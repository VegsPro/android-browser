package com.example.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.browser.ui.viewmodel.SettingsViewModel

/**
 * Real privacy controls — status labels reflect actual capability in Android WebView.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyCenterScreen(
    viewModel: SettingsViewModel,
    blockedThisSession: Int = 0,
    onClearData: () -> Unit,
    onBack: () -> Unit
) {
    val privacyShield by viewModel.privacyShield.collectAsState()
    val stripTracking by viewModel.stripTracking.collectAsState()
    val thirdPartyCookies by viewModel.thirdPartyCookies.collectAsState()
    val webrtc by viewModel.webrtcProtect.collectAsState()
    val siteDark by viewModel.siteDarkEnabled.collectAsState()
    val adBlock by viewModel.extAdBlock.collectAsState()
    val dnt by viewModel.extDnt.collectAsState()
    val jsEnabled by viewModel.jsEnabled.collectAsState()
    var clearedMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Центр конфиденциальности") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            StatusCard(
                "Статистика сессии",
                "Заблокировано запросов (реклама/трекеры): $blockedThisSession"
            )

            Spacer(Modifier.height(12.dp))
            SectionCard("Защита от идентификации") {
                PrivacySwitch(
                    "Privacy Shield (Canvas/WebGL/Audio/Navigator)",
                    "Стандартизация отпечатка через JS. Не делает WebView уникальным — использует общий профиль.",
                    "Защищено (частично, уровень приложения)",
                    privacyShield
                ) { viewModel.setPrivacyShield(it) }
                PrivacySwitch(
                    "WebRTC host-candidate filter",
                    "Фильтрует локальные ICE-кандидаты в JS. Полный запрет WebRTC в Chromium WebView недоступен.",
                    if (webrtc) "Частично защищено" else "Отключено",
                    webrtc
                ) { viewModel.setWebrtcProtect(it) }
                Note("Font fingerprinting, TLS/JA3, QUIC fingerprint: не контролируются приложением (стек Chromium).")
            }

            Spacer(Modifier.height(12.dp))
            SectionCard("Сеть и трекеры") {
                PrivacySwitch(
                    "Блокировка рекламы и трекеров",
                    "Локальный hosts-фильтр (EasyList-подобные домены + встроенный список).",
                    if (adBlock) "Защищено" else "Отключено",
                    adBlock
                ) { viewModel.setExtAdBlock(it) }
                PrivacySwitch(
                    "Удаление tracking-параметров URL",
                    "fbclid, gclid, utm_*, msclkid и др. при навигации.",
                    if (stripTracking) "Защищено" else "Отключено",
                    stripTracking
                ) { viewModel.setStripTracking(it) }
                PrivacySwitch(
                    "DNT + Sec-GPC",
                    "Заголовки Do Not Track и Global Privacy Control.",
                    if (dnt) "Защищено" else "Отключено",
                    dnt
                ) { viewModel.setExtDnt(it) }
                PrivacySwitch(
                    "Сторонние cookies",
                    "По умолчанию выключены (рекомендуется для приватности).",
                    if (!thirdPartyCookies) "Защищено" else "Разрешены",
                    thirdPartyCookies
                ) { viewModel.setThirdPartyCookies(it) }
            }

            Spacer(Modifier.height(12.dp))
            SectionCard("Хранилище") {
                PrivacySwitch(
                    "Тёмная тема сайтов",
                    "CSS + algorithmic darkening WebView.",
                    if (siteDark) "Включено" else "Отключено",
                    siteDark
                ) { viewModel.setSiteDark(it) }
                PrivacySwitch(
                    "JavaScript",
                    "Отключение ломает большинство сайтов.",
                    if (jsEnabled) "Включено" else "Отключено (максимальная изоляция скриптов)",
                    jsEnabled
                ) { viewModel.setJsEnabled(it) }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onClearData()
                        clearedMsg = "Cookies, кэш, WebStorage очищены (поддерживаемые API)."
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Очистить данные браузера")
                }
                clearedMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp))
                }
                Note("IndexedDB/Service Workers/OPFS: частичная очистка через WebStorage API. Полная изоляция профиля — ограничение WebView.")
            }

            Spacer(Modifier.height(12.dp))
            SectionCard("Ограничения Android WebView") {
                Note(
                    "• TLS/JA3 fingerprint, HTTP/2 fingerprint — Chromium\n" +
                    "• DNS leak — зависит от системы/VPN, не от приложения\n" +
                    "• Полный WebRTC kill switch — недоступен публичным API\n" +
                    "• Изоляция storage per-site как в Firefox — ограничена\n" +
                    "• JS Bridge на страницах отключён (редактор — отдельный WebView)"
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun PrivacySwitch(
    title: String,
    description: String,
    status: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 6.dp)
    )
}
