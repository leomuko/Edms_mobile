package com.edmsplus.mobile.feature.planner.meetings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingRepository
import com.edmsplus.mobile.core.domain.planner.MeetingTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MeetingsUiState(
    val time: MeetingTime = MeetingTime.UPCOMING,
    /** Which tab [meetings] belongs to; lags behind [time] while the new tab loads. */
    val shownTime: MeetingTime = MeetingTime.UPCOMING,
    val meetings: LoadState<List<Meeting>> = LoadState.Loading,
)

sealed interface MeetingsAction {
    data class SelectTime(val time: MeetingTime) : MeetingsAction
    data object Retry : MeetingsAction
}

class MeetingsViewModel(private val meetings: MeetingRepository) : ViewModel() {
    private val _state = MutableStateFlow(MeetingsUiState())
    val state = _state.asStateFlow()
    private var loading: Job? = null

    init {
        load()
    }

    fun onAction(action: MeetingsAction) {
        when (action) {
            is MeetingsAction.SelectTime -> if (action.time != _state.value.time) {
                _state.update { it.copy(time = action.time) }
                load()
            }
            MeetingsAction.Retry -> {
                _state.update { it.copy(meetings = LoadState.Loading) }
                load()
            }
        }
    }

    private fun load() {
        loading?.cancel()
        val time = _state.value.time
        loading = viewModelScope.launch {
            meetings.meetings(time).collect { next ->
                _state.update {
                    if (next is LoadState.Loading && it.meetings is LoadState.Content) {
                        it
                    } else {
                        it.copy(meetings = next, shownTime = time)
                    }
                }
            }
        }
    }
}
