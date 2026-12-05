package com.example.soontok.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.soontok.data.ModSettings

private data class StyleOption(val id: String, val title: String, val desc: String, val badge: String)

private val options = listOf(
    StyleOption("m3_dynamic", "Material 3 — Material You", "Динамические цвета системы (Android 12+). Современный M3 стиль.", "M3"),
    StyleOption("m3_pink", "Material 3 — Фиолетовый", "Классическая M3 палитра SoonTok (фиолетовая).", "M3"),
    StyleOption("m3_blue", "Material 3 — Синий", "Спокойная M3 палитра в синих тонах.", "M3"),
    StyleOption("m2", "Material 2 — Классика", "Классический стиль Material 2 (синий/teal), как в старых приложениях.", "M2"),
    StyleOption("primer", "Primer — GitHub", "Стиль GitHub Primer: чистые цвета, нейтральные поверхности, синий акцент.", "Primer"),
    StyleOption("windows", "Windows — Fluent", "Стиль Windows/Fluent: синий акцент, нейтральные серые поверхности.", "Win"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StyleScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(title = { Text("Стиль интерфейса") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
        })
    }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Выбери стиль приложения. M3 — новый Material Design 3, M2 — классический Material 2.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            items(options, key = { it.id }) { opt ->
                val selected = ModSettings.uiStyle == opt.id
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { ModSettings.saveUiStyle(context, opt.id) },
                    shape = RoundedCornerShape(16.dp),
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(opt.badge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.size(8.dp))
                                Text(opt.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(opt.desc, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (selected) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
