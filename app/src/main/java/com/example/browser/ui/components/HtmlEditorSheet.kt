package com.example.browser.ui.components

import android.annotation.SuppressLint
import android.util.Base64
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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

private const val TAG = "HtmlEditor"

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
    var pageHtml by remember { mutableStateOf<String?>(null) }
    var editorReady by remember { mutableStateOf(false) }
    var injecting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Читаю HTML страницы…") }

    val http = remember {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    fun injectCode(view: WebView, html: String) {
        if (html.isEmpty()) {
            status = "Пустой HTML"
            return
        }
        injecting = true
        status = "Передаю код в CodeMirror…"
        val chunkSize = 24_000 // safe for evaluateJavascript
        val bytes = html.toByteArray(Charsets.UTF_8)

        view.evaluateJavascript("window.__cmBegin && window.__cmBegin();", null)

        var offset = 0
        var chunkIndex = 0
        while (offset < bytes.size) {
            val end = minOf(offset + chunkSize, bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
            // Push as string literal — b64 is ASCII-safe
            view.evaluateJavascript("window.__cmPush && window.__cmPush('$b64');", null)
            offset = end
            chunkIndex++
        }

        view.evaluateJavascript(
            "window.__cmFinish && window.__cmFinish();"
        ) { result ->
            injecting = false
            val n = result?.trim()?.removeSurrounding("\"") ?: "?"
            status = "В редакторе: $n символов · чанков: $chunkIndex"
            Log.d(TAG, "inject finish result=$result chunks=$chunkIndex")
            // Extra refresh
            view.evaluateJavascript(
                "window.editorApi && window.editorApi.refresh();",
                null
            )
        }
    }

    fun tryInject() {
        val view = editorView ?: return
        val html = pageHtml ?: return
        if (!editorReady) return
        injectCode(view, html)
    }

    LaunchedEffect(webView) {
        status = "Читаю HTML страницы…"
        webView?.getOuterHtml { html ->
            pageHtml = html
            status = if (html.isBlank()) {
                "Страница пуста"
            } else {
                "HTML прочитан (${html.length} символов) · ждём редактор…"
            }
            tryInject()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.fillMaxHeight(0.95f)
    ) {
        Column(Modifier.fillMaxSize()) {
            Text(
                "Редактор кода",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (pageHtml == null || !editorReady || injecting) {
                LinearProgressIndicator(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            settings.allowFileAccessFromFileURLs = true
                            settings.allowUniversalAccessFromFileURLs = true
                            settings.mixedContentMode =
                                android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            // Important for absolute CM height
                            setBackgroundColor(0xFF0D1117.toInt())

                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                    Log.d(TAG, "JS ${msg?.messageLevel()}: ${msg?.message()}")
                                    return true
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    Log.d(TAG, "editor page finished $url")
                                    // Fallback if onEditorReady not called within 1.5s
                                    view?.postDelayed({
                                        if (!editorReady) {
                                            Log.w(TAG, "onEditorReady timeout — force ready")
                                            editorReady = true
                                            tryInject()
                                        }
                                    }, 1500)
                                }
                            }

                            addJavascriptInterface(object {
                                @JavascriptInterface
                                fun onEditorReady() {
                                    Log.d(TAG, "onEditorReady from JS")
                                    post {
                                        editorReady = true
                                        status = "Редактор готов · вставляю код…"
                                        tryInject()
                                    }
                                }

                                @JavascriptInterface
                                fun onEditorError(msg: String) {
                                    post { status = "Ошибка редактора: $msg" }
                                }

                                @JavascriptInterface
                                fun onApply(code: String, mode: String) {
                                    webView?.post {
                                        try {
                                            when (mode) {
                                                "css" -> {
                                                    webView.injectCss(code)
                                                    Toast.makeText(context, "CSS применён", Toast.LENGTH_SHORT).show()
                                                }
                                                "javascript" -> {
                                                    webView.evaluateJavascript(code, null)
                                                    Toast.makeText(context, "JS выполнен", Toast.LENGTH_SHORT).show()
                                                }
                                                else -> {
                                                    // Safer apply: replace document via JS instead of loadData
                                                    val b64 = Base64.encodeToString(
                                                        code.toByteArray(Charsets.UTF_8),
                                                        Base64.NO_WRAP
                                                    )
                                                    webView.evaluateJavascript(
                                                        """
                                                        (function(){
                                                          try {
                                                            var html = (function(b64){
                                                              var bin = atob(b64);
                                                              var bytes = new Uint8Array(bin.length);
                                                              for (var i=0;i<bin.length;i++) bytes[i]=bin.charCodeAt(i);
                                                              return new TextDecoder('utf-8').decode(bytes);
                                                            })('$b64');
                                                            document.open();
                                                            document.write(html);
                                                            document.close();
                                                            return 'ok';
                                                          } catch(e) { return 'err:'+e; }
                                                        })();
                                                        """.trimIndent()
                                                    ) { res ->
                                                        Toast.makeText(
                                                            context,
                                                            if (res?.contains("ok") == true) "HTML применён"
                                                            else "Ошибка: $res",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                    onApplied()
                                                }
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }

                                @JavascriptInterface
                                fun onCopy(code: String) {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                        as android.content.ClipboardManager
                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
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
                                        // Chunk AI result if large
                                        val b64 = Base64.encodeToString(
                                            result.toByteArray(Charsets.UTF_8),
                                            Base64.NO_WRAP
                                        )
                                        editorView?.post {
                                            if (b64.length < 400_000) {
                                                editorView?.evaluateJavascript(
                                                    """
                                                    (function(){
                                                      try {
                                                        var bin = atob('$b64');
                                                        var bytes = new Uint8Array(bin.length);
                                                        for (var i=0;i<bin.length;i++) bytes[i]=bin.charCodeAt(i);
                                                        var t = new TextDecoder('utf-8').decode(bytes);
                                                        if (window.onAiResult) window.onAiResult(t);
                                                      } catch(e) {
                                                        if (window.onAiResult) window.onAiResult('Decode error: '+e);
                                                      }
                                                    })();
                                                    """.trimIndent(),
                                                    null
                                                )
                                            } else {
                                                editorView?.evaluateJavascript(
                                                    "window.onAiResult && window.onAiResult(${org.json.JSONObject.quote(result.take(8000))});",
                                                    null
                                                )
                                            }
                                        }
                                    }
                                }
                            }, "AndroidEditorBridge")

                            // Local only — no network needed for CodeMirror
                            loadUrl("file:///android_asset/code_editor.html")
                            editorView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (pageHtml == null) {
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
        val snippet = if (code.length > 8000) code.take(8000) + "\n<!-- truncated -->" else code
        val full =
            "You are an HTML/CSS/JS assistant. Return ONLY the updated code, no markdown fences.\n" +
                "Task: $prompt\n\nCurrent code:\n$snippet"
        val url = "https://text.pollinations.ai/" + URLEncoder.encode(full, "UTF-8")
        val req = Request.Builder().url(url).get().header("User-Agent", "BrowserPlus/0.2").build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return "Ошибка AI HTTP ${resp.code}: ${body.take(200)}"
            body.replace(Regex("^```[a-zA-Z]*\\n?"), "")
                .replace(Regex("```\\s*$"), "")
                .trim()
                .ifBlank { "Пустой ответ AI" }
        }
    } catch (e: Exception) {
        "Ошибка AI: ${e.message}"
    }
}
