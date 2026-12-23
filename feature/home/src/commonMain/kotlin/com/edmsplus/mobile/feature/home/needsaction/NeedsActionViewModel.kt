package com.edmsplus.mobile.feature.home.needsaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.domain.home.HomeRepository
import com.edmsplus.mobile.core.ui.toNavKey
import com.edmsplus.mobile.feature.home.common.replacedBy
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

/** The full list behind Home's "See all". Changing the type filter keeps the old list until the new one arrives. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class NeedsActionViewModel(
    home: HomeRepository,
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZoneContext.System.currentTimeZone() },
) : ViewModel() {
    private val _state = MutableStateFlow(NeedsActionUiState(now = clock.now(), zone = timeZone()))
    val state: StateFlow<NeedsActionUiState> = _state.asStateFlow()

    private val _effects = Channel<NeedsActionEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val retryKey = MutableStateFlow(0)

    init {
        combine(_state.map { it.kind }.distinctUntilChanged(), retryKey) { kind, _ -> kind }
            .flatMapLatest { kind -> home.needsAction(kind) }
            .onEach { loaded -> _state.update { it.copy(list = it.list.replacedBy(loaded)) } }
            .launchIn(viewModelScope)
    }

    fun onAction(action: NeedsActionAction) {
        when (action) {
            is NeedsActionAction.SelectKind -> _state.update { it.copy(kind = action.kind) }
            is NeedsActionAction.Open -> _effects.trySend(NeedsActionEffect.Open(action.item.target.toNavKey()))
            NeedsActionAction.Retry -> retryKey.update { it + 1 }
            NeedsActionAction.Tick -> _state.update { it.copy(now = clock.now(), zone = timeZone()) }
            NeedsActionAction.Back -> _effects.trySend(NeedsActionEffect.Back)
        }
    }
}
