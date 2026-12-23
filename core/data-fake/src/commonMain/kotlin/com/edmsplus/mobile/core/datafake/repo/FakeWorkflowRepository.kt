package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.applyDecision
import com.edmsplus.mobile.core.datafake.store.derive
import com.edmsplus.mobile.core.datafake.store.isInvolved
import com.edmsplus.mobile.core.datafake.store.person
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.ItemTarget
import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.workflows.SignatureOptions
import com.edmsplus.mobile.core.domain.workflows.SignaturePlacement
import com.edmsplus.mobile.core.domain.workflows.StageDecision
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowEvent
import com.edmsplus.mobile.core.domain.workflows.WorkflowEventKind
import com.edmsplus.mobile.core.domain.workflows.WorkflowFilter
import com.edmsplus.mobile.core.domain.workflows.WorkflowList
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.domain.workflows.WorkflowScope
import com.edmsplus.mobile.core.domain.workflows.WorkflowStatus
import com.edmsplus.mobile.core.domain.workflows.WorkflowType
import com.edmsplus.mobile.core.domain.workflows.validate
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

internal class FakeWorkflowRepository(private val store: FakeStore) : WorkflowRepository {
    override fun workflows(scope: WorkflowScope, query: String, filter: WorkflowFilter): Flow<LoadState<WorkflowList>> {
        val emptyCounts = WorkflowScope.entries.associateWith { 0 }
        return store.observe(empty = WorkflowList(emptyList(), emptyCounts)) { w ->
            val me = w.me?.userNo ?: return@observe WorkflowList(emptyList(), emptyCounts)
            val now = store.now()
            val all = w.ws.workflows.map { it.derive(now, me) }
            val counts = WorkflowScope.entries.associateWith { s -> all.count { inScope(it, s, me) } }
            val q = query.trim()
            val items = all.filter { inScope(it, scope, me) }
                .filter { q.isEmpty() || it.title.contains(q, true) || it.reference.contains(q, true) || it.department.contains(q, true) }
                .filter { filter.statuses.isEmpty() || it.status in filter.statuses }
                .filter { filter.priorities.isEmpty() || it.priority in filter.priorities }
                .filter { filter.types.isEmpty() || it.type in filter.types }
                .filter { filter.departments.isEmpty() || it.department in filter.departments }
            WorkflowList(sorted(items, scope, now), counts)
        }
    }

    private fun inScope(w: Workflow, scope: WorkflowScope, me: com.edmsplus.mobile.core.domain.UserNo): Boolean = when (scope) {
        WorkflowScope.MY_ACTION -> w.viewer.awaitingAction
        WorkflowScope.PASSED_THROUGH_ME -> w.viewer.hasActed
        WorkflowScope.SENT_BACK -> w.status == WorkflowStatus.SENT_BACK && w.isInvolved(me)
        WorkflowScope.COMPLETED -> w.status == WorkflowStatus.COMPLETED && w.isInvolved(me)
        WorkflowScope.CREATED_BY_ME -> w.viewer.isOwner
        WorkflowScope.ALL_INVOLVED -> w.isInvolved(me)
    }

    private fun sorted(items: List<Workflow>, scope: WorkflowScope, now: Instant): List<Workflow> =
        if (scope == WorkflowScope.MY_ACTION) {
            // Overdue first, then soonest due; no due date last.
            items.sortedWith(compareBy<Workflow> { w -> w.dueAt.let { it == null || it >= now } }.thenBy { it.dueAt ?: Instant.DISTANT_FUTURE })
        } else {
            items.sortedByDescending { it.createdAt }
        }

    override fun workflow(id: WorkflowId): Flow<LoadState<Workflow>> = store.observeEntity { w ->
        val me = w.me?.userNo ?: return@observeEntity null
        w.ws.workflows.firstOrNull { it.id == id }?.derive(store.now(), me)
    }

