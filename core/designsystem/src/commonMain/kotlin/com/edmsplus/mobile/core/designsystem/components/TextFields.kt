package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_clear
import com.edmsplus.mobile.core.designsystem.resources.ds_counter
import com.edmsplus.mobile.core.designsystem.resources.ds_hide_password
import com.edmsplus.mobile.core.designsystem.resources.ds_search
import com.edmsplus.mobile.core.designsystem.resources.ds_show_password
import com.edmsplus.mobile.core.designsystem.util.visibleWhenFocused
import org.jetbrains.compose.resources.stringResource

/**
 * Label above, bordered field, helper or error text below. Shared by the text, date and search fields.
 * The error line carries an icon so it is not signalled by colour alone.
 */
@Composable
internal fun FieldContainer(
    modifier: Modifier,
    label: String?,
    helper: String?,
    error: String?,
    counter: String?,
    focused: Boolean,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    minHeight: Dp = 48.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = EdmsTheme.colors
    val borderColor = when {
        error != null -> colors.danger.content
        focused -> colors.primary
        else -> colors.border
    }
    val borderWidth = if (focused || error != null) 2.dp else 1.dp
    Column(modifier = modifier) {
        if (label != null) {
            // The control itself carries the label for screen readers, so this copy would be read twice.
            Text(label, modifier = Modifier.clearAndSetSemantics {}, style = EdmsTheme.typography.bodySmall, color = colors.text)
            Spacer(Modifier.size(6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .clip(EdmsTheme.shapes.medium)
                .border(BorderStroke(borderWidth, borderColor), EdmsTheme.shapes.medium)
                .let { if (onClick != null) it.clickable(enabled = enabled, onClick = onClick) else it }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        if (error != null || helper != null || counter != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (error != null) {
                        Icon(
                            EdmsIcons.CircleAlert,
                            contentDescription = null,
                            tint = colors.danger.content,
                            modifier = Modifier.padding(top = 1.dp).size(16.dp),
                        )
                        Text(error, style = EdmsTheme.typography.bodySmall, color = colors.danger.content)
                    } else if (helper != null) {
                        Text(helper, style = EdmsTheme.typography.bodySmall, color = colors.textMuted)
                    }
                }
                if (counter != null) {
                    Text(counter, style = EdmsTheme.typography.bodySmall, color = colors.textMuted)
                }
            }
        }
    }
}

/**
 * Single or multi line text input. [error] wins over [helper]. Set [maxLength] to cap input and show a counter.
 * [isPassword] adds the show/hide toggle.
 */
@Composable
fun EdmsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    maxLength: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null,
) {
    val colors = EdmsTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val effectiveKeyboard = if (isPassword) {
        keyboardOptions.copy(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)
    } else {
        keyboardOptions
    }
    val counter = maxLength?.let { stringResource(Res.string.ds_counter, value.length, it) }

    FieldContainer(
        modifier = modifier.visibleWhenFocused(),
        label = label,
        helper = helper,
        error = error,
        counter = counter,
        focused = focused,
        enabled = enabled,
        minHeight = if (minLines == 1) 48.dp else 96.dp,
    ) {
        val name = label ?: placeholder
        var edited by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
        BasicTextField(
            value = edited.withText(value),
            onValueChange = { next ->
                if (fitsLimit(next.text.length, value.length, maxLength)) {
                    edited = next
                    if (next.text != value) onValueChange(next.text)
                }
            },
            modifier = Modifier
                .weight(1f)
                .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
                .semantics {
                    if (name != null) contentDescription = name
                    if (error != null) error(error)
                },
            enabled = enabled,
            readOnly = readOnly,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = EdmsTheme.typography.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = effectiveKeyboard,
            keyboardActions = keyboardActions,
            visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
            interactionSource = interaction,
            // The icon and the padding are part of the field, so tapping them focuses it too.
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (leadingIcon != null) {
                        Icon(leadingIcon, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                modifier = Modifier.clearAndSetSemantics {},
                                style = EdmsTheme.typography.body,
                                color = colors.textMuted,
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
        if (isPassword) {
            EdmsIconButton(
                icon = if (passwordVisible) EdmsIcons.EyeOff else EdmsIcons.Eye,
                contentDescription = stringResource(if (passwordVisible) Res.string.ds_hide_password else Res.string.ds_show_password),
                onClick = { passwordVisible = !passwordVisible },
                tint = colors.textMuted,
            )
        } else if (trailing != null) {
            trailing()
        }
    }
}

/** [text] as the caller set it. A cursor at the end stays at the end, so text filled in for the user can be continued. */
internal fun TextFieldValue.withText(text: String): TextFieldValue = when {
    text == this.text -> this
    selection.collapsed && selection.end == this.text.length -> TextFieldValue(text, TextRange(text.length))
    else -> copy(text = text)
}

/** Text already over the limit can still be shortened. */
internal fun fitsLimit(newLength: Int, currentLength: Int, maxLength: Int?): Boolean =
    maxLength == null || newLength <= maxLength || newLength < currentLength

/** Multi line input with a character counter when [maxLength] is set. */
@Composable
fun EdmsTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    maxLength: Int? = null,
    minLines: Int = 4,
    enabled: Boolean = true,
) {
    EdmsTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        placeholder = placeholder,
        helper = helper,
        error = error,
        enabled = enabled,
        singleLine = false,
        minLines = minLines,
        maxLength = maxLength,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    )
}

/** Search box with a clear button. Pass [autoFocus] on dedicated search screens. */
@Composable
fun EdmsSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(Res.string.ds_search),
    onSearch: (() -> Unit)? = null,
    autoFocus: Boolean = false,
) {
    val requester = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { requester.requestFocus() }
    EdmsTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = EdmsIcons.Search,
        trailing = if (value.isNotEmpty()) {
            {
                EdmsIconButton(
                    icon = EdmsIcons.X,
                    contentDescription = stringResource(Res.string.ds_clear),
                    onClick = { onValueChange("") },
                    tint = EdmsTheme.colors.textMuted,
                )
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        focusRequester = requester,
    )
}
