package com.edmsplus.mobile.feature.inbox.memos

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.feature.inbox.memos.compose.AttachmentPickerViewModel
import com.edmsplus.mobile.feature.inbox.testing.FakeSearchRepository
import com.edmsplus.mobile.feature.inbox.testing.StubDocumentsRepository
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import com.edmsplus.mobile.feature.inbox.testing.fileItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class AttachmentPickerViewModelTest : ViewModelTest() {
    private val budget = fileItem("f1", "Budget 2027.pdf")
    private val minutes = fileItem("f2", "Board minutes.pdf")
    private val search = FakeSearchRepository(listOf(budget, minutes))
    private fun viewModel() = AttachmentPickerViewModel(StubDocumentsRepository(listOf(budget, minutes)), search)

    private fun AttachmentPickerViewModel.ids() = (state.value.files as LoadState.Content).value.map { it.id.value }

    @Test
    fun showsRecentFilesBeforeAnythingIsTyped() = runTest {
        assertEquals(listOf("f1", "f2"), viewModel().ids())
    }

    @Test
    fun searchesByNameOnceTheUserPauses() = runTest {
        val viewModel = viewModel()
        viewModel.onQueryChanged("board")
        assertEquals(listOf("f1", "f2"), viewModel.ids(), "recent files stay while typing")
        pass(300)
        assertEquals(listOf("board"), search.queries)
        assertEquals(listOf("f2"), viewModel.ids())
    }

    @Test
    fun clearingTheSearchBringsRecentFilesBack() = runTest {
        val viewModel = viewModel()
        viewModel.onQueryChanged("board")
        pass(300)
        viewModel.onQueryChanged("")
        pass(0)
        assertEquals(listOf("f1", "f2"), viewModel.ids())
    }
}
