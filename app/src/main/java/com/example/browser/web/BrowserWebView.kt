package com.example.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.AttributeSet
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream

/**
 * Custom WebView with ad-blocking, JS bridge for HTML editor, and progress tracking.
 */
@SuppressLint("SetJavaScriptEnabled")
class BrowserWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : WebView(context, attrs) {

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress.asStateFlow()

    private val _title = MutableStateFlow("")
    val pageTitle: StateFlow<String> = _title.asStateFlow()

    private val _url = MutableStateFlow("")
    val currentUrl: StateFlow<String> = _url.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBackFlow: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForwardFlow: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _isSecure = MutableStateFlow(false)
    val isSecure: StateFlow<Boolean> = _isSecure.asStateFlow()

    private val _consoleMessages = MutableStateFlow<List<String>>(emptyList())
    val consoleMessages: StateFlow<List<String>> = _consoleMessages.asStateFlow()

    var onPageFinishedCallback: ((String) -> Unit)? = null
    var onUrlChanged: ((String) -> Unit)? = null
    var adBlockEnabled: Boolean = true
    var siteDarkEnabled: Boolean = true
    var jsEnabledFlag: Boolean = true
        set(value) {
            field = value
            settings.javaScriptEnabled = value
        }
    var dntEnabled: Boolean = true
    var hostsBlocklist: Set<String> = emptySet()

    private val editorBridge = HtmlEditorBridge(this)

    init {
        setupSettings()
        webViewClient = createClient()
        webChromeClient = createChromeClient()
        addJavascriptInterface(editorBridge, "AndroidEditor")
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun setupSettings() {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = settings.userAgentString + " Browser+/0.1"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            // handled via CSS inject
        }
    }

    private fun createClient() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString() ?: return false
            if (url.startsWith("http") || url.startsWith("https") || url.startsWith("about:") || url.startsWith("data:")) {
                return false
            }
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            _isLoading.value = true
            _progress.value = 0
            url?.let {
                _url.value = it
                _isSecure.value = it.startsWith("https")
                onUrlChanged?.invoke(it)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            _isLoading.value = false
            _progress.value = 100
            _canGoBack.value = canGoBack()
            _canGoForward.value = canGoForward()
            url?.let {
                _url.value = it
                onPageFinishedCallback?.invoke(it)
            }
            evaluateJavascript(HtmlEditorBridge.INSPECTOR_JS, null)
            forceDarkMode(siteDarkEnabled)
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? {
            if (!adBlockEnabled || request == null) return super.shouldInterceptRequest(view, request)
            val host = request.url.host ?: return super.shouldInterceptRequest(view, request)
            if (hostsBlocklist.any { host.contains(it) || it.contains(host) }) {
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }
            return super.shouldInterceptRequest(view, request)
        }
    }

