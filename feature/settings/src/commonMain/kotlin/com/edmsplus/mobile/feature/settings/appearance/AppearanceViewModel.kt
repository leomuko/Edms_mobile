package com.edmsplus.mobile.feature.settings.appearance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppearanceViewModel(private val preferences: PreferencesRepository) : ViewModel() {
    private val _state = MutableStateFlow(AppearanceUiState(preferences.appPreferences.value.theme))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.appPreferences.collect { prefs -> _state.update { it.copy(theme = prefs.theme) } }
        }
    }

    /** The shell reads the same preference, so the whole app changes the moment this is stored. */
    fun onAction(action: AppearanceAction) {
        when (action) {
            is AppearanceAction.Select -> {
                if (action.theme == _state.value.theme) return
                // Show the choice at once; the stored value follows and re-confirms it.
                _state.update { it.copy(theme = action.theme) }
                viewModelScope.launch { preferences.setTheme(action.theme) }
            }
        }
    }
}
