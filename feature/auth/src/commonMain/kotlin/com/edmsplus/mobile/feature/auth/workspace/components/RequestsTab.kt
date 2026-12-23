package com.edmsplus.mobile.feature.auth.workspace.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CardListSkeleton
import com.edmsplus.mobile.core.designsystem.components.DataErrorState
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_cancel_request
import com.edmsplus.mobile.feature.auth.resources.auth_request_sent
import com.edmsplus.mobile.feature.auth.resources.auth_requests_empty_message
import com.edmsplus.mobile.feature.auth.resources.auth_requests_empty_title
import com.edmsplus.mobile.feature.auth.resources.auth_status_approved
import com.edmsplus.mobile.feature.auth.resources.auth_status_cancelled
import com.edmsplus.mobile.feature.auth.resources.auth_status_pending
import com.edmsplus.mobile.feature.auth.resources.auth_status_rejected
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RequestsTab(
    requests: LoadState<List<JoinRequest>>,
    busyId: JoinRequestId?,
    onCancel: (JoinRequest) -> Unit,
    onRetry: () -> Unit,
    contentPadding: PaddingValues,
) {
    val dates = remember { RelativeDateFormatter() }
    when (requests) {
        LoadState.Loading -> CardListSkeleton(Modifier.padding(contentPadding))
        is LoadState.Failed -> DataErrorState(requests.error, onRetry)
        is LoadState.Content -> if (requests.value.isEmpty()) {
            EmptyState(
                title = stringResource(Res.string.auth_requests_empty_title),
                message = stringResource(Res.string.auth_requests_empty_message),
                icon = EdmsIcons.Send,
            )
        } else {
            LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(requests.value, key = { it.id.value }) { request ->
                    RequestCard(request, dates.format(request.requestedAt), busyId == request.id, busyId == null, onCancel)
                }
            }
        }
    }
}

@Composable
private fun RequestCard(request: JoinRequest, requestedAt: String, busy: Boolean, enabled: Boolean, onCancel: (JoinRequest) -> Unit) {
    val (label, tone) = when (request.status) {
        JoinRequestStatus.PENDING -> stringResource(Res.string.auth_status_pending) to Tone.Warning
        JoinRequestStatus.APPROVED -> stringResource(Res.string.auth_status_approved) to Tone.Success
        JoinRequestStatus.REJECTED -> stringResource(Res.string.auth_status_rejected) to Tone.Danger
        JoinRequestStatus.CANCELLED -> stringResource(Res.string.auth_status_cancelled) to Tone.Neutral
    }
    EdmsCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
            Column(Modifier.weight(1f)) {
                Text(request.workspaceName, style = EdmsTheme.typography.subheading, color = EdmsTheme.colors.text)
                Text(
                    stringResource(Res.string.auth_request_sent, requestedAt),
                    style = EdmsTheme.typography.bodySmall,
                    color = EdmsTheme.colors.textMuted,
                )
            }
            StatusPill(label, tone = tone)
        }
        if (request.message.isNotBlank()) {
            Text(
                request.message,
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.text,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = EdmsTheme.spacing.sm),
            )
        }
        if (request.status == JoinRequestStatus.PENDING) {
            EdmsButton(
                text = stringResource(Res.string.auth_cancel_request),
                onClick = { onCancel(request) },
                modifier = Modifier.fillMaxWidth().padding(top = EdmsTheme.spacing.md),
                style = ButtonStyle.Secondary,
                enabled = enabled,
                loading = busy,
            )
        }
    }
}
