package com.example.soontok.ui.screens

import android.content.Intent
import android.net.Uri

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.soontok.BuildConfig
import com.example.soontok.data.AuthRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(onAuthed: () -> Unit, onBack: () -> Unit, onOpenTikTokWebLogin: () -> Unit = {}) {
    var isRegister by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        AuthRepository.pendingTikTokCode.collect { code ->
            if (code.isNullOrBlank()) return@collect
            AuthRepository.pendingTikTokCode.value = null
            loading = true
            msg = null
            val r = AuthRepository.signInWithTikTokCode(code)
            loading = false
            r.onSuccess { onAuthed() }.onFailure { msg = it.message }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(if (isRegister) "Регистрация" else "Вход") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
        })
    }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (isRegister) {
                OutlinedTextField(username, { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Телефон (необязательно)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            OutlinedTextField(password, { password = it }, label = { Text("Пароль") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
            if (msg != null) Text(msg!!)

            Button(onClick = {
                loading = true; msg = null
                scope.launch {
                    val res = if (isRegister) AuthRepository.signUpEmail(email.trim(), password, username.trim())
                    else AuthRepository.signInEmail(email.trim(), password)
                    loading = false
                    res.onSuccess { onAuthed() }.onFailure { msg = it.message ?: "Ошибка" }
                }
            }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(if (loading) "..." else if (isRegister) "Зарегистрироваться" else "Войти")
            }

            if (!isRegister) {
                OutlinedButton(onClick = {
                    if (phone.isBlank()) { msg = "Укажи телефон для OTP"; return@OutlinedButton }
                    loading = true; msg = null
                    scope.launch {
                        val res = AuthRepository.signInPhoneOtp(phone.trim())
                        loading = false
                        res.onSuccess { msg = "OTP отправлен (если SMS настроен в Supabase)" }.onFailure { msg = it.message ?: "Ошибка" }
                    }
                }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text("Войти по номеру телефона (OTP)")
                }
            }

            OutlinedButton(onClick = { isRegister = !isRegister; msg = null }, modifier = Modifier.fillMaxWidth()) {
                Text(if (isRegister) "Уже есть аккаунт? Войти" else "Нет аккаунта? Регистрация")
            }

            OutlinedButton(onClick = {
                val clientKey = BuildConfig.TIKTOK_CLIENT_KEY.trim()
                val redirectUri = BuildConfig.TIKTOK_REDIRECT_URI.trim()
                if (clientKey.isBlank() || redirectUri.isBlank()) {
                    msg = "TIKTOK_CLIENT_KEY / TIKTOK_REDIRECT_URI не настроены"
                    return@OutlinedButton
                }
                val state = java.util.UUID.randomUUID().toString()
                val url = "https://www.tiktok.com/v2/auth/authorize/?" +
                    "client_key=" + Uri.encode(clientKey) +
                    "&scope=" + Uri.encode("user.info.basic") +
                    "&response_type=code" +
                    "&redirect_uri=" + Uri.encode(redirectUri) +
                    "&state=" + Uri.encode(state)
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }.onFailure { msg = "Не удалось открыть TikTok: ${it.message}" }
            }, modifier = Modifier.fillMaxWidth()) {
                Text("Войти через TikTok")
            }
            OutlinedButton(onClick = onOpenTikTokWebLogin, modifier = Modifier.fillMaxWidth()) {
                Text("Войти через TikTok (аккаунт/веб)")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
