package com.edmsplus.mobile.feature.inbox.previews

import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.feature.inbox.circulars.CircularDetailScreen
import com.edmsplus.mobile.feature.inbox.circulars.CircularDetailUiState
import com.edmsplus.mobile.feature.inbox.letters.LetterDetailScreen
import com.edmsplus.mobile.feature.inbox.letters.LetterDetailUiState
import com.edmsplus.mobile.feature.inbox.memos.compose.MemoForm
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoScreen
import com.edmsplus.mobile.feature.inbox.memos.compose.NewMemoUiState
import com.edmsplus.mobile.feature.inbox.memos.compose.SaveStatus
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailNavigation
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailScreen
import com.edmsplus.mobile.feature.inbox.memos.detail.MemoDetailUiState
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
private fun MemoDetail(dark: Boolean) = PreviewTheme(dark) {
    MemoDetailScreen(
        state = MemoDetailUiState(memo = LoadState.Content(PreviewData.memo), now = PreviewData.now),
        onAction = {},
        navigation = MemoDetailNavigation({}, {}, {}, {}),
        snackbar = SnackbarHostState(),
    )
}

@Preview
@Composable
private fun MemoDetailLightPreview() = MemoDetail(dark = false)

@Preview
@Composable
private fun MemoDetailDarkPreview() = MemoDetail(dark = true)

@Composable
private fun LetterDetail(dark: Boolean) = PreviewTheme(dark) {
    LetterDetailScreen(
        state = LetterDetailUiState(letter = LoadState.Content(PreviewData.letter), now = PreviewData.now),
        onAction = {},
        onBack = {},
        onOpenFile = {},
        snackbar = SnackbarHostState(),
    )
}

@Preview
@Composable
private fun LetterDetailLightPreview() = LetterDetail(dark = false)

@Preview
@Composable
private fun LetterDetailDarkPreview() = LetterDetail(dark = true)

@Composable
private fun CircularDetail(dark: Boolean) = PreviewTheme(dark) {
    CircularDetailScreen(
        state = CircularDetailUiState(circular = LoadState.Content(PreviewData.circular), now = PreviewData.now),
        onAction = {},
        onBack = {},
        onOpenFile = {},
        snackbar = SnackbarHostState(),
    )
}

@Preview
@Composable
private fun CircularDetailLightPreview() = CircularDetail(dark = false)

@Preview
@Composable
private fun CircularDetailDarkPreview() = CircularDetail(dark = true)

@Composable
private fun NewMemo(dark: Boolean) = PreviewTheme(dark) {
    NewMemoScreen(
        state = NewMemoUiState(
            restoring = false,
            form = MemoForm(to = listOf(PreviewData.sender), subject = "Budget review", message = "Please review."),
            recipientCount = 1,
            saveStatus = SaveStatus.Saved,
        ),
        onAction = {},
        scrollState = rememberScrollState(),
        fieldOffsets = mutableMapOf(),
        snackbar = SnackbarHostState(),
        onViewSent = {},
        onDone = {},
    )
}

@Preview
@Composable
private fun NewMemoLightPreview() = NewMemo(dark = false)

@Preview
@Composable
private fun NewMemoDarkPreview() = NewMemo(dark = true)
