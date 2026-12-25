package com.edmsplus.mobile.feature.planner.meetings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.MeetingActionId
import com.edmsplus.mobile.core.domain.MeetingId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.planner.Attendance
import com.edmsplus.mobile.core.domain.planner.Meeting
import com.edmsplus.mobile.core.domain.planner.MeetingRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MeetingDetailUiState(
    val meeting: LoadState<Meeting> = LoadState.Loading,
    val me: UserNo? = null,
    val savingAttendance: Boolean = false,
    val busyActions: Set<MeetingActionId> = emptySet(),
    val acknowledging: Boolean = false,
)

sealed interface MeetingDetailAction {
    data class SetAttendance(val attendance: Attendance) : MeetingDetailAction
    data class SetActionDone(val id: MeetingActionId, val done: Boolean) : MeetingDetailAction
    data object Acknowledge : MeetingDetailAction
    data object Retry : MeetingDetailAction
}

enum class MeetingMessage { AttendanceSaved, ActionCompleted, ActionReopened, MinutesAcknowledged }

sealed interface MeetingDetailEffect {
    data class Message(val message: MeetingMessage) : MeetingDetailEffect
    data class Failed(val error: DataError) : MeetingDetailEffect
}

class MeetingDetailViewModel(
    meetingId: String,
    private val meetings: MeetingRepository,
    session: SessionRepository,
) : ViewModel() {
    private val id = MeetingId(meetingId)
    private val _state = MutableStateFlow(MeetingDetailUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<MeetingDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private var loading: Job? = null

    init {
        viewModelScope.launch {
            session.session.collect { s ->
                _state.update { it.copy(me = (s as? Session.Active)?.user?.userNo) }
            }
        }
        load()
    }

    private fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            meetings.meeting(id).collect { meeting -> _state.update { it.copy(meeting = meeting) } }
        }
    }

    fun onAction(action: MeetingDetailAction) {
        when (action) {
            is MeetingDetailAction.SetAttendance -> setAttendance(action.attendance)
            is MeetingDetailAction.SetActionDone -> setActionDone(action.id, action.done)
            MeetingDetailAction.Acknowledge -> acknowledge()
            MeetingDetailAction.Retry -> {
                _state.update { it.copy(meeting = LoadState.Loading) }
                load()
            }
        }
    }

    private fun current(): Meeting? = (_state.value.meeting as? LoadState.Content)?.value

    private fun setAttendance(attendance: Attendance) {
        val meeting = current() ?: return
        if (_state.value.savingAttendance || meeting.myAttendance == attendance) return
        if (!MeetingRules.canChangeAttendance(meeting.minutes)) return
        _state.update { it.copy(savingAttendance = true) }
        viewModelScope.launch {
            val result = meetings.setAttendance(id, attendance)
            _state.update { it.copy(savingAttendance = false) }
            report(result, MeetingMessage.AttendanceSaved)
        }
    }

    private fun setActionDone(actionId: MeetingActionId, done: Boolean) {
        val action = current()?.actions?.firstOrNull { it.id == actionId } ?: return
        if (actionId in _state.value.busyActions || !MeetingRules.canCompleteAction(action, _state.value.me)) return
        _state.update { it.copy(busyActions = it.busyActions + actionId) }
        viewModelScope.launch {
            val result = meetings.setActionDone(id, actionId, done)
            _state.update { it.copy(busyActions = it.busyActions - actionId) }
            report(result, if (done) MeetingMessage.ActionCompleted else MeetingMessage.ActionReopened)
        }
    }

    private fun acknowledge() {
        val meeting = current() ?: return
        if (_state.value.acknowledging || !MeetingRules.needsAcknowledgement(meeting.minutes)) return
        _state.update { it.copy(acknowledging = true) }
        viewModelScope.launch {
            val result = meetings.acknowledgeMinutes(id)
            _state.update { it.copy(acknowledging = false) }
            report(result, MeetingMessage.MinutesAcknowledged)
        }
    }

    private suspend fun report(result: DataResult<Unit>, message: MeetingMessage) {
        _effects.send(
            when (result) {
                is DataResult.Success -> MeetingDetailEffect.Message(message)
                is DataResult.Failure -> MeetingDetailEffect.Failed(result.error)
            },
        )
    }
}
