package com.edmsplus.mobile.feature.inbox.memos

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.DraftId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.domain.communications.MemoDraft
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.platform.PickedFile
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoField
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoFieldError
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoOverlay
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoAction
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoEffect
import com.edmsplus.mobile.feature.inbox.memos.compose.RecipientList
import com.edmsplus.mobile.feature.inbox.memos.compose.SaveStatus
import com.edmsplus.mobile.feature.inbox.testing.Daniel
import com.edmsplus.mobile.feature.inbox.testing.Grace
import com.edmsplus.mobile.feature.inbox.testing.Priya
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

class NewMemoViewModelTest : NewMemoTestBase() {
    // -- draft id and restore -----------------------------------------------------------------------------------

    @Test
    fun aNewMemoGetsOneDraftIdAndKeepsItInTheSavedHandle() = runTest {
        val handle = SavedStateHandle()
        viewModel(handle = handle, id = "first")
        assertEquals("first", handle.get<String>("draftId"))
        // After process death the handle comes back; the id must not change even if the factory would make another.
        viewModel(handle = handle, id = "second").dispatch(NewMemoAction.SubjectChanged("Hello"))
        pass(800)
        assertEquals(DraftId("first"), repository.savedDrafts.single().id)
    }

    @Test
    fun anOpenedDraftIsRestoredIntoTheForm() = runTest {
        repository.draftStore.value = mapOf(
            DraftId("d9") to MemoDraft(
                id = DraftId("d9"),
                toPeople = listOf(UserNo(2)),
                cc = listOf(UserNo(4)),
                subject = "Quarterly",
                message = "Text",
                attachments = listOf(DraftAttachment(FileId("f"), "a.pdf", 10)),
                priority = MemoPriority.HIGH,
                requiredResponse = RequiredResponse.ACKNOWLEDGE,
                respondWithinHours = 12,
            ),
        )
        val state = viewModel(resume = "d9").state.value
        assertFalse(state.restoring)
        assertEquals(listOf(Daniel), state.form.to)
        assertEquals(listOf(Priya), state.form.cc)
        assertEquals("Quarterly", state.form.subject)
        assertEquals(MemoPriority.HIGH, state.form.priority)
        assertEquals("12", state.form.respondWithinHours)
        assertEquals(1, state.form.attachments.size)
    }

    @Test
    fun restoringAnUntouchedDraftDoesNotSaveItAgain() = runTest {
        repository.draftStore.value = mapOf(DraftId("d9") to MemoDraft(DraftId("d9"), subject = "Kept"))
        viewModel(resume = "d9")
        pass(2000)
        assertTrue(repository.savedDrafts.isEmpty())
    }

    @Test
    fun aDraftThatWasNeverSavedOpensAsANewMemo() = runTest {
        val state = viewModel(resume = "unknown").state.value
        assertFalse(state.restoring)
        assertNull(state.loadError)
    }

    @Test
    fun aDraftThatCannotBeLoadedShowsAnErrorInsteadOfAnEmptyFormThatWouldOverwriteIt() = runTest {
        repository.draftFailure = DataError.Offline
        repository.draftStore.value = mapOf(DraftId("d9") to MemoDraft(DraftId("d9"), subject = "Kept"))
        val viewModel = viewModel(resume = "d9")
        assertEquals(DataError.Offline, viewModel.state.value.loadError)
        viewModel.onAction(NewMemoAction.SubjectChanged("typed over it"))
        pass(2000)
        assertTrue(repository.savedDrafts.isEmpty())
        repository.draftFailure = null
        viewModel.onAction(NewMemoAction.Retry)
        assertEquals("Kept", viewModel.state.value.form.subject)
    }

    // -- autosave -----------------------------------------------------------------------------------------------

