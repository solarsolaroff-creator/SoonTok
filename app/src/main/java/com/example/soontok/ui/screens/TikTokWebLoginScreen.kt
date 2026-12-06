package com.example.soontok.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.soontok.data.ModSettings
import com.example.soontok.data.TikTokSessionRepository
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TikTokWebLoginScreen(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var progress by remember { mutableIntStateOf(0) }
    var handled by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Войди в TikTok. После входа сессия сохранится автоматически.") }
    val context = androidx.compose.ui.platform.LocalContext.current

    fun tryCaptureSession() {
        if (handled) return
        val cm = CookieManager.getInstance()
        val cookies = listOf(
            cm.getCookie("https://www.tiktok.com").orEmpty(),
            cm.getCookie("https://m.tiktok.com").orEmpty(),
            cm.getCookie("https://www.tiktok.com/login").orEmpty(),
            cm.getCookie(".tiktok.com").orEmpty()
        ).joinToString(";")
        val map = cookies.split(';').mapNotNull {
            val t = it.trim(); val i = t.indexOf('=');
            if (i > 0) t.substring(0, i).trim() to t.substring(i + 1).trim() else null
        }.toMap()
        val sessionId = map["sessionid"]?.takeIf { it.isNotBlank() }
            ?: map["sessionid_ss"]?.takeIf { it.isNotBlank() }
            ?: return
        handled = true
        status = "Сессия найдена, проверяю профиль..."
        scope.launch {
            val res = TikTokSessionRepository.verifySession(sessionId)
            val profile = res.getOrNull()
            val username = profile?.username?.ifBlank { profile.nickname }.orEmpty()
            val avatar = profile?.avatarUrl.orEmpty()
            ModSettings.saveTikTokSession(context, sessionId, username, avatar)
            val msg = if (username.isNotBlank()) "TikTok: @$username" else "TikTok сессия сохранена"
            status = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            onDone()
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Вход через TikTok") }, navigationIcon = {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (progress in 1..99) {
                LinearProgressIndicator(progress = { (progress / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            Text(status, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            AndroidView(modifier = Modifier.fillMaxSize(), factory = { ctx ->
                WebView(ctx).apply {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.loadsImagesAutomatically = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.userAgentString = settings.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (url?.contains("/login") == false) status = "Вход выполнен? Проверяю сессию..."
                            tryCaptureSession()
                        }
                    }
                    loadUrl("https://www.tiktok.com/login")
                }
            })
        }
    }
}
