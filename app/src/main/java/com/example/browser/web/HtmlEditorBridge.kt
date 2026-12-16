package com.example.browser.web

import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject

/**
 * JS bridge for interactive HTML/CSS/JS editing, element inspection and live preview.
 * Provides Chrome DevTools-like functionality via evaluateJavascript + contentEditable.
 */
class HtmlEditorBridge(private val webView: WebView) {

    companion object {
        val INSPECTOR_JS = """
            (function() {
                if (window.__browserInspectorInstalled) return;
                window.__browserInspectorInstalled = true;
                window.__selectedEl = null;
                window.__editHistory = [];
                window.__editHistoryIndex = -1;

                function highlight(el) {
                    if (window.__selectedEl) {
                        window.__selectedEl.style.outline = '';
                    }
                    window.__selectedEl = el;
                    if (el) {
                        el.style.outline = '2px solid #FF5722';
                        el.style.outlineOffset = '2px';
                    }
                }

                document.addEventListener('contextmenu', function(e) {
                    if (!window.__browserEditMode) return;
                    e.preventDefault();
                    var el = e.target;
                    highlight(el);
                    var info = {
                        tag: el.tagName.toLowerCase(),
                        id: el.id || '',
                        className: el.className || '',
                        outerHTML: el.outerHTML.substring(0, 2000),
                        computedStyle: window.getComputedStyle(el).cssText.substring(0, 1500)
                    };
                    if (window.AndroidEditor && AndroidEditor.onElementSelected) {
                        AndroidEditor.onElementSelected(JSON.stringify(info));
                    }
                }, true);

                document.addEventListener('click', function(e) {
                    if (!window.__browserEditMode) return;
                    if (e.ctrlKey || e.metaKey) {
                        e.preventDefault();
                        e.stopPropagation();
                        highlight(e.target);
                    }
                }, true);

                window.__pushHistory = function() {
                    var snapshot = document.documentElement.outerHTML;
                    window.__editHistory = window.__editHistory.slice(0, window.__editHistoryIndex + 1);
                    window.__editHistory.push(snapshot);
                    window.__editHistoryIndex = window.__editHistory.length - 1;
                    if (window.__editHistory.length > 50) {
                        window.__editHistory.shift();
                        window.__editHistoryIndex--;
                    }
                };

                window.__undo = function() {
                    if (window.__editHistoryIndex > 0) {
                        window.__editHistoryIndex--;
                        document.open();
                        document.write(window.__editHistory[window.__editHistoryIndex]);
                        document.close();
                    }
                };

                window.__redo = function() {
                    if (window.__editHistoryIndex < window.__editHistory.length - 1) {
                        window.__editHistoryIndex++;
                        document.open();
                        document.write(window.__editHistory[window.__editHistoryIndex]);
                        document.close();
                    }
                };

                console.log('[Browser+] Inspector installed');
            })();
        """.trimIndent()
    }

    @JavascriptInterface
    fun onElementSelected(json: String) {
        // Handled via WebView evaluate + Compose state if needed
        // For now log / store
        android.util.Log.d("HtmlEditor", "Selected: $json")
    }

    @JavascriptInterface
    fun log(message: String) {
        android.util.Log.d("HtmlEditor", message)
    }

    fun selectElementHtml(callback: (String) -> Unit) {
        webView.evaluateJavascript(
            """
            (function() {
                if (window.__selectedEl) return window.__selectedEl.outerHTML;
                return document.body.outerHTML.substring(0, 5000);
            })();
            """.trimIndent()
        ) { result ->
            callback(result?.removeSurrounding("\"")?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: "")
        }
    }

    fun replaceSelectedHtml(newHtml: String) {
        val escaped = JSONObject.quote(newHtml)
        webView.evaluateJavascript(
            """
            (function() {
                if (window.__selectedEl) {
                    window.__pushHistory && window.__pushHistory();
                    window.__selectedEl.outerHTML = $escaped;
                    window.__selectedEl = null;
                }
            })();
            """.trimIndent(),
            null
        )
    }

    fun getComputedStyles(callback: (String) -> Unit) {
        webView.evaluateJavascript(
            """
            (function() {
                if (!window.__selectedEl) return '';
                return window.getComputedStyle(window.__selectedEl).cssText;
            })();
            """.trimIndent()
        ) { callback(it?.removeSurrounding("\"") ?: "") }
    }

    fun deleteSelected() {
        webView.evaluateJavascript(
            """
            (function() {
                if (window.__selectedEl) {
                    window.__pushHistory && window.__pushHistory();
                    window.__selectedEl.remove();
                    window.__selectedEl = null;
                }
            })();
            """.trimIndent(),
            null
        )
    }

    fun hideSelected() {
        webView.evaluateJavascript(
            """
            (function() {
                if (window.__selectedEl) {
                    window.__pushHistory && window.__pushHistory();
                    window.__selectedEl.style.display = 'none';
                }
            })();
            """.trimIndent(),
            null
        )
    }
}
