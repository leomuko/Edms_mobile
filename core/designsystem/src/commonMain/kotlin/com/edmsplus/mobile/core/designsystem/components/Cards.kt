package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_priority_high
import com.edmsplus.mobile.core.designsystem.resources.ds_priority_low
import com.edmsplus.mobile.core.designsystem.resources.ds_priority_normal
import com.edmsplus.mobile.core.designsystem.resources.ds_priority_urgent
import org.jetbrains.compose.resources.stringResource

/** White card with a 1 dp border and 12 dp radius. No shadow. Clickable when [onClick] is set. */
@Composable
fun EdmsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = EdmsTheme.colors
    val inner: @Composable () -> Unit = { Column(Modifier.padding(contentPadding), content = content) }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = EdmsTheme.shapes.medium,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            content = inner,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = EdmsTheme.shapes.medium,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.border),
            content = inner,
        )
    }
}

@Composable
fun EdmsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = EdmsTheme.colors.border)
}

/**
 * Generic list row: optional [leading] (avatar, icon tile), title, subtitle, small [meta] line and [trailing].
 * Titles wrap to two lines and then ellipsise.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    meta: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleStrong: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
    val colors = EdmsTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = if (titleStrong) EdmsTheme.typography.bodyStrong else EdmsTheme.typography.body,
                color = colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (meta != null) {
                Text(meta, style = EdmsTheme.typography.label, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}

/** Small upper-case group label with an optional action ("See all (12)"). Marked as a heading for screen readers. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = EdmsTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title.uppercase(),
            style = EdmsTheme.typography.overline,
            color = colors.textMuted,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            EdmsButton(actionLabel, onClick = onAction, style = ButtonStyle.Text)
        }
    }
}

/** A coloured tinted tile holding an icon. Used for type icons in lists and sheet headers. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Info,
    size: Dp = 40.dp,
) {
    val tint = EdmsTheme.colors.tone(tone)
    Box(
        modifier = modifier.size(size).clip(EdmsTheme.shapes.medium).background(tint.container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint.content, modifier = Modifier.size(size * 0.5f))
    }
}

/** Status as a pill. Always carries text; add [icon] where colour must not be the only cue. */
@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Neutral,
    icon: ImageVector? = null,
) {
    val tint = EdmsTheme.colors.tone(tone)
    Row(
        modifier = modifier
            .clip(EdmsTheme.shapes.pill)
            .background(tint.container)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = tint.content, modifier = Modifier.size(12.dp))
        Text(text, style = EdmsTheme.typography.label, color = tint.content, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

enum class PriorityLevel(val tone: Tone) { Low(Tone.Neutral), Normal(Tone.Info), High(Tone.Warning), Urgent(Tone.Danger) }

/** Dot plus label. Use the (label, tone) overload for task priorities P1 to P4. */
@Composable
fun PriorityTag(label: String, tone: Tone, modifier: Modifier = Modifier) {
    val tint = EdmsTheme.colors.tone(tone)
    Row(
        modifier = modifier
            .clip(EdmsTheme.shapes.small)
            .background(tint.container)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tint.content))
        Text(label, style = EdmsTheme.typography.label, color = tint.content, maxLines = 1)
    }
}

@Composable
fun PriorityTag(level: PriorityLevel, modifier: Modifier = Modifier) {
    val label = stringResource(
        when (level) {
            PriorityLevel.Low -> Res.string.ds_priority_low
            PriorityLevel.Normal -> Res.string.ds_priority_normal
            PriorityLevel.High -> Res.string.ds_priority_high
            PriorityLevel.Urgent -> Res.string.ds_priority_urgent
        },
    )
    PriorityTag(label, level.tone, modifier)
}

/** Unread or pending count. Shows "99+" above 99 and nothing when [count] is zero. */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = EdmsTheme.colors.primary,
    contentColor: Color = EdmsTheme.colors.onPrimary,
) {
    if (count <= 0) return
    // The badge sits on top of an icon, so it grows only a little with the text size and never hides it.
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MaxBadgeFontScale))) {
        CountBadgeContent(count, modifier, containerColor, contentColor)
    }
}

private const val MaxBadgeFontScale = 1.2f

@Composable
private fun CountBadgeContent(count: Int, modifier: Modifier, containerColor: Color, contentColor: Color) {
    Box(
        modifier = modifier
            .heightIn(min = 18.dp)
            .clip(EdmsTheme.shapes.pill)
            .background(containerColor)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > 99) "99+" else count.toString(),
            style = EdmsTheme.typography.label,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** Inline message block: warnings above forms, "Your approval is needed", demo notices. */
@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Info,
    title: String? = null,
    icon: ImageVector = when (tone) {
        Tone.Success -> EdmsIcons.CircleCheck
        Tone.Warning -> EdmsIcons.TriangleAlert
        Tone.Danger -> EdmsIcons.CircleAlert
        else -> EdmsIcons.Info
    },
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tint = EdmsTheme.colors.tone(tone)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(EdmsTheme.shapes.medium)
            .background(tint.container)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint.content, modifier = Modifier.padding(top = 1.dp).size(20.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (title != null) Text(title, style = EdmsTheme.typography.bodyStrong, color = tint.content)
            Text(text, style = EdmsTheme.typography.bodySmall, color = tint.content)
            if (actionLabel != null && onAction != null) {
                Text(
                    actionLabel,
                    style = EdmsTheme.typography.button,
                    color = tint.content,
                    modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onAction).padding(top = 12.dp),
                )
            }
        }
    }
}
