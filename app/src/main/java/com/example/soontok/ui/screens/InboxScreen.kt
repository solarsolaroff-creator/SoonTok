package com.example.soontok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.soontok.data.InboxRepository
import com.example.soontok.data.ModSettings
import com.example.soontok.model.MessagePreview

@Composable
fun InboxScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var messages by remember { mutableStateOf<List<MessagePreview>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showCompose by remember { mutableStateOf(false) }
    var toName by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        messages = runCatching { InboxRepository.fetchInbox(context) }.getOrDefault(emptyList())
        loading = false
    }

    LaunchedEffect(ModSettings.tiktokSessionId) { load() }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Входящие",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(16.dp)
            )

            when {
                loading -> Text("Загрузка...", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                messages.isEmpty() -> Text(
                    if (ModSettings.tiktokSessionId.isBlank()) "Войдите через TikTok, чтобы видеть входящие." else "Пока нет сообщений/уведомлений.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(messages, key = { it.id }) { message ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = message.user.avatarUrl,
                                contentDescription = message.user.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(message.user.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(message.time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    message.lastMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 84.dp))
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCompose = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Написать")
        }
    }

    if (showCompose) {
        AlertDialog(
            onDismissRequest = { showCompose = false },
            title = { Text("Написать в TikTok") },
            text = {
                Column {
                    OutlinedTextField(toName, { toName = it }, label = { Text("Кому (@username)") }, singleLine = true)
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(text, { text = it }, label = { Text("Сообщение") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val msg = text.trim()
                    if (msg.isNotBlank()) {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("message", msg))
                        val nick = toName.trim().removePrefix("@")
                        val url = if (nick.isNotBlank()) "https://www.tiktok.com/@${nick}" else "https://www.tiktok.com/messages?lang=en"
                        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                        text = ""; toName = ""; showCompose = false
                    }
                }) { Text("Скопировать и открыть TikTok") }
            },
            dismissButton = { TextButton(onClick = { showCompose = false }) { Text("Отмена") } }
        )
    }
}
