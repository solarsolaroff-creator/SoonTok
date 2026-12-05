package com.example.soontok.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.soontok.BuildConfig
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.ModSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Composable
fun CreateScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val loggedIn = AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        videoUri = uri
        status = if (uri != null) "Видео выбрано из галереи" else null
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (uri != null) {
            videoUri = uri
            status = "Видео записано камерой"
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Создать видео", style = MaterialTheme.typography.headlineSmall)

        if (!loggedIn) {
            Text("Чтобы выложить видео, нужно войти в аккаунт.", color = MaterialTheme.colorScheme.error)
            Text("Войдите через профиль/настройки, затем вернитесь сюда.", style = MaterialTheme.typography.bodySmall)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { galleryPicker.launch("video/*") }, modifier = Modifier.weight(1f)) {
                Text("Галерея")
            }
            OutlinedButton(onClick = {
                runCatching {
                    val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
                    cameraLauncher.launch(intent)
                }.onFailure {
                    status = "Камера недоступна: ${it.message}"
                }
            }, modifier = Modifier.weight(1f)) {
                Text("Камера")
            }
        }

        videoUri?.let { Text(it.toString(), style = MaterialTheme.typography.bodySmall, maxLines = 2) }
        OutlinedTextField(title, { title = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = loggedIn)
        OutlinedTextField(description, { description = it }, label = { Text("Описание") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = loggedIn)
        Button(onClick = {
            if (!loggedIn) { status = "Сначала войдите в аккаунт"; return@Button }
            val uri = videoUri ?: run { status = "Сначала выберите или запишите видео"; return@Button }
            loading = true; status = "Публикую..."
            scope.launch {
                status = publishVideo(context, uri, title, description)
                loading = false
            }
        }, enabled = !loading && loggedIn, modifier = Modifier.fillMaxWidth()) {
            Text(if (loading) "Публикация..." else "Опубликовать")
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(8.dp))
        Text("Видео публикуется в SoonTok (через Firebase/бэкенд, если настроены). TikTok не обязателен.", style = MaterialTheme.typography.bodySmall)
    }
}


private suspend fun publishVideo(context: android.content.Context, uri: Uri, title: String, description: String): String = withContext(Dispatchers.IO) {
    runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Не удалось прочитать видео")
        val fbProject = BuildConfig.FIREBASE_PROJECT_ID.trim()
        val fbKey = BuildConfig.FIREBASE_WEB_API_KEY.trim()
        val fbBucket = BuildConfig.FIREBASE_STORAGE_BUCKET.trim().ifBlank { if (fbProject.isNotBlank()) "$fbProject.appspot.com" else "" }
        val backend = BuildConfig.SOONTOK_BACKEND_URL.trim().removeSuffix("/")
        val client = OkHttpClient.Builder().callTimeout(90, TimeUnit.SECONDS).build()

        // 1) Firebase (без своего хостинга, без Google-входа)
        if (fbProject.isNotBlank() && fbKey.isNotBlank() && fbBucket.isNotBlank()) {
            val token = AuthRepository.accessToken
            val fileName = "uploads/${System.currentTimeMillis()}_${AuthRepository.userId ?: "anon"}.mp4"
            val encodedName = java.net.URLEncoder.encode(fileName, "UTF-8")
            val uploadUrl = "https://firebasestorage.googleapis.com/v0/b/$fbBucket/o?uploadType=media&name=$encodedName"
            val uploadReq = Request.Builder().url(uploadUrl)
                .post(bytes.toRequestBody("video/mp4".toMediaType()))
                .header("Content-Type", "video/mp4")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .build()
            val downloadToken = client.newCall(uploadReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Ошибка загрузки в Firebase: ${resp.code} ${raw.take(160)}")
                JSONObject(raw).optString("downloadTokens").ifBlank { "" }
            }
            val publicUrl = "https://firebasestorage.googleapis.com/v0/b/$fbBucket/o/$encodedName?alt=media" +
                (if (downloadToken.isNotBlank()) "&token=$downloadToken" else "")

            val fields = JSONObject()
                .put("title", fsStr(title.ifBlank { "Видео" }))
                .put("description", fsStr(description))
                .put("video_url", fsStr(publicUrl))
                .put("region", fsStr(ModSettings.region))
                .put("author_id", fsStr(AuthRepository.userId.orEmpty()))
                .put("author_username", fsStr(AuthRepository.username.orEmpty()))
                .put("author_name", fsStr(AuthRepository.username.orEmpty()))
                .put("likes_count", fsInt(0))
                .put("comments_count", fsInt(0))
                .put("bookmarks_count", fsInt(0))
                .put("shares_count", fsInt(0))
            val body = JSONObject().put("fields", fields).toString().toRequestBody("application/json".toMediaType())
            val docReq = Request.Builder()
                .url("https://firestore.googleapis.com/v1/projects/$fbProject/databases/(default)/documents/videos?key=$fbKey")
                .post(body)
                .header("Content-Type", "application/json")
                .apply { if (!token.isNullOrBlank()) header("Authorization", "Bearer $token") }
                .build()
            client.newCall(docReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Видео загружено, но не сохранено в ленте: ${resp.code} ${raw.take(160)}")
            }
            return@runCatching "Опубликовано в SoonTok ✅"
        }

        // 2) Собственный бэкенд (если настроен)
        if (backend.isNotBlank() && !backend.contains("127.0.0.1") && !backend.contains("localhost")) {
            val key = BuildConfig.SOONTOK_API_KEY.trim()
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            val uploadBody = JSONObject().put("video_base64", b64).put("filename", "upload.mp4").toString().toRequestBody("application/json".toMediaType())
            val uploadReq = Request.Builder().url("$backend/v1/upload").post(uploadBody).header("Content-Type", "application/json")
                .apply { if (key.isNotBlank()) header("X-API-Key", key) }.build()
            val videoUrl = client.newCall(uploadReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Ошибка загрузки: ${resp.code}")
                val json = JSONObject(raw)
                json.optString("full_url").ifBlank { backend + json.optString("url") }
            }
            val bodyJson = JSONObject().put("title", title).put("description", description).put("video_url", videoUrl).put("region", ModSettings.region)
                .toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$backend/v1/publish").post(bodyJson).header("Content-Type", "application/json")
                .apply { if (key.isNotBlank()) header("X-API-Key", key) }
                .apply { val t = AuthRepository.accessToken; if (!t.isNullOrBlank()) header("Authorization", "Bearer $t") }
                .build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Ошибка публикации: ${resp.code} $raw")
            }
            return@runCatching "Опубликовано в SoonTok ✅"
        }

        "Не настроена публикация. Нужен Firebase (FIREBASE_PROJECT_ID/FIREBASE_WEB_API_KEY) или свой бэкенд (SOONTOK_BACKEND_URL)."
    }.getOrElse { "Ошибка: ${it.message}" }
}

private fun fsStr(v: String) = JSONObject().put("stringValue", v)
private fun fsInt(v: Int) = JSONObject().put("integerValue", v.toString())
