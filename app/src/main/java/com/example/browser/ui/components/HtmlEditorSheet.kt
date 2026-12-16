package com.example.browser.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.web.BrowserWebView
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HtmlEditorSheet(
    webView: BrowserWebView?,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var editorView by remember { mutableStateOf<WebView?>(null) }
    var initialHtml by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(webView) {
        webView?.getOuterHtml { html ->
            initialHtml = html
            editorView?.evaluateJavascript(
                "window.editorApi && window.editorApi.setCode(${JSONObject.quote(html)});",
                null
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.fillMaxHeight(0.92f)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            Text(
                "Редактор кода · CodeMirror + AI",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    initialHtml?.let { html ->
                                        view?.evaluateJavascript(
                                            "window.editorApi && window.editorApi.setCode(${JSONObject.quote(html)});",
                                            null
                                        )
                                    }
                                }
                            }
                            addJavascriptInterface(object {
                                @JavascriptInterface
                                fun onApply(code: String) {
                                    webView?.post {
                                        webView.applyHtml(code)
                                        onApplied()
                                        Toast.makeText(context, "HTML применён", Toast.LENGTH_SHORT).show()
                                    }
                                }

                                @JavascriptInterface
                                fun onCopy(code: String) {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("html", code))
                                    webView?.post {
                                        Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }, "AndroidEditorBridge")
                            loadUrl("file:///android_asset/code_editor.html")
                            editorView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            editorView?.destroy()
            editorView = null
        }
    }
}
