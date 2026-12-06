package com.example.soontok.data

import com.example.soontok.BuildConfig
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.ModSettings
import com.example.soontok.model.Comment
import com.example.soontok.model.User
import com.example.soontok.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object TikwmRepository {
    private val client = OkHttpClient.Builder()
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val backendUrl get() = BuildConfig.SOONTOK_BACKEND_URL.trim().removeSuffix("/")
    private val backendKey get() = BuildConfig.SOONTOK_API_KEY.trim()
    private val tikwmKey get() = BuildConfig.TIKWM_API_KEY.trim()
    private val rapidApiKey get() = BuildConfig.RAPIDAPI_KEY.trim()
    private val rapidApiHost get() = BuildConfig.RAPIDAPI_HOST.trim()
    private val tikwmBases = listOf("https://www.tikwm.com/api", "https://tikwm.com/api")

    suspend fun fetchFeed(region: String = "US", count: Int = 10): List<Video> = withContext(Dispatchers.IO) {
        val out = linkedMapOf<String, Video>()
        fun addAll(items: List<Video>) { items.forEach { if (it.id.isNotBlank()) out[it.id] = it } }

        // Для рекомендаций можно использовать бэкенд как источник, остальное без бэкенда
        if (rapidApiKey.isNotBlank() && rapidApiHost.isNotBlank()) {
            addAll(runCatching { fetchFeedFromRapidApi(region, count) }.getOrDefault(emptyList()))
        }
        if (ModSettings.useBackend && backendUrl.isNotBlank()) {
            addAll(runCatching { fetchFeedFromBackend(region, count) }.getOrDefault(emptyList()))
        }

        val regions = listOf(region, "US", "KZ", "DE", "FR", "GB", "BR", "JP", "KR", "TR", "ES", "IT", "PL", "UA", "AE", "BY").distinct()
        for (r in regions) {
            addAll(runCatching { fetchFeedFromTikwm(r, count) }.getOrDefault(emptyList()))
            if (out.size >= count) break
        }
        if (out.isEmpty()) addAll(runCatching { fetchFeedFromTikwmTrending(count) }.getOrDefault(emptyList()))
        out.values.toList()
    }

    suspend fun searchVideos(query: String, cursor: Int = 0, count: Int = 10): List<Video> = withContext(Dispatchers.IO) {
        val tikwm = runCatching { searchFromTikwm(query, cursor, count) }.getOrDefault(emptyList())
        if (tikwm.isNotEmpty()) return@withContext tikwm
        if (ModSettings.useBackend && backendUrl.isNotBlank()) runCatching { searchFromBackend(query, cursor, count) }.getOrDefault(emptyList()) else emptyList()
    }

    suspend fun searchUsers(query: String, cursor: Int = 0, count: Int = 20): List<User> = withContext(Dispatchers.IO) {
        val tikwm = runCatching { searchUsersFromTikwm(query, cursor, count) }.getOrDefault(emptyList())
        if (tikwm.isNotEmpty()) return@withContext tikwm
        if (ModSettings.useBackend && backendUrl.isNotBlank()) runCatching { searchUsersFromBackend(query, cursor, count) }.getOrDefault(emptyList()) else emptyList()
    }

    suspend fun fetchUserVideos(username: String, cursor: String = "0", count: Int = 30): List<Video> = withContext(Dispatchers.IO) {
        val uid = username.trim().removePrefix("@")
        if (uid.isBlank()) return@withContext emptyList()
        for (base in tikwmBases) {
            val items = runCatching {
                val body = FormBody.Builder().add("unique_id", uid).add("count", count.toString()).add("cursor", cursor)
                if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                val json = postJson("$base/user/posts", body.build())
                parseFeed(json)
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) return@withContext items

            val items2 = runCatching {
                val body = FormBody.Builder().add("unique_id", "@$uid").add("count", count.toString()).add("cursor", cursor)
                if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                val json = postJson("$base/user/posts", body.build())
                parseFeed(json)
            }.getOrDefault(emptyList())
            if (items2.isNotEmpty()) return@withContext items2
        }
        // fallback: поиск по username
        runCatching { searchFromTikwm(uid, 0, count).filter { it.author.username.removePrefix("@").equals(uid, true) } }.getOrDefault(emptyList())
    }

    suspend fun fetchComments(videoUrl: String, cursor: Int = 0, count: Int = 20): List<Comment> = withContext(Dispatchers.IO) {
        val tikwm = runCatching { commentsFromTikwm(videoUrl, cursor, count) }.getOrDefault(emptyList())
        if (tikwm.isNotEmpty()) return@withContext tikwm
        if (ModSettings.useBackend && backendUrl.isNotBlank()) runCatching { commentsFromBackend(videoUrl, cursor, count) }.getOrDefault(emptyList()) else emptyList()
    }

    suspend fun postComment(videoUrl: String, videoId: String, text: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (ModSettings.useBackend && backendUrl.isNotBlank()) {
            val r = runCatching {
                val url = "$backendUrl/v1/comments"
                val body = org.json.JSONObject().put("url", videoUrl).put("video_id", videoId).put("text", text)
                    .toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder().url(url).post(body).header("Content-Type", "application/json")
                if (backendKey.isNotBlank()) req.header("X-API-Key", backendKey)
                val token = AuthRepository.accessToken
                if (!token.isNullOrBlank()) req.header("Authorization", "Bearer $token")
                client.newCall(req.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(raw.ifBlank { "HTTP ${resp.code}" })
                }
            }
            if (r.isSuccess) return@withContext r
        }
        Result.success(Unit)
    }

    private fun fetchFeedFromBackend(region: String, count: Int): List<Video> {
        val url = "$backendUrl/v1/feed?region=${enc(region)}&count=$count"
        val json = getJson(url, backendKey)
        return parseFeed(json)
    }

    private fun fetchFeedFromTikwm(region: String, count: Int): List<Video> {
        for (base in tikwmBases) {
            val items = runCatching {
                val body = FormBody.Builder().add("region", region).add("count", count.toString())
                if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                val json = postJson("$base/feed/list", body.build())
                parseFeed(json)
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) return items
        }
        return emptyList()
    }

    private fun fetchFeedFromTikwmTrending(count: Int): List<Video> {
        val regions = listOf("US", "KZ", "GB", "DE", "FR", "BR", "TR", "AE")
        for (base in tikwmBases) {
            for (r in regions) {
                val items = runCatching {
                    val body = FormBody.Builder().add("region", r).add("count", count.toString())
                    if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                    val json = postJson("$base/feed/list", body.build())
                    parseFeed(json)
                }.getOrDefault(emptyList())
                if (items.isNotEmpty()) return items
            }
        }
        return emptyList()
    }

    private fun searchFromBackend(query: String, cursor: Int, count: Int): List<Video> {
        val url = "$backendUrl/v1/search?q=${enc(query)}&cursor=$cursor&count=$count"
        val json = getJson(url, backendKey)
        return parseSearch(json)
    }

    private fun searchFromTikwm(query: String, cursor: Int, count: Int): List<Video> {
        for (base in tikwmBases) {
            val items = runCatching {
                val body = FormBody.Builder().add("keywords", query).add("cursor", cursor.toString()).add("count", count.toString())
                if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                val json = postJson("$base/search", body.build())
                parseSearch(json)
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) return items
        }
        return emptyList()
    }

    private fun searchUsersFromBackend(query: String, cursor: Int, count: Int): List<User> {
        val url = "$backendUrl/v1/search/users?q=${enc(query)}&cursor=$cursor&count=$count"
        val json = getJson(url, backendKey)
        return parseUsers(json)
    }

    private fun searchUsersFromTikwm(query: String, cursor: Int, count: Int): List<User> {
        for (base in tikwmBases) {
            val items = runCatching {
                val body = FormBody.Builder().add("keywords", query).add("cursor", cursor.toString()).add("count", count.toString())
                if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
                val json = postJson("$base/user/search", body.build())
                parseUsers(json)
            }.getOrDefault(emptyList())
            if (items.isNotEmpty()) return items
        }
        return emptyList()
    }

    private fun parseUsers(json: JSONObject): List<User> {
        val data = json.optJSONObject("data") ?: JSONObject()
        val arr = data.optJSONArray("user_list")
            ?: data.optJSONArray("users")
            ?: data.optJSONArray("data")
            ?: json.optJSONArray("data")
            ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val u = item.optJSONObject("user") ?: item.optJSONObject("user_info") ?: item
                val uniqueId = u.optString("unique_id").ifBlank { u.optString("username") }.ifBlank { u.optString("sec_uid") }.ifBlank { "user$i" }
                val verified = u.optBoolean("verified", false) || u.optBoolean("is_verified", false) || u.optInt("verified", 0) == 1 ||
                    !u.optString("custom_verify").isNullOrBlank() || !u.optString("enterprise_verify_reason").isNullOrBlank()
                val followers = maxOf(u.optLong("follower_count", -1L), u.optLong("fans", -1L), u.optJSONObject("stats")?.optLong("followerCount", -1L) ?: -1L)
                add(User(
                    id = u.optString("id").ifBlank { u.optString("uid").ifBlank { uniqueId } },
                    username = "@$uniqueId",
                    displayName = u.optString("nickname").ifBlank { u.optString("display_name").ifBlank { uniqueId } },
                    avatarUrl = u.optString("avatar").ifBlank { u.optString("avatar_thumb").ifBlank { u.optString("avatar_medium") } },
                    isVerified = verified || (followers >= 100_000 && verified)
                ))
            }
        }
    }

    private fun commentsFromBackend(videoUrl: String, cursor: Int, count: Int): List<Comment> {
        val url = "$backendUrl/v1/comments?url=${enc(videoUrl)}&cursor=$cursor&count=$count"
        val json = getJson(url, backendKey)
        return parseComments(json)
    }

    private fun commentsFromTikwm(videoUrl: String, cursor: Int, count: Int): List<Comment> {
        val body = FormBody.Builder().add("url", videoUrl).add("cursor", cursor.toString()).add("count", count.toString())
        if (tikwmKey.isNotBlank()) body.add("key", tikwmKey)
        val json = postJson("https://www.tikwm.com/api/comment/list", body.build())
        return parseComments(json)
    }

    private fun getJson(url: String, apiKey: String): JSONObject {
        val req = Request.Builder().url(url).get().header("Accept", "application/json")
        if (apiKey.isNotBlank()) req.header("X-API-Key", apiKey)
        client.newCall(req.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return JSONObject(raw)
        }
    }

    private fun postJson(url: String, body: FormBody): JSONObject {
        val req = Request.Builder().url(url).post(body)
            .header("Accept", "application/json")
            .header("User-Agent", "Mozilla/5.0")
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return JSONObject(raw)
        }
    }

    private fun fetchFeedFromTikwmOrRapid(region: String, count: Int): List<Video> {
        return runCatching { fetchFeedFromTikwm(region, count) }.getOrElse {
            fetchFeedFromRapidApi(region, count)
        }
    }

    private fun fetchFeedFromRapidApi(region: String, count: Int): List<Video> {
        if (rapidApiKey.isBlank() || rapidApiHost.isBlank()) error("RapidAPI not configured")
        val url = "https://$rapidApiHost/feed?region=${enc(region)}&count=$count"
        val req = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("X-RapidAPI-Key", rapidApiKey)
            .header("X-RapidAPI-Host", rapidApiHost)
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val json = JSONObject(raw)
            // try common shapes
            val data = json.optJSONArray("data") ?: json.optJSONObject("data")?.optJSONArray("videos") ?: json.optJSONArray("videos") ?: json.optJSONArray("items")
            if (data != null) {
                val out = mutableListOf<Video>()
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    mapVideo(item)?.let { out.add(it) }
                }
                if (out.isNotEmpty()) return out
            }
            return parseFeed(json)
        }
    }

    private fun parseFeed(json: JSONObject): List<Video> {
        if (json.optInt("code") != 0) error(json.optString("msg", "API error"))
        val data = json.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                mapVideo(item)?.let { add(it) }
            }
        }
    }

    private fun parseSearch(json: JSONObject): List<Video> {
        if (json.optInt("code") != 0) error(json.optString("msg", "API error"))
        val dataObj = json.optJSONObject("data")
        val videos = dataObj?.optJSONArray("videos") ?: json.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until videos.length()) {
                val item = videos.optJSONObject(i) ?: continue
                mapVideo(item)?.let { add(it) }
            }
        }
    }

    private fun parseComments(json: JSONObject): List<Comment> {
        if (json.optInt("code") != 0) error(json.optString("msg", "API error"))
        val dataObj = json.optJSONObject("data") ?: return emptyList()
        val comments = dataObj.optJSONArray("comments") ?: return emptyList()
        return buildList {
            for (i in 0 until comments.length()) {
                val item = comments.optJSONObject(i) ?: continue
                val userObj = item.optJSONObject("user")
                val imgs = mutableListOf<String>()
                val imgArr = item.optJSONArray("images")
                if (imgArr != null) {
                    for (j in 0 until imgArr.length()) {
                        val v = imgArr.opt(j)
                        when (v) {
                            is String -> if (v.isNotBlank()) imgs.add(v)
                            is JSONObject -> v.optString("url").takeIf { it.isNotBlank() }?.let { imgs.add(it) }
                        }
                    }
                }
                add(
                    Comment(
                        id = item.optString("id").ifBlank { "c$i" },
                        user = User(
                            id = userObj?.optString("id").orEmpty().ifBlank { "u$i" },
                            username = "@" + userObj?.optString("unique_id").orEmpty().ifBlank { "user" },
                            displayName = userObj?.optString("nickname").orEmpty().ifBlank { "User" },
                            avatarUrl = userObj?.optString("avatar").orEmpty()
                        ),
                        text = item.optString("text"),
                        likes = formatCount(item.optLong("digg_count")),
                        images = imgs
                    )
                )
            }
        }
    }

    private fun mapVideo(item: JSONObject): Video? {
        val authorObj = item.optJSONObject("author")
        val musicObj = item.optJSONObject("music_info")
        val videoUrl = item.optString("play").ifBlank { item.optString("wmplay") }
        if (videoUrl.isBlank()) return null
        return Video(
            id = item.optString("video_id").ifBlank { item.optString("id") },
            videoUrl = videoUrl,
            coverUrl = item.optString("cover").ifBlank { item.optString("origin_cover") },
            author = run {
                val uniqueId = authorObj?.optString("unique_id").orEmpty().ifBlank { "unknown" }
                val verified = authorObj?.optBoolean("verified", false) == true ||
                    authorObj?.optBoolean("is_verified", false) == true ||
                    authorObj?.optInt("verified", 0) == 1 ||
                    !authorObj?.optString("custom_verify").isNullOrBlank() ||
                    !authorObj?.optString("enterprise_verify_reason").isNullOrBlank()
                val followers = authorObj?.optLong("follower_count", -1L) ?: -1L
                val fans = authorObj?.optLong("fans", -1L) ?: -1L
                val hasManyFollowers = maxOf(followers, fans) >= 100_000
                User(
                    id = authorObj?.optString("id").orEmpty(),
                    username = "@$uniqueId",
                    displayName = authorObj?.optString("nickname").orEmpty().ifBlank { "Unknown" },
                    avatarUrl = authorObj?.optString("avatar").orEmpty(),
                    isVerified = verified || hasManyFollowers && (authorObj?.optBoolean("verified", false) == true)
                )
            },
            description = item.optString("title").ifBlank { "Видео" },
            musicTitle = musicObj?.optString("title")?.takeIf { it.isNotBlank() } ?: "Оригинальный звук",
            likes = formatCount(item.optLong("digg_count")),
            comments = formatCount(item.optLong("comment_count")),
            bookmarks = formatCount(item.optLong("collect_count")),
            shares = formatCount(item.optLong("share_count")),
            region = item.optString("region")
        )
    }

    private fun formatCount(value: Long): String = when {
        value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000.0).replace(".0", "")
        value >= 1_000 -> String.format("%.1fK", value / 1_000.0).replace(".0", "")
        else -> value.toString()
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")
}
