package com.example.soontok.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object UpdateChecker {
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private const val RELEASES_URL = "https://api.github.com/repos/solarsolaroff-creator/SoonTok/releases/latest"

    data class UpdateInfo(val versionName: String, val apkUrl: String, val notes: String)

    suspend fun check(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(RELEASES_URL).header("Accept", "application/vnd.github+json").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string().orEmpty())
                val tag = json.optString("tag_name").removePrefix("v").trim()
                if (tag.isBlank() || tag == currentVersion.trim()) return@runCatching null
                if (!isNewer(tag, currentVersion)) return@runCatching null
                val assets = json.optJSONArray("assets")
                var apkUrl = json.optString("html_url")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.optJSONObject(i) ?: continue
                        val name = a.optString("name")
                        if (name.endsWith(".apk")) { apkUrl = a.optString("browser_download_url").ifBlank { apkUrl }; break }
                    }
                }
                UpdateInfo(tag, apkUrl, json.optString("body").take(500))
            }
        }.getOrNull()
    }

    private fun isNewer(remote: String, current: String): Boolean {
        fun parts(v: String) = v.split(Regex("[^0-9]+")).filter { it.isNotBlank() }.map { it.toIntOrNull() ?: 0 }
        val r = parts(remote); val c = parts(current)
        val n = maxOf(r.size, c.size)
        for (i in 0 until n) {
            val rv = r.getOrElse(i) { 0 }; val cv = c.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return remote.trim() != current.trim() && remote.isNotBlank()
    }

    fun openUpdate(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
