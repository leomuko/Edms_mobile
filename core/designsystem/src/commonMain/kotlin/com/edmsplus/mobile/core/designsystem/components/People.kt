package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.initialsOf
import com.edmsplus.mobile.core.designsystem.util.stableIndex

/** What the design system needs to draw a person. Features map their domain model to this. */
@Immutable
data class PersonUi(
    val id: String,
    val name: String,
    /** Job title or department, shown under the name. */
    val subtitle: String? = null,
    /** Keeps the avatar colour stable. Defaults to the id. */
    val colorKey: String = id,
)

/** Initials on a stable tint (the same person always gets the same colour). Text contrast is at least 4.5:1. */
@Composable
fun Avatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    colorKey: String = name,
    contentDescription: String? = null,
) {
    val colors = EdmsTheme.colors
    val tint = remember(colors, colorKey) { colors.tints[stableIndex(colorKey, colors.tints.size)] }
    val fontSize = with(LocalDensity.current) { (size * 0.38f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.container)
            .let {
                if (contentDescription != null) it.semantics { this.contentDescription = contentDescription }
                else it.clearAndSetSemantics { }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initialsOf(name),
            style = EdmsTheme.typography.label.copy(fontSize = fontSize, lineHeight = fontSize),
            color = tint.content,
            maxLines = 1,
        )
    }
}

@Composable
fun Avatar(person: PersonUi, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Avatar(person.name, modifier, size, person.colorKey)
}

/** Overlapping avatars with a "+n" tile after [max]. Reads out as the list of names. */
@Composable
fun AvatarStack(
    people: List<PersonUi>,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    max: Int = 3,
) {
    val shown = people.take(max)
    val extra = people.size - shown.size
    val names = people.joinToString { it.name }
    val ring = EdmsTheme.colors.surface
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = names },
        horizontalArrangement = Arrangement.spacedBy(-(size * 0.3f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        shown.forEach { Avatar(it, Modifier.border(2.dp, ring, CircleShape), size) }
        if (extra > 0) {
            Box(
                modifier = Modifier
                    .size(size)
                    .border(2.dp, ring, CircleShape)
                    .clip(CircleShape)
                    .background(EdmsTheme.colors.neutral.container),
                contentAlignment = Alignment.Center,
            ) {
                val fontSize = with(LocalDensity.current) { (size * 0.34f).toSp() }
                Text(
                    "+$extra",
                    style = EdmsTheme.typography.label.copy(fontSize = fontSize, lineHeight = fontSize),
                    color = EdmsTheme.colors.neutral.content,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * A person in a list or picker. When [selected] is non-null a round tick shows the selection.
 * A disabled row shows [disabledReason] instead of the subtitle.
 */
@Composable
fun PersonRow(
    person: PersonUi,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    selected: Boolean? = null,
    enabled: Boolean = true,
    disabledReason: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = EdmsTheme.colors
    val support = if (!enabled && disabledReason != null) disabledReason else person.subtitle
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .let {
                when {
                    onClick == null -> it
                    // A picker row is a checkbox to screen readers, which also announces the ones that can't change.
                    selected != null -> it.toggleable(selected, enabled = enabled, role = Role.Checkbox) { onClick() }
                    enabled -> it.clickable(onClick = onClick)
                    else -> it
                }
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Avatar(person)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                person.name,
                style = EdmsTheme.typography.bodyStrong,
                color = if (enabled) colors.text else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (support != null) {
                Text(support, style = EdmsTheme.typography.bodySmall, color = colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
        if (selected != null) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surface)
                    .border(2.dp, if (selected) colors.primary else colors.textMuted, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(EdmsIcons.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}
