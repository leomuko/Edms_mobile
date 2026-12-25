package com.edmsplus.mobile.feature.inbox.letters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.Addressee
import com.edmsplus.mobile.core.domain.communications.Letter
import com.edmsplus.mobile.core.domain.communications.LetterDirection
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.LetterDetail
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.ui.BodyText
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.common.AttachmentsSection
import com.edmsplus.mobile.feature.inbox.common.HeaderField
import com.edmsplus.mobile.feature.inbox.common.HeaderText
import com.edmsplus.mobile.feature.inbox.common.InboxNotice
import com.edmsplus.mobile.feature.inbox.common.InboxNotices
import com.edmsplus.mobile.feature.inbox.common.StatusLine
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge
import com.edmsplus.mobile.feature.inbox.resources.inbox_date
import com.edmsplus.mobile.feature.inbox.resources.inbox_done_letter_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_expires
import com.edmsplus.mobile.feature.inbox.resources.inbox_from
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_acknowledge_pending
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_registered_by
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_mark_unread
import com.edmsplus.mobile.feature.inbox.resources.inbox_menu_pdf
import com.edmsplus.mobile.feature.inbox.resources.inbox_reference
import com.edmsplus.mobile.feature.inbox.resources.inbox_to
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun LetterDetailRoute(key: LetterDetail, navigator: AppNavigator) {
    val viewModel = koinViewModel<LetterDetailViewModel>(parameters = { parametersOf(key.letterId) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val notices = koinInject<InboxNotices>()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            LetterDetailEffect.Acknowledged -> {
                val text = getString(Res.string.inbox_done_letter_acknowledged)
                scope.launch { snackbar.showSnackbar(text) }
            }
            LetterDetailEffect.MarkedUnread -> {
                // Staying would mark it read again, so the letter closes, as for memos.
                notices.post(InboxNotice.MarkedUnread)
                navigator.back()
            }
            is LetterDetailEffect.Failed -> {
                val text = getString(effect.error.messageRes)
                scope.launch { snackbar.showSnackbar(text) }
            }
        }
    }
    LetterDetailScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = navigator::back,
        onOpenFile = { navigator.navigate(Preview(it)) },
        snackbar = snackbar,
    )
}

@Composable
internal fun LetterDetailScreen(
    state: LetterDetailUiState,
    onAction: (LetterDetailAction) -> Unit,
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val letter = (state.letter as? LoadState.Content)?.value
    EdmsScaffold(
        modifier = modifier,
        topBar = {
            EdmsTopBar(stringResource(Res.string.inbox_letter_title), onBack = onBack) {
                if (letter != null) {
                    OverflowMenu(
                        buildList {
                            add(MenuAction(stringResource(Res.string.inbox_menu_pdf), { onOpenFile(letter.pdfFileId.value) }, EdmsIcons.FileText))
                            if (state.canMarkUnread) {
                                add(MenuAction(stringResource(Res.string.inbox_mark_unread), { onAction(LetterDetailAction.MarkUnread) }, EdmsIcons.Mail))
                            }
                        },
                    )
                }
            }
        },
        bottomBar = {
            if (state.canAcknowledge) {
                BottomActionBar {
                    EdmsButton(
                        stringResource(Res.string.inbox_acknowledge),
                        onClick = { onAction(LetterDetailAction.Acknowledge) },
                        modifier = Modifier.weight(1f),
                        loading = state.acknowledging,
                        leadingIcon = EdmsIcons.Check,
                    )
                }
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbar) },
    ) { padding ->
        StateHost(
            state = state.letter,
            onRetry = { onAction(LetterDetailAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { loaded ->
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
            ) {
                LetterDocument(loaded, onOpenFile)
            }
        }
    }
}

/** The letter as printed: addressee block at the top, reference and date, subject, body. */
@Composable
private fun LetterDocument(letter: Letter, onOpenFile: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg)) {
        EdmsCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
                HeaderField(stringResource(Res.string.inbox_from)) { AddresseeBlock(letter.from) }
                HeaderField(stringResource(Res.string.inbox_to)) { AddresseeBlock(letter.to) }
                HeaderField(stringResource(Res.string.inbox_reference)) { HeaderText(letter.reference) }
                HeaderField(stringResource(Res.string.inbox_date)) { HeaderText(DateText.date(letter.sentAt)) }
                letter.expiresAt?.let { expiresAt ->
                    HeaderField(stringResource(Res.string.inbox_expires)) { HeaderText(DateText.date(expiresAt)) }
                }
            }
        }
        Text(
            letter.subject,
            style = EdmsTheme.typography.heading,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        EdmsDivider()
        BodyText(letter.body)
        AttachmentsSection(letter.attachments, onOpen = { onOpenFile(it.fileId.value) })
        Text(
            stringResource(Res.string.inbox_letter_registered_by, letter.registeredBy.name),
            style = EdmsTheme.typography.bodySmall,
            color = EdmsTheme.colors.textMuted,
        )
        if (letter.direction == LetterDirection.IN_TRAY && letter.requiresAcknowledgement) {
            val acknowledgedAt = letter.acknowledgedAt
            if (acknowledgedAt != null) {
                StatusLine(stringResource(Res.string.inbox_letter_acknowledged, DateText.dateTime(acknowledgedAt)), Tone.Success, EdmsIcons.CircleCheck)
            } else {
                StatusLine(stringResource(Res.string.inbox_letter_acknowledge_pending), Tone.Warning, EdmsIcons.Clock)
            }
        }
    }
}

@Composable
private fun AddresseeBlock(addressee: Addressee) {
    Column {
        Text(addressee.name, style = EdmsTheme.typography.bodyStrong, color = EdmsTheme.colors.text)
        addressee.title?.let { Text(it, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text) }
        Text(addressee.organization, style = EdmsTheme.typography.body, color = EdmsTheme.colors.text)
        addressee.addressLines.forEach { Text(it, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted) }
    }
}
