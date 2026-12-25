package com.edmsplus.mobile.feature.workflows.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.contentOrNull
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.domain.workflows.validate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val KEY_TO = "to"

@OptIn(ExperimentalCoroutinesApi::class)
class WorkflowDetailViewModel(
    private val workflowId: WorkflowId,
    private val workflows: WorkflowRepository,
    private val directory: DirectoryRepository,
    session: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(
        WorkflowDetailUiState(me = (session.session.value as? Session.Active)?.user?.userNo),
    )
    val state: StateFlow<WorkflowDetailUiState> = _state.asStateFlow()

    private val _effects = Channel<WorkflowDetailEffect>(Channel.BUFFERED)
    val effects: Flow<WorkflowDetailEffect> = _effects.receiveAsFlow()

    private val reloads = MutableStateFlow(0)
    private var loadingPeople: Job? = null

    /** Sheets closed with text in them come back with it, until the decision is recorded. */
    private val drafts = mutableMapOf<DecisionKind, DecisionSheetState>()

    init {
        viewModelScope.launch {
            reloads.flatMapLatest { workflows.workflow(workflowId) }.collect { result ->
                // Keep what is on screen while a reload is in flight.
                _state.update { current ->
                    if (result == LoadState.Loading && current.workflow is LoadState.Content) current else current.copy(workflow = result)
                }
            }
        }
        loadPeople()
    }

    private fun loadPeople() {
        loadingPeople?.cancel()
        _state.update { it.copy(people = LoadState.Loading) }
        loadingPeople = viewModelScope.launch {
            directory.people().collect { result -> _state.update { it.copy(people = it.people.updatedWith(result)) } }
        }
    }

    fun onAction(action: WorkflowDetailAction) {
        when (action) {
            WorkflowDetailAction.Retry -> {
                _state.update { it.copy(workflow = LoadState.Loading) }
                reloads.update { it + 1 }
            }
            WorkflowDetailAction.Reload -> reload()
            WorkflowDetailAction.RetryPeople -> loadPeople()
            is WorkflowDetailAction.OpenSheet -> openSheet(action.kind)
            WorkflowDetailAction.DismissSheet -> dismissSheet()
            is WorkflowDetailAction.CommentChanged -> editSheet { it.copy(comment = action.text) }
            is WorkflowDetailAction.SendBackStageSelected -> editSheet { it.copy(sendBackTo = action.stageNo) }
            is WorkflowDetailAction.DelegateSelected -> editSheet { it.copy(delegateTo = action.userNo) }
            WorkflowDetailAction.Submit -> submit()
            WorkflowDetailAction.ToggleDescription -> _state.update { it.copy(descriptionExpanded = !it.descriptionExpanded) }
            WorkflowDetailAction.ShowAllHistory -> _state.update { it.copy(historyExpanded = true) }
        }
    }

    private fun openSheet(kind: DecisionKind) {
        _state.update { current ->
            val workflow = current.workflow.contentOrNull()
            val stage = workflow?.currentStage ?: return@update current
            // A draft reopened later is pinned to the stage that is current now, not the one it was written on.
            val sheet = drafts[kind]?.pinnedTo(workflow)
                ?: DecisionSheetState(kind, stage.no, stage.name, workflow.sendBackOptions())
            current.copy(sheet = sheet)
        }
    }

    private fun dismissSheet() {
        val sheet = _state.value.sheet ?: return
        // A request in flight finishes and reports through the sheet, so closing is refused until then.
        if (sheet.isBusy) return
        if (!sheet.isFinished) drafts[sheet.kind] = sheet.copy(status = SheetStatus.Editing, fieldErrors = emptyMap())
        _state.update { it.copy(sheet = null) }
    }

    /** Edits are ignored while sending or after the decision was recorded. Errors are rechecked live once shown. */
    private fun editSheet(change: (DecisionSheetState) -> DecisionSheetState) {
        _state.update { current ->
            val sheet = current.sheet ?: return@update current
            if (sheet.isBusy || sheet.isFinished) return@update current
            val edited = change(sheet).let { if (it.status is SheetStatus.Failed) it.copy(status = SheetStatus.Editing) else it }
            val recheck = sheet.fieldErrors.isNotEmpty()
            current.copy(sheet = if (recheck) edited.copy(fieldErrors = errorsFor(edited, current.me)) else edited)
        }
    }

    /** Messages are empty on purpose: the screen words each error from its own string resources, by key. */
    private fun errorsFor(sheet: DecisionSheetState, me: UserNo?): Map<String, String> {
        val errors = sheet.toDecision().validate(sheet.stageNo, me ?: UserNo(-1)).mapValues { "" }.toMutableMap()
        if (sheet.kind == DecisionKind.Delegate && sheet.delegateTo == null) errors[KEY_TO] = ""
        return errors
    }

    private fun submit() {
        val current = _state.value
        val sheet = current.sheet ?: return
        // Guard here, not in the button: a second tap before the first request answers must do nothing.
        if (sheet.isBusy || sheet.isFinished) return
        val errors = errorsFor(sheet, current.me)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(sheet = sheet.copy(fieldErrors = errors, status = SheetStatus.Editing)) }
            return
        }
        val decision = sheet.toDecision()
        _state.update { it.copy(sheet = sheet.copy(fieldErrors = emptyMap(), status = SheetStatus.Submitting)) }
        viewModelScope.launch {
            when (val result = // The pinned stage goes out, never the live one: if it moved on, the repository answers Conflict.
            workflows.act(workflowId, sheet.stageNo, decision)) {
                is DataResult.Success -> {
                    drafts.remove(sheet.kind)
                    setStatus(SheetStatus.Done)
                    _effects.send(WorkflowDetailEffect.ShowMessage(sheet.kind.message()))
                }
                is DataResult.Failure -> onFailure(result.error)
            }
        }
    }

    private fun onFailure(error: DataError) {
        when (error) {
            is DataError.Validation -> {
                val known = error.fields.filterKeys { it == "comment" || it == "toStage" || it == KEY_TO }
                if (known.isEmpty()) setStatus(SheetStatus.Failed(SubmitFailure.Other))
                else _state.update { it.copy(sheet = it.sheet?.copy(fieldErrors = known, status = SheetStatus.Editing)) }
            }
            DataError.Conflict -> setStatus(SheetStatus.Failed(SubmitFailure.Conflict))
            DataError.Forbidden -> setStatus(SheetStatus.Failed(SubmitFailure.Forbidden))
            DataError.Offline -> setStatus(SheetStatus.Failed(SubmitFailure.Offline))
            DataError.NotFound, DataError.Unauthorized, is DataError.Unknown -> setStatus(SheetStatus.Failed(SubmitFailure.Other))
        }
    }

    private fun setStatus(status: SheetStatus) = _state.update { it.copy(sheet = it.sheet?.copy(status = status)) }

    /**
     * The detail already follows the store, so the newer version is on screen once the conflict is reported.
     * If the user can still act, the sheet is pinned to the new current stage and keeps their text. Otherwise it stays
     * open, says they can no longer act and shows what they typed.
     */
    private fun reload() {
        reloads.update { it + 1 }
        _state.update { current ->
            val sheet = current.sheet
            val workflow = current.workflow.contentOrNull()
            when {
                sheet == null -> current
                workflow != null && workflow.viewer.awaitingAction && workflow.currentStage != null ->
                    current.copy(sheet = sheet.pinnedTo(workflow))
                else -> {
                    drafts.remove(sheet.kind)
                    current.copy(sheet = sheet.copy(fieldErrors = emptyMap(), status = SheetStatus.Closed))
                }
            }
        }
        viewModelScope.launch { _effects.send(WorkflowDetailEffect.ShowMessage(DetailMessage.Reloaded)) }
    }
}

private fun DecisionKind.message(): DetailMessage = when (this) {
    DecisionKind.Approve -> DetailMessage.Approved
    DecisionKind.Reject -> DetailMessage.Rejected
    DecisionKind.SendBack -> DetailMessage.SentBack
    DecisionKind.Delegate -> DetailMessage.Delegated
}
