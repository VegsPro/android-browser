package com.example.browser.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository
) : ViewModel() {

    val themeMode: StateFlow<String> = repo.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    val dynamicColor: StateFlow<Boolean> = repo.dynamicColor
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val searchEngine: StateFlow<String> = repo.searchEngine
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "google")

    val adBlockEnabled: StateFlow<Boolean> = repo.adBlockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val jsEnabled: StateFlow<Boolean> = repo.jsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val dntEnabled: StateFlow<Boolean> = repo.dntEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val siteDarkEnabled: StateFlow<Boolean> = repo.siteDarkEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val extAdBlock: StateFlow<Boolean> = repo.extAdBlock
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val extDnt: StateFlow<Boolean> = repo.extDnt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val privacyShield: StateFlow<Boolean> = repo.privacyShield
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val stripTracking: StateFlow<Boolean> = repo.stripTracking
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val thirdPartyCookies: StateFlow<Boolean> = repo.thirdPartyCookies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val webrtcProtect: StateFlow<Boolean> = repo.webrtcProtect
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setThemeMode(mode: String) = viewModelScope.launch { repo.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repo.setDynamicColor(enabled) }
    fun setSearchEngine(engine: String) = viewModelScope.launch { repo.setSearchEngine(engine) }
    fun setAdBlock(enabled: Boolean) = viewModelScope.launch { repo.setAdBlock(enabled) }
    fun setJsEnabled(enabled: Boolean) = viewModelScope.launch { repo.setJsEnabled(enabled) }
    fun setDnt(enabled: Boolean) = viewModelScope.launch { repo.setDnt(enabled) }
    fun setSiteDark(enabled: Boolean) = viewModelScope.launch { repo.setSiteDark(enabled) }
    fun setExtAdBlock(enabled: Boolean) = viewModelScope.launch { repo.setExtAdBlock(enabled) }
    fun setExtDnt(enabled: Boolean) = viewModelScope.launch { repo.setExtDnt(enabled) }
    fun setPrivacyShield(enabled: Boolean) = viewModelScope.launch { repo.setPrivacyShield(enabled) }
    fun setStripTracking(enabled: Boolean) = viewModelScope.launch { repo.setStripTracking(enabled) }
    fun setThirdPartyCookies(enabled: Boolean) = viewModelScope.launch { repo.setThirdPartyCookies(enabled) }
    fun setWebrtcProtect(enabled: Boolean) = viewModelScope.launch { repo.setWebrtcProtect(enabled) }
}
