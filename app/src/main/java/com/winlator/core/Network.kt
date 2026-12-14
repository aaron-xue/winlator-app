package com.winlator.core

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

object Network {
    private const val TAG = "Network"

    // 可选：开启 DoH（DNS over HTTPS）防污染，用于绕过运营商对 raw.githubusercontent.com 等域名的 DNS 污染。
    // 默认关闭。默认源 cdn.jsdelivr.net 在国内走系统 DNS 即可，只有需要访问被污染的源时才建议开启。
    private const val USE_DOH_DNS = false

    private const val PROBE_CONNECT_TIMEOUT_SECONDS = 3L
    private const val PROBE_READ_TIMEOUT_SECONDS = 5L

    private const val SEGMENT_COUNT = 8
    private const val MAX_SEGMENT_RETRIES = 3
    private const val SEGMENT_THRESHOLD = 8L * 1024 * 1024 // 8MB

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .apply { if (USE_DOH_DNS) dns(DohDns) }
        .build()

    // 连通性预探测客户端：使用更短的超时，避免卡在长时间 loading
    val probeClient: OkHttpClient = client.newBuilder()
        .connectTimeout(PROBE_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(PROBE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    // ---------- 字符串下载 ----------

    suspend fun downloadString(url: String): String? = downloadString(listOf(url))

    suspend fun downloadString(urls: List<String>): String? = withContext(Dispatchers.IO) {
        for (url in urls) {
            val result = downloadStringOnce(url)
            if (result != null) return@withContext result
        }
        null
    }

    private fun downloadStringOnce(url: String): String? {
        return try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }
        catch (e: Exception) {
            Log.w(TAG, "Failed to download string from $url", e)
            null
        }
    }

    // ---------- 文件下载（多源回退 + 断点续传 + 大文件分段多线程）----------

    suspend fun downloadToFile(url: String, destination: File, onProgress: ((Int) -> Unit)? = null): Boolean =
        downloadToFile(listOf(url), destination, onProgress)

    suspend fun downloadToFile(urls: List<String>, destination: File, onProgress: ((Int) -> Unit)? = null): Boolean = withContext(Dispatchers.IO) {
        destination.parentFile?.mkdirs()

        var index = 0
        while (index < urls.size) {
            when (val result = probeSource(urls[index])) {
                is ProbeResult.RangeSupported -> {
                    if (result.total > SEGMENT_THRESHOLD && downloadSegmented(urls, index, destination, result.total, onProgress)) {
                        return@withContext true
                    }
                    if (downloadSingleFrom(urls, index, destination, onProgress)) return@withContext true
                    break
                }
                is ProbeResult.NoRange -> {
                    if (downloadSingleFrom(urls, index, destination, onProgress)) return@withContext true
                    break
                }
                is ProbeResult.Unreachable -> index++
            }
        }

        if (destination.isFile) destination.delete()
        false
    }

    private fun downloadSingleFrom(urls: List<String>, startIndex: Int, destination: File, onProgress: ((Int) -> Unit)?): Boolean {
        for (i in startIndex until urls.size) {
            try {
                if (downloadToFileOnce(urls[i], destination, onProgress)) return true
            }
            catch (e: Exception) {
                Log.w(TAG, "Failed to download file from ${urls[i]}", e)
            }
        }
        return false
    }

    private fun probeSource(url: String): ProbeResult {
        return try {
            val request = Request.Builder().url(url).header("Range", "bytes=0-0").build()
            probeClient.newCall(request).execute().use { response ->
                when (response.code) {
                    206 -> ProbeResult.RangeSupported(parseContentRangeTotal(response))
                    else -> ProbeResult.NoRange
                }
            }
        }
        catch (e: Exception) {
            ProbeResult.Unreachable
        }
    }

    private fun parseContentRangeTotal(response: Response): Long {
        val contentRange = response.header("Content-Range") ?: return -1
        val slash = contentRange.lastIndexOf('/')
        if (slash < 0 || slash + 1 >= contentRange.length) return -1
        val totalStr = contentRange.substring(slash + 1).trim()
        if (totalStr == "*") return -1
        return totalStr.toLongOrNull() ?: -1
    }

    private fun downloadSegmented(urls: List<String>, startIndex: Int, destination: File, total: Long, onProgress: ((Int) -> Unit)?): Boolean {
        val sources = urls.subList(startIndex, urls.size)
        if (sources.isEmpty()) return false

        val parent = destination.parentFile ?: return false
        if (!parent.isDirectory()) parent.mkdirs()

        val chunk = (total + SEGMENT_COUNT - 1) / SEGMENT_COUNT
        val count = maxOf(1, ((total + chunk - 1) / chunk).toInt())

        val failures = AtomicInteger(0)
        val latch = CountDownLatch(count)
        val executor = Executors.newFixedThreadPool(SEGMENT_COUNT)

        for (i in 0 until count) {
            val start = i * chunk
            val end = minOf(start + chunk - 1, total - 1)
            val segFile = File(parent, destination.name + ".seg$i")
            executor.execute {
                val ok = try {
                    downloadSegment(segFile, sources, start, end)
                }
                catch (e: Exception) {
                    false
                }
                if (!ok) failures.incrementAndGet()
                latch.countDown()
            }
        }

        val progressDone = AtomicBoolean(false)
        val progressThread = Thread {
            var lastProgress = -1
            while (!progressDone.get()) {
                try {
                    Thread.sleep(200)
                }
                catch (e: InterruptedException) {
                    break
                }
                val progress = (sumSegmentSizes(destination, count) * 100 / total).toInt()
                if (progress != lastProgress && onProgress != null) {
                    lastProgress = progress
                    onProgress(progress)
                }
            }
        }
        progressThread.start()

        latch.await()
        progressDone.set(true)
        try {
            progressThread.join(1000)
        }
        catch (e: InterruptedException) {
        }
        executor.shutdownNow()

        if (failures.get() > 0) {
            cleanupSegments(destination, count)
            return false
        }
        if (!assembleSegments(destination, count)) {
            cleanupSegments(destination, count)
            return false
        }
        return true
    }

    private fun downloadSegment(segFile: File, sources: List<String>, start: Long, end: Long): Boolean {
        val expected = end - start + 1
        if (segFile.isFile && segFile.length() >= expected) return true

        val maxAttempts = maxOf(sources.size * 2, MAX_SEGMENT_RETRIES)
        for (attempt in 0 until maxAttempts) {
            if (segFile.isFile && segFile.length() >= expected) return true

            val offset = if (segFile.isFile) segFile.length() else 0L
            val resumeStart = start + offset
            if (resumeStart > end) return true

            val url = sources[attempt % sources.size]
            val request = Request.Builder().url(url).header("Range", "bytes=$resumeStart-$end").build()
            try {
                client.newCall(request).execute().use { response ->
                    if (response.code == 416) return true
                    if (response.code == 206) {
                        val body = response.body
                        if (body != null) {
                            body.byteStream().use { input ->
                                FileOutputStream(segFile, true).use { output ->
                                    val buffer = ByteArray(StreamUtils.BUFFER_SIZE)
                                    var read = input.read(buffer)
                                    while (read != -1) {
                                        output.write(buffer, 0, read)
                                        read = input.read(buffer)
                                    }
                                }
                            }
                        }
                    }
                }
                if (segFile.isFile && segFile.length() >= expected) return true
            }
            catch (e: Exception) {
                // 重试，下一次尝试轮转备用源
            }
        }
        return false
    }

    private fun sumSegmentSizes(destination: File, count: Int): Long {
        val parent = destination.parentFile ?: return 0
        var sum = 0L
        for (i in 0 until count) {
            val segFile = File(parent, destination.name + ".seg$i")
            if (segFile.isFile) sum += segFile.length()
        }
        return sum
    }

    private fun cleanupSegments(destination: File, count: Int) {
        val parent = destination.parentFile ?: return
        for (i in 0 until count) {
            File(parent, destination.name + ".seg$i").delete()
        }
    }

    private fun assembleSegments(destination: File, count: Int): Boolean {
        val parent = destination.parentFile ?: return false
        val staging = File(parent, destination.name + ".part")
        return try {
            for (i in 0 until count) {
                if (!File(parent, destination.name + ".seg$i").isFile) return false
            }

            val buffer = ByteArray(StreamUtils.BUFFER_SIZE)
            FileOutputStream(staging).use { out ->
                for (i in 0 until count) {
                    FileInputStream(File(parent, destination.name + ".seg$i")).use { input ->
                        var read = input.read(buffer)
                        while (read != -1) {
                            out.write(buffer, 0, read)
                            read = input.read(buffer)
                        }
                    }
                }
            }

            if (destination.isFile) destination.delete()
            if (!staging.renameTo(destination)) return false
            cleanupSegments(destination, count)
            true
        }
        catch (e: Exception) {
            staging.delete()
            false
        }
    }

    private fun downloadToFileOnce(url: String, destination: File, onProgress: ((Int) -> Unit)?): Boolean {
        val existing = if (destination.isFile) destination.length() else 0L
        val builder = Request.Builder().url(url)
        if (existing > 0) builder.header("Range", "bytes=$existing-")

        return client.newCall(builder.build()).execute().use { response ->
            if (response.code == 416) return true // 已下载完整
            if (response.code != 200 && response.code != 206) return false

            val body = response.body ?: return false
            val append = response.code == 206
            val contentLength = if (append) existing + body.contentLength() else body.contentLength()

            body.byteStream().use { input ->
                FileOutputStream(destination, append).use { output ->
                    val buffer = ByteArray(StreamUtils.BUFFER_SIZE)
                    var total = if (append) existing else 0L
                    var lastProgress = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        total += read
                        if (contentLength > 0 && onProgress != null) {
                            val progress = ((total * 100) / contentLength).toInt()
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
            }
            true
        }
    }

}

// 源探测结果：区分不可达、可达但不支持 Range、支持 Range（附带总大小）
private sealed class ProbeResult {
    object Unreachable : ProbeResult()
    object NoRange : ProbeResult()
    data class RangeSupported(val total: Long) : ProbeResult()
}

// DoH（DNS over HTTPS）防污染解析器：通过 HTTPS 向公共 DoH 服务器查询，绕过运营商 DNS 污染
private object DohDns : Dns {
    private const val DOH_HOST = "dns.alidns.com"
    private val DOH_IPS = listOf("223.5.5.5", "223.6.6.6")

    // DoH 服务器自身用固定 IP 解析，避免递归依赖系统 DNS
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                if (hostname.equals(DOH_HOST, ignoreCase = true)) {
                    return DOH_IPS.map { InetAddress.getByName(it) }
                }
                return Dns.SYSTEM.lookup(hostname)
            }
        })
        .build()

    override fun lookup(hostname: String): List<InetAddress> {
        val doh = resolve(hostname)
        if (doh.isNotEmpty()) return doh
        return Dns.SYSTEM.lookup(hostname)
    }

    private fun resolve(hostname: String): List<InetAddress> {
        return try {
            val url = "https://$DOH_HOST/resolve?name=$hostname&type=A"
            val request = Request.Builder().url(url).header("Accept", "application/dns-json").build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val json = JSONObject(response.body?.string() ?: return emptyList())
                val answers = json.optJSONArray("Answer") ?: return emptyList()
                val result = ArrayList<InetAddress>()
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i)
                    if (item != null && item.optInt("type") == 1) {
                        val ip = item.optString("data")
                        if (ip.isNotEmpty()) result.add(InetAddress.getByName(ip))
                    }
                }
                result
            }
        }
        catch (e: Exception) {
            emptyList()
        }
    }
}