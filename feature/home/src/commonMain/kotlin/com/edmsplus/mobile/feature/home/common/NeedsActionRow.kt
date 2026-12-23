package com.edmsplus.mobile.feature.home.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.ActionRequired
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_action_acknowledge
import com.edmsplus.mobile.feature.home.resources.home_action_approve
import com.edmsplus.mobile.feature.home.resources.home_action_reply
import com.edmsplus.mobile.feature.home.resources.home_action_sign
import com.edmsplus.mobile.feature.home.resources.home_due
import com.edmsplus.mobile.feature.home.resources.home_from_department
import com.edmsplus.mobile.feature.home.resources.home_no_due_date
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

/** From this font scale on, the action pill sits under the text so it does not squeeze it. */
private const val STACKED_FONT_SCALE = 1.3f

internal fun stacksActionPill(fontScale: Float): Boolean = fontScale >= STACKED_FONT_SCALE

/** True once the deadline passed, also when the list was loaded before it did. */
internal fun NeedsActionItem.isOverdueAt(now: Instant): Boolean =
    bucket == ActionBucket.OVERDUE || dueAt?.let { it < now } == true

/** One "needs your action" line, used on Home and on the full list. */
@Composable
internal fun NeedsActionRow(
    item: NeedsActionItem,
    now: Instant,
    zone: TimeZone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overdue = item.isOverdueAt(now)
    val stacked = stacksActionPill(LocalDensity.current.fontScale)
    val colors = EdmsTheme.colors
    val tone = if (overdue) Tone.Danger else Tone.Info
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.md),
        verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md),
    ) {
        IconTile(item.kind.icon(), tone = tone)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                item.title,
                style = EdmsTheme.typography.bodyStrong,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(Res.string.home_from_department, item.fromName, item.department),
                style = EdmsTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = if (stacked) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                dueText(item, overdue, now, zone),
                style = EdmsTheme.typography.label,
                color = if (overdue) colors.danger.content else colors.textMuted,
            )
            if (stacked) {
                StatusPill(item.required.label(), Modifier.padding(top = EdmsTheme.spacing.xs), tone = tone)
            }
        }
        if (!stacked) StatusPill(item.required.label(), tone = tone)
    }
}

@Composable
private fun dueText(item: NeedsActionItem, overdue: Boolean, now: Instant, zone: TimeZone): String {
    val due = item.dueAt ?: return stringResource(Res.string.home_no_due_date)
    if (overdue) return latenessOf(due, now, zone).text()
    val clock = object : Clock {
        override fun now() = now
    }
    val relative = RelativeDateFormatter(clock) { zone }.format(due)
    return stringResource(Res.string.home_due, relative.lowercaseRelativeWord())
}

/** "In 5 min" and "Tomorrow" read mid-sentence after "Due"; dates such as "12 Dec" stay as they are. */
private fun String.lowercaseRelativeWord(): String =
    if (startsWith("In ") || startsWith("Tomorrow")) replaceFirstChar { it.lowercase() } else this

internal fun NeedsActionKind.icon(): ImageVector = when (this) {
    NeedsActionKind.WORKFLOW -> EdmsIcons.Workflow
    NeedsActionKind.MEMO -> EdmsIcons.Mail
    NeedsActionKind.LETTER -> EdmsIcons.FileText
    NeedsActionKind.CIRCULAR -> EdmsIcons.Megaphone
}

@Composable
internal fun ActionRequired.label(): String = stringResource(
    when (this) {
        ActionRequired.APPROVE -> Res.string.home_action_approve
        ActionRequired.SIGN -> Res.string.home_action_sign
        ActionRequired.ACKNOWLEDGE -> Res.string.home_action_acknowledge
        ActionRequired.REPLY -> Res.string.home_action_reply
    },
)
