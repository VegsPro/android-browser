package com.example.browser.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.browser.ui.screens.BookmarksScreen
import com.example.browser.ui.screens.BrowserScreen
import com.example.browser.ui.screens.HistoryScreen
import com.example.browser.ui.screens.SettingsScreen
import com.example.browser.ui.screens.PrivacyCenterScreen
import com.example.browser.ui.viewmodel.BrowserViewModel
import com.example.browser.ui.viewmodel.SettingsViewModel

/**
 * Browser stays composed under overlays so WebView/page state is never destroyed
 * when opening Settings / Bookmarks / History.
 */
@Composable
fun BrowserAppNav() {
    val browserVm: BrowserViewModel = hiltViewModel()
    val settingsVm: SettingsViewModel = hiltViewModel()
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = overlay != null) { overlay = null }

    Box(Modifier.fillMaxSize()) {
        BrowserScreen(
            viewModel = browserVm,
            settingsViewModel = settingsVm,
            onOpenSettings = { overlay = "settings" },
            onOpenPrivacy = { overlay = "privacy" },
            onOpenBookmarks = { overlay = "bookmarks" },
            onOpenHistory = { overlay = "history" }
        )

        AnimatedContent(
            targetState = overlay,
            transitionSpec = {
                (slideInHorizontally { it } + fadeIn()) togetherWith
                    (slideOutHorizontally { it } + fadeOut())
            },
            label = "overlay"
        ) { target ->
            when (target) {
                "settings" -> SettingsScreen(
                    viewModel = settingsVm,
                    onBack = { overlay = null },
                    onOpenPrivacy = { overlay = "privacy" }
                )
                "privacy" -> PrivacyCenterScreen(
                    viewModel = settingsVm,
                    blockedThisSession = 0,
                    onClearData = {
                        // Best-effort: CookieManager + WebStorage (WebView instances clear on next load)
                        android.webkit.CookieManager.getInstance().removeAllCookies(null)
                        android.webkit.CookieManager.getInstance().flush()
                        try { android.webkit.WebStorage.getInstance().deleteAllData() } catch (_: Exception) {}
                    },
                    onBack = { overlay = null }
                )
                "bookmarks" -> BookmarksScreen(
                    viewModel = browserVm,
                    onBack = { overlay = null },
                    onOpenUrl = { url ->
                        browserVm.newTab(url)
                        overlay = null
                    }
                )
                "history" -> HistoryScreen(
                    viewModel = browserVm,
                    onBack = { overlay = null },
                    onOpenUrl = { url ->
                        browserVm.newTab(url)
                        overlay = null
                    }
                )
                else -> {}
            }
        }
    }
}
