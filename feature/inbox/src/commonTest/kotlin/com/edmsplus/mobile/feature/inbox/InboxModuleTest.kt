package com.edmsplus.mobile.feature.inbox

import androidx.lifecycle.SavedStateHandle
import com.edmsplus.mobile.core.domain.communications.CircularFilter
import com.edmsplus.mobile.core.domain.communications.CircularRepository
import com.edmsplus.mobile.core.domain.communications.LetterFilter
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.feature.inbox.circulars.CircularDetailViewModel
import com.edmsplus.mobile.feature.inbox.circulars.CircularListViewModel
import com.edmsplus.mobile.feature.inbox.home.InboxViewModel
import com.edmsplus.mobile.feature.inbox.letters.LetterDetailViewModel
import com.edmsplus.mobile.feature.inbox.letters.LetterListViewModel
import com.edmsplus.mobile.feature.inbox.memos.compose.AttachmentPickerViewModel
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoViewModel
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailViewModel
import com.edmsplus.mobile.feature.inbox.memos.list.MemoChip
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListViewModel
import com.edmsplus.mobile.feature.inbox.testing.FakeBadgeRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeCircularRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeDirectoryRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeLetterRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeMemoRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeSearchRepository
import com.edmsplus.mobile.feature.inbox.testing.FakeSession
import com.edmsplus.mobile.feature.inbox.testing.StubDocumentsRepository
import com.edmsplus.mobile.feature.inbox.testing.ViewModelTest
import kotlin.test.Test
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class InboxModuleTest : ViewModelTest() {
    private val data = module {
        single<MemoRepository> { FakeMemoRepository() }
        single<LetterRepository> { FakeLetterRepository() }
        single<CircularRepository> { FakeCircularRepository() }
        single<BadgeRepository> { FakeBadgeRepository() }
        single<DirectoryRepository> { FakeDirectoryRepository() }
        single<DocumentsRepository> { StubDocumentsRepository() }
        single<SearchRepository> { FakeSearchRepository() }
        single<SessionRepository> { FakeSession() }
        factory { SavedStateHandle() }
    }

    /** Each screen asks with the same parameters its route passes, so a mismatch fails here and not on a device. */
    @Test
    fun everyViewModelResolvesWithTheParametersItsRoutePasses() {
        val app = koinApplication { modules(inboxModule, data) }
        val koin = app.koin
        koin.get<InboxViewModel> { parametersOf(InboxRoot()) }
        koin.get<MemoListViewModel> { parametersOf(MemoChip.Inbox) }
        koin.get<LetterListViewModel> { parametersOf(LetterFilter.IN_TRAY) }
        koin.get<CircularListViewModel> { parametersOf(CircularFilter.ALL) }
        koin.get<MemoDetailViewModel> { parametersOf("memo") }
        koin.get<LetterDetailViewModel> { parametersOf("letter") }
        koin.get<CircularDetailViewModel> { parametersOf("circular") }
        koin.get<NewMemoViewModel> { parametersOf(null) }
        koin.get<NewMemoViewModel> { parametersOf("draft") }
        koin.get<AttachmentPickerViewModel>()
        app.close()
    }
}
