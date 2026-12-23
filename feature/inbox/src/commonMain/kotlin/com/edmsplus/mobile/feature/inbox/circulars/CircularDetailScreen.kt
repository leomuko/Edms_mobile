package com.edmsplus.mobile.feature.inbox.circulars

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
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.Circular
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CircularDetail
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.ui.BodyText
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.messageRes
import com.edmsplus.mobile.feature.inbox.common.AttachmentsSection
import com.edmsplus.mobile.feature.inbox.common.HeaderField
import com.edmsplus.mobile.feature.inbox.common.HeaderText
import com.edmsplus.mobile.feature.inbox.common.StatusLine
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_acknowledge
import com.edmsplus.mobile.feature.inbox.resources.inbox_circular_title
import com.edmsplus.mobile.feature.inbox.resources.inbox_date
import com.edmsplus.mobile.feature.inbox.resources.inbox_done_circular_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_expires
import com.edmsplus.mobile.feature.inbox.resources.inbox_from
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_acknowledge_pending
import com.edmsplus.mobile.feature.inbox.resources.inbox_letter_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_reference
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CircularDetailRoute(key: CircularDetail, navigator: AppNavigator) {
    val viewModel = koinViewModel<CircularDetailViewModel>(parameters = { parametersOf(key.circularId) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        val text = when (effect) {
            CircularDetailEffect.Acknowledged -> getString(Res.string.inbox_done_circular_acknowledged)
            is CircularDetailEffect.Failed -> getString(effect.error.messageRes)
        }
        scope.launch { snackbar.showSnackbar(text) }
    }
    CircularDetailScreen(state, viewModel::onAction, navigator::back, { navigator.navigate(Preview(it)) }, snackbar)
}

@Composable
internal fun CircularDetailScreen(
    state: CircularDetailUiState,
    onAction: (CircularDetailAction) -> Unit,
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.inbox_circular_title), onBack = onBack) },
        bottomBar = {
            if (state.canAcknowledge) {
                BottomActionBar {
                    EdmsButton(
                        stringResource(Res.string.inbox_acknowledge),
                        onClick = { onAction(CircularDetailAction.Acknowledge) },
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
            state = state.circular,
            onRetry = { onAction(CircularDetailAction.Retry) },
            modifier = Modifier.padding(padding).fillMaxSize(),
            skeleton = { DetailSkeleton() },
        ) { circular ->
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(EdmsTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.lg),
            ) {
                CircularDocument(circular, onOpenFile)
            }
        }
    }
}

@Composable
private fun CircularDocument(circular: Circular, onOpenFile: (String) -> Unit) {
    Text(
        circular.subject,
        style = EdmsTheme.typography.heading,
        color = EdmsTheme.colors.text,
        modifier = Modifier.semantics { heading() },
    )
    EdmsCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
            HeaderField(stringResource(Res.string.inbox_from)) {
                HeaderText("${circular.sender.name}, ${circular.sender.department}")
            }
            HeaderField(stringResource(Res.string.inbox_date)) { HeaderText(DateText.date(circular.sentAt)) }
            HeaderField(stringResource(Res.string.inbox_reference)) { HeaderText(circular.reference) }
            circular.expiresAt?.let { HeaderField(stringResource(Res.string.inbox_expires)) { HeaderText(DateText.date(it)) } }
        }
    }
    EdmsDivider()
    BodyText(circular.body)
    AttachmentsSection(circular.attachments, onOpen = { onOpenFile(it.fileId.value) })
    if (circular.requiresAcknowledgement) {
        val acknowledgedAt = circular.acknowledgedAt
        if (acknowledgedAt != null) {
            StatusLine(stringResource(Res.string.inbox_letter_acknowledged, DateText.dateTime(acknowledgedAt)), Tone.Success, EdmsIcons.CircleCheck)
        } else {
            StatusLine(stringResource(Res.string.inbox_letter_acknowledge_pending), Tone.Warning, EdmsIcons.Clock)
        }
    }
}
