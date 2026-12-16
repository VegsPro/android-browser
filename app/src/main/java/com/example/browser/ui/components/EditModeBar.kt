package com.example.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditModeBar(
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onReset: () -> Unit,
    onExit: () -> Unit,
    onOpenEditor: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
        TopAppBar(
            title = {
                Text(
                    "Режим редактирования",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            actions = {
                IconButton(onClick = onOpenEditor) {
                    Icon(Icons.Default.Code, "Редактор кода")
                }
                IconButton(onClick = onPreview) {
                    Icon(Icons.Default.Visibility, "Предпросмотр")
                }
                IconButton(onClick = onSave) {
                    Icon(Icons.Default.Save, "Сохранить")
                }
                IconButton(onClick = onReset) {
                    Icon(Icons.Default.Refresh, "Сброс")
                }
                IconButton(onClick = onExit) {
                    Icon(Icons.Default.Close, "Выйти")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer
            )
        )
    }
}
