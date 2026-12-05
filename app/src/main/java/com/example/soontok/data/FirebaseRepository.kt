package com.example.soontok.data

import com.example.soontok.BuildConfig
import com.example.soontok.model.Comment
import com.example.soontok.model.User
import com.example.soontok.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Firebase REST (без google-services.json и без Google-входа).
 * Использует Firestore REST API. Для чтения нужны открытые правила или токен.
 */
object FirebaseRepository {
    private val client = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
    private val projectId get() = BuildConfig.FIREBASE_PROJECT_ID.trim()
    private val apiKey get() = BuildConfig.FIREBASE_WEB_API_KEY.trim()

    private fun enabled() = projectId.isNotBlank() && apiKey.isNotBlank()

    suspend fun fetchFeed(count: Int = 10): List<Video> = withContext(Dispatchers.IO) {
        if (!enabled()) return@withContext emptyList()
        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/videos?pageSize=$count&key=$apiKey"
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return@withContext emptyList()
            val docs = JSONObject(raw).optJSONArray("documents") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until docs.length()) {
                    val doc = docs.optJSONObject(i) ?: continue
                    val f = doc.optJSONObject("fields") ?: continue
                    val videoUrl = str(f, "video_url")
                    if (videoUrl.isBlank()) continue
                    val id = doc.optString("name").substringAfterLast("/")
                    add(
                        Video(
                            id = id,
                            videoUrl = videoUrl,
                            coverUrl = str(f, "cover_url"),
                            author = User(
                                id = str(f, "author_id"),
                                username = "@" + str(f, "author_username").ifBlank { "user" },
                                displayName = str(f, "author_name").ifBlank { "User" },
                                avatarUrl = str(f, "author_avatar")
                            ),
                            description = str(f, "description").ifBlank { str(f, "title") },
                            musicTitle = str(f, "music_title").ifBlank { "Оригинальный звук" },
                            likes = num(f, "likes_count"),
                            comments = num(f, "comments_count"),
                            bookmarks = num(f, "bookmarks_count"),
                            shares = num(f, "shares_count"),
                            region = str(f, "region")
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchComments(videoId: String): List<Comment> = withContext(Dispatchers.IO) { emptyList() }

    private fun str(fields: JSONObject, name: String): String =
        fields.optJSONObject(name)?.optString("stringValue").orEmpty()
    private fun num(fields: JSONObject, name: String): String =
        fields.optJSONObject(name)?.optString("integerValue")?.takeIf { it.isNotBlank() }
            ?: fields.optJSONObject(name)?.optString("doubleValue")?.takeIf { it.isNotBlank() }
            ?: "0"
}
