package com.edmsplus.mobile.feature.inbox.previews

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.communications.MemoCounts
import com.edmsplus.mobile.core.domain.communications.MemoPage
import com.edmsplus.mobile.core.navigation.InboxSegment
import com.edmsplus.mobile.feature.inbox.circulars.CircularListScreen
import com.edmsplus.mobile.feature.inbox.circulars.CircularListUiState
import com.edmsplus.mobile.feature.inbox.home.InboxScreen
import com.edmsplus.mobile.feature.inbox.home.InboxUiState
import com.edmsplus.mobile.feature.inbox.letters.LetterListScreen
import com.edmsplus.mobile.feature.inbox.letters.LetterListUiState
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListScreen
import com.edmsplus.mobile.feature.inbox.memos.list.MemoListUiState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
private fun InboxWithMemos(dark: Boolean) = PreviewTheme(dark) {
    InboxScreen(
        state = InboxUiState(InboxSegment.Memos, memosUnread = 1, lettersUnread = 2, messagesUnread = 3),
        snackbar = SnackbarHostState(),
        onAction = {},
        onNewMemo = {},
        onOpenMessages = {},
    ) { tabs ->
        MemoListScreen(
            tabs = tabs,
            state = MemoListUiState(
                memos = LoadState.Content(MemoPage(listOf(PreviewData.memo), total = 1, hasMore = false)),
                counts = MemoCounts(unread = 1, needsAction = 1, drafts = 0),
                now = PreviewData.now,
            ),
            onAction = {},
            onOpenMemo = {},
            onOpenDraft = {},
        )
    }
}

@Preview
@Composable
private fun InboxLightPreview() = InboxWithMemos(dark = false)

@Preview
@Composable
private fun InboxDarkPreview() = InboxWithMemos(dark = true)

@Composable
private fun Letters(dark: Boolean) = PreviewTheme(dark) {
    LetterListScreen(
        state = LetterListUiState(letters = LoadState.Content(listOf(PreviewData.letter)), now = PreviewData.now),
        onAction = {},
        onOpenLetter = {},
    )
}

@Preview
@Composable
private fun LettersLightPreview() = Letters(dark = false)

@Preview
@Composable
private fun LettersDarkPreview() = Letters(dark = true)

@Composable
private fun Circulars(dark: Boolean) = PreviewTheme(dark) {
    CircularListScreen(
        state = CircularListUiState(circulars = LoadState.Content(listOf(PreviewData.circular)), now = PreviewData.now),
        onAction = {},
        onOpenCircular = {},
    )
}

@Preview
@Composable
private fun CircularsLightPreview() = Circulars(dark = false)

@Preview
@Composable
private fun CircularsDarkPreview() = Circulars(dark = true)
