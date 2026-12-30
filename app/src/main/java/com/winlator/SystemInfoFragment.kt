package com.winlator

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import com.winlator.core.GPUHelper
import com.winlator.core.MmkvPreferences
import com.winlator.ui.theme.WinlatorTheme
import java.io.File
import java.io.IOException
import java.util.Locale

class SystemInfoFragment : Fragment() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (requireActivity() as AppCompatActivity).supportActionBar?.title = getString(R.string.system_info)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val preferences = MmkvPreferences.getDefault()
        val darkTheme = preferences.getInt("app_theme", SettingsFragment.APP_THEME_DARK.toInt()) != SettingsFragment.APP_THEME_LIGHT.toInt()

        return ComposeView(context).apply {
            setContent {
                WinlatorTheme(darkTheme = darkTheme) {
                    SystemInfoScreen()
                }
            }
        }
    }
}

private const val TAG = "SystemInfoFragment"

@Composable
private fun SystemInfoScreen() {
    val context = LocalContext.current

    // 系统信息含 /proc/cpuinfo 读取与 Vulkan native 调用，只构建一次避免重组时重复执行
    val systemInfo = remember(context) { buildSystemInfo(context) }

    // 进入界面时打印一次到 logcat（LaunchedEffect 保证只执行一次）
    LaunchedEffect(Unit) {
        Log.d(TAG, "System info:\n$systemInfo")
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.system_info),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            systemInfo,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

private fun getGpuInfo(context: Context): String {
    val gpuInfo = StringBuilder()
    try {
        // 通过 OpenGL ES 获取 GPU 型号
        val gpuModel = GPUHelper.glGetRenderer(context)
        if (gpuModel.isNotEmpty()) {
            gpuInfo.append(context.getString(R.string.system_info_gpu_model)).append("：").append(gpuModel).append(System.lineSeparator())
        }

        // 通过 Vulkan 获取 API 版本
        val apiVersion = GPUHelper.vkGetApiVersion()
        if (apiVersion > 0) {
            val versionStr =
                String.format(
                    Locale.ENGLISH,
                    "%d.%d.%d",
                    GPUHelper.vkVersionMajor(apiVersion),
                    GPUHelper.vkVersionMinor(apiVersion),
                    GPUHelper.vkVersionPatch(apiVersion),
                )
            gpuInfo.append(context.getString(R.string.system_info_vulkan_version)).append("：").append(versionStr).append(System.lineSeparator())
        }
    } catch (e: Exception) {
        gpuInfo.append("Unable to get GPU info: ").append(e.message)
    }
    return gpuInfo.toString()
}

private fun getCpuInfoFromProc(context: Context): String {
    val cpuInfo = StringBuilder()
    val variant = StringBuilder()
    var processorCount = 0
    var cpuFeatures: String? = null

    try {
        File("/proc/cpuinfo").bufferedReader().useLines { lines ->
            lines.forEach { line ->
                when {
                    line.startsWith("processor") -> processorCount++

                    line.startsWith("CPU variant") -> {
                        val parts = line.split(":")
                        if (parts.size > 1) {
                            variant.append("CPU").append(processorCount - 1)
                                .append("：").append(parts[1].trim())
                                .append(System.lineSeparator())
                        }
                    }

                    (line.startsWith("Features") || line.startsWith("flags")) && cpuFeatures == null -> {
                        val parts = line.split(":")
                        if (parts.size > 1) {
                            cpuFeatures = parts[1].trim()
                        }
                    }
                }
            }
        }

        cpuInfo.append(context.getString(R.string.system_info_cpu_cores)).append("：").append(processorCount).append(System.lineSeparator())
        cpuInfo.append(variant)
        // 局部变量承接，避免 var 被 lambda 捕获后 smart cast 失效
        val features = cpuFeatures
        if (features != null) {
            cpuInfo.append(context.getString(R.string.system_info_cpu_features)).append("：").append(features)
        }
    } catch (e: IOException) {
        cpuInfo.append("Unable to read /proc/cpuinfo: ").append(e.message)
    }
    return cpuInfo.toString()
}

/** 汇总设备 / CPU / GPU / 内存信息，供系统信息界面展示。 */
private fun buildSystemInfo(context: Context): String = buildString {
    val sep = System.lineSeparator()
    val str: (Int) -> String = { resId -> context.getString(resId) }

    // === 通用信息 ===
    append("=== ${str(R.string.system_info_general_information)} ===").append(sep)
    append("${str(R.string.system_info_device_manufacturer)}：${Build.MANUFACTURER}").append(sep)
    append("${str(R.string.system_info_device_model)}：${Build.MODEL}").append(sep)
    append("${str(R.string.system_info_device_name)}：${Build.DEVICE}").append(sep)
    append("${str(R.string.system_info_product)}：${Build.PRODUCT}").append(sep)
    append("${str(R.string.system_info_hardware)}：${Build.HARDWARE}").append(sep)
    append("${str(R.string.system_info_supported_abis)}：${Build.SUPPORTED_ABIS.joinToString(", ")}").append(sep)
    append("${str(R.string.system_info_android_version)}：${Build.VERSION.RELEASE} API（${Build.VERSION.SDK_INT}）").append(sep)
    append("${str(R.string.system_info_android_security_patch)}：${Build.VERSION.SECURITY_PATCH}").append(sep)
    append("${str(R.string.system_info_build_id)}：${Build.ID}").append(sep).append(sep)

    // === CPU 信息 ===
    append("=== ${str(R.string.system_info_cpu_info)} ===").append(sep)
    // SOC_MODEL 为 API 31+（Android 12）新增，旧系统下为空字符串
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL.orEmpty().isNotBlank()) {
        append("${str(R.string.system_info_soc)} ${Build.SOC_MODEL}").append(sep)
    }
    append(getCpuInfoFromProc(context)).append(sep).append(sep)

    // === GPU 信息 ===
    append("=== ${str(R.string.system_info_gpu_information)} ===").append(sep)
    append(getGpuInfo(context)).append(sep)

    // === 内存信息 ===
    append("=== ${str(R.string.system_info_memory_info)} ===").append(sep)
    // getSystemService 可能返回 null，用 as? 安全转换并判空；totalMem 为 0 时显示 "?"
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val totalRamMb = activityManager?.let { am ->
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        memInfo.totalMem.takeIf { it > 0 }?.div(1024 * 1024)
    }
    append("${str(R.string.system_info_total_memory)}： ${totalRamMb ?: "?"} MB")
}