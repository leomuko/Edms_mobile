package com.edmsplus.mobile.feature.inbox

import com.edmsplus.mobile.core.domain.CircularId
import com.edmsplus.mobile.core.domain.LetterId
import com.edmsplus.mobile.core.domain.MemoId
import com.edmsplus.mobile.feature.inbox.circulars.CircularDetailViewModel
import com.edmsplus.mobile.feature.inbox.circulars.CircularListViewModel
import com.edmsplus.mobile.feature.inbox.common.InboxNotices
import com.edmsplus.mobile.feature.inbox.home.InboxViewModel
import com.edmsplus.mobile.feature.inbox.letters.LetterDetailViewModel
import com.edmsplus.mobile.feature.inbox.letters.LetterListViewModel
import com.edmsplus.mobile.feature.inbox.memos.compose.AttachmentPickerViewModel
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoViewModel
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailViewModel
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListViewModel
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Koin bindings for feature:inbox. Screens pass what identifies them (a key, an id, a starting filter) with
 * `parametersOf`; repositories come from the data layer the host app provides.
 */
@OptIn(ExperimentalUuidApi::class)
val inboxModule = module {
    single { InboxNotices() }
    viewModel { params -> InboxViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> MemoListViewModel(params.get(), get(), Clock.System) }
    viewModel { params -> LetterListViewModel(params.get(), get(), Clock.System) }
    viewModel { params -> CircularListViewModel(params.get(), get(), Clock.System) }
    viewModel { params -> MemoDetailViewModel(MemoId(params.get()), get(), Clock.System) }
    viewModel { params -> LetterDetailViewModel(LetterId(params.get()), get(), Clock.System) }
    viewModel { params -> CircularDetailViewModel(CircularId(params.get()), get(), Clock.System) }
    viewModel { params ->
        NewMemoViewModel(
            resumeDraftId = params.getOrNull<String>(),
            memos = get(),
            directory = get(),
            session = get(),
            documents = get(),
            handle = get(),
            newDraftId = { Uuid.random().toString() },
        )
    }
    viewModel { AttachmentPickerViewModel(get(), get()) }
}
