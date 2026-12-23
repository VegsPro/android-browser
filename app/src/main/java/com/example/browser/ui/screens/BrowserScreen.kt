package com.example.browser.ui.screens

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.browser.ui.components.EditModeBar
import com.example.browser.ui.components.StylishAddressBar
import com.example.browser.ui.components.StylishBottomBar
import com.example.browser.ui.icons.BrowserIcons
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import com.example.browser.ui.components.HtmlEditorSheet
import com.example.browser.ui.components.NewTabPage
import com.example.browser.ui.components.TabsSheet
import com.example.browser.ui.viewmodel.BrowserViewModel
import com.example.browser.ui.viewmodel.SettingsViewModel
import com.example.browser.ui.viewmodel.TabState
import com.example.browser.web.BrowserWebView
import java.io.BufferedReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    settingsViewModel: SettingsViewModel,
    onOpenSettings: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPrivacy: () -> Unit = {}
) {
    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()
    val isEditMode by viewModel.isEditMode.collectAsState()
    val showTabs by viewModel.showTabs.collectAsState()
    val showMenu by viewModel.showMenu.collectAsState()
    val searchEngine by settingsViewModel.searchEngine.collectAsState()

    val activity = LocalContext.current as? android.app.Activity
    LaunchedEffect(isEditMode) {
        activity?.window?.setSoftInputMode(
            if (isEditMode)
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            else
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }
    val adBlock by settingsViewModel.adBlockEnabled.collectAsState()
    val siteDark by settingsViewModel.siteDarkEnabled.collectAsState()
    val jsEnabled by settingsViewModel.jsEnabled.collectAsState()
    val dntEnabled by settingsViewModel.dntEnabled.collectAsState()
    val privacyShield by settingsViewModel.privacyShield.collectAsState()
    val stripTracking by settingsViewModel.stripTracking.collectAsState()
    val thirdPartyCookies by settingsViewModel.thirdPartyCookies.collectAsState()

    val activeTab = tabs.find { it.id == activeTabId } ?: tabs.first()
    var addressText by remember(activeTabId) { mutableStateOf(activeTab.url.takeIf { it != "about:blank" } ?: "") }
    var isAddressFocused by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<BrowserWebView?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var hosts by remember { mutableStateOf<Set<String>>(emptySet()) }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try {
            val reader = context.assets.open("hosts_blocklist.txt").bufferedReader()
            hosts = reader.useLines { lines ->
                lines.filter { it.isNotBlank() && !it.startsWith("#") }.toSet()
            }
        } catch (_: Exception) {}
    }

    BackHandler(enabled = isEditMode) {
        viewModel.setEditMode(false)
        webViewRef?.disableEditMode()
    }

    Scaffold(
        topBar = {
            Column {
                if (isEditMode) {
                    EditModeBar(
                        onPreview = { /* live already */ },
                        onSave = {
                            webViewRef?.getOuterHtml { html ->
                                // Save logic would go here
                            }
                        },
                        onReset = {
                            webViewRef?.reload()
                            viewModel.updateTab(activeTabId) { it.copy(isEdited = false) }
                        },
                        onExit = {
                            viewModel.setEditMode(false)
                            webViewRef?.disableEditMode()
                        },
                        onOpenEditor = { showEditor = true }
                    )
                } else {
                    TopAppBar(
                        title = {
                            StylishAddressBar(
                                text = addressText,
                                onTextChange = { addressText = it },
                                isFocused = isAddressFocused,
                                onFocusChange = { isAddressFocused = it },
                                isSecure = activeTab.isSecure,
                                isLoading = activeTab.isLoading,
                                isEdited = activeTab.isEdited,
                                onSubmit = {
                                    val url = normalizeUrl(addressText, searchEngine)
                                    viewModel.updateTab(activeTabId) { it.copy(url = url) }
                                    webViewRef?.loadUrlSmart(url)
                                    focusManager.clearFocus()
                                },
                                onCancel = {
                                    addressText = activeTab.url.takeIf { it != "about:blank" } ?: ""
                                    focusManager.clearFocus()
                                },
                                onRefresh = { webViewRef?.reload() },
                                onBookmark = {
                                    viewModel.toggleBookmark(activeTab.url, activeTab.title)
                                },
                                focusRequester = focusRequester
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { viewModel.toggleMenu() }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Меню")
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.toggleTabs() }) {
                                BadgedBox(badge = {
                                    if (tabs.size > 1) {
                                        Badge { Text("${tabs.size}") }
                                    }
                                }) {
                                    Icon(Icons.Default.Tab, contentDescription = "Вкладки")
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
                if (activeTab.isLoading && activeTab.progress < 100) {
                    LinearProgressIndicator(
                        progress = { activeTab.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        bottomBar = {
            androidx.compose.animation.AnimatedVisibility(
                visible = !isEditMode,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut()
            ) {
                StylishBottomBar(
                    canGoBack = activeTab.canGoBack,
                    canGoForward = activeTab.canGoForward,
                    tabCount = tabs.size,
                    onBack = { webViewRef?.goBack() },
                    onForward = { webViewRef?.goForward() },
                    onHome = {
                        viewModel.updateTab(activeTabId) { it.copy(url = "about:blank", title = "Новая вкладка") }
                        addressText = ""
                    },
                    onTabs = { viewModel.toggleTabs() },
                    onMenu = { viewModel.toggleMenu() }
                )
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            // WebView always stays composed so page state is never destroyed
            androidx.compose.runtime.key(activeTabId) {
                WebViewContainer(
                    url = activeTab.url,
                    adBlockEnabled = adBlock,
                    siteDark = siteDark,
                    jsEnabled = jsEnabled,
                    dntEnabled = dntEnabled,
                    privacyShield = privacyShield,
                    stripTracking = stripTracking,
                    thirdPartyCookies = thirdPartyCookies,
                    hosts = hosts,
                    onWebViewCreated = { wv ->
                        webViewRef = wv
                    },
                    onProgress = { p ->
                        viewModel.updateTab(activeTabId) { it.copy(progress = p, isLoading = p < 100) }
                    },
                    onTitle = { t ->
                        viewModel.updateTab(activeTabId) { it.copy(title = t) }
                        val u = viewModel.getActiveTab().url
                        if (u.startsWith("http")) viewModel.addToHistory(u, t)
                    },
                    onUrl = { u ->
                        // Never wipe a real page with blank from transient callbacks
                        if (u.isNotBlank() && u != "about:blank") {
                            viewModel.updateTab(activeTabId) {
                                it.copy(url = u, isSecure = u.startsWith("https"))
                            }
                            if (!isAddressFocused) addressText = u
                        }
                    },
                    onCanNavigate = { back, forward ->
                        viewModel.updateTab(activeTabId) { it.copy(canGoBack = back, canGoForward = forward) }
                    }
                )
            }
            if (activeTab.url == "about:blank" || activeTab.url.isEmpty()) {
                NewTabPage(
                    searchEngine = searchEngine,
                    onSearch = { query ->
                        val url = normalizeUrl(query, searchEngine)
                        viewModel.updateTab(activeTabId) { it.copy(url = url) }
                        addressText = url
                        webViewRef?.loadUrlSmart(url)
                    },
                    onOpenBookmarks = onOpenBookmarks,
                    onOpenHistory = onOpenHistory,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }

    if (showTabs) {
        TabsSheet(
            tabs = tabs,
            activeId = activeTabId,
            onSelect = { viewModel.switchTab(it) },
            onClose = { viewModel.closeTab(it) },
            onNewTab = { viewModel.newTab() },
            onNewPrivate = { viewModel.newTab(incognito = true) },
            onCloseAll = { viewModel.closeAllTabs() },
            onDismiss = { viewModel.toggleTabs() }
        )
    }

    if (showMenu) {
        MenuSheet(
            onDismiss = { viewModel.hideMenu() },
            onNewTab = { viewModel.newTab(); viewModel.hideMenu() },
            onPrivateTab = { viewModel.newTab(incognito = true); viewModel.hideMenu() },
            onBookmarks = { onOpenBookmarks(); viewModel.hideMenu() },
            onHistory = { onOpenHistory(); viewModel.hideMenu() },
            onHtmlEditor = {
                viewModel.setEditMode(true)
                webViewRef?.enableEditMode()
                viewModel.hideMenu()
            },
            onSettings = { onOpenSettings(); viewModel.hideMenu() },
            onFind = { /* TODO find in page */ viewModel.hideMenu() }
        )
    }

    if (showEditor) {
        HtmlEditorSheet(
            webView = webViewRef,
            onDismiss = { showEditor = false },
            onApplied = {
                viewModel.updateTab(activeTabId) { it.copy(isEdited = true) }
            }
        )
    }
}

@Composable
private fun LegacyAddressBar(
    text: String,
    onTextChange: (String) -> Unit,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    isSecure: Boolean,
    isLoading: Boolean,
    isEdited: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    onRefresh: () -> Unit,
    onBookmark: () -> Unit,
    focusRequester: FocusRequester
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = when {
                    isEdited -> Icons.Default.Code
                    isSecure -> Icons.Default.Lock
                    text.startsWith("http") -> Icons.Default.Warning
                    else -> Icons.Default.Search
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChange(it.isFocused) },
                decorationBox = { inner ->
                    if (text.isEmpty()) {
                        Text(
                            "Поиск или URL",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    inner()
                }
            )
            if (isFocused) {
                TextButton(onClick = onCancel) { Text("Отмена") }
                TextButton(onClick = onSubmit) { Text("Перейти") }
            } else {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onBookmark, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.StarBorder, null, Modifier.size(18.dp))
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebViewContainer(
    url: String,
    adBlockEnabled: Boolean,
    siteDark: Boolean,
    jsEnabled: Boolean,
    dntEnabled: Boolean,
    privacyShield: Boolean,
    stripTracking: Boolean,
    thirdPartyCookies: Boolean,
    hosts: Set<String>,
    onWebViewCreated: (BrowserWebView) -> Unit,
    onProgress: (Int) -> Unit,
    onTitle: (String) -> Unit,
    onUrl: (String) -> Unit,
    onCanNavigate: (Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    AndroidView(
        factory = {
            BrowserWebView(context).apply {
                this.adBlockEnabled = adBlockEnabled
                this.siteDarkEnabled = siteDark
                this.jsEnabledFlag = jsEnabled
                this.dntEnabled = dntEnabled
                this.privacyShieldEnabled = privacyShield
                this.stripTrackingParams = stripTracking
                this.applyThirdPartyCookies(thirdPartyCookies)
                this.hostsBlocklist = hosts
                onWebViewCreated(this)
                if (url.isNotBlank() && url != "about:blank") {
                    loadUrlSmart(url)
                }
            }
        },
        update = { wv ->
            wv.adBlockEnabled = adBlockEnabled
            wv.hostsBlocklist = hosts
            wv.siteDarkEnabled = siteDark
            wv.jsEnabledFlag = jsEnabled
            wv.dntEnabled = dntEnabled
            wv.privacyShieldEnabled = privacyShield
            wv.stripTrackingParams = stripTracking
            wv.applyThirdPartyCookies(thirdPartyCookies)
            wv.forceDarkMode(siteDark)
            // Load only if Compose asks for a different http(s) URL than current
            val cur = wv.url ?: ""
            if (url.startsWith("http") && cur != url && !cur.startsWith(url) && !url.startsWith(cur.split('#')[0])) {
                // Avoid reload when already on page (query differences handled lightly)
                if (!cur.startsWith(url.substringBefore('?')) && url != cur) {
                    wv.loadUrl(url)
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )

    // Note: for production, collect StateFlows from WebView in a more robust way
    // using DisposableEffect + snapshotFlow or callbacks.
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuSheet(
    onDismiss: () -> Unit,
    onNewTab: () -> Unit,
    onPrivateTab: () -> Unit,
    onBookmarks: () -> Unit,
    onHistory: () -> Unit,
    onHtmlEditor: () -> Unit,
    onSettings: () -> Unit,
    onFind: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(16.dp)) {
            MenuItem("Новая вкладка", Icons.Default.Add, onNewTab)
            MenuItem("Приватная вкладка", Icons.Default.Lock, onPrivateTab)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            MenuItem("Закладки", Icons.Default.Star, onBookmarks)
            MenuItem("История", Icons.Default.Info, onHistory)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            MenuItem("Редактор HTML", Icons.Default.Code, onHtmlEditor)
            MenuItem("Найти на странице", Icons.Default.Search, onFind)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            MenuItem("Настройки", Icons.Default.MoreVert, onSettings)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun normalizeUrl(input: String, searchEngine: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return "about:blank"
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("about:") || trimmed.startsWith("data:")) {
        return trimmed
    }
    if (trimmed.contains(".") && !trimmed.contains(" ")) {
        return "https://$trimmed"
    }
    val query = java.net.URLEncoder.encode(trimmed, "UTF-8")
    return when (searchEngine) {
        "duckduckgo" -> "https://duckduckgo.com/?q=$query"
        "yandex" -> "https://yandex.ru/search/?text=$query"
        "bing" -> "https://www.bing.com/search?q=$query"
        else -> "https://www.google.com/search?q=$query"
    }
}


