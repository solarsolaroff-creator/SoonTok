package com.example.soontok.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.soontok.data.ModSettings
import com.example.soontok.data.TikwmRepository
import com.example.soontok.model.User
import com.example.soontok.model.Video
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiscoverScreen(modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Video>>(emptyList()) }
    var users by remember { mutableStateOf<List<User>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(query) {
        if (query.trim().length < 2) {
            results = emptyList(); users = emptyList(); loading = false
            error = "Введите запрос для поиска"
            return@LaunchedEffect
        }
        loading = true
        error = null
        delay(450)
        val q = query.trim()
        val videoRes = runCatching { TikwmRepository.searchVideos(q, count = 12) }
        val userRes = runCatching { TikwmRepository.searchUsers(q, count = 20) }
        results = videoRes.getOrDefault(emptyList())
        users = userRes.getOrDefault(emptyList())
        if (results.isEmpty() && users.isEmpty()) error = videoRes.exceptionOrNull()?.message ?: "Ничего не найдено"
        loading = false
    }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text("Поиск видео, людей и тем") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true, shape = RoundedCornerShape(28.dp)
        )

        if (query.trim().length < 2) {
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(16.dp)) {
                Column {
                    Text("SoonTok Mod", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Открывай настройки мода, смотри ленту без ограничений и тестируй новые функции.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }

        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            query.trim().length >= 2 -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                if (users.isNotEmpty()) {
                    item { Text("Люди", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    items(users, key = { "u_" + it.id + it.username }) { u ->
                        val verified = u.isVerified || ModSettings.isVisuallyVerified(u.id, u.username)
                        val isFollowed = ModSettings.isFollowing(u.id, u.username)
                        Row(
                            modifier = Modifier.fillMaxWidth().combinedClickable(
                                onClick = {},
                                onLongClick = { ModSettings.toggleVisualVerified(context, u.id, u.username); Toast.makeText(context, if (ModSettings.isVisuallyVerified(u.id, u.username)) "Визуальная галочка включена" else "Визуальная галочка выключена", Toast.LENGTH_SHORT).show() }
                            ).padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(model = u.avatarUrl, contentDescription = u.displayName, modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(u.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    if (verified) { Spacer(Modifier.width(4.dp)); Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = Color(0xFF1DA1F2), modifier = Modifier.size(18.dp)) }
                                }
                                Text(u.username, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {
                                val loggedIn = com.example.soontok.data.AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()
                                if (!loggedIn) {
                                    Toast.makeText(context, "Войдите, чтобы подписываться", Toast.LENGTH_SHORT).show()
                                } else {
                                    ModSettings.toggleFollow(context, u.id, u.username)
                                }
                            }) {
                                Text(if (isFollowed) "Подписан" else "Подписаться")
                            }
                        }
                    }
                }
                if (results.isNotEmpty()) {
                    item { Text("Видео", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    item {
                        // grid-like rows inside LazyColumn
                        val rows = results.chunked(2)
                        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { video ->
                                        Box(modifier = Modifier.weight(1f).aspectRatio(0.75f).clip(RoundedCornerShape(20.dp))) {
                                            AsyncImage(model = video.coverUrl, contentDescription = video.description, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))))
                                            Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                                                val vVerified = video.author.isVerified || ModSettings.isVisuallyVerified(video.author.id, video.author.username)
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(text = video.author.displayName, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                                    if (vVerified) { Spacer(Modifier.width(4.dp)); Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color(0xFF1DA1F2), modifier = Modifier.size(14.dp)) }
                                                }
                                                Text(text = video.likes + " лайков", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                if (users.isEmpty() && results.isEmpty()) {
                    item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text(error ?: "Ничего не найдено") } }
                }
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error ?: "Нет данных") }
        }
    }
}
