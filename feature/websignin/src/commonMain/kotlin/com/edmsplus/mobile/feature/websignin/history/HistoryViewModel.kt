package com.edmsplus.mobile.feature.websignin.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

internal class HistoryViewModel(repository: WebSignInRepository) : ViewModel() {
    private val reload = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<LoadState<List<SignInHistoryEntry>>> = reload
        .flatMapLatest { repository.history() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState.Loading)

    fun retry() = reload.update { it + 1 }
}
