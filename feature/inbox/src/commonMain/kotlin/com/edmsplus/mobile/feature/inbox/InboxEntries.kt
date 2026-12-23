package com.edmsplus.mobile.feature.inbox

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CircularDetail
import com.edmsplus.mobile.core.navigation.InboxRoot
import com.edmsplus.mobile.core.navigation.LetterDetail
import com.edmsplus.mobile.core.navigation.MemoDetail
import com.edmsplus.mobile.core.navigation.NewMemo
import com.edmsplus.mobile.feature.inbox.circulars.CircularDetailRoute
import com.edmsplus.mobile.feature.inbox.home.InboxRoute
import com.edmsplus.mobile.feature.inbox.letters.LetterDetailRoute
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoRoute
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailRoute

/** Navigation entries owned by feature:inbox: the tab root, memo, letter and circular details, and the memo composer. */
fun EntryProviderScope<NavKey>.inboxEntries(navigator: AppNavigator) {
    entry<InboxRoot> { InboxRoute(it, navigator) }
    entry<MemoDetail> { MemoDetailRoute(it, navigator) }
    entry<NewMemo> { NewMemoRoute(it, navigator) }
    entry<LetterDetail> { LetterDetailRoute(it, navigator) }
    entry<CircularDetail> { CircularDetailRoute(it, navigator) }
}