    @Test
    fun savesTheDraftAShortWhileAfterTheLastChangeAndSaysSo() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.SubjectChanged("Bud"))
        pass(500)
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        pass(799)
        assertTrue(repository.savedDrafts.isEmpty(), "each keystroke restarts the wait")
        pass(1)
        assertEquals("Budget", repository.savedDrafts.single().subject)
        assertEquals(SaveStatus.Saved, viewModel.state.value.saveStatus)
    }

    @Test
    fun aFailedSaveIsShownAndRetriedWithTheNextChange() = runTest {
        val viewModel = viewModel()
        repository.failNext = DataError.Offline
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        pass(800)
        assertEquals(SaveStatus.Failed, viewModel.state.value.saveStatus)
        viewModel.onAction(NewMemoAction.MessageChanged("Text"))
        pass(800)
        assertEquals(SaveStatus.Saved, viewModel.state.value.saveStatus)
    }

    @Test
    fun aBlankFormIsNeverStoredAndClearingEverythingRemovesTheEarlierDraft() = runTest {
        val viewModel = viewModel()
        pass(2000)
        assertTrue(repository.savedDrafts.isEmpty())

        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        pass(800)
        assertEquals(1, repository.draftStore.value.size)
        viewModel.onAction(NewMemoAction.SubjectChanged(""))
        pass(800)
        assertTrue(repository.draftStore.value.isEmpty())
        assertEquals(SaveStatus.Idle, viewModel.state.value.saveStatus)
    }

    @Test
    fun theSavedDraftCarriesEverythingOnTheForm() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm(setOf("2", "3"))
        viewModel.dispatch(
            NewMemoAction.RecipientsPicked(RecipientList.Cc, setOf("4")),
            NewMemoAction.PriorityChanged(MemoPriority.URGENT),
            NewMemoAction.RequiredResponseChanged(RequiredResponse.FEEDBACK),
            NewMemoAction.HoursChanged("48"),
            NewMemoAction.AttachmentPicked(DraftAttachment(FileId("f1"), "a.pdf", 5)),
        )
        pass(800)
        val saved = repository.savedDrafts.last()
        assertEquals(listOf(UserNo(2), UserNo(3)), saved.toPeople)
        assertEquals(listOf(UserNo(4)), saved.cc)
        assertEquals(MemoPriority.URGENT, saved.priority)
        assertEquals(RequiredResponse.FEEDBACK, saved.requiredResponse)
        assertEquals(48, saved.respondWithinHours)
        assertEquals(1, saved.attachments.size)
    }

    // -- recipients ---------------------------------------------------------------------------------------------

    @Test
    fun aPersonCannotBeInToAndCcAtTheSameTime() = runTest {
        val viewModel = viewModel()
        viewModel.dispatch(
            NewMemoAction.RecipientsPicked(RecipientList.To, setOf("2", "3")),
            NewMemoAction.RecipientsPicked(RecipientList.Cc, setOf("3", "4")),
        )
        assertEquals(listOf(Daniel), viewModel.state.value.form.to)
        assertEquals(listOf(Grace, Priya), viewModel.state.value.form.cc)
    }

    @Test
    fun removingAChipRemovesThatPerson() = runTest {
        val viewModel = viewModel()
        viewModel.dispatch(
            NewMemoAction.RecipientsPicked(RecipientList.To, setOf("2", "3")),
            NewMemoAction.RemoveRecipient(RecipientList.To, Daniel),
        )
        assertEquals(listOf(Grace), viewModel.state.value.form.to)
    }

    @Test
    fun theResolvedCountComesFromTheRepositoryAfterTheListSettles() = runTest {
        repository.resolve = { DataResult.Success(listOf(Daniel, Grace, Priya)) }
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.RecipientsPicked(RecipientList.To, setOf("2")))
        assertNull(viewModel.state.value.recipientCount)
        pass(300)
        assertEquals(3, viewModel.state.value.recipientCount)
        viewModel.onAction(NewMemoAction.RemoveRecipient(RecipientList.To, Daniel))
        pass(300)
        assertNull(viewModel.state.value.recipientCount)
    }

    // -- validation ---------------------------------------------------------------------------------------------

    @Test
    fun sendingAnEmptyFormShowsEveryErrorAndScrollsToTheFirst() = runTest {
        val viewModel = viewModel()
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.Send)
            assertEquals(NewMemoEffect.ScrollTo(MemoField.To), awaitItem())
        }
        assertEquals(
            mapOf(
                MemoField.To to MemoFieldError.RecipientsRequired,
                MemoField.Subject to MemoFieldError.SubjectRequired,
                MemoField.Message to MemoFieldError.MessageRequired,
            ),
            viewModel.state.value.errors,
        )
        assertEquals(MemoOverlay.None, viewModel.state.value.overlay)
    }

    @Test
    fun scrollsToTheFirstFieldInFormOrderNotTheFirstThatWasChecked() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.RecipientsPicked(RecipientList.To, setOf("2")))
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.Send)
            assertEquals(NewMemoEffect.ScrollTo(MemoField.Subject), awaitItem())
        }
    }

    @Test
    fun anErrorDisappearsAsSoonAsTheFieldIsRight() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.Send)
        viewModel.onAction(NewMemoAction.SubjectChanged("B"))
        assertFalse(MemoField.Subject in viewModel.state.value.errors)
        assertTrue(MemoField.Message in viewModel.state.value.errors, "other errors stay until their field is fixed")
        // Before an error was shown, typing never shows one.
        val fresh = viewModel(id = "other")
        fresh.onAction(NewMemoAction.SubjectChanged(""))
        assertTrue(fresh.state.value.errors.isEmpty())
    }

    @Test
    fun askingForAResponseNeedsAReasonableTime() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.RequiredResponseChanged(RequiredResponse.ACKNOWLEDGE))
        assertEquals("24", viewModel.state.value.form.respondWithinHours, "a sensible default")

        viewModel.onAction(NewMemoAction.HoursChanged("0"))
        viewModel.onAction(NewMemoAction.Send)
        assertEquals(MemoFieldError.HoursInvalid, viewModel.state.value.errors[MemoField.RespondWithin])
        viewModel.onAction(NewMemoAction.HoursChanged("721"))
        assertEquals(MemoFieldError.HoursInvalid, viewModel.state.value.errors[MemoField.RespondWithin])
        viewModel.onAction(NewMemoAction.HoursChanged("720"))
        assertNull(viewModel.state.value.errors[MemoField.RespondWithin])
        viewModel.onAction(NewMemoAction.HoursChanged("ab1c"))
        assertEquals("1", viewModel.state.value.form.respondWithinHours, "only digits are kept")
    }

    @Test
    fun noTimeIsNeededWhenNothingIsAskedOfTheReaders() = runTest {
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.Send)
        assertTrue(viewModel.state.value.errors.isEmpty())
        assertNull(viewModel.state.value.form.toDraft(DraftId("x")).respondWithinHours)
    }

    // -- leaving ------------------------------------------------------------------------------------------------

    @Test
    fun leavingAnEmptyFormJustLeaves() = runTest {
        val viewModel = viewModel()
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.Back)
            assertEquals(NewMemoEffect.Leave(), awaitItem())
        }
    }

    @Test
    fun leavingAFormWithContentAsksAndKeepingSavesAtOnce() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        viewModel.onAction(NewMemoAction.Back)
        assertEquals(MemoOverlay.LeavePrompt, viewModel.state.value.overlay)
        assertTrue(repository.savedDrafts.isEmpty(), "not saved yet: the wait is still running")
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.KeepDraftAndLeave)
            assertEquals(NewMemoEffect.Leave(draftKept = true), awaitItem())
        }
        assertEquals("Budget", repository.savedDrafts.single().subject)
        pass(2000)
        assertEquals(1, repository.savedDrafts.size, "no second save after leaving")
    }

    @Test
    fun discardingAsksFirstThenDeletesTheDraft() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.SubjectChanged("Budget"))
        pass(800)
        viewModel.dispatch(NewMemoAction.Back, NewMemoAction.AskDiscard)
        assertEquals(MemoOverlay.DiscardConfirm, viewModel.state.value.overlay)
        assertEquals(1, repository.draftStore.value.size, "asking does not delete")
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.ConfirmDiscard)
            assertEquals(NewMemoEffect.Leave(), awaitItem())
        }
        assertTrue(repository.draftStore.value.isEmpty())
    }

    @Test
    fun cancellingTheDiscardKeepsEditing() = runTest {
        val viewModel = viewModel()
        viewModel.dispatch(NewMemoAction.SubjectChanged("Budget"), NewMemoAction.AskDiscard, NewMemoAction.DismissOverlay)
        assertEquals(MemoOverlay.None, viewModel.state.value.overlay)
        assertEquals("Budget", viewModel.state.value.form.subject)
    }

    // -- attachments --------------------------------------------------------------------------------------------

    private fun deviceFile(name: String, bytes: ByteArray? = byteArrayOf(1, 2, 3)) =
        PickedFile(name, bytes?.size?.toLong(), "application/pdf") { bytes ?: error("gone") }

    @Test
    fun aDeviceFileIsUploadedAndThenAttached() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(NewMemoAction.DeviceFilesPicked(listOf(deviceFile("scan.pdf"))))
        assertEquals("scan.pdf", documents.uploaded.single().name)
        assertEquals("scan.pdf", viewModel.state.value.form.attachments.single().name)
        assertNull(viewModel.state.value.uploading)
    }

    @Test
    fun sendingWaitsForAnUploadToFinish() = runTest {
        val gate = CompletableDeferred<Unit>()
        documents.uploadGate = gate
        val viewModel = viewModel()
        viewModel.fillValidForm()
        viewModel.onAction(NewMemoAction.DeviceFilesPicked(listOf(deviceFile("scan.pdf"))))
        assertEquals("scan.pdf", viewModel.state.value.uploading)
        viewModel.onAction(NewMemoAction.Send)
        assertEquals(MemoOverlay.None, viewModel.state.value.overlay)
        gate.complete(Unit)
        viewModel.onAction(NewMemoAction.Send)
        assertEquals(MemoOverlay.SendConfirm(1), viewModel.state.value.overlay)
    }

    @Test
    fun aFailedUploadOrUnreadableFileIsReportedAndNotAttached() = runTest {
        val viewModel = viewModel()
        documents.uploadError = DataError.Forbidden
        viewModel.effects.test {
            viewModel.onAction(NewMemoAction.DeviceFilesPicked(listOf(deviceFile("a.pdf"))))
            assertEquals(NewMemoEffect.Failed(DataError.Forbidden), awaitItem())
            viewModel.onAction(NewMemoAction.DeviceFilesPicked(listOf(deviceFile("b.pdf", bytes = null))))
            assertEquals(NewMemoEffect.Failed(DataError.Unknown("gone")), awaitItem())
        }
        assertTrue(viewModel.state.value.form.attachments.isEmpty())
        assertNull(viewModel.state.value.uploading)
    }

    @Test
    fun theSameFileIsAttachedOnlyOnce() = runTest {
        val viewModel = viewModel()
        val file = DraftAttachment(FileId("f1"), "a.pdf", 10)
        viewModel.dispatch(NewMemoAction.AttachmentPicked(file), NewMemoAction.AttachmentPicked(file))
        assertEquals(1, viewModel.state.value.form.attachments.size)
        viewModel.onAction(NewMemoAction.RemoveAttachment(file))
        assertTrue(viewModel.state.value.form.attachments.isEmpty())
    }
}
