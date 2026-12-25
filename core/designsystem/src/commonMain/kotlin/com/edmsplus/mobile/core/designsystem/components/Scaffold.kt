package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_back
import com.edmsplus.mobile.core.designsystem.resources.ds_notifications
import com.edmsplus.mobile.core.designsystem.resources.ds_profile
import com.edmsplus.mobile.core.designsystem.util.isKeyboardCrowding
import org.jetbrains.compose.resources.stringResource

/**
 * Screen frame. Edge to edge: the top bar pads for the status bar, the bottom bar for the navigation bar and keyboard,
 * and the content lambda receives the padding to apply to its list (`contentPadding = padding`).
 * In landscape the content also stays clear of a camera cut-out at the side, while bar backgrounds run edge to edge.
 * A screen that draws up to the edges itself, like the file viewer, passes `contentClearOfSides = false`.
 * Inside a screen that already sits above the app tab bar, pass `contentWindowInsets = WindowInsets(0)`.
 */
@Composable
fun EdmsScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    containerColor: Color = EdmsTheme.colors.background,
    contentWindowInsets: WindowInsets = ScaffoldDefaults.contentWindowInsets,
    contentClearOfSides: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val sides = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        floatingActionButton = { Box(sides) { floatingActionButton() } },
        snackbarHost = { Box(sides) { snackbarHost() } },
        containerColor = containerColor,
        contentColor = EdmsTheme.colors.text,
        contentWindowInsets = contentWindowInsets.only(WindowInsetsSides.Vertical),
    ) { padding -> Box(if (contentClearOfSides) sides else Modifier) { content(padding) } }
}

@Composable
private fun TopBarFrame(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val colors = EdmsTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * Title bar with optional back arrow and trailing actions. Titles wrap to two lines then ellipsise.
 *
 * On a short window it steps aside while the keyboard is up, like [BottomActionBar], so the field keeps its full height.
 */
@Composable
fun EdmsTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    if (isKeyboardCrowding()) return
    TopBarFrame(modifier) {
        if (onBack != null) {
            EdmsIconButton(EdmsIcons.ArrowLeft, stringResource(Res.string.ds_back), onBack)
        } else {
            Box(Modifier.size(12.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                title,
                style = EdmsTheme.typography.heading,
                color = EdmsTheme.colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(subtitle, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
    }
}

/** Bar for tab roots: wordmark, bell with unread badge, and the user's avatar. */
@Composable
fun HomeTopBar(
    userName: String,
    unreadNotifications: Int,
    onNotificationsClick: () -> Unit,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarColorKey: String = userName,
) {
    TopBarFrame(modifier) {
        EdmsWordmark(modifier = Modifier.padding(start = 12.dp).weight(1f), height = 26.dp)
        Box {
            EdmsIconButton(EdmsIcons.Bell, stringResource(Res.string.ds_notifications), onNotificationsClick)
            if (unreadNotifications > 0) {
                CountBadge(
                    unreadNotifications,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 2.dp),
                    containerColor = EdmsTheme.colors.dangerSolid,
                    contentColor = EdmsTheme.colors.onDangerSolid,
                )
            }
        }
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.IconButton(onClick = onAvatarClick) {
                Avatar(userName, size = 32.dp, colorKey = avatarColorKey, contentDescription = stringResource(Res.string.ds_profile))
            }
        }
    }
}

/**
 * Sticky bottom bar for the primary action. Pads for the navigation bar and keyboard.
 *
 * On a short window it steps aside while the keyboard is up, or the field being typed in would have no room.
 * Give a screen with fields `Modifier.aboveKeyboard(padding)`. A bar that holds the field itself sets [staysWithKeyboard].
 */
@Composable
fun BottomActionBar(
    modifier: Modifier = Modifier,
    staysWithKeyboard: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    if (!staysWithKeyboard && isKeyboardCrowding()) return
    val colors = EdmsTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(colors.surface)) {
        EdmsDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Extended floating action button. Collapses to the icon when [expanded] is false (for example while scrolling). */
@Composable
fun EdmsFab(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        expanded = expanded,
        // Material hides the text from screen readers, so the icon names the button.
        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp)) },
        text = { Text(label, style = EdmsTheme.typography.button) },
        shape = EdmsTheme.shapes.tile,
        containerColor = EdmsTheme.colors.primary,
        contentColor = EdmsTheme.colors.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(3.dp, 3.dp, 3.dp, 3.dp),
    )
}

/** "EDMS" in Outfit bold with the blue plus. Uses the navy brand colour in light theme and the foreground colour in dark. */
@Composable
fun EdmsWordmark(modifier: Modifier = Modifier, height: Dp = 28.dp) {
    val colors = EdmsTheme.colors
    val textColor = if (colors.isDark) colors.text else colors.brandNavy
    val fontSize = with(LocalDensity.current) { (height * 0.82f).toSp() }
    val plusSize = height * 0.62f
    Row(
        modifier = modifier.semantics { contentDescription = "EDMS+" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "EDMS",
            style = EdmsTheme.typography.display.copy(fontSize = fontSize, lineHeight = fontSize * 1.15f, letterSpacing = (-0.5).sp),
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
        val primary = colors.primary
        Canvas(Modifier.padding(start = 2.dp, bottom = height * 0.08f).size(plusSize)) {
            val w = size.width * 0.24f
            drawLine(primary, Offset(size.width / 2, w / 2), Offset(size.width / 2, size.height - w / 2), w, StrokeCap.Round)
            drawLine(primary, Offset(w / 2, size.height / 2), Offset(size.width - w / 2, size.height / 2), w, StrokeCap.Round)
        }
    }
}
