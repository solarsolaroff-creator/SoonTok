package com.example.soontok.ui.components

import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.ModSettings
import com.example.soontok.model.Video
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoPage(
    video: Video,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var liked by remember(video.id) { mutableStateOf(video.isLiked) }
    var bookmarked by remember(video.id) { mutableStateOf(false) }
    var showComments by remember(video.id) { mutableStateOf(false) }
    var isDownloading by remember(video.id) { mutableStateOf(false) }
    var isFullscreen by remember(video.id) { mutableStateOf(false) }
    var reposted by remember(video.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val exoPlayer = remember(video.videoUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.videoUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
            prepare()
        }
    }

    DisposableEffect(isActive, exoPlayer) {
        exoPlayer.playWhenReady = isActive && ModSettings.autoPlay
        onDispose {
            exoPlayer.playWhenReady = false
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { it.player = exoPlayer }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.25f),
                            Color.Black.copy(alpha = 0.75f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp, bottom = 8.dp)
            ) {
                val authorVerified = video.author.isVerified || ModSettings.isVisuallyVerified(video.author.id, video.author.username)
                val isFollowed = ModSettings.isFollowing(video.author.id, video.author.username)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = {
                            ModSettings.toggleVisualVerified(context, video.author.id, video.author.username)
                            Toast.makeText(context, if (ModSettings.isVisuallyVerified(video.author.id, video.author.username)) "Визуальная галочка включена" else "Визуальная галочка выключена", Toast.LENGTH_SHORT).show()
                        }
                    )
                ) {
                    Text(
                        text = video.author.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (authorVerified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Verified", tint = Color(0xFF1DA1F2), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isFollowed) Color.White.copy(alpha = 0.2f) else Color(0xFFFF2D55),
                        modifier = Modifier.clickable {
                            val loggedIn = AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()
                            if (!loggedIn) Toast.makeText(context, "Войдите, чтобы подписываться", Toast.LENGTH_SHORT).show()
                            else ModSettings.toggleFollow(context, video.author.id, video.author.username)
                        }
                    ) {
                        Text(
                            text = if (isFollowed) "Подписан" else "Подписаться",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = if (video.region.isNotBlank()) "${video.author.username} · ${video.region}" else video.author.username,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = video.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = video.musicTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                AsyncImage(
                    model = video.author.avatarUrl,
                    contentDescription = video.author.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )

                ActionButton(
                    icon = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    label = video.likes,
                    tint = if (liked) Color(0xFFFF4D67) else Color.White,
                    onClick = {
                        val loggedIn = AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()
                        if (!loggedIn) { Toast.makeText(context, "Войдите в аккаунт, чтобы ставить лайки", Toast.LENGTH_SHORT).show() }
                        else liked = !liked
                    }
                )
                ActionButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    label = video.comments,
                    onClick = { showComments = true }
                )
                ActionButton(
                    icon = if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = video.bookmarks,
                    tint = if (bookmarked) MaterialTheme.colorScheme.primaryContainer else Color.White,
                    onClick = {
                        val loggedIn = AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()
                        if (!loggedIn) { Toast.makeText(context, "Войдите в аккаунт, чтобы добавить в избранное", Toast.LENGTH_SHORT).show() }
                        else bookmarked = !bookmarked
                    }
                )
                ActionButton(
                    icon = Icons.Filled.Fullscreen,
                    label = "Экран",
                    onClick = { isFullscreen = true }
                )
                ActionButton(
                    icon = Icons.Filled.Repeat,
                    label = if (reposted) "Репостнуто" else "Репост",
                    tint = if (reposted) MaterialTheme.colorScheme.primaryContainer else Color.White,
                    onClick = {
                        val loggedIn = AuthRepository.isLoggedIn() || ModSettings.tiktokSessionId.isNotBlank()
                        if (!loggedIn) { Toast.makeText(context, "Войдите в аккаунт, чтобы сделать репост", Toast.LENGTH_SHORT).show() }
                        else reposted = !reposted
                    }
                )
                ActionButton(
                    icon = Icons.Filled.Download,
                    label = "Скачать",
                    onClick = {
                        if (isDownloading) return@ActionButton
                        scope.launch {
                            isDownloading = true
                            runCatching {
                                val req = DownloadManager.Request(Uri.parse(video.videoUrl))
                                    .setTitle(video.description.take(40))
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "soontok_${video.id}.mp4")
                                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                dm.enqueue(req)
                                Toast.makeText(context, "Скачивание началось", Toast.LENGTH_SHORT).show()
                            }.onFailure { Toast.makeText(context, "Ошибка скачивания", Toast.LENGTH_SHORT).show() }
                            delay(900)
                            isDownloading = false
                        }
                    }
                )
                ActionButton(
                    icon = Icons.Filled.Link,
                    label = "Ссылка",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("video", video.videoUrl))
                        Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
                    }
                )
                ActionButton(
                    icon = Icons.Filled.Share,
                    label = "Отправить",
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, video.videoUrl)
                        }
                        context.startActivity(Intent.createChooser(intent, "Отправить видео"))
                    }
                )
            }
        }

        if (isDownloading) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(88.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 4.dp
                )
            }
        }

        if (isFullscreen) {
            Dialog(onDismissRequest = { isFullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        factory = {
                            PlayerView(it).apply {
                                player = exoPlayer
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                        update = { it.player = exoPlayer }
                    )
                    androidx.compose.material3.IconButton(onClick = { isFullscreen = false }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                        Icon(Icons.Filled.FullscreenExit, contentDescription = "Закрыть", tint = Color.White)
                    }
                }
            }
        }

        if (showComments) {
            CommentsSheet(video = video, onDismiss = { showComments = false })
        }
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    val animatedTint by animateColorAsState(targetValue = tint, label = "actionTint")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.25f),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = animatedTint,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}
