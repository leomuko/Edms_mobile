package com.edmsplus.mobile.core.domain.workflows

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Attachment
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

enum class WorkflowType { APPROVAL, ESIGN }

/** Values follow the API where documented. `OVERDUE` is derived: an open workflow past its due time. */
enum class WorkflowStatus {
    DRAFT, PENDING, IN_PROGRESS, SENT_BACK, OVERDUE, COMPLETED, REJECTED, CANCELLED;

    val isOpen: Boolean get() = this == PENDING || this == IN_PROGRESS || this == SENT_BACK || this == OVERDUE
}

enum class WorkflowPriority { LOW, MEDIUM, HIGH }

enum class CompletionRule { ANY, ALL }

enum class StageState { UPCOMING, ACTIVE, COMPLETED, REJECTED }

enum class ActorDecision { PENDING, APPROVED, REJECTED, SENT_BACK, DELEGATED, SIGNED }

data class StageActor(
    val person: Person,
    val decision: ActorDecision,
    val decidedAt: Instant?,
    val comment: String?,
)

data class WorkflowStage(
    /** Starts at 1. */
    val no: Int,
    val name: String,
    val slaHours: Int,
    val completionRule: CompletionRule,
    val state: StageState,
    val actors: List<StageActor>,
    val startedAt: Instant?,
)

data class WorkflowAttachment(
    val file: Attachment,
    val needsSignature: Boolean,
    val signed: Boolean,
)

enum class WorkflowEventKind { CREATED, SUBMITTED, APPROVED, REJECTED, SENT_BACK, DELEGATED, SIGNED, COMMENTED, COMPLETED, CANCELLED }

data class WorkflowEvent(
    val id: String,
    val at: Instant,
    val actor: Person,
    val kind: WorkflowEventKind,
    val text: String,
)

/** What the signed-in user is to this workflow. */
data class WorkflowViewer(
    /** It is the user's turn: show the action bar and the "needed" banner. */
    val awaitingAction: Boolean,
    val isOwner: Boolean,
    /** The user already acted on an earlier stage. */
    val hasActed: Boolean,
)

data class Workflow(
    val id: WorkflowId,
    val reference: String,
    val title: String,
    val type: WorkflowType,
    val status: WorkflowStatus,
    val priority: WorkflowPriority,
    val department: String,
    val owner: Person,
    val createdAt: Instant,
    val dueAt: Instant?,
    val description: String,
    val stages: List<WorkflowStage>,
    val attachments: List<WorkflowAttachment>,
    /** Newest first. */
    val events: List<WorkflowEvent>,
    val viewer: WorkflowViewer,
) {
    /** The stage being worked on, null when finished or not started. */
    val currentStage: WorkflowStage? get() = stages.firstOrNull { it.state == StageState.ACTIVE }

    val documentsNeedingMySignature: List<WorkflowAttachment>
        get() = if (viewer.awaitingAction) attachments.filter { it.needsSignature && !it.signed } else emptyList()
}

enum class WorkflowScope { MY_ACTION, PASSED_THROUGH_ME, SENT_BACK, COMPLETED, CREATED_BY_ME, ALL_INVOLVED }

/** Filter sheet. Empty sets mean "any". */
data class WorkflowFilter(
    val statuses: Set<WorkflowStatus> = emptySet(),
    val priorities: Set<WorkflowPriority> = emptySet(),
    val types: Set<WorkflowType> = emptySet(),
    val departments: Set<String> = emptySet(),
) {
    val activeCount: Int
        get() = listOf(statuses, priorities, types, departments).count { it.isNotEmpty() }
}

/** [counts] are per scope for the chips, ignoring [WorkflowFilter] and the search query. */
data class WorkflowList(val items: List<Workflow>, val counts: Map<WorkflowScope, Int>)

data class SignaturePlacement(
    /** Starts at 1. */
    val page: Int,
    /** Fractions 0..1 of the page, origin top-left. */
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val isValid: Boolean
        get() = page >= 1 && x in 0f..1f && y in 0f..1f && width > 0f && height > 0f && width <= 1f && height <= 1f &&
            x + width <= 1.0001f && y + height <= 1.0001f
}

data class SignatureOptions(val includeName: Boolean = true, val includeDate: Boolean = true)

/** The decision on the user's stage (API: `POST /workflows/{id}/stages/{no}/action`). */
sealed interface StageDecision {
    val comment: String?

    data class Approve(override val comment: String? = null) : StageDecision

    /** The API makes the comment optional; the app requires it. ASSUMPTION(product). */
    data class Reject(override val comment: String) : StageDecision

    /** [toStage] must be at least 1 and lower than the current stage; the comment is required. */
    data class SendBack(val toStage: Int, override val comment: String) : StageDecision

    data class Delegate(val to: UserNo, override val comment: String? = null) : StageDecision
}

/** Field errors for [decision], keyed `comment`, `toStage` or `to`. Empty means valid. Used by the repository too. */
fun StageDecision.validate(currentStageNo: Int, me: UserNo): Map<String, String> = buildMap {
    when (val d = this@validate) {
        is StageDecision.Approve -> Unit
        is StageDecision.Reject -> if (d.comment.isBlank()) put("comment", "Say why you are rejecting")
        is StageDecision.SendBack -> {
            if (d.toStage < 1 || d.toStage >= currentStageNo) put("toStage", "Choose an earlier stage")
            if (d.comment.isBlank()) put("comment", "Explain what needs to change")
        }
        is StageDecision.Delegate -> if (d.to == me) put("to", "You can't delegate to yourself")
    }
}

/** The API's SEND_BACK is not available on the first stage. */
fun Workflow.canSendBack(): Boolean = (currentStage?.no ?: 1) > 1

interface WorkflowRepository {
    /** Scope semantics are listed in docs/domain-api.md. [query] matches title, reference and department. */
    fun workflows(
        scope: WorkflowScope,
        query: String = "",
        filter: WorkflowFilter = WorkflowFilter(),
    ): Flow<LoadState<WorkflowList>>

    fun workflow(id: WorkflowId): Flow<LoadState<Workflow>>

    /**
     * Acts on the user's turn. Failures: `Validation` (see [validate]), `Forbidden` when it is not the
     * user's turn, `Conflict` when the workflow changed meanwhile (the seeded Conflict workflow does this
     * once, then reflects the other approver's decision).
     */
    suspend fun act(id: WorkflowId, stageNo: Int, decision: StageDecision): DataResult<Workflow>

    /**
     * Signs one document with the saved signature, or with [oneTimeSignature] when it is given (the user chose
     * "Use once"; nothing is saved and no saved signature is needed). ASSUMPTION(api): the real API accepts
     * a signature image with the sign call. Fails with `Validation(signature)` when there is no usable
     * signature (none saved and none given, or a drawing with no strokes) and `Validation(placement)` for a
     * bad [placement]. When the last document the user must sign is signed,
     * the user's stage is approved automatically (the API treats signing and approving as separate calls;
     * the app presents them as one). ASSUMPTION(api).
     */
    suspend fun signDocument(
        id: WorkflowId,
        fileId: FileId,
        placement: SignaturePlacement,
        options: SignatureOptions = SignatureOptions(),
        oneTimeSignature: SignatureArtwork? = null,
    ): DataResult<Workflow>
}
