package com.example.browser.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.AttributeSet
import android.util.Base64
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayInputStream
import java.net.URI

/**
 * Hardened WebView: ad/tracker blocking, privacy shield injection,
 * no privileged JS bridges on arbitrary pages.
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

    private val _blockedCount = MutableStateFlow(0)
    val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

    var onPageFinishedCallback: ((String) -> Unit)? = null
    var onUrlChanged: ((String) -> Unit)? = null
    var adBlockEnabled: Boolean = true
    var siteDarkEnabled: Boolean = true
    var privacyShieldEnabled: Boolean = true
    var stripTrackingParams: Boolean = true
    var thirdPartyCookies: Boolean = false
    var jsEnabledFlag: Boolean = true
        set(value) {
            field = value
            settings.javaScriptEnabled = value
        }
    var dntEnabled: Boolean = true
    var hostsBlocklist: Set<String> = emptySet()
    var isIncognito: Boolean = false

    private var privacyScript: String? = null

    init {
        setupSettings()
        webViewClient = createClient()
        webChromeClient = createChromeClient()
        // CRITICAL: do NOT addJavascriptInterface for page content.
        // Editor bridge lives only in the isolated editor WebView.
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        try {
            privacyScript = context.assets.open("privacy_shield.js").bufferedReader().use { it.readText() }
        } catch (_: Exception) {}
    }

    private fun setupSettings() {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            // SECURITY: no unsafe file access
            allowFileAccess = false
            allowContentAccess = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
            }
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = settings.userAgentString
                .replace("; wv", "")
                .let { if (!it.contains("Browser+")) "$it Browser+/0.3" else it }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            // Geolocation off by default — user prompt via ChromeClient
            setGeolocationEnabled(false)
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, thirdPartyCookies)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(false)
        }
    }

    fun applyThirdPartyCookies(allow: Boolean) {
        thirdPartyCookies = allow
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, allow)
    }

    private fun createClient() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString() ?: return false
            if (url.startsWith("http") || url.startsWith("https") || url.startsWith("about:") || url.startsWith("data:")) {
                return false
            }
            // Block dangerous schemes
            return true
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            _isLoading.value = true
            _progress.value = 0
            _blockedCount.value = 0
            url?.let {
                val clean = if (stripTrackingParams) stripTracking(it) else it
                _url.value = clean
                _isSecure.value = clean.startsWith("https")
                onUrlChanged?.invoke(clean)
                // Early inject at document start via evaluateJavascript on start is late;
                // use script injection on finished + optional document start via WebViewCompat if available
            }
            injectPrivacyEarly()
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
            injectPrivacyEarly()
            forceDarkMode(siteDarkEnabled)
        }

        override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
        ): WebResourceResponse? {
            if (request == null) return super.shouldInterceptRequest(view, request)
            val host = request.url.host ?: return super.shouldInterceptRequest(view, request)

            if (adBlockEnabled && hostsBlocklist.isNotEmpty()) {
                val blocked = hostsBlocklist.any { rule ->
                    host.equals(rule, true) || host.endsWith(".$rule")
                }
                if (blocked) {
                    _blockedCount.value = _blockedCount.value + 1
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
            }
            return super.shouldInterceptRequest(view, request)
        }
    }

    private fun createChromeClient() = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            _progress.value = newProgress
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            _title.value = title.orEmpty()
        }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
            consoleMessage?.let {
                val msg = "${it.messageLevel()}: ${it.message()}"
                _consoleMessages.value = (_consoleMessages.value + msg).takeLast(100)
            }
            return true
        }

        override fun onGeolocationPermissionsShowPrompt(
            origin: String?,
            callback: android.webkit.GeolocationPermissions.Callback?
        ) {
            // Deny by default — privacy
            callback?.invoke(origin, false, false)
        }

        override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
            // Deny camera/mic by default
            request?.deny()
        }
    }

    private fun injectPrivacyEarly() {
        if (!privacyShieldEnabled) return
        val script = privacyScript ?: return
        val config = """
            window.__bpPrivacyConfig = {
              canvas: true, webgl: true, audio: true, hardware: true,
              screen: true, media: true, webrtc: true, battery: true, referrer: true
            };
        """.trimIndent()
        evaluateJavascript(config + "\n" + script, null)
    }

    fun enableEditMode() {
        evaluateJavascript(
            """
            (function() {
                document.body.contentEditable = 'true';
                document.body.style.outline = '2px dashed #6C9EFF';
                window.__browserEditMode = true;
            })();
            """.trimIndent(),
            null
        )
        // Inject inspector only in edit mode (no native bridge needed for basic highlight)
        evaluateJavascript(HtmlEditorBridge.INSPECTOR_JS, null)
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
                setTimeout(lock, 50);
                setTimeout(lock, 300);
              }, true);
              if (window.visualViewport) {
                window.visualViewport.addEventListener('resize', function(){ lock(); });
              }
            })();
            """.trimIndent(),
            null
        )
    }

    fun getOuterHtml(callback: (String) -> Unit) {
        evaluateJavascript(
            "(function(){try{return btoa(unescape(encodeURIComponent(document.documentElement.outerHTML)));}catch(e){return '';}})();"
        ) { result ->
            val b64 = result?.trim()?.removeSurrounding("\"") ?: ""
            val html = try {
                if (b64.isBlank()) ""
                else String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
            } catch (_: Exception) { "" }
            callback(html)
        }
    }

    fun loadUrlSmart(url: String) {
        val cleaned = if (stripTrackingParams) stripTracking(url) else url
        val headers = mutableMapOf<String, String>()
        if (dntEnabled) headers["DNT"] = "1"
        headers["Sec-GPC"] = "1"
        if (headers.isEmpty()) loadUrl(cleaned) else loadUrl(cleaned, headers)
    }

    fun applyHtml(html: String) {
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

    fun forceDarkMode(enabled: Boolean) {
        if (!enabled) {
            evaluateJavascript(
                "(function(){var s=document.getElementById('__browser_force_dark');if(s)s.remove();})();",
                null
            )
            if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                try {
                    WebSettingsCompat.setForceDark(settings, WebSettingsCompat.FORCE_DARK_OFF)
                } catch (_: Throwable) {}
            }
            return
        }
        evaluateJavascript(
            """
            (function() {
              if (document.getElementById('__browser_force_dark')) return;
              var s = document.createElement('style');
              s.id = '__browser_force_dark';
              s.textContent = 'html{color-scheme:dark!important}html,body{background:#0d1117!important;color:#e6edf3!important}a{color:#8ab4f8!important}';
              document.documentElement.appendChild(s);
            })();
            """.trimIndent(),
            null
        )
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            try {
                WebSettingsCompat.setForceDark(settings, WebSettingsCompat.FORCE_DARK_ON)
            } catch (_: Throwable) {}
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            try {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true)
            } catch (_: Throwable) {}
        }
    }

    /** Clear session data for private mode / privacy center */
    fun clearSiteData() {
        clearCache(true)
        clearFormData()
        clearHistory()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        try {
            WebStorage.getInstance().deleteAllData()
        } catch (_: Exception) {}
    }

    companion object {
        private val TRACKING_PARAMS = setOf(
            "fbclid", "gclid", "gclsrc", "dclid", "gbraid", "wbraid",
            "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
            "mc_cid", "mc_eid", "msclkid", "yclid", "ymclid",
            "_ga", "_gl", "igshid", "si", "feature", "ref_src", "ref_url",
            "spm", "scm", "mkt_tok", "vero_id", "wickedid"
        )

        fun stripTracking(url: String): String {
            return try {
                val uri = URI(url)
                val q = uri.rawQuery ?: return url
                val kept = q.split("&").filter { part ->
                    val key = part.substringBefore("=").lowercase()
                    key.isNotEmpty() && key !in TRACKING_PARAMS
                }
                val newQuery = kept.joinToString("&").ifEmpty { null }
                URI(
                    uri.scheme, uri.authority, uri.path, newQuery, uri.fragment
                ).toString()
            } catch (_: Exception) {
                url
            }
        }
    }
}
