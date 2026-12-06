package com.example.soontok.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TikTokProfile(val username: String = "", val avatarUrl: String = "", val nickname: String = "")

object TikTokSessionRepository {
    private val client = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun verifySession(sessionId: String): Result<TikTokProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val sid = sessionId.trim()
            if (sid.isBlank()) error("sessionid пустой")

            // 1) Try TikTok web account info
            val p1 = runCatching {
                val req = Request.Builder()
                    .url("https://www.tiktok.com/passport/web/account/info/?aid=1459&app_language=en&app_name=tiktok_web&browser_language=en-US&browser_name=Mozilla&browser_online=true&browser_platform=Win32&browser_version=5.0")
                    .get()
                    .header("Cookie", "sessionid=$sid; sessionid_ss=$sid")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .header("Referer", "https://www.tiktok.com/")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.isNotBlank()) {
                        val json = JSONObject(raw)
                        val data = json.optJSONObject("data") ?: JSONObject()
                        val username = data.optString("username").ifBlank { data.optString("screen_name") }.ifBlank { data.optString("unique_id") }
                        val avatar = data.optString("avatar_url").ifBlank { data.optString("avatar") }.ifBlank { data.optString("avatar_larger") }.ifBlank { data.optString("avatar_thumb") }
                        val nickname = data.optString("nickname").ifBlank { username }
                        if (username.isNotBlank() || avatar.isNotBlank()) TikTokProfile(username, avatar, nickname) else null
                    } else null
                }
            }.getOrNull()
            if (p1 != null) return@runCatching p1

            // 2) Try TikTok web api user detail
            val p2 = runCatching {
                val req = Request.Builder()
                    .url("https://www.tiktok.com/api/user/detail/self/?aid=1988&app_language=en&app_name=tiktok_web&browser_language=en-US&browser_name=Mozilla&browser_online=true&browser_platform=Win32&browser_version=5.0&channel=tiktok_web&cookie_enabled=true&device_platform=web_pc&focus_state=true&from_page=user&history_len=1&is_fullscreen=false&is_page_visible=true&os=windows&priority_region=&referer=&region=US&screen_height=1080&screen_width=1920&tz_name=UTC&webcast_language=en")
                    .get()
                    .header("Cookie", "sessionid=$sid; sessionid_ss=$sid; tt_webid_v2=0")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .header("Referer", "https://www.tiktok.com/")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.isNotBlank()) {
                        val json = JSONObject(raw)
                        val user = json.optJSONObject("userInfo")?.optJSONObject("user")
                            ?: json.optJSONObject("data")?.optJSONObject("user")
                            ?: JSONObject()
                        val username = user.optString("uniqueId").ifBlank { user.optString("username") }
                        val nickname = user.optString("nickname").ifBlank { username }
                        val avatar = user.optString("avatarLarger").ifBlank { user.optString("avatarMedium") }.ifBlank { user.optString("avatarThumb") }
                        if (username.isNotBlank() || avatar.isNotBlank()) TikTokProfile(username, avatar, nickname) else null
                    } else null
                }
            }.getOrNull()
            if (p2 != null) return@runCatching p2

            // 3) Try mobile API
            val p3 = runCatching {
                val req = Request.Builder()
                    .url("https://api16-normal-c-useast1a.tiktokv.com/aweme/v1/user/profile/self/?aid=1233")
                    .get()
                    .header("Cookie", "sessionid=$sid; sessionid_ss=$sid")
                    .header("User-Agent", "com.zhiliaoapp.musically/0_0.0.0 (Linux; U; Android 13; en_US; Pixel 7; Build/TP1A.220624.014;tt-ok/3.12.13.1)")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.isNotBlank()) {
                        val json = JSONObject(raw)
                        val user = json.optJSONObject("user") ?: JSONObject()
                        val username = user.optString("unique_id").ifBlank { user.optString("short_id") }
                        val nickname = user.optString("nickname").ifBlank { username }
                        val avatar = user.optJSONObject("avatar_larger")?.optJSONArray("url_list")?.optString(0).orEmpty()
                            .ifBlank { user.optJSONObject("avatar_medium")?.optJSONArray("url_list")?.optString(0).orEmpty() }
                        if (username.isNotBlank() || nickname.isNotBlank()) TikTokProfile(username, avatar, nickname) else null
                    } else null
                }
            }.getOrNull()
            if (p3 != null) return@runCatching p3

            // 4) Session may still be valid but profile endpoints blocked — save session anyway
            TikTokProfile(username = "", avatarUrl = "", nickname = "")
        }
    }
}
