package com.example.soontok.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import com.example.soontok.ui.components.M3Loading
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.soontok.data.ModSettings
import com.example.soontok.data.TikwmRepository
import com.example.soontok.data.LocalVideosRepository
import androidx.compose.ui.platform.LocalContext
import com.example.soontok.model.Video
import com.example.soontok.ui.components.VideoPage

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedPage by remember { mutableStateOf(0) }
    val feedRegions = remember(ModSettings.region) {
        listOf(ModSettings.region, "US", "KZ", "DE", "FR", "GB", "BR", "JP", "KR", "TR", "ES", "IT").distinct()
    }

    suspend fun loadBatch(page: Int): List<Video> {
        val region = feedRegions[page % feedRegions.size]
        val primary = runCatching { TikwmRepository.fetchFeed(region = region, count = 20) }.getOrDefault(emptyList())
        if (primary.isNotEmpty()) return primary
        // fallback: search popular queries to keep feed infinite
        val q = listOf("funny", "music", "dance", "gaming", "sport", "news", "cats", "cars")[page % 8]
        return runCatching { TikwmRepository.searchVideos(q, cursor = page * 10, count = 20) }.getOrDefault(emptyList())
    }

    var reloadTick by remember { mutableStateOf(0) }
    LaunchedEffect(ModSettings.region, reloadTick) {
        loading = true
        error = null
        feedPage = 0
        val local = runCatching { LocalVideosRepository.myVideos(context) }.getOrDefault(emptyList())
        runCatching { loadBatch(0) }
            .onSuccess {
                videos = (local + it).distinctBy { v -> v.id }
                feedPage = 1
                if (videos.isEmpty()) error = "Видео не загрузились. Проверь интернет/VPN и нажми «Повторить»."
            }
            .onFailure {
                videos = local
                if (videos.isEmpty()) error = (it.message ?: "Ошибка загрузки") + "\nПроверь интернет/VPN и нажми «Повторить»."
            }
        loading = false
    }

    val pagerState = rememberPagerState(pageCount = { videos.size.coerceAtLeast(1) })

    LaunchedEffect(pagerState.currentPage, videos.size, loadingMore) {
        if (videos.isNotEmpty() && !loadingMore && pagerState.currentPage >= videos.size - 3) {
            loadingMore = true
            runCatching { loadBatch(feedPage) }
                .onSuccess { more ->
                    val existing = videos.map { it.id }.toHashSet()
                    val added = more.filter { it.id !in existing }
                    if (added.isNotEmpty()) videos = videos + added
                    feedPage += 1
                }
                .onFailure { feedPage += 1 }
            loadingMore = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            loading -> M3Loading(modifier = Modifier.align(Alignment.Center), contained = true)
            videos.isNotEmpty() -> VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondBoundsPageCount = 0
            ) { page ->
                val video = videos.getOrNull(page) ?: return@VerticalPager
                VideoPage(
                    video = video,
                    isActive = pagerState.settledPage == page
                )
            }
            else -> androidx.compose.foundation.layout.Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = error ?: "Нет видео", color = Color.White)
                androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                Button(onClick = { reloadTick++ }) { Text("Повторить") }
            }
        }

        val logoUrl = if (ModSettings.logoMode == "custom" && ModSettings.customLogoUrl.isNotBlank()) {
            ModSettings.customLogoUrl
        } else {
            "https://imagepaste.org/i/pn7h5xcb.png"
        }
        AsyncImage(
            model = logoUrl,
            contentDescription = "SoonTok logo",
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).height(32.dp)
        )
    }
}
