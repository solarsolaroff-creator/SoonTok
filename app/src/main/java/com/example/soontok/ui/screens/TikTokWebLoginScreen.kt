package com.example.soontok.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.soontok.data.ModSettings
import com.example.soontok.data.ProxyAutoSelector
import com.example.soontok.data.TikTokSessionRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TikTokWebLoginScreen(onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var handled by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Вход в TikTok") }
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }

    fun tryCaptureSession() {
        if (handled) return
        val cm = CookieManager.getInstance()
        val cookies = listOf(
            cm.getCookie("https://www.tiktok.com").orEmpty(),
            cm.getCookie("https://tiktok.com").orEmpty(),
            cm.getCookie(".tiktok.com").orEmpty(),
            cm.getCookie("https://m.tiktok.com").orEmpty()
        ).joinToString(";")
        val map = cookies.split(';').mapNotNull {
            val t = it.trim(); val i = t.indexOf('=');
            if (i > 0) t.substring(0, i).trim() to t.substring(i + 1).trim() else null
        }.toMap()
        val sessionId = map["sessionid"]?.takeIf { it.isNotBlank() }
            ?: map["sessionid_ss"]?.takeIf { it.isNotBlank() }
            ?: return
        handled = true
        scope.launch {
            val res = TikTokSessionRepository.verifySession(sessionId)
            val profile = res.getOrNull()
            val username = profile?.username.orEmpty()
            val avatar = profile?.avatarUrl.orEmpty()
            val nick = profile?.nickname.orEmpty()
            ModSettings.saveTikTokSession(context, sessionId, username, avatar)
            // сохраняем ник как username если username пустой
            if (ModSettings.tiktokUsername.isBlank() && nick.isNotBlank()) {
                ModSettings.saveTikTokSession(context, sessionId, nick, avatar)
            }
            Toast.makeText(context, if (username.isNotBlank()) "TikTok: @$username" else "TikTok сессия сохранена", Toast.LENGTH_SHORT).show()
            onDone()
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(title, maxLines = 1) }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
        })
    }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (loading) {
                LinearProgressIndicator(progress = (progress / 100f).coerceIn(0f,1f), modifier = Modifier.fillMaxWidth())
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, t: String?) { if (!t.isNullOrBlank()) title = t }
                            override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress; loading = newProgress < 100 }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) { loading = true }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                loading = false
                                CookieManager.getInstance().flush()
                                // заставляем window.open работать в этом же WebView
                                view?.evaluateJavascript("""
                                    (function(){
                                      if(window.__stPatched) return; window.__stPatched=true;
                                      window.open = function(u){ if(u) location.href=u; return window; };
                                    })();
                                """.trimIndent(), null)
                                tryCaptureSession()
                                // иногда сессия появляется чуть позже
                                view?.postDelayed({ tryCaptureSession() }, 1500)
                                view?.postDelayed({ tryCaptureSession() }, 3500)
                            }
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val u = request?.url?.toString().orEmpty()
                                if (u.startsWith("intent:") || u.startsWith("market:")) return true
                                return false
                            }
                        }
                        loadUrl("about:blank")
                        scope.launch {
                            val proxy = ProxyAutoSelector.pickWorkingProxy()
                            if (proxy != null) {
                                runCatching {
                                    if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                                        val config = androidx.webkit.ProxyConfig.Builder().addProxyRule(proxy).build()
                                        androidx.webkit.ProxyController.getInstance().setProxyOverride(config, { }, { })
                                    }
                                }
                            } else {
                                runCatching {
                                    if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                                        androidx.webkit.ProxyController.getInstance().clearProxyOverride({ }, { })
                                    }
                                }
                            }
                            post { loadUrl("https://www.tiktok.com/login/") }
                        }
                    }
                },
                update = { }
            )
        }
    }
}
