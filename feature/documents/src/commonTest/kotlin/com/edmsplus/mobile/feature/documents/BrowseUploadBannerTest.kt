@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.feature.documents.browse.BrowseAction
import com.edmsplus.mobile.feature.documents.browse.BrowseEffect
import com.edmsplus.mobile.feature.documents.browse.BrowseViewModel
import com.edmsplus.mobile.feature.documents.browse.UploadStatus
import com.edmsplus.mobile.feature.documents.preview.anchoredScroll
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.support.UploadSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

internal class BrowseUploadBannerTest : MainDispatcherTest() {
    @Test
    fun theBannerFollowsUploadsUntilTheyAreViewedOrDismissed() = runTest(dispatcher) {
        val repo = FakeDocumentsRepository()
        val feed = Channel<UploadState>()
        repo.uploads["big.pdf"] = { feed.consumeAsFlow() }
        val manager = UploadManager(repo, CoroutineScope(dispatcher))
        val vm = BrowseViewModel(FolderId.Root.value, repo, FakePreferences(), NavResults(), DeleteNotices(), manager)
        val ids = manager.enqueue(listOf(UploadSource.of("big.pdf", ByteArray(1), "application/pdf")), FolderId.Root)
        manager.release(ids)
        advanceUntilIdle()
        assertEquals(UploadStatus(uploading = 1, failed = 0), vm.state.value.uploads)

        feed.send(UploadState.Failed(DataError.Offline))
        advanceUntilIdle()
        assertEquals(UploadStatus(uploading = 0, failed = 1), vm.state.value.uploads)

        vm.effects.test {
            vm.onAction(BrowseAction.ViewUploads)
            assertEquals(BrowseEffect.Navigate(Upload()), awaitItem())
        }
        vm.onAction(BrowseAction.DismissUploads)
        advanceUntilIdle()
        assertNull(vm.state.value.uploads)
    }
}

class ZoomAnchorTest {
    @Test
    fun theTouchedPointStaysPut() {
        // Content at 150 (scroll 100 + focus 50) doubles to 300, which must still be at 50 on screen.
        assertEquals(250f, anchoredScroll(scroll = 100f, focus = 50f, factor = 2f))
        assertEquals(100f, anchoredScroll(scroll = 250f, focus = 50f, factor = 0.5f))
        // Space ahead of the content does not scale.
        assertEquals(170f, anchoredScroll(scroll = 100f, focus = 50f, factor = 2f, leadBefore = 80f, leadAfter = 80f))
        assertEquals(0f, anchoredScroll(scroll = 0f, focus = 50f, factor = 0.5f))
    }
}
