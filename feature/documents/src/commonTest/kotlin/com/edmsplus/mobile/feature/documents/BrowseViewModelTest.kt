@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.Folder as FolderKey
import com.edmsplus.mobile.core.navigation.FolderPicked
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.feature.documents.browse.BrowseAction
import com.edmsplus.mobile.feature.documents.browse.BrowseDialog
import com.edmsplus.mobile.feature.documents.browse.BrowseEffect
import com.edmsplus.mobile.feature.documents.browse.BrowseMessage
import com.edmsplus.mobile.feature.documents.browse.BrowseViewModel
import com.edmsplus.mobile.feature.documents.support.DeleteNotice
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.UploadManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class BrowseViewModelTest : MainDispatcherTest() {
    private val repo = FakeDocumentsRepository()
    private val prefs = FakePreferences()
    private val results = NavResults()
    private val notices = DeleteNotices()

    private val budgets = folder("budgets", "Budgets", parent = "finance")
    private val reports = file("reports", "Reports.pdf", folder = "finance")
    private val plan = file("plan", "Plan.docx", folder = "finance")
    private val finance = folder("finance", "Finance", items = 3)

    private fun viewModel(id: String = "finance") = BrowseViewModel(id, repo, prefs, results, notices, UploadManager(repo, CoroutineScope(dispatcher)))

    private fun seedFinance() {
        repo.world[FolderId("finance")] = LoadState.Content(content(finance, listOf(budgets), listOf(reports, plan)))
        repo.world[FolderId("legal")] = LoadState.Content(content(folder("legal", "Legal"), files = listOf(file("x", "Reports.pdf", "legal"))))
        repo.world[FolderId.Root] = LoadState.Content(content(folders = listOf(finance)))
    }

    // Folder loading

    @Test
    fun showsLoadingThenContent() = runTest(dispatcher) {
        repo.world[FolderId("finance")] = LoadState.Loading
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(LoadState.Loading, vm.state.value.content)

        repo.calls.last().flow.value = LoadState.Content(content(finance, listOf(budgets)))
        advanceUntilIdle()
        assertEquals(listOf(budgets), vm.state.value.loadedContent?.folders)
    }

    @Test
    fun failedLoadCanBeRetried() = runTest(dispatcher) {
        repo.world[FolderId("finance")] = LoadState.Failed(DataError.Offline)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.content)

        seedFinance()
        vm.onAction(BrowseAction.Retry)
        advanceUntilIdle()
        assertIs<LoadState.Content<*>>(vm.state.value.content)
    }

    @Test
    fun noPermissionShowsAsFailure() = runTest(dispatcher) {
        repo.world[FolderId("finance")] = LoadState.Failed(DataError.Forbidden)
        val vm = viewModel()
        advanceUntilIdle()
        assertEquals(LoadState.Failed(DataError.Forbidden), vm.state.value.content)
    }

    // Sort and filter

    @Test
    fun sortAndLayoutComeFromRememberedPreferences() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.SetSort(SortBy.SIZE, SortDirection.DESCENDING))
        vm.onAction(BrowseAction.SetLayout(DocumentsLayout.GRID))
        advanceUntilIdle()

        assertEquals(SortBy.SIZE, vm.state.value.sortBy)
        assertEquals(SortDirection.DESCENDING, vm.state.value.direction)
        assertEquals(DocumentsLayout.GRID, vm.state.value.layout)
        val last = repo.calls.last()
        assertEquals(SortBy.SIZE, last.sortBy)
        assertEquals(SortDirection.DESCENDING, last.direction)
    }

    @Test
    fun filterAsksTheRepositoryAgainAndKeepsOldContentWhileLoading() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        val before = vm.state.value.loadedContent

        vm.onAction(BrowseAction.SetFilter(ItemFilter.FILES))
        advanceUntilIdle()
        assertEquals(ItemFilter.FILES, repo.calls.last().filter)

        repo.calls.last().flow.value = LoadState.Loading
        advanceUntilIdle()
        assertEquals(before, vm.state.value.loadedContent)

        repo.calls.last().flow.value = LoadState.Content(content(finance, files = listOf(reports, plan)))
        advanceUntilIdle()
        assertTrue(vm.state.value.loadedContent!!.folders.isEmpty())
    }

    // Selection mode

    @Test
    fun longPressStartsSelectionAndTapsToggle() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ToggleSelect(ItemRef.File(reports.id)))
        assertTrue(vm.state.value.selecting)
        vm.onAction(BrowseAction.ToggleSelect(ItemRef.Folder(budgets.id)))
        assertEquals(2, vm.state.value.selection.size)
        vm.onAction(BrowseAction.ToggleSelect(ItemRef.File(reports.id)))
        assertEquals(setOf<ItemRef>(ItemRef.Folder(budgets.id)), vm.state.value.selection)
        vm.onAction(BrowseAction.ClearSelection)
        assertTrue(!vm.state.value.selecting)
    }

    @Test
    fun selectAllTakesEverythingInTheFolder() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.SelectAll)
        assertEquals(3, vm.state.value.selection.size)
    }

    @Test
    fun itemsThatDisappearLeaveTheSelection() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.SelectAll)
        repo.calls.last().flow.value = LoadState.Content(content(finance, files = listOf(reports)))
        advanceUntilIdle()
        assertEquals(setOf<ItemRef>(ItemRef.File(reports.id)), vm.state.value.selection)
    }

    // Name validation

    @Test
    fun newFolderNameIsValidatedWhileTyping() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.NewFolder))

        fun errorFor(text: String): NameError? {
            vm.onAction(BrowseAction.NameChanged(text))
            return vm.state.value.nameField.error
        }
        assertEquals(NameError.EMPTY, errorFor("  "))
        assertEquals(NameError.TOO_LONG, errorFor("a".repeat(121)))
        assertEquals(NameError.INVALID_CHARACTERS, errorFor("Q1/Q2"))
        assertEquals(NameError.DUPLICATE, errorFor("budgets"))
        assertNull(errorFor("Quarterly"))
    }

    @Test
    fun newFolderIsCreatedAndConfirmed() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(BrowseAction.ShowDialog(BrowseDialog.NewFolder))
            vm.onAction(BrowseAction.NameChanged(" Quarterly "))
            vm.onAction(BrowseAction.SubmitName)
            advanceUntilIdle()

            assertEquals(listOf(FolderId("finance") to "Quarterly"), repo.created)
            assertNull(vm.state.value.dialog)
            assertEquals(BrowseEffect.Message(BrowseMessage.FolderCreated("Quarterly")), awaitItem())
        }
    }

    @Test
    fun invalidNameIsNeverSent() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.NewFolder))
        vm.onAction(BrowseAction.NameChanged("a:b"))
        vm.onAction(BrowseAction.SubmitName)
        advanceUntilIdle()
        assertTrue(repo.created.isEmpty())
        assertIs<BrowseDialog.NewFolder>(vm.state.value.dialog)
    }

    @Test
    fun serverNameErrorStaysOnTheField() = runTest(dispatcher) {
        seedFinance()
        repo.createFolderResult = { com.edmsplus.mobile.core.common.DataResult.Failure(DataError.Validation(mapOf("name" to "Taken just now"))) }
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.NewFolder))
        vm.onAction(BrowseAction.NameChanged("Quarterly"))
        vm.onAction(BrowseAction.SubmitName)
        advanceUntilIdle()
        assertEquals("Taken just now", vm.state.value.nameField.serverError)
        assertTrue(!vm.state.value.nameField.submitting)
    }

    @Test
    fun renameStartsFromTheCurrentNameAndIgnoresItsOwnName() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(ItemRef.File(reports.id), reports.name)))
        assertEquals("Reports", vm.state.value.nameField.text)
        vm.onAction(BrowseAction.NameChanged("Reports"))
        assertNull(vm.state.value.nameField.error)
    }

    @Test
    fun renamingAFileKeepsItsExtension() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(ItemRef.File(reports.id), reports.name)))
        vm.onAction(BrowseAction.NameChanged(""))
        assertEquals(NameError.EMPTY, vm.state.value.nameField.error)
        vm.onAction(BrowseAction.NameChanged("Summary"))
        assertEquals("Summary.pdf", vm.state.value.nameField.fullName)
        vm.onAction(BrowseAction.SubmitName)
        advanceUntilIdle()
        assertEquals(listOf<Pair<ItemRef, String>>(ItemRef.File(reports.id) to "Summary.pdf"), repo.renamed)
    }

    @Test
    fun aFolderNameWithADotIsEditedWhole() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.Rename(ItemRef.Folder(budgets.id), "Budgets.old")))
        assertEquals("Budgets.old", vm.state.value.nameField.text)
    }

    @Test
    fun withoutEditPermissionTheAddSheetDoesNotOpen() = runTest(dispatcher) {
        repo.world[FolderId("legal")] = LoadState.Content(content(folder("legal", "Legal", permissions = ItemPermissions.Viewer)))
        val vm = viewModel("legal")
        advanceUntilIdle()
        vm.onAction(BrowseAction.ShowDialog(BrowseDialog.Add))
        assertNull(vm.state.value.dialog)
    }

    // Move rules and conflicts

    @Test
    fun movingAsksTheFolderPickerThenMoves() = runTest(dispatcher) {
        seedFinance()
        repo.world[FolderId("budgets")] = LoadState.Content(content(budgets))
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(BrowseAction.StartMove(listOf(ItemRef.File(plan.id))))
            val key = (awaitItem() as BrowseEffect.Navigate).key as FolderPicker
            assertEquals(FolderPickerPurpose.Move, key.purpose)
            assertEquals("plan", key.excludeItemId)

            results.send(FolderPicked(key.requestId, "budgets"))
            advanceUntilIdle()

            assertEquals(listOf(listOf<ItemRef>(ItemRef.File(plan.id)) to FolderId("budgets")), repo.moved)
            assertEquals(BrowseEffect.Message(BrowseMessage.Moved(1, "Plan.docx", "Budgets")), awaitItem())
        }
    }

    @Test
    fun answerForAnotherRequestIsIgnored() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.StartMove(listOf(ItemRef.File(plan.id))))
        results.send(FolderPicked("someone-else", "legal"))
        advanceUntilIdle()
        assertTrue(repo.moved.isEmpty())
    }

    @Test
    fun moveIsBlockedByANameAlreadyInTheDestination() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.StartMove(listOf(ItemRef.File(reports.id))))
        val key = (vm.effects.first() as BrowseEffect.Navigate).key as FolderPicker
        results.send(FolderPicked(key.requestId, "legal"))
        advanceUntilIdle()

        assertTrue(repo.moved.isEmpty())
        assertEquals(BrowseDialog.MoveBlocked(listOf("Reports.pdf"), "Legal"), vm.state.value.dialog)
    }

    @Test
    fun copyingIsNotBlockedByTheSameName() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.StartCopy(listOf(ItemRef.File(reports.id))))
        val key = (vm.effects.first() as BrowseEffect.Navigate).key as FolderPicker
        results.send(FolderPicked(key.requestId, "legal"))
        advanceUntilIdle()
        assertEquals(1, repo.copied.size)
    }

    @Test
    fun refusedDestinationExplainsWhy() = runTest(dispatcher) {
        seedFinance()
        repo.destinationCheck = { _, _ -> DestinationCheck.InsideItself }
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(BrowseAction.StartMove(listOf(ItemRef.Folder(budgets.id))))
            val key = (awaitItem() as BrowseEffect.Navigate).key as FolderPicker
            results.send(FolderPicked(key.requestId, "budgets"))
            advanceUntilIdle()
            assertEquals(BrowseEffect.Message(BrowseMessage.Refused(DestinationCheck.InsideItself)), awaitItem())
        }
        assertTrue(repo.moved.isEmpty())
    }

    // Delete with undo

    @Test
    fun deleteAsksFirstNamingTheItem() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(BrowseAction.ConfirmDelete(listOf(ItemRef.File(plan.id))))
        assertEquals(BrowseDialog.Delete(listOf(ItemRef.File(plan.id)), 1, "Plan.docx"), vm.state.value.dialog)
        assertTrue(repo.deleted.isEmpty())
    }

    @Test
    fun deleteOffersUndoWhichRestoresTheItems() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        val items = listOf<ItemRef>(ItemRef.File(plan.id))
        vm.effects.test {
            vm.onAction(BrowseAction.ConfirmDelete(items))
            vm.onAction(BrowseAction.Delete)
            advanceUntilIdle()
            assertEquals(listOf(items), repo.deleted)
            assertEquals(BrowseEffect.Message(BrowseMessage.Deleted(1, "Plan.docx", items)), awaitItem())

            vm.onAction(BrowseAction.UndoDelete(items, "Plan.docx"))
            advanceUntilIdle()
            assertEquals(listOf(items), repo.undone)
            assertEquals(BrowseEffect.Message(BrowseMessage.Restored(1, "Plan.docx")), awaitItem())
        }
    }

    @Test
    fun failedDeleteTellsTheUserAndAllowsAnotherTry() = runTest(dispatcher) {
        seedFinance()
        repo.failNextAction = DataError.Offline
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(BrowseAction.ConfirmDelete(listOf(ItemRef.File(plan.id))))
            vm.onAction(BrowseAction.Delete)
            advanceUntilIdle()
            assertEquals(BrowseEffect.Message(BrowseMessage.Failed(DataError.Offline)), awaitItem())
            assertTrue(!vm.state.value.busy)
        }
    }

    @Test
    fun viewersCannotDelete() = runTest(dispatcher) {
        val locked = file("locked", "Locked.pdf", "legal", ItemPermissions.Viewer)
        repo.world[FolderId("legal")] = LoadState.Content(content(folder("legal", "Legal", permissions = ItemPermissions.Viewer), files = listOf(locked)))
        val vm = viewModel("legal")
        advanceUntilIdle()
        vm.onAction(BrowseAction.ConfirmDelete(listOf(ItemRef.File(locked.id))))
        assertNull(vm.state.value.dialog)
    }

    @Test
    fun deletingFromAFileDetailShowsUndoHere() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            val items = listOf<ItemRef>(ItemRef.File(plan.id))
            notices.post(DeleteNotice(items, 1, "Plan.docx"))
            assertEquals(BrowseEffect.Message(BrowseMessage.Deleted(1, "Plan.docx", items)), awaitItem())
        }
    }

    @Test
    fun openingItemsNavigates() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel()
        advanceUntilIdle()
        vm.effects.test {
            vm.onAction(BrowseAction.OpenFolder(budgets.id))
            assertEquals(BrowseEffect.Navigate(FolderKey("budgets")), awaitItem())
        }
    }

    @Test
    fun theFirstCrumbGoesBackToTheTabAndOthersOpenTheirFolder() = runTest(dispatcher) {
        seedFinance()
        val vm = viewModel("budgets")
        vm.effects.test {
            vm.onAction(BrowseAction.OpenCrumb(FolderId.Root))
            assertEquals(BrowseEffect.Navigate(DocumentsRoot), awaitItem())
            vm.onAction(BrowseAction.OpenCrumb(finance.id))
            assertEquals(BrowseEffect.Navigate(FolderKey("finance")), awaitItem())
        }
    }
}
