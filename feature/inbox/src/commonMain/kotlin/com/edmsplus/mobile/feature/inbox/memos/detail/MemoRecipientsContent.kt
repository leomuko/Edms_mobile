package com.edmsplus.mobile.feature.inbox.memos.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.domain.communications.RecipientStatus
import com.edmsplus.mobile.core.ui.DateText
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_pill_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_pill_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_pill_responded
import com.edmsplus.mobile.feature.inbox.resources.inbox_recipient_acknowledged
import com.edmsplus.mobile.feature.inbox.resources.inbox_recipient_pending
import com.edmsplus.mobile.feature.inbox.resources.inbox_recipient_read
import com.edmsplus.mobile.feature.inbox.resources.inbox_recipient_responded
import org.jetbrains.compose.resources.stringResource

/** Who has read, acknowledged or still has to act on a memo the user sent. People who have not read it come first. */
@Composable
internal fun MemoRecipients(recipients: List<RecipientStatus>, modifier: Modifier = Modifier) {
    val ordered = recipients.sortedWith(compareBy({ it.readAt != null }, { it.person.name }))
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.xs)) {
        ordered.forEach { status ->
            val (text, tone) = status.describe()
            PersonRow(
                person = status.person.toUi(subtitle = text),
                trailing = { StatusPill(text = statusLabel(status), tone = tone) },
            )
            EdmsDivider()
        }
    }
}

@Composable
private fun RecipientStatus.describe(): Pair<String, Tone> {
    respondedAt?.let { return stringResource(Res.string.inbox_recipient_responded, DateText.dateTime(it)) to Tone.Success }
    acknowledgedAt?.let { return stringResource(Res.string.inbox_recipient_acknowledged, DateText.dateTime(it)) to Tone.Success }
    readAt?.let { return stringResource(Res.string.inbox_recipient_read, DateText.dateTime(it)) to Tone.Info }
    return stringResource(Res.string.inbox_recipient_pending) to Tone.Neutral
}

/** The pill carries the short word so the state is readable without the colour. */
@Composable
private fun statusLabel(status: RecipientStatus): String = when {
    status.respondedAt != null -> stringResource(Res.string.inbox_pill_responded)
    status.acknowledgedAt != null -> stringResource(Res.string.inbox_pill_acknowledged)
    status.readAt != null -> stringResource(Res.string.inbox_pill_read)
    else -> stringResource(Res.string.inbox_recipient_pending)
}
