package com.example.browser.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.browser.ui.icons.BrowserIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditModeBar(
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onExit: () -> Unit,
    onOpenEditor: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
        TopAppBar(
            title = {
                Text(
                    "Режим редактирования",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            actions = {
                IconButton(onClick = onOpenEditor) {
                    Icon(BrowserIcons.Code, "Редактор кода", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onSave) {
                    Icon(BrowserIcons.Star, "Сохранить", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onReset) {
                    Icon(BrowserIcons.Refresh, "Сброс", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onExit) {
                    Icon(BrowserIcons.Close, "Выйти", tint = MaterialTheme.colorScheme.error)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier.statusBarsPadding()
        )
    }
}
