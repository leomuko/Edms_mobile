package com.edmsplus.mobile.feature.inbox.memos

import androidx.lifecycle.SavedStateHandle
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoAction
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoViewModel
import com.edmsplus.mobile.feature.inbox.memos.compose.RecipientList
import com.edmsplus.mobile.feature.inbox.testing.FakeDirectoryRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeMemoRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeSession
import com.edmsplus.mobile.feature.inbox.testing.StubDocumentsRepository
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest

/** A ViewModel over fakes and a filled form, shared by the composer tests. */
abstract class NewMemoTestBase : ViewModelTest() {
    protected val repository = FakeMemoRepository()
    protected val documents = StubDocumentsRepository()

    protected fun viewModel(resume: String? = null, handle: SavedStateHandle = SavedStateHandle(), id: String = "draft-1") =
        NewMemoViewModel(resume, repository, FakeDirectoryRepository(), FakeSession(), documents, handle) { id }

    protected fun NewMemoViewModel.dispatch(vararg actions: NewMemoAction) = actions.forEach(::onAction)

    protected fun NewMemoViewModel.fillValidForm(to: Set<String> = setOf("2")) = dispatch(
        NewMemoAction.RecipientsPicked(RecipientList.To, to),
        NewMemoAction.SubjectChanged("Budget"),
        NewMemoAction.MessageChanged("Please review."),
    )
}
