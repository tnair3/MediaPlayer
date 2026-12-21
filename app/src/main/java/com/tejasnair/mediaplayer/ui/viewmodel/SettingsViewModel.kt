package com.tejasnair.mediaplayer.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.tejasnair.mediaplayer.data.model.AppColours
import com.tejasnair.mediaplayer.data.model.AppTheme
import com.tejasnair.mediaplayer.data.model.Appearance
import com.tejasnair.mediaplayer.data.model.PlayerColours
import com.tejasnair.mediaplayer.data.repository.SettingsRepository

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    // Null until the saved choices have loaded, so the app never flashes the wrong colours
    val appearance: StateFlow<Appearance?> = repository.appearance
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAppColours(value: AppColours) {
        viewModelScope.launch { repository.setAppColours(value) }
    }

    fun setPlayerColours(value: PlayerColours) {
        viewModelScope.launch { repository.setPlayerColours(value) }
    }

    fun setTheme(value: AppTheme) {
        viewModelScope.launch { repository.setTheme(value) }
    }
}
