package com.example.soontok.data

import android.content.Context
import com.example.soontok.model.MessagePreview
import com.example.soontok.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object InboxRepository {
    private val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()

    private fun localFile(context: Context) = File(context.filesDir, "inbox_local.json")

    fun localMessages(context: Context): List<MessagePreview> {
        val f = localFile(context)
        if (!f.exists()) return emptyList()
        val arr = runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
        return buildList {
            for (i in arr.length() - 1 downTo 0) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    MessagePreview(
                        id = o.optString("id"),
                        user = User("local", o.optString("username", "@you"), o.optString("name", "Вы"), o.optString("avatar", "")),
                        lastMessage = o.optString("text"),
                        time = o.optString("time", ""),
                        unread = false
                    )
                )
            }
        }
    }

    fun addLocalMessage(context: Context, toName: String, text: String) {
        val f = localFile(context)
        val arr = if (f.exists()) runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray()) else JSONArray()
        arr.put(JSONObject().apply {
            put("id", "local_" + System.currentTimeMillis())
            put("name", toName.ifBlank { "Сообщение" })
            put("username", "@me")
            put("avatar", ModSettings.tiktokAvatarUrl)
            put("text", text)
            put("time", "сейчас")
        })
        f.writeText(arr.toString())
    }

    suspend fun fetchInbox(context: Context): List<MessagePreview> = withContext(Dispatchers.IO) {
        val local = localMessages(context)
        val remote = fetchTikTokInbox().ifEmpty { emptyList() }
        (local + remote).distinctBy { it.id }
    }

    private fun fetchTikTokInbox(): List<MessagePreview> {
        val sid = ModSettings.tiktokSessionId.trim()
        if (sid.isBlank()) return emptyList()
        // Best-effort: TikTok web notification list (not full DM API, but real session-based inbox data)
        val urls = listOf(
            "https://www.tiktok.com/api/notice/list/?aid=1988&count=20&cursor=0&notice_group=36",
            "https://www.tiktok.com/api/notice/list/?aid=1988&count=20&cursor=0"
        )
        for (url in urls) {
            val items = runCatching {
                val req = Request.Builder().url(url).get()
                    .header("Cookie", "sessionid=$sid; sessionid_ss=$sid")
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
                    .header("Referer", "https://www.tiktok.com/")
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || raw.isBlank()) return@runCatching emptyList<MessagePreview>()
                    parseNoticeList(raw)
                }
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) return items
        }
        return emptyList()
    }

    private fun parseNoticeList(raw: String): List<MessagePreview> {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val list = json.optJSONObject("notice_list")
            ?.optJSONArray("notice_list")
            ?: json.optJSONObject("data")?.optJSONArray("notice_list")
            ?: json.optJSONArray("notice_list")
            ?: return emptyList()
        return buildList {
            for (i in 0 until list.length()) {
                val o = list.optJSONObject(i) ?: continue
                val fromUser = o.optJSONObject("from_user") ?: o.optJSONObject("user") ?: JSONObject()
                val nick = fromUser.optString("nickname").ifBlank { fromUser.optString("unique_id").ifBlank { "TikTok" } }
                val avatar = fromUser.optString("avatar_url").ifBlank { fromUser.optJSONObject("avatar_thumb")?.optJSONArray("url_list")?.optString(0).orEmpty() }
                val content = o.optString("content").ifBlank { o.optString("title").ifBlank { o.optString("notice_type").ifBlank { "Уведомление" } } }
                val id = o.optString("nid").ifBlank { o.optString("id").ifBlank { "n_$i" } }
                add(
                    MessagePreview(
                        id = id,
                        user = User(fromUser.optString("uid", id), "@${fromUser.optString("unique_id", "user")}", nick, avatar),
                        lastMessage = content,
                        time = "",
                        unread = o.optBoolean("is_read", true).not()
                    )
                )
            }
        }
    }
}
