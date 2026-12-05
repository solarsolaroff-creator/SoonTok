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
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.ModSettings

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
            if (videoUri == null) { status = "Сначала выберите или запишите видео"; return@Button }
            val tiktokUser = ModSettings.tiktokUsername.trim()
            if (tiktokUser.isBlank()) {
                status = "Войдите в TikTok-аккаунт (нужна сессия TikTok), чтобы продолжить публикацию."
                return@Button
            }
            status = "Откройте TikTok и войдите в аккаунт @$tiktokUser, затем подтвердите публикацию."
            // Открываем профиль/аккаунт пользователя в TikTok
            runCatching {
                val profileIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/@${tiktokUser}"))
                context.startActivity(profileIntent)
            }
            // Системный шаринг видео в TikTok (пользователь сам публикует)
            runCatching {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "video/*"
                    putExtra(Intent.EXTRA_STREAM, videoUri)
                    putExtra(Intent.EXTRA_TEXT, description.ifBlank { title })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    setPackage("com.zhiliaoapp.musically")
                }
                context.startActivity(share)
            }.onFailure {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "video/*"
                    putExtra(Intent.EXTRA_STREAM, videoUri)
                    putExtra(Intent.EXTRA_TEXT, description.ifBlank { title })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(share, "Публикация"))
            }
        }, enabled = !loading && loggedIn, modifier = Modifier.fillMaxWidth()) {
            Text("Публикация")
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (ModSettings.tiktokUsername.isNotBlank()) {
            Text("Аккаунт TikTok: @${ModSettings.tiktokUsername}", style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Text("Видео выбирается из галереи или записывается камерой. Публикация доступна только после входа.", style = MaterialTheme.typography.bodySmall)
    }
}

