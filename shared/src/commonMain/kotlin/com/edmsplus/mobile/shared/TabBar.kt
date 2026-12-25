package com.edmsplus.mobile.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.home.BadgeCounts
import com.edmsplus.mobile.core.navigation.Tab
import com.edmsplus.mobile.shared.resources.Res
import com.edmsplus.mobile.shared.resources.tab_documents
import com.edmsplus.mobile.shared.resources.tab_home
import com.edmsplus.mobile.shared.resources.tab_home_description
import com.edmsplus.mobile.shared.resources.tab_inbox
import com.edmsplus.mobile.shared.resources.tab_inbox_description
import com.edmsplus.mobile.shared.resources.tab_more
import com.edmsplus.mobile.shared.resources.tab_work
import com.edmsplus.mobile.shared.resources.tab_work_description
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The number a tab shows as a badge. Zero hides it. */
internal fun BadgeCounts.forTab(tab: Tab): Int = when (tab) {
    Tab.Home -> home
    Tab.Inbox -> inbox
    Tab.Work -> workflowsAwaiting
    Tab.Documents, Tab.More -> 0
}

internal val NoBadges = BadgeCounts(0, 0, 0, 0, 0, 0, 0, 0)

// Five labels have to fit one row; beyond this the label ellipsizes and the full name stays in the
// TalkBack description, so 200% text size cannot push the bar off the screen.
private const val MaxBarFontScale = 1.15f

@Composable
internal fun TabBar(selected: Tab, badges: BadgeCounts, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MaxBarFontScale)),
    ) {
        NavigationBar(
            modifier = modifier,
            containerColor = EdmsTheme.colors.surface,
            contentColor = EdmsTheme.colors.textMuted,
        ) {
            Tab.entries.forEach { tab ->
                val count = badges.forTab(tab)
                val label = stringResource(tab.label())
                val description = tab.countDescription()?.takeIf { count > 0 }
                    ?.let { pluralStringResource(it, count, count) } ?: label
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    // Set on the item: Material drops the icon's own semantics when there is a label.
                    modifier = Modifier.semantics { contentDescription = description },
                    icon = {
                        Box {
                            Icon(tab.icon(), contentDescription = null)
                            if (count > 0) {
                                CountBadge(count, Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-8).dp))
                            }
                        }
                    },
                    // The item already carries the full description, so the label is not read twice.
                    label = {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = EdmsTheme.colors.onPrimaryContainer,
                        selectedTextColor = EdmsTheme.colors.primary,
                        indicatorColor = EdmsTheme.colors.primaryContainer,
                        unselectedIconColor = EdmsTheme.colors.textMuted,
                        unselectedTextColor = EdmsTheme.colors.textMuted,
                    ),
                )
            }
        }
    }
}

private fun Tab.icon(): ImageVector = when (this) {
    Tab.Home -> EdmsIcons.House
    Tab.Documents -> EdmsIcons.FolderOpen
    Tab.Inbox -> EdmsIcons.Inbox
    Tab.Work -> EdmsIcons.ClipboardCheck
    Tab.More -> EdmsIcons.Ellipsis
}

private fun Tab.label(): StringResource = when (this) {
    Tab.Home -> Res.string.tab_home
    Tab.Documents -> Res.string.tab_documents
    Tab.Inbox -> Res.string.tab_inbox
    Tab.Work -> Res.string.tab_work
    Tab.More -> Res.string.tab_more
}

private fun Tab.countDescription(): PluralStringResource? = when (this) {
    Tab.Home -> Res.plurals.tab_home_description
    Tab.Inbox -> Res.plurals.tab_inbox_description
    Tab.Work -> Res.plurals.tab_work_description
    Tab.Documents, Tab.More -> null
}