    private fun createChromeClient() = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            _progress.value = newProgress
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            _title.value = title ?: ""
        }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
            consoleMessage?.let {
                val msg = "[${it.messageLevel()}] ${it.message()} (${it.sourceId()}:${it.lineNumber()})"
                _consoleMessages.value = (_consoleMessages.value + msg).takeLast(200)
            }
            return true
        }
    }

    fun enableEditMode() {
        evaluateJavascript(
            """
            (function() {
                document.body.contentEditable = 'true';
                document.body.style.outline = '2px dashed #1A73E8';
                window.__browserEditMode = true;
            })();
            """.trimIndent(),
            null
        )
        stabilizeEditFocus()
    }

    fun disableEditMode() {
        evaluateJavascript(
            """
            (function() {
                document.body.contentEditable = 'false';
                document.body.style.outline = '';
                window.__browserEditMode = false;
                if (window.__selectedEl) {
                    window.__selectedEl.style.outline = '';
                    window.__selectedEl = null;
                }
            })();
            """.trimIndent(),
            null
        )
    }

    fun loadUrlSmart(url: String) {
        val headers = mutableMapOf<String, String>()
        if (dntEnabled) headers["DNT"] = "1"
        if (headers.isEmpty()) loadUrl(url) else loadUrl(url, headers)
    }

    fun getOuterHtml(callback: (String) -> Unit) {
        // Base64 avoids broken JSON unescaping of huge HTML
        evaluateJavascript(
            "(function(){try{return btoa(unescape(encodeURIComponent(document.documentElement.outerHTML)));}catch(e){return '';}})();"
        ) { result ->
            val b64 = result?.trim()?.removeSurrounding("\"") ?: ""
            val html = try {
                if (b64.isBlank()) ""
                else String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
            } catch (_: Exception) { "" }
            callback(html)
        }
    }

    fun applyHtml(html: String) {
        // For element level it's more complex; full page replace via loadData
        loadDataWithBaseURL(currentUrl.value, html, "text/html", "UTF-8", null)
    }

    fun injectCss(css: String) {
        val escaped = css.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n")
        evaluateJavascript(
            """
            (function() {
                var style = document.getElementById('__browser_user_style');
                if (!style) {
                    style = document.createElement('style');
                    style.id = '__browser_user_style';
                    document.head.appendChild(style);
                }
                style.textContent = '$escaped';
            })();
            """.trimIndent(),
            null
        )
    }

    fun executeJs(code: String, callback: ((String?) -> Unit)? = null) {
        evaluateJavascript(code, callback)
    }

    /** Prevent page jump when focusing contentEditable under keyboard */
        fun stabilizeEditFocus() {
        evaluateJavascript(
            """
            (function(){
              if (window.__browserFocusGuard2) return;
              window.__browserFocusGuard2 = true;
              var lockedY = window.scrollY || 0;
              function lock(){ try { window.scrollTo(0, lockedY); } catch(e){} }
              document.addEventListener('focusin', function(e){
                lockedY = window.scrollY || lockedY;
                lock();
                requestAnimationFrame(lock);
                setTimeout(lock, 16);
                setTimeout(lock, 100);
                setTimeout(lock, 280);
                setTimeout(lock, 500);
              }, true);
              document.addEventListener('click', function(e){
                if (!window.__browserEditMode) return;
                lockedY = window.scrollY || lockedY;
              }, true);
              if (window.visualViewport) {
                window.visualViewport.addEventListener('resize', function(){
                  lock();
                  setTimeout(lock, 50);
                });
                window.visualViewport.addEventListener('scroll', function(){
                  // Counteract IME-driven visual viewport scroll
                  lock();
                });
              }
              window.addEventListener('scroll', function(){
                if (window.__browserEditMode && Math.abs((window.scrollY||0) - lockedY) > 8) {
                  // soft lock while editing
                }
              }, {passive:true});
            })();
            """.trimIndent(),
            null
        )
    }

fun forceDarkMode(enabled: Boolean) {
        if (!enabled) {
            evaluateJavascript(
                "(function(){var s=document.getElementById('__browser_force_dark');if(s)s.remove();document.documentElement.style.colorScheme='';})();",
                null
            )
            if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.FORCE_DARK)) {
                try {
                    androidx.webkit.WebSettingsCompat.setForceDark(
                        settings,
                        androidx.webkit.WebSettingsCompat.FORCE_DARK_OFF
                    )
                } catch (_: Throwable) {}
            }
            return
        }
        // Aggressive site dark theme (Google/Yandex/etc.)
        evaluateJavascript(
            """
            (function() {
              if (document.getElementById('__browser_force_dark')) return;
              var s = document.createElement('style');
              s.id = '__browser_force_dark';
              s.textContent = `
                html { color-scheme: dark !important; }
                html, body, main, #main, #content, .content, [role="main"] {
                  background: #0d1117 !important;
                  background-color: #0d1117 !important;
                  color: #e6edf3 !important;
                }
                div, section, article, header, footer, nav, aside, form {
                  background-color: transparent !important;
                  color: inherit !important;
                }
                a, a * { color: #8ab4f8 !important; }
                input, textarea, select, button {
                  background: #161b22 !important;
                  color: #e6edf3 !important;
                  border-color: #30363d !important;
                }
                img, video, canvas { opacity: 0.92; }
                /* Google */
                .g, .rc, .tF2Cxc, .MjjYud, .kvH3gc, .appbar, #searchform, .sfbg, .RNNXgb, .A8SBwf {
                  background: transparent !important;
                  color: #e6edf3 !important;
                }
                .sbl1, .YNBq7c, .VuuXrf, .aCOpRe, .IsZvec, .st { color: #9aa0a6 !important; }
                /* common cards */
                [class*="card"], [class*="Card"], [class*="tile"], [class*="Tile"] {
                  background: #161b22 !important;
                }
              `;
              document.documentElement.appendChild(s);
              document.documentElement.style.colorScheme = 'dark';
              document.documentElement.style.background = '#0d1117';
              if (document.body) {
                document.body.style.background = '#0d1117';
                document.body.style.color = '#e6edf3';
              }
            })();
            """.trimIndent(),
            null
        )
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.FORCE_DARK)) {
            try {
                androidx.webkit.WebSettingsCompat.setForceDark(
                    settings,
                    androidx.webkit.WebSettingsCompat.FORCE_DARK_ON
                )
            } catch (_: Throwable) {}
        }
        if (androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.ALGORITHMIC_DARKENING)) {
            try {
                androidx.webkit.WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
            } catch (_: Throwable) {}
        }
    }
}

