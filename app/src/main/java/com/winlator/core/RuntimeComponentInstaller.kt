package com.winlator.core

import android.content.Context
import android.content.Intent
import com.winlator.R
import com.winlator.XServerDisplayActivity
import com.winlator.container.Container
import com.winlator.services.ForegroundService
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Executes a WinNative-style component manifest against the target container.
 *
 * The manifest is a minimal YAML document whose `Steps` list supports the
 * `install_msi`, `override_dll` and `uninstall` actions. Installers are staged
 * under `C:\wn-install` and launched inside the container through
 * XServerDisplayActivity running in dependency-install mode, then the process
 * exit code is collected via [DependencyInstallBridge].
 */
class RuntimeComponentInstaller(
    private val context: Context,
    private val container: Container,
    private val componentId: String,
    private val manifestYaml: String,
    private val componentDir: File,
) {
    companion object {
        const val INSTALLED_DIR = ".wn-components"
        private const val DLL_OVERRIDES = "Software\\Wine\\DllOverrides"
        private const val INSTALL_TIMEOUT_MS = 30 * 60 * 1000L
        private const val MSI_LOG_NAME = "msi-install.log"
        private const val PROGRESS_POLL_MS = 400L
        private const val PROGRESS_TAIL_BYTES = 8192L
        private const val MSI_SCAN_CHUNK_BYTES = 512L * 1024L
        private const val MSI_STAGE_CREEP_MS = 15_000L

        /** `Progress: 42`, `Progress: 1234, 5678` — case-insensitive, as Wine may upper-case it. */
        private val PROGRESS_REGEX =
            Regex("""Progress:\s*(\d+)(?:\s*,\s*(\d+))?""", RegexOption.IGNORE_CASE)

        /**
         * Matches Wine's msiexec action lines in either language:
         *   `Action start 4:12:33: InstallFiles.` / `Action ended 4:12:33: InstallFiles. Return value 1.`
         *   `操作开始 4:12:33: InstallFiles。` / `操作结束 4:12:33: InstallFiles。返回值 1。`
         * Group 1 = English verb, group 2 = Chinese verb, group 3 = action name.
         */
        private val MSI_ACTION_LINE_REGEX =
            Regex("""(?:Action\s+(start|ended)|操作(开始|结束))\s*\d+:\d+:\d+:\s*([A-Za-z0-9_.]+)""")

        /** Percentage to show once the given standard action has finished. */
        private val MSI_ACTION_PROGRESS =
            mapOf(
                "COSTINITIALIZE" to 2,
                "FILECOST" to 4,
                "ISOLATECOMPONENTS" to 5,
                "COSTFINALIZE" to 8,
                "MIGRATEFEATURESTATES" to 9,
                "INSTALLVALIDATE" to 10,
                "INSTALLINITIALIZE" to 12,
                "ALLOCATEREGISTRYSPACE" to 13,
                "PROCESSCOMPONENTS" to 14,
                "UNPUBLISHCOMPONENTS" to 15,
                "MSIUNPUBLISHASSEMBLIES" to 15,
                "UNPUBLISHFEATURES" to 15,
                "STOPSERVICES" to 16,
                "DELETESERVICES" to 16,
                "UNREGISTERCOMPLUS" to 16,
                "SELFUNREGMODULES" to 17,
                "UNREGISTERTYPELIBRARIES" to 17,
                "REMOVEODBC" to 17,
                "UNREGISTERFONTS" to 17,
                "REMOVEREGISTRYVALUES" to 18,
                "UNREGISTERCLASSINFO" to 18,
                "UNREGISTEREXTENSIONINFO" to 18,
                "UNREGISTERPROGIDINFO" to 18,
                "UNREGISTERMIMEINFO" to 18,
                "REMOVEINIVALUES" to 18,
                "REMOVESHORTCUTS" to 18,
                "REMOVEENVIRONMENTSTRINGS" to 18,
                "REMOVEDUPLICATEFILES" to 18,
                "REMOVEFILES" to 19,
                "REMOVEFOLDERS" to 20,
                "CREATEFOLDERS" to 22,
                "MOVEFILES" to 24,
                "INSTALLFILES" to 75,
                "PATCHFILES" to 78,
                "DUPLICATEFILES" to 80,
                "BINDIMAGE" to 81,
                "CREATESHORTCUTS" to 84,
                "REGISTERCLASSINFO" to 85,
                "REGISTEREXTENSIONINFO" to 85,
                "REGISTERPROGIDINFO" to 86,
                "REGISTERMIMEINFO" to 86,
                "REGISTERTYPELIBRARIES" to 88,
                "SELFREGMODULES" to 91,
                "REGISTERCOMPLUS" to 92,
                "INSTALLODBC" to 92,
                "REGISTERFONTS" to 93,
                "INSTALLREGISTRYVALUES" to 95,
                "REGISTERPRODUCT" to 96,
                "PUBLISHCOMPONENTS" to 96,
                "MSIPUBLISHASSEMBLIES" to 97,
                "PUBLISHFEATURES" to 97,
                "PUBLISHPRODUCT" to 98,
                "INSTALLEXECUTE" to 98,
                "INSTALLEXECUTEAGAIN" to 98,
                "STARTSERVICES" to 98,
                "INSTALLFINALIZE" to 99,
                "REMOVEEXISTINGPRODUCTS" to 99,
                "REGISTERUSER" to 99,
                "SCHEDULEREBOOT" to 99,
                "INSTALL" to 100,
            )

        /**
         * Wine's msiexec log is written in the system ANSI code page (GBK on Chinese locales, UTF-8
         * on C.UTF-8). Try UTF-8 first and fall back to GBK when replacement chars appear.
         */
        private fun decodeMsiLog(bytes: ByteArray): String {
            val utf8 = String(bytes, Charsets.UTF_8)
            if (!utf8.contains('\uFFFD')) return utf8
            return try {
                String(bytes, java.nio.charset.Charset.forName("GBK"))
            } catch (e: Exception) {
                utf8
            }
        }
    }

    private val driveC = File(container.rootDir, ".wine/drive_c")
    private val userReg = File(container.rootDir, ".wine/user.reg")

    fun run() {
        if (!driveC.isDirectory) throw RuntimeException("容器尚未初始化")

        val steps = parseSteps(manifestYaml)
        for (step in steps) {
            val action = step["action"] as? String
            when (action) {
                "install_msi" -> installMsi(step)
                "override_dll" -> overrideDll(step)
                "uninstall" -> {} // Installer overwrites the previous version, nothing to do here.
            }
        }

        markInstalled()
    }

    private fun markInstalled() {
        val dir = File(container.rootDir, INSTALLED_DIR)
        dir.mkdirs()
        val marker = File(dir, componentId)
        marker.writeText(System.currentTimeMillis().toString())
    }

    private fun installMsi(step: Map<String, Any>) {
        val targetList = step["for"] as? List<*>
        if (!targetList.isNullOrEmpty()) {
            val requiresWin64 = targetList.any { it.toString() == "win64" }
            if (requiresWin64 && is32BitWine()) return
        }

        val fileName = (step["rename"] as? String) ?: (step["file_name"] as? String) ?: return
        val src = File(componentDir, fileName)
        if (!src.isFile) throw RuntimeException("找不到安装包：$fileName")

        val stageDir = File(driveC, "wn-install")
        stageDir.mkdirs()
        val staged = File(stageDir, fileName)
        if (!FileUtils.copy(src, staged)) throw RuntimeException("无法复制安装包：$fileName")

        val winPath = "C:\\wn-install\\$fileName"
        val arguments = (step["arguments"] as? String).orEmpty()

        // /L*V produces a verbose log we tail while msiexec runs so the launch dialog can show a
        // real percentage instead of a bare elapsed-time counter.
        val logFile = File(stageDir, MSI_LOG_NAME)
        logFile.delete()
        val bootArgs =
            "/i $winPath /L*V C:\\wn-install\\$MSI_LOG_NAME ${arguments.ifBlank { "/quiet" }} /norestart"
                .trim()

        val code =
            launchInContainerAndWait(
                "msiexec",
                bootArgs,
                logFile,
                context.getString(R.string.installing_component, fileName),
            )
        val msiResult = dumpMsiLog(logFile)
        if (code != 0 && code != 3010 && code != 143) {
            throw RuntimeException("安装失败，退出码：$code")
        }
        if (msiResult != null && msiResult != 1) {
            throw RuntimeException("安装失败，MSI 返回：$msiResult")
        }
    }

    private fun overrideDll(step: Map<String, Any>) {
        val dll = step["dll"] as? String ?: return
        val type = (step["type"] as? String) ?: "native,builtin"
        WineRegistryEditor(userReg).use { editor ->
            editor.setCreateKeyIfNotExist(true)
            editor.setStringValue(DLL_OVERRIDES, dll, type)
        }
    }

    private fun dumpMsiLog(log: File): Int? {
        val length =
            try {
                log.length()
            } catch (e: Exception) {
                -1L
            }
        if (!log.isFile || length <= 0) return null
        val size = minOf(length, PROGRESS_TAIL_BYTES).toInt()
        val bytes = ByteArray(size)
        try {
            java.io.RandomAccessFile(log, "r").use { raf ->
                raf.seek(length - size)
                var off = 0
                while (off < size) {
                    val n = raf.read(bytes, off, size - off)
                    if (n < 0) break
                    off += n
                }
            }
        } catch (_: Exception) {
            return null
        }
        val text = decodeMsiLog(bytes).replace("\r", "")
        val lines = text.lines()
        // Wine has no "MainEngineThread is returning" line (that's native Windows). The authoritative
        // result is the top-level INSTALL action's "Return value N". Wine writes `!rc`, so 1 = success.
        val installEndLine =
            lines.lastOrNull {
                (it.contains("Action ended") || it.contains("操作结束")) && it.contains("INSTALL")
            }
        return installEndLine?.let { line ->
            val m =
                Regex("""返回值\s*(\d+)""").find(line) ?: Regex("""Return value\s*(\d+)""").find(line)
            m?.groupValues?.get(1)?.toIntOrNull()
        }
    }

    private fun is32BitWine(): Boolean = container.wineVersion.contains("x86")

    private fun launchInContainerAndWait(
        bootExe: String,
        bootArgs: String,
        progressLog: File? = null,
        statusText: String? = null,
    ): Int {
        if (ForegroundService.isSessionActive()) {
            throw RuntimeException("请先退出正在运行的容器")
        }

        DependencyInstallBridge.begin()
        DependencyInstallBridge.updateStatus(statusText)
        val intent = Intent(context, XServerDisplayActivity::class.java).apply {
            putExtra("container_id", container.id)
            putExtra("boot_exe", bootExe)
            putExtra("boot_exe_args", bootArgs)
            putExtra("is_dependency_installer", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val stopTailer = progressLog?.let { startProgressTailer(it) }
        context.startActivity(intent)

        return try {
            DependencyInstallBridge.await(INSTALL_TIMEOUT_MS)
                ?: throw RuntimeException("安装超时")
        } finally {
            stopTailer?.run()
            DependencyInstallBridge.updateProgress(-1)
            DependencyInstallBridge.updateAction(null)
            DependencyInstallBridge.updateStatus(null)
            DependencyInstallBridge.reset()
        }
    }

    /**
     * Watches [log] (written by msiexec inside the container) on a background thread and forwards
     * the newest parsed percentage to the launch dialog. Returns a handle that stops the thread.
     */
    private fun startProgressTailer(log: File): Runnable {
        val stop = AtomicBoolean(false)
        val tracker = MsiProgressTracker()
        var lastReportedPercent = -1
        var lastActionName: String? = null
        val worker =
            thread(start = true, isDaemon = true, name = "msi-progress-tail") {
                while (!stop.get()) {
                    val percent = tracker.poll(log)
                    val action = tracker.actionName
                    if (action != lastActionName) {
                        lastActionName = action
                        DependencyInstallBridge.updateAction(action)
                    }
                    if (percent != null && percent != lastReportedPercent) {
                        lastReportedPercent = percent
                        DependencyInstallBridge.updateProgress(percent)
                    }
                    try {
                        Thread.sleep(PROGRESS_POLL_MS)
                    } catch (e: InterruptedException) {
                        break
                    }
                }
            }
        return Runnable {
            stop.set(true)
            worker.interrupt()
        }
    }

    /**
     * Reads the tail of the msiexec log and returns the most recent progress percentage, or null if
     * the log has no parsable `Progress:` entry yet.
     */
    private fun readProgressPercent(log: File): Int? {
        val length =
            try {
                if (!log.isFile) return null
                log.length()
            } catch (e: Exception) {
                return null
            }
        if (length <= 0) return null
        val size = minOf(length, PROGRESS_TAIL_BYTES).toInt()
        var from = length - size
        if (from % 2L != 0L) from -= 1
        val bytes = ByteArray((length - from).toInt())
        try {
            java.io.RandomAccessFile(log, "r").use { raf ->
                raf.seek(from)
                var offset = 0
                while (offset < bytes.size) {
                    val n = raf.read(bytes, offset, bytes.size - offset)
                    if (n < 0) break
                    offset += n
                }
            }
        } catch (e: Exception) {
            return null
        }

        var result: Int? = null
        for (charset in listOf(Charsets.UTF_8, Charsets.UTF_16LE)) {
            val text =
                try {
                    String(bytes, charset)
                } catch (e: Exception) {
                    continue
                }
            val match = PROGRESS_REGEX.findAll(text).lastOrNull() ?: continue
            val first = match.groupValues[1].toLongOrNull() ?: continue
            val total = match.groupValues[2].takeIf { it.isNotEmpty() }?.toLongOrNull()
            val percent =
                when {
                    total != null && total > 0 -> first * 100 / total
                    first in 0L..100L -> first
                    else -> continue
                }
            result = percent.coerceIn(0L, 100L).toInt()
        }
        return result
    }

    /**
     * Incremental scanner for the msiexec verbose log. Wine's msiexec never writes a numeric
     * `Progress:` value, so progress is driven by how far the standard-action sequence has advanced.
     */
    private inner class MsiProgressTracker {
        private var offset = 0L
        private var percent = -1
        private var stageEndedAt = 0L

        /** Raw name of the action currently running, or the one that just finished. */
        @Volatile var actionName: String? = null

        fun poll(log: File): Int? {
            readProgressPercent(log)?.let { return it }
            val length =
                try {
                    if (!log.isFile) return current()
                    log.length()
                } catch (e: Exception) {
                    return current()
                }
            if (length > offset) {
                val chunk = minOf(length - offset, MSI_SCAN_CHUNK_BYTES).toInt()
                val bytes = ByteArray(chunk)
                val read =
                    try {
                        java.io.RandomAccessFile(log, "r").use { raf ->
                            raf.seek(offset)
                            var off = 0
                            while (off < chunk) {
                                val n = raf.read(bytes, off, chunk - off)
                                if (n < 0) break
                                off += n
                            }
                            off
                        }
                    } catch (e: Exception) {
                        return current()
                    }
                val text = decodeMsiLog(bytes.copyOf(read))
                for (m in MSI_ACTION_LINE_REGEX.findAll(text)) {
                    val name = m.groupValues[3]
                    val key = name.uppercase(Locale.ROOT)
                    val isStart = m.groupValues[1] == "start" || m.groupValues[2] == "开始"
                    if (isStart) {
                        if (key != "INSTALL") actionName = name
                        continue
                    }
                    val target = MSI_ACTION_PROGRESS[key]
                    if (target != null && target > percent) {
                        percent = target
                        stageEndedAt = System.currentTimeMillis()
                        actionName = name
                    }
                }
                offset = length
            }
            return current()
        }

        /** Creeps towards the next action's value so long-running stages keep moving. */
        private fun current(): Int? {
            if (percent < 0) return null
            val next = MSI_ACTION_PROGRESS.values.filter { it > percent }.minOrNull() ?: 100
            val room = (next - percent).coerceAtLeast(0)
            if (room == 0) return percent
            val creep =
                ((System.currentTimeMillis() - stageEndedAt).toDouble() / MSI_STAGE_CREEP_MS * room)
                    .coerceIn(0.0, room * 0.9)
            return (percent + creep).toInt().coerceIn(0, 100)
        }
    }

    /**
     * Parses the minimal YAML used by component manifests. Only the `Steps`
     * block is consumed; each step is a `- action: ...` list item followed by
     * indented `key: value` fields. `for:` sub-lists are collected verbatim.
     */
    private fun parseSteps(yaml: String): List<Map<String, Any>> {
        val steps = mutableListOf<MutableMap<String, Any>>()
        var currentStep: MutableMap<String, Any>? = null
        var currentFor: MutableList<String>? = null
        var inSteps = false

        for (rawLine in yaml.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val indent = rawLine.length - rawLine.trimStart().length

            if (indent == 0 && !trimmed.startsWith("- ")) {
                inSteps = trimmed.startsWith("Steps:")
                continue
            }
            if (!inSteps) continue

            if (trimmed.startsWith("- ")) {
                val item = trimmed.substring(2).trim()
                if (item.startsWith("action:")) {
                    val step = mutableMapOf<String, Any>()
                    step["action"] = item.substringAfter(":", "").trim()
                    steps.add(step)
                    currentStep = step
                    currentFor = null
                }
                else currentFor?.add(item)
            }
            else if (currentStep != null) {
                val step = currentStep
                val key = trimmed.substringBefore(":").trim()
                val value = trimmed.substringAfter(":", "").trim()
                if (key == "for") {
                    val forList = mutableListOf<String>()
                    step["for"] = forList
                    currentFor = forList
                    if (value.isNotEmpty()) forList.add(value.trim('[', ']'))
                }
                else step[key] = value
            }
        }

        return steps
    }
}