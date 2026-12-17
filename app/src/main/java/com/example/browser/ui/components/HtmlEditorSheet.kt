package com.example.browser.ui.components

import android.annotation.SuppressLint
import android.util.Base64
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.web.BrowserWebView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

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
    val scope = rememberCoroutineScope()
    var editorView by remember { mutableStateOf<WebView?>(null) }
    var initialHtml by remember { mutableStateOf<String?>(null) }
    var loadingHtml by remember { mutableStateOf(true) }
    var editorReady by remember { mutableStateOf(false) }
    var injecting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Читаю HTML страницы…") }

    val http = remember {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    fun injectHtmlChunked(view: WebView, html: String) {
        injecting = true
        status = "Вставляю код в редактор…"
        // Reset buffer in page
        view.evaluateJavascript(
            "(function(){ window.__chunks=[]; window.__pendingCode=null; return true; })();",
            null
        )
        val chunkSize = 40_000
        var i = 0
        var index = 0
        while (i < html.length) {
            val end = minOf(i + chunkSize, html.length)
            val part = html.substring(i, end)
            val b64 = Base64.encodeToString(part.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val js = "(function(){ try { window.__chunks=window.__chunks||[]; window.__chunks.push(decodeURIComponent(escape(atob('$b64')))); } catch(e){} return window.__chunks.length; })();"
            view.evaluateJavascript(js, null)
            i = end
            index++
        }
        view.evaluateJavascript(
            """
            (function(){
              var full = (window.__chunks||[]).join('');
              window.__chunks = [];
              if (window.editorApi) { window.editorApi.setCode(full); }
              else { window.__pendingCode = full; }
              return full.length;
            })();
            """.trimIndent()
        ) {
            injecting = false
            status = "Код в редакторе (${html.length} символов)"
        }
    }

    fun tryInject() {
        val view = editorView ?: return
        val html = initialHtml ?: return
        if (!editorReady) return
        if (html.isBlank()) {
            status = "Пустая страница"
            return
        }
        injectHtmlChunked(view, html)
    }

    LaunchedEffect(webView) {
        loadingHtml = true
        status = "Читаю HTML страницы…"
        webView?.getOuterHtml { html ->
            initialHtml = html
            loadingHtml = false
            status = if (html.isBlank()) "Пустая страница" else "HTML прочитан (${html.length} символов)"
            tryInject()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.fillMaxHeight(0.94f)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 4.dp)) {
            Text(
                "Редактор кода · CodeMirror + AI",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            if (loadingHtml || !editorReady || injecting) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            // allow network for CodeMirror CDN
                            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    editorReady = true
                                    // flush pending
                                    view?.evaluateJavascript(
                                        """
                                        (function(){
                                          if (window.__pendingCode && window.editorApi) {
                                            window.editorApi.setCode(window.__pendingCode);
                                            window.__pendingCode = null;
                                          }
                                          return !!window.editorApi;
                                        })();
                                        """.trimIndent()
                                    ) { tryInject() }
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

                                @JavascriptInterface
                                fun onAiRequest(prompt: String, codeSnippet: String) {
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            runAi(http, prompt, codeSnippet)
                                        }
                                        editorView?.post {
                                            val b64 = Base64.encodeToString(
                                                result.toByteArray(Charsets.UTF_8),
                                                Base64.NO_WRAP
                                            )
                                            editorView?.evaluateJavascript(
                                                """
                                                (function(){
                                                  try {
                                                    var t = decodeURIComponent(escape(atob('$b64')));
                                                    if (window.onAiResult) window.onAiResult(t);
                                                  } catch(e) {
                                                    if (window.onAiResult) window.onAiResult('Ошибка декодирования: '+e);
                                                  }
                                                })();
                                                """.trimIndent(),
                                                null
                                            )
                                        }
                                    }
                                }
                            }, "AndroidEditorBridge")
                            loadUrl("file:///android_asset/code_editor.html")
                            editorView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (loadingHtml) {
                    CircularProgressIndicator()
                }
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

private fun runAi(client: OkHttpClient, prompt: String, code: String): String {
    return try {
        val snippet = if (code.length > 10000) code.take(10000) + "\n<!-- truncated -->" else code
        val full =
            "You are an HTML assistant. Return ONLY updated HTML code, no markdown fences, no explanation.\n" +
                "Task: $prompt\n\nCurrent HTML:\n$snippet"
        val url = "https://text.pollinations.ai/" + URLEncoder.encode(full, "UTF-8")
        val req = Request.Builder().url(url).get().header("User-Agent", "BrowserPlus/0.1").build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return "Ошибка AI HTTP ${resp.code}: ${body.take(200)}"
            body.replace(Regex("^```[a-zA-Z]*\\n?"), "").replace(Regex("```\\s*$"), "").trim()
                .ifBlank { "Пустой ответ AI" }
        }
    } catch (e: Exception) {
        "Ошибка AI: ${e.message}"
    }
}
