package com.example.soontok.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.soontok.data.AuthRepository
import com.example.soontok.data.TikTokSessionRepository
import com.example.soontok.data.ModSettings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenAuth: () -> Unit = {}, onOpenDetail: (String) -> Unit = {}, onOpenRegion: () -> Unit = {}, onOpenStyle: () -> Unit = {}) {
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showSessionDialog by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }
    var newPassword by remember { mutableStateOf("") }
    var sessionInput by remember { mutableStateOf(ModSettings.tiktokSessionId) }
    var proxyInput by remember { mutableStateOf(ModSettings.webProxy) }
    var sessionChecking by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item { SectionTitle("Настройки мода") }
            item { NavRow("Стиль интерфейса (M3/M2/Primer/Windows)", when (ModSettings.uiStyle) { "m2" -> "Material 2"; "m3_blue" -> "Material 3 Blue"; "m3_pink" -> "Material 3 Pink"; "primer" -> "Primer (GitHub)"; "windows" -> "Windows (Fluent)"; else -> "Material 3 Material You" }) { onOpenStyle() } }
            item { NavRow("Прокси для веб-входа", if (ModSettings.webProxy.isBlank()) "Не задан (host:port)" else ModSettings.webProxy) { proxyInput = ModSettings.webProxy; showProxyDialog = true } }
            item { NavRow("Лого", if (ModSettings.logoMode == "custom") "Свой URL" else "SoonTok (по умолчанию)") { ModSettings.logoMode = if (ModSettings.logoMode == "default") "custom" else "default" } }
            if (ModSettings.logoMode == "custom") {
                item { OutlinedTextField(ModSettings.customLogoUrl, { ModSettings.customLogoUrl = it }, label = { Text("URL логотипа") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), singleLine = true) }
            }
            item { SwitchRow("Без рекламы", "Убрать рекламные блоки из ленты", ModSettings.noAds) { ModSettings.noAds = it } }
            item { SwitchRow("Скрывать водяной знак", "Показывать видео без watermark", ModSettings.hideWatermark) { ModSettings.hideWatermark = it } }
            item { SwitchRow("Автовоспроизведение", "Автоматически играть видео в ленте", ModSettings.autoPlay) { ModSettings.autoPlay = it } }
            item { SwitchRow("Скачивание видео", "Разрешить загрузку видео", ModSettings.downloadVideos) { ModSettings.downloadVideos = it } }
            item { SwitchRow("Скрывать Live", "Не показывать прямые эфиры", ModSettings.hideLive) { ModSettings.hideLive = it } }
            item { SwitchRow("Показывать регион", "Отображать регион видео/автора", ModSettings.showRegion) { ModSettings.showRegion = it } }
            item { SwitchRow("Обход гео-блоков", "Пытаться загружать недоступный контент", ModSettings.bypassGeoBlock) { ModSettings.bypassGeoBlock = it } }
            item { SwitchRow("Использовать бэкенд", "Подключаться к SoonTok backend", ModSettings.useBackend) { ModSettings.useBackend = it } }
            item { SwitchRow("Использовать PocketBase", "Подключаться к PocketBase", ModSettings.usePocketBase) { ModSettings.usePocketBase = it } }
            item { SwitchRow("Показывать удалённые сообщения", "Показывать удалённые сообщения в входящих полупрозрачными", ModSettings.showDeletedMessages) { ModSettings.showDeletedMessages = it } }
            item { SwitchRow("Режим разработчика", "Показать отладочную информацию", ModSettings.developerMode) { ModSettings.developerMode = it } }

            item { SectionTitle("Аккаунт") }
            item { NavRow(if (AuthRepository.isLoggedIn()) "Аккаунт: ${AuthRepository.userEmail ?: \"вход выполнен\"}" else "Войти / Регистрация", "Email, username, телефон") { onOpenAuth() } }
            item { NavRow("Смена пароля", "Изменить пароль аккаунта") { if (AuthRepository.isLoggedIn()) showPasswordDialog = true else onOpenAuth() } }
            item { NavRow("TikTok sessionid (неофициально)", when { ModSettings.tiktokSessionId.isBlank() -> "Вставить cookie sessionid"; ModSettings.tiktokUsername.isNotBlank() -> "Подключён: @${ModSettings.tiktokUsername}"; else -> "sessionid сохранён" }) { sessionInput = ModSettings.tiktokSessionId; showSessionDialog = true } }
            item { NavRow("Регион контента", "Текущий: ${ModSettings.region}") { onOpenRegion() } }
            item { NavRow("Конфиденциальность", "Приватность аккаунта и контента") { onOpenDetail("privacy") } }
            item { NavRow("Безопасность и вход", "Устройства и активность") { onOpenDetail("security") } }

            item { SectionTitle("Контент и отображение") }
            item { NavRow("Уведомления", "Push-уведомления и inbox") { onOpenDetail("notifications") } }
            item { NavRow("Язык", "Язык приложения") { onOpenDetail("language") } }
            item { NavRow("Экранное время", "Ограничения и перерывы") { onOpenDetail("screentime") } }
            item { NavRow("Контент", "Фильтры и предпочтения") { onOpenDetail("content") } }

            item { SectionTitle("Кэш и данные") }
            item { NavRow("Освободить место", "Очистка кэша и загрузок") { onOpenDetail("cache") } }
            item { NavRow("Экономия трафика", "Меньше данных при просмотре") { onOpenDetail("datasaver") } }

            item { SectionTitle("О приложении") }
            item { NavRow("SoonTok", "Material You TikTok-клиент") { msg = "SoonTok v1.0.0" } }
            item { NavRow("Лицензия", "MIT") { msg = "MIT License © 2026 solarsolaroff-creator" } }
            item { Spacer(Modifier.padding(bottom = 24.dp)) }
        }
    }

    if (showPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Смена пароля") },
            text = { OutlinedTextField(newPassword, { newPassword = it }, label = { Text("Новый пароль") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { scope.launch { val r = AuthRepository.updatePassword(newPassword); msg = r.fold({"Пароль обновлён"},{"Ошибка: ${it.message}"}); showPasswordDialog = false; newPassword = "" } }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { showPasswordDialog = false }) { Text("Отмена") } }
        )
    }
    if (showSessionDialog) {
        AlertDialog(
            onDismissRequest = { showSessionDialog = false },
            title = { Text("TikTok sessionid") },
            text = {
                Column {
                    Text("Неофициальный способ. Вставь cookie sessionid из браузера. Риски: сессия может слетать, возможны ограничения аккаунта, не делись sessionid с другими.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.padding(top = 8.dp))
                    OutlinedTextField(sessionInput, { sessionInput = it }, label = { Text("sessionid") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.padding(top = 8.dp))
                    OutlinedButton(onClick = {
                        sessionChecking = true
                        scope.launch {
                            val res = TikTokSessionRepository.verifySession(sessionInput)
                            sessionChecking = false
                            res.onSuccess { profile ->
                                ModSettings.saveTikTokSession(context, sessionInput, profile.username, profile.avatarUrl)
                                msg = if (profile.username.isNotBlank()) "OK: @${profile.username}" else "sessionid сохранён"
                            }.onFailure { msg = "Ошибка проверки: ${it.message}" }
                        }
                    }, enabled = !sessionChecking, modifier = Modifier.fillMaxWidth()) {
                        Text(if (sessionChecking) "Проверка..." else "Проверить sessionid")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ModSettings.saveTikTokSession(context, sessionInput)
                    msg = if (ModSettings.tiktokSessionId.isNotBlank()) "sessionid сохранён (неофициально)" else "sessionid очищен"
                    showSessionDialog = false
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = {
                    ModSettings.saveTikTokSession(context, "")
                    sessionInput = ""
                    msg = "sessionid очищен"
                    showSessionDialog = false
                }) { Text("Удалить") }
            }
        )
    }
    if (showProxyDialog) {
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            title = { Text("Прокси для веб-входа") },
            text = {
                Column {
                    Text("Формат: host:port (например 127.0.0.1:8080). Применяется для WebView входа TikTok.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.padding(top = 8.dp))
                    OutlinedTextField(proxyInput, { proxyInput = it }, label = { Text("host:port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { ModSettings.saveWebProxy(context, proxyInput); showProxyDialog = false; msg = if (ModSettings.webProxy.isBlank()) "Прокси отключён" else "Прокси сохранён" }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { ModSettings.saveWebProxy(context, ""); proxyInput = ""; showProxyDialog = false; msg = "Прокси отключён" }) { Text("Удалить") } }
        )
    }
    if (msg != null) {
        AlertDialog(onDismissRequest = { msg = null }, title = { Text("Инфо") }, text = { Text(msg!!) }, confirmButton = { TextButton(onClick = { msg = null }) { Text("OK") } })
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    HorizontalDivider()
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}
