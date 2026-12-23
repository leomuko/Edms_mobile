package com.edmsplus.mobile.feature.settings.more

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.profile.ProfileRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.platform.AppInfo
import com.edmsplus.mobile.core.platform.OpenUrlResult
import com.edmsplus.mobile.core.platform.UrlOpener
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Web addresses behind "Help" and "Open EDMS+ on the web". ASSUMPTION(api): the real addresses come with the backend. */
internal const val HELP_URL = "https://help.edmsplus.example.com"
internal const val WEB_URL = "https://app.edmsplus.example.com"

class MoreViewModel(
    private val session: SessionRepository,
    profile: ProfileRepository,
    preferences: PreferencesRepository,
    webSignIn: WebSignInRepository,
    appInfo: AppInfo,
    private val urlOpener: UrlOpener,
) : ViewModel() {
    private val _state = MutableStateFlow(MoreUiState(versionName = appInfo.versionName, isDemo = appInfo.isDemo))
    val state = _state.asStateFlow()
    private val _effects = Channel<MoreEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            session.session.collect { s ->
                if (s is Session.Active) {
                    _state.update {
                        it.copy(
                            workspaceName = s.workspace.name,
                            // Until the profile loads, the signed-in person is enough for the card.
                            name = it.name.ifEmpty { s.user.name },
                            jobTitle = it.jobTitle.ifEmpty { s.user.jobTitle },
                            avatarKey = it.avatarKey.ifEmpty { s.user.avatarSeed.toString() },
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            profile.profile().collect { result ->
                if (result is LoadState.Content) {
                    val profile = result.value
                    _state.update {
                        it.copy(name = profile.name, jobTitle = profile.jobTitle, avatarKey = profile.avatarSeed.toString())
                    }
                }
            }
        }
        viewModelScope.launch {
            webSignIn.status().collect { result ->
                if (result is LoadState.Content) _state.update { it.copy(webSignInOn = result.value.enabled) }
            }
        }
        viewModelScope.launch {
            preferences.appPreferences.collect { prefs -> _state.update { it.copy(appLockOn = prefs.biometricLock) } }
        }
    }

    fun onAction(action: MoreAction) {
        when (action) {
            is MoreAction.Open -> _effects.trySend(MoreEffect.Navigate(action.key))
            MoreAction.OpenHelp -> open(HELP_URL)
            MoreAction.OpenWeb -> open(WEB_URL)
            MoreAction.AskSignOut -> _state.update { it.copy(confirmingSignOut = true) }
            MoreAction.CancelSignOut -> _state.update { it.copy(confirmingSignOut = false) }
            MoreAction.ConfirmSignOut -> {
                _state.update { it.copy(confirmingSignOut = false) }
                viewModelScope.launch { session.signOut() }
            }
        }
    }

    private fun open(url: String) {
        if (urlOpener.open(url) != OpenUrlResult.Opened) _effects.trySend(MoreEffect.NoBrowser)
    }
}
