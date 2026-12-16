package com.example.browser.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.browser.web.BrowserWebView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HtmlEditorSheet(
    webView: BrowserWebView?,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var htmlCode by remember { mutableStateOf("") }
    var cssCode by remember { mutableStateOf("/* Пользовательские стили */\n") }
    var jsCode by remember { mutableStateOf("// console.log('Hello');") }
    var consoleOut by remember { mutableStateOf("") }

    LaunchedEffect(webView) {
        webView?.getOuterHtml { html ->
            htmlCode = html
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.fillMaxHeight(0.85f)
    ) {
        Column(Modifier.padding(16.dp).fillMaxWidth()) {
            Text("Редактор HTML / CSS / JS", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            TabRow(selectedTabIndex = selectedTab) {
                listOf("HTML", "CSS", "JS", "Консоль").forEachIndexed { i, title ->
                    Tab(
                        selected = selectedTab == i,
                        onClick = { selectedTab = i },
                        text = { Text(title) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            val scroll = rememberScrollState()
            BasicTextField(
                value = when (selectedTab) {
                    0 -> htmlCode
                    1 -> cssCode
                    2 -> jsCode
                    else -> consoleOut
                },
                onValueChange = {
                    when (selectedTab) {
                        0 -> htmlCode = it
                        1 -> cssCode = it
                        2 -> jsCode = it
                    }
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scroll)
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp)
            )

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        when (selectedTab) {
                            0 -> {
                                webView?.applyHtml(htmlCode)
                                onApplied()
                            }
                            1 -> {
                                webView?.injectCss(cssCode)
                                onApplied()
                            }
                            2 -> {
                                webView?.executeJs(jsCode) { result ->
                                    consoleOut += "\n> $jsCode\n${result ?: "undefined"}"
                                }
                            }
                            else -> {
                                // refresh console from webView
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (selectedTab == 2) "Выполнить" else "Применить")
                }
                Spacer(Modifier.padding(8.dp))
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Закрыть")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
