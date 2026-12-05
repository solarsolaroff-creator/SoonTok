package com.example.soontok.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TikTokProfile(val username: String = "", val avatarUrl: String = "", val nickname: String = "")

object TikTokSessionRepository {
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    suspend fun verifySession(sessionId: String): Result<TikTokProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val sid = sessionId.trim()
            if (sid.isBlank()) error("sessionid пустой")
            val req = Request.Builder()
                .url("https://www.tiktok.com/passport/web/account/info/?aid=1459&app_language=en&app_name=tiktok_web&browser_language=en-US&browser_name=Mozilla&browser_online=true&browser_platform=Win32&browser_version=5.0")
                .get()
                .header("Cookie", "sessionid=$sid; sessionid_ss=$sid")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                .header("Referer", "https://www.tiktok.com/")
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val json = JSONObject(raw)
                val data = json.optJSONObject("data") ?: JSONObject()
                val username = data.optString("username").ifBlank { data.optString("screen_name") }.ifBlank { data.optString("unique_id") }
                val avatar = data.optString("avatar_url").ifBlank { data.optString("avatar") }.ifBlank { data.optString("avatar_thumb") }
                val nickname = data.optString("nickname").ifBlank { username }
                if (username.isNotBlank() || avatar.isNotBlank() || data.length() > 0) {
                    return@runCatching TikTokProfile(username = username, avatarUrl = avatar, nickname = nickname)
                }
                val msg = json.optString("message").ifBlank { json.optString("error") }
                if (msg.isNotBlank()) error(msg)
                error("Не удалось подтвердить sessionid")
            }
        }
    }
}
