package com.example.soontok.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

object ProxyAutoSelector {
    private val client = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

    suspend fun pickWorkingProxy(): String? = withContext(Dispatchers.IO) {
        val candidates = mutableListOf<String>()
        // Try to fetch fresh proxy list
        runCatching {
            val req = Request.Builder()
                .url("https://api.proxyscrape.com/v2/?request=displayproxies&protocol=http&timeout=5000&country=all&ssl=all&anonymity=all")
                .get().build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.body?.string().orEmpty().lines().map { it.trim() }.filter { it.contains(":") }.take(30).forEach { candidates.add(it) }
                }
            }
        }
        // fallback static candidates (may be stale, but better than nothing)
        if (candidates.isEmpty()) candidates.addAll(listOf())

        for (p in candidates.shuffled().take(15)) {
            val parts = p.split(":")
            if (parts.size < 2) continue
            val host = parts[0].trim()
            val port = parts[1].trim().toIntOrNull() ?: continue
            val ok = runCatching {
                val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
                val pc = OkHttpClient.Builder().proxy(proxy).callTimeout(6, TimeUnit.SECONDS).build()
                val req = Request.Builder().url("https://www.tiktok.com/").head().build()
                pc.newCall(req).execute().use { it.code in 200..399 || it.code == 405 }
            }.getOrDefault(false)
            if (ok) return@withContext "$host:$port"
        }
        null
    }
}
