package com.edmsplus.mobile.feature.workflows.detail

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.Workflow

enum class DecisionKind { Approve, Reject, SendBack, Delegate }

/** Why a decision could not be recorded. What the user typed stays in the sheet. */
enum class SubmitFailure { Conflict, Forbidden, Offline, Other }

sealed interface SheetStatus {
    data object Editing : SheetStatus
    data object Submitting : SheetStatus
    data class Failed(val failure: SubmitFailure) : SheetStatus
    data object Done : SheetStatus
    /** Reloaded after a conflict and the user can no longer act: their text is shown so it can be copied. */
    data object Closed : SheetStatus
}

/** An earlier stage the workflow could be sent back to, captured when the sheet opened. */
data class StageOption(val no: Int, val name: String, val actors: String)

/**
 * One decision sheet and everything typed into it. The sheet is pinned to the stage that was current when it
 * opened ([stageNo], [stageName], [sendBackOptions]): the user decides on what they reviewed, even if the live
 * workflow moves on meanwhile.
 */
data class DecisionSheetState(
    val kind: DecisionKind,
    val stageNo: Int,
    val stageName: String = "",
    val sendBackOptions: List<StageOption> = emptyList(),
    val comment: String = "",
    val sendBackTo: Int? = null,
    val delegateTo: UserNo? = null,
    /** Keyed `comment`, `toStage` or `to`, as in the domain's validation. */
    val fieldErrors: Map<String, String> = emptyMap(),
    val status: SheetStatus = SheetStatus.Editing,
) {
    val isBusy: Boolean get() = status is SheetStatus.Submitting

    /** Nothing more can be sent from this sheet. */
    val isFinished: Boolean get() = status is SheetStatus.Done || status is SheetStatus.Closed

    /**
     * True when the live [workflow] is no longer on the pinned stage or no longer waits for the user, so a
     * decision would be answered with Conflict. Not stale once the decision itself was recorded.
     */
    fun isStale(workflow: Workflow?): Boolean =
        !isFinished && (workflow == null || !workflow.viewer.awaitingAction || workflow.currentStage?.no != stageNo)

    /** Pins this sheet to [workflow]'s current stage, keeping the text. A send-back target that is not earlier any more is dropped. */
    fun pinnedTo(workflow: Workflow): DecisionSheetState {
        val stage = workflow.currentStage ?: return this
        val options = workflow.sendBackOptions()
        return copy(
            stageNo = stage.no,
            stageName = stage.name,
            sendBackOptions = options,
            sendBackTo = sendBackTo?.takeIf { target -> options.any { it.no == target } },
            fieldErrors = emptyMap(),
            status = SheetStatus.Editing,
        )
    }
}

internal fun Workflow.sendBackOptions(): List<StageOption> {
    val current = currentStage?.no ?: return emptyList()
    return stages.filter { it.no < current }.map { StageOption(it.no, it.name, it.actors.joinToString { actor -> actor.person.name }) }
}

data class WorkflowDetailUiState(
    val workflow: LoadState<Workflow> = LoadState.Loading,
    val me: UserNo? = null,
    val people: LoadState<List<Person>> = LoadState.Loading,
    val sheet: DecisionSheetState? = null,
    val descriptionExpanded: Boolean = false,
    val historyExpanded: Boolean = false,
)

sealed interface WorkflowDetailAction {
    data object Retry : WorkflowDetailAction
    /** After a conflict: take the latest version and let the user decide again. */
    data object Reload : WorkflowDetailAction
    data object RetryPeople : WorkflowDetailAction
    data class OpenSheet(val kind: DecisionKind) : WorkflowDetailAction
    data object DismissSheet : WorkflowDetailAction
    data class CommentChanged(val text: String) : WorkflowDetailAction
    data class SendBackStageSelected(val stageNo: Int) : WorkflowDetailAction
    data class DelegateSelected(val userNo: UserNo?) : WorkflowDetailAction
    data object Submit : WorkflowDetailAction
    data object ToggleDescription : WorkflowDetailAction
    data object ShowAllHistory : WorkflowDetailAction
}

enum class DetailMessage { Approved, Rejected, SentBack, Delegated, Reloaded }

sealed interface WorkflowDetailEffect {
    data class ShowMessage(val message: DetailMessage) : WorkflowDetailEffect
}

/** The decision the sheet would send. A missing send-back stage becomes 0, which the domain rule rejects. */
fun DecisionSheetState.toDecision(): StageDecision {
    val text = comment.trim()
    return when (kind) {
        DecisionKind.Approve -> StageDecision.Approve(text.ifEmpty { null })
        DecisionKind.Reject -> StageDecision.Reject(text)
        DecisionKind.SendBack -> StageDecision.SendBack(sendBackTo ?: 0, text)
        DecisionKind.Delegate -> StageDecision.Delegate(delegateTo ?: UserNo(0), text.ifEmpty { null })
    }
}