    override suspend fun act(id: WorkflowId, stageNo: Int, decision: StageDecision): DataResult<Workflow> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val now = store.now()
        val stored = w.ws.workflows.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        val current = stored.derive(now, me.userNo)
        if (current.currentStage?.no != stageNo && id !in w.ws.pendingConflicts) return@act DataResult.Failure(DataError.Conflict)
        if (!current.viewer.awaitingAction) return@act DataResult.Failure(DataError.Forbidden)
        val errors = decision.validate(stageNo, me.userNo)
        if (errors.isNotEmpty()) return@act DataResult.Failure(DataError.Validation(errors))
        val delegate = (decision as? StageDecision.Delegate)?.let { w.ws.person(it.to) ?: return@act DataResult.Failure(DataError.Validation(mapOf("to" to "Choose a colleague"))) }
        if (decision is StageDecision.Approve && current.type == WorkflowType.ESIGN && current.documentsNeedingMySignature.isNotEmpty()) {
            return@act DataResult.Failure(DataError.Validation(mapOf("documents" to "Sign every document first")))
        }
        val stage = current.currentStage ?: return@act DataResult.Failure(DataError.Conflict)
        if (id in w.ws.pendingConflicts) {
            // Another approver acts first: the workflow moves on under the user.
            val other = stage.actors.firstOrNull { it.person.userNo != me.userNo }?.person ?: me
            val moved = stored.applyDecision(stageNo, StageDecision.Approve("Approved while you were reviewing."), other, null, now, store.newId("ev"))
            store.updateWs { it.copy(workflows = it.workflows.map { x -> if (x.id == id) moved else x }, pendingConflicts = it.pendingConflicts - id) }
            return@act DataResult.Failure(DataError.Conflict)
        }
        val updated = stored.applyDecision(stageNo, decision, me, delegate, now, store.newId("ev"))
        store.updateWs { it.copy(workflows = it.workflows.map { x -> if (x.id == id) updated else x }).withRead(ItemTarget.Workflow(id)) }
        DataResult.Success(updated.derive(now, me.userNo))
    }

    override suspend fun signDocument(id: WorkflowId, fileId: FileId, placement: SignaturePlacement, options: SignatureOptions, oneTimeSignature: SignatureArtwork?): DataResult<Workflow> = store.act {
        val w = store.world.value
        val me = w.me ?: return@act DataResult.Failure(DataError.Unauthorized)
        val now = store.now()
        val stored = w.ws.workflows.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        val current = stored.derive(now, me.userNo)
        if (!current.viewer.awaitingAction) return@act DataResult.Failure(DataError.Forbidden)
        val document = stored.attachments.firstOrNull { it.file.fileId == fileId } ?: return@act DataResult.Failure(DataError.NotFound)
        if (!document.needsSignature || document.signed) return@act DataResult.Failure(DataError.Validation(mapOf("fileId" to "This document does not need your signature")))
        if (!placement.isValid) return@act DataResult.Failure(DataError.Validation(mapOf("placement" to "Place the signature inside the page")))
        val hasSignature = if (oneTimeSignature != null) oneTimeSignature.hasInk() else w.signature != null
        if (!hasSignature) return@act DataResult.Failure(DataError.Validation(mapOf("signature" to "Create your signature first")))
        val stageNo = current.currentStage?.no ?: return@act DataResult.Failure(DataError.Conflict)
        var updated = stored.copy(
            attachments = stored.attachments.map { if (it.file.fileId == fileId) it.copy(signed = true) else it },
            events = listOf(WorkflowEvent(store.newId("ev"), now, me, WorkflowEventKind.SIGNED, "signed ${document.file.name}")) + stored.events,
        )
        if (updated.attachments.none { it.needsSignature && !it.signed }) {
            updated = updated.applyDecision(stageNo, StageDecision.Approve(), me, null, now, store.newId("ev"))
        }
        store.updateWs { it.copy(workflows = it.workflows.map { x -> if (x.id == id) updated else x }).withRead(ItemTarget.Workflow(id)) }
        DataResult.Success(updated.derive(now, me.userNo))
    }
}

/** Opening or acting on an item settles the notifications that point at it. */
internal fun WorkspaceData.withRead(target: ItemTarget): WorkspaceData =
    copy(notifications = notifications.map { if (it.target == target && !it.read) it.copy(read = true) else it })

private fun SignatureArtwork.hasInk(): Boolean = when (this) {
    is SignatureArtwork.Drawn -> strokes.any { it.isNotEmpty() }
    is SignatureArtwork.Image -> content.bytes.isNotEmpty()
}
