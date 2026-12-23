package com.edmsplus.mobile.feature.settings.signature

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.navigation.CreateSignature
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.SignatureReady
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SignatureViewModel(signatures: SignatureRepository, results: NavResults) : ViewModel() {
    private val _state = MutableStateFlow(SignatureUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<SignatureEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private val reload = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            reload.flatMapLatest { signatures.saved() }.collect { saved -> _state.update { it.copy(saved = saved) } }
        }
        viewModelScope.launch {
            results.of<SignatureReady>().collect { _effects.trySend(SignatureEffect.Updated) }
        }
    }

    fun onAction(action: SignatureAction) {
        when (action) {
            SignatureAction.OpenEditor -> _effects.trySend(SignatureEffect.Navigate(CreateSignature()))
            SignatureAction.Retry -> {
                _state.update { it.copy(saved = LoadState.Loading) }
                reload.update { it + 1 }
            }
        }
    }
}
