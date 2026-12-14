package com.winlator.core

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit

object Network {
    private const val TAG = "Network"

    // 可选：开启 DoH（DNS over HTTPS）防污染，用于绕过运营商对 raw.githubusercontent.com 等域名的 DNS 污染。
    // 默认关闭。默认源 cdn.jsdelivr.net 在国内走系统 DNS 即可，只有需要访问被污染的源时才建议开启。
    private const val USE_DOH_DNS = false

    private const val PROBE_CONNECT_TIMEOUT_SECONDS = 3L
    private const val PROBE_READ_TIMEOUT_SECONDS = 5L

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

    // ---------- 文件下载（多源回退 + 断点续传）----------

    suspend fun downloadToFile(url: String, destination: File, onProgress: ((Int) -> Unit)? = null): Boolean =
        downloadToFile(listOf(url), destination, onProgress)

    suspend fun downloadToFile(urls: List<String>, destination: File, onProgress: ((Int) -> Unit)? = null): Boolean = withContext(Dispatchers.IO) {
        destination.parentFile?.mkdirs()
        for (url in urls) {
            try {
                if (downloadToFileOnce(url, destination, onProgress)) return@withContext true
            }
            catch (e: Exception) {
                Log.w(TAG, "Failed to download file from $url", e)
            }
        }
        if (destination.isFile) destination.delete()
        false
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