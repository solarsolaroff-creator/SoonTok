package com.example.soontok.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.MockData
import com.example.soontok.data.ModSettings
import com.example.soontok.data.TikwmRepository
import com.example.soontok.data.TikTokSessionRepository
import com.example.soontok.data.LocalVideosRepository

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(modifier: Modifier = Modifier, onOpenSettings: () -> Unit = {}, onOpenAuth: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val tiktokLoggedIn = ModSettings.tiktokSessionId.isNotBlank()
    val loggedIn = AuthRepository.isLoggedIn() || tiktokLoggedIn
    val displayName = when {
        AuthRepository.isLoggedIn() -> (AuthRepository.username ?: AuthRepository.userEmail ?: "Аккаунт")
        tiktokLoggedIn -> (ModSettings.tiktokUsername.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "TikTok аккаунт")
        else -> "Войдите в аккаунт"
    }
    val username = when {
        AuthRepository.isLoggedIn() -> (AuthRepository.userEmail ?: "")
        tiktokLoggedIn -> "Вход через TikTok выполнен"
        else -> "Чтобы публиковать видео и комментировать"
    }
    val avatar = when {
        tiktokLoggedIn && ModSettings.tiktokAvatarUrl.isNotBlank() -> ModSettings.tiktokAvatarUrl
        else -> "https://i.pravatar.cc/150?img=3"
    }
    var videos by remember { mutableStateOf<List<com.example.soontok.model.Video>>(emptyList()) }
    var videosLoading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refreshTick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(ModSettings.tiktokUsername, tiktokLoggedIn, refreshTick) {
        val local = runCatching { LocalVideosRepository.myVideos(context) }.getOrDefault(emptyList())
        var u = ModSettings.tiktokUsername.trim()
        if (tiktokLoggedIn && u.isBlank() && ModSettings.tiktokSessionId.isNotBlank()) {
            // попробуем подтянуть username по сохранённой сессии
            val profile = runCatching { TikTokSessionRepository.verifySession(ModSettings.tiktokSessionId).getOrNull() }.getOrNull()
            if (profile != null && (profile.username.isNotBlank() || profile.nickname.isNotBlank())) {
                val name = profile.username.ifBlank { profile.nickname }
                ModSettings.saveTikTokSession(context, ModSettings.tiktokSessionId, name, profile.avatarUrl)
                u = name
            }
        }
        if (tiktokLoggedIn && u.isNotBlank()) {
            videosLoading = true
            val remote = runCatching { TikwmRepository.fetchUserVideos(u) }.getOrDefault(emptyList())
            videos = (local + remote).distinctBy { it.id }
            videosLoading = false
        } else {
            videos = local
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(180.dp)) {
            AsyncImage(
                model = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?w=1200",
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(modifier = Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.55f)))))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
        AsyncImage(
            model = avatar,
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .offset(y = (-48).dp)
                .size(96.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
        )
        Spacer(Modifier.height((-24).dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = username,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (ModSettings.tiktokSessionId.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (ModSettings.tiktokUsername.isNotBlank()) "TikTok: @${ModSettings.tiktokUsername} (sessionid)" else "TikTok sessionid подключён (экспериментально)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatBlock("0", "Подписки")
            StatBlock("0", "Подписчики")
            StatBlock("0", "Лайки")
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = { if (loggedIn) onOpenSettings() else onOpenAuth() }, modifier = Modifier.weight(1f)) {
                Text(if (loggedIn) "Редактировать" else "Войти")
            }
            OutlinedButton(onClick = {
                if (AuthRepository.isLoggedIn()) AuthRepository.signOut()
                else if (tiktokLoggedIn) ModSettings.saveTikTokSession(context, "")
                else onOpenAuth()
            }, modifier = Modifier.weight(1f)) {
                Text(if (loggedIn) "Выйти" else "Регистрация")
            }
        }

        Spacer(Modifier.height(16.dp))
        if (videosLoading) {
            Text("Загрузка видео...", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (videos.isEmpty()) {
            val hint = when {
                tiktokLoggedIn && ModSettings.tiktokUsername.isBlank() -> "Сессия TikTok сохранена, но имя пользователя не определилось. Укажи @username в Настройки → TikTok sessionid."
                tiktokLoggedIn && ModSettings.tiktokUsername.isNotBlank() -> "Видео профиля не загрузились для @${ModSettings.tiktokUsername}. Проверь интернет/VPN или попробуй позже."
                else -> "Видео пока нет"
            }
            Text(hint, modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(videos) { video ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                if (video.id.startsWith("local_")) {
                                    LocalVideosRepository.delete(context, video.id)
                                    refreshTick++
                                    android.widget.Toast.makeText(context, "Локальное видео удалено", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                ) {
                    AsyncImage(
                        model = video.coverUrl.ifBlank { video.videoUrl },
                        contentDescription = video.description,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (video.id.startsWith("local_")) {
                        Text("Моё", modifier = Modifier.align(Alignment.TopStart).padding(4.dp), color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
