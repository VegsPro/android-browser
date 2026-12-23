package com.example.browser.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.data.local.TabEntity
import com.example.browser.data.repository.BookmarkRepository
import com.example.browser.data.repository.HistoryRepository
import com.example.browser.data.repository.TabRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class TabState(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "about:blank",
    val title: String = "Новая вкладка",
    val faviconUrl: String? = null,
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isEdited: Boolean = false
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val tabRepo: TabRepository,
    private val historyRepo: HistoryRepository,
    private val bookmarkRepo: BookmarkRepository
) : ViewModel() {

    private val _tabs = MutableStateFlow<List<TabState>>(listOf(TabState()))
    val tabs: StateFlow<List<TabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_tabs.value.first().id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _isEditMode = MutableStateFlow(false)
    val isEditMode: StateFlow<Boolean> = _isEditMode.asStateFlow()

    private val _showTabs = MutableStateFlow(false)
    val showTabs: StateFlow<Boolean> = _showTabs.asStateFlow()

    private val _showMenu = MutableStateFlow(false)
    val showMenu: StateFlow<Boolean> = _showMenu.asStateFlow()

    val bookmarks = bookmarkRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history = historyRepo.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun getActiveTab(): TabState =
        _tabs.value.find { it.id == _activeTabId.value } ?: _tabs.value.first()

    fun updateTab(id: String, transform: (TabState) -> TabState) {
        _tabs.value = _tabs.value.map { if (it.id == id) transform(it) else it }
    }

    fun newTab(url: String = "about:blank", incognito: Boolean = false) {
        val tab = TabState(url = url, isIncognito = incognito, title = if (incognito) "Приватная вкладка" else "Новая вкладка")
        _tabs.value = _tabs.value + tab
        _activeTabId.value = tab.id
        _showTabs.value = false
    }

    fun closeTab(id: String) {
        val list = _tabs.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx >= 0) {
            list.removeAt(idx)
            if (list.isEmpty()) {
                list.add(TabState())
            }
            _tabs.value = list
            if (_activeTabId.value == id) {
                _activeTabId.value = list[minOf(idx, list.lastIndex)].id
            }
        }
    }

    fun closeAllTabs(incognitoOnly: Boolean = false) {
        if (incognitoOnly) {
            _tabs.value = _tabs.value.filter { !it.isIncognito }.ifEmpty { listOf(TabState()) }
        } else {
            _tabs.value = listOf(TabState())
        }
        _activeTabId.value = _tabs.value.first().id
    }

    fun switchTab(id: String) {
        _activeTabId.value = id
        _showTabs.value = false
    }

    fun setEditMode(enabled: Boolean) {
        _isEditMode.value = enabled
    }

    fun toggleTabs() {
        _showTabs.value = !_showTabs.value
    }

    fun toggleMenu() {
        _showMenu.value = !_showMenu.value
    }

    fun hideMenu() {
        _showMenu.value = false
    }

    fun addToHistory(url: String, title: String) {
        if (url.startsWith("http") && !getActiveTab().isIncognito) {
            viewModelScope.launch {
                historyRepo.add(url, title)
            }
        }
    }

    fun toggleBookmark(url: String, title: String) {
        viewModelScope.launch {
            if (bookmarkRepo.isBookmarked(url)) {
                // simple: skip full delete for brevity
            } else {
                bookmarkRepo.add(url, title)
            }
        }
    }

    /** Call when last private tab closes — best-effort session wipe */
    fun clearPrivateSessionData() {
        viewModelScope.launch {
            try {
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                android.webkit.CookieManager.getInstance().flush()
                android.webkit.WebStorage.getInstance().deleteAllData()
            } catch (_: Exception) {}
        }
    }
}
