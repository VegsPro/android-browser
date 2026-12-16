package com.example.browser.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.browser.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsState()
    val dynamicColor by viewModel.dynamicColor.collectAsState()
    val searchEngine by viewModel.searchEngine.collectAsState()
    val adBlock by viewModel.adBlockEnabled.collectAsState()
    val jsEnabled by viewModel.jsEnabled.collectAsState()
    val dnt by viewModel.dntEnabled.collectAsState()
    val siteDark by viewModel.siteDarkEnabled.collectAsState()
    val extAd by viewModel.extAdBlock.collectAsState()
    val extDnt by viewModel.extDnt.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Внешний вид")
            ThemeOption("Системная", "system", themeMode) { viewModel.setThemeMode(it) }
            ThemeOption("Светлая", "light", themeMode) { viewModel.setThemeMode(it) }
            ThemeOption("Тёмная (AMOLED)", "dark", themeMode) { viewModel.setThemeMode(it) }
            SwitchItem("Динамические цвета", dynamicColor) { viewModel.setDynamicColor(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Приватность")
            SwitchItem("Блокировщик рекламы", adBlock) { viewModel.setAdBlock(it) }
            SwitchItem("Do Not Track", dnt) { viewModel.setDnt(it) }
            SwitchItem("JavaScript", jsEnabled) { viewModel.setJsEnabled(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Расширения")
            Text(
                "Включаются и отключаются как в Chrome. Порядок: сверху важнее.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            SwitchItem("🌙 Тёмная тема сайтов", siteDark) { viewModel.setSiteDark(it) }
            SwitchItem("🛡 Блокировщик рекламы", extAd) { viewModel.setExtAdBlock(it) }
            SwitchItem("🚫 Do Not Track", extDnt) { viewModel.setExtDnt(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("Поиск")
            ThemeOption("Google", "google", searchEngine) { viewModel.setSearchEngine(it) }
            ThemeOption("DuckDuckGo", "duckduckgo", searchEngine) { viewModel.setSearchEngine(it) }
            ThemeOption("Яндекс", "yandex", searchEngine) { viewModel.setSearchEngine(it) }
            ThemeOption("Bing", "bing", searchEngine) { viewModel.setSearchEngine(it) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SectionHeader("О браузере")
            ListItem(
                headlineContent = { Text("Browser+") },
                supportingContent = { Text("Версия 0.1.0 — современный Android-браузер с HTML-редактором") }
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun ThemeOption(label: String, value: String, current: String, onSelect: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onSelect(value) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = current == value, onClick = { onSelect(value) })
        Text(label, Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SwitchItem(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onChange)
        }
    )
}
