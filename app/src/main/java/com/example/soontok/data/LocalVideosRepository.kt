package com.example.soontok.data

import android.content.Context
import android.net.Uri
import com.example.soontok.model.User
import com.example.soontok.model.Video
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object LocalVideosRepository {
    private fun dir(context: Context) = File(context.filesDir, "my_videos").apply { mkdirs() }
    private fun meta(context: Context) = File(dir(context), "videos.json")

    fun publish(context: Context, uri: Uri, title: String, description: String): Video {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Не удалось прочитать видео")
        val out = File(dir(context), "video_${System.currentTimeMillis()}.mp4")
        out.outputStream().use { it.write(bytes) }
        val video = Video(
            id = "local_${out.nameWithoutExtension}",
            videoUrl = Uri.fromFile(out).toString(),
            coverUrl = "",
            author = User(
                id = AuthRepository.userId ?: "local",
                username = "@" + (AuthRepository.username ?: ModSettings.tiktokUsername.ifBlank { "you" }),
                displayName = AuthRepository.username ?: ModSettings.tiktokUsername.ifBlank { "Вы" },
                avatarUrl = ModSettings.tiktokAvatarUrl
            ),
            description = description.ifBlank { title }.ifBlank { "Моё видео" },
            musicTitle = "Оригинальный звук",
            likes = "0",
            comments = "0",
            bookmarks = "0",
            shares = "0",
            region = ModSettings.region
        )
        val arr = read(context)
        arr.put(videoToJson(video, title))
        meta(context).writeText(arr.toString())
        return video
    }

    fun myVideos(context: Context): List<Video> {
        val arr = read(context)
        return buildList {
            for (i in arr.length() - 1 downTo 0) {
                val o = arr.optJSONObject(i) ?: continue
                val path = o.optString("path")
                if (path.isNotBlank() && !File(path).exists()) continue
                add(jsonToVideo(o))
            }
        }
    }

    fun delete(context: Context, id: String) {
        val arr = read(context)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) {
                val path = o.optString("path")
                if (path.isNotBlank()) runCatching { File(path).delete() }
                continue
            }
            out.put(o)
        }
        meta(context).writeText(out.toString())
    }

    private fun read(context: Context): JSONArray {
        val f = meta(context)
        if (!f.exists()) return JSONArray()
        return runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray())
    }

    private fun videoToJson(v: Video, title: String) = JSONObject()
        .put("id", v.id)
        .put("path", v.videoUrl.removePrefix("file://"))
        .put("video_url", v.videoUrl)
        .put("title", title)
        .put("description", v.description)
        .put("author_id", v.author.id)
        .put("author_username", v.author.username)
        .put("author_name", v.author.displayName)
        .put("author_avatar", v.author.avatarUrl)
        .put("region", v.region)
        .put("createdAt", System.currentTimeMillis())

    private fun jsonToVideo(o: JSONObject): Video {
        val path = o.optString("path")
        val url = o.optString("video_url").ifBlank { if (path.isNotBlank()) Uri.fromFile(File(path)).toString() else "" }
        return Video(
            id = o.optString("id").ifBlank { "local_${o.optLong("createdAt")}" },
            videoUrl = url,
            coverUrl = "",
            author = User(
                id = o.optString("author_id"),
                username = o.optString("author_username").ifBlank { "@you" },
                displayName = o.optString("author_name").ifBlank { "Вы" },
                avatarUrl = o.optString("author_avatar")
            ),
            description = o.optString("description").ifBlank { o.optString("title") },
            musicTitle = "Оригинальный звук",
            likes = "0", comments = "0", bookmarks = "0", shares = "0",
            region = o.optString("region")
        )
    }
}
