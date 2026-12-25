package com.edmsplus.mobile.feature.inbox.memos.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.AttachmentRow
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.FileKindUi
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.domain.communications.MemoPriority
import com.edmsplus.mobile.core.domain.communications.RequiredResponse
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.ui.formatFileSize
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.inbox.resources.Res
import com.edmsplus.mobile.feature.inbox.resources.inbox_add_attachment
import com.edmsplus.mobile.feature.inbox.resources.inbox_attachments
import com.edmsplus.mobile.feature.inbox.resources.inbox_error_hours
import com.edmsplus.mobile.feature.inbox.resources.inbox_error_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_error_subject
import com.edmsplus.mobile.feature.inbox.resources.inbox_error_to
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_message
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_priority
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_response
import com.edmsplus.mobile.feature.inbox.resources.inbox_field_subject
import com.edmsplus.mobile.feature.inbox.resources.inbox_hours_helper
import com.edmsplus.mobile.feature.inbox.resources.inbox_hours_label
import com.edmsplus.mobile.feature.inbox.resources.inbox_message_helper
import com.edmsplus.mobile.feature.inbox.resources.inbox_priority_high
import com.edmsplus.mobile.feature.inbox.resources.inbox_priority_low
import com.edmsplus.mobile.feature.inbox.resources.inbox_priority_normal
import com.edmsplus.mobile.feature.inbox.resources.inbox_priority_urgent
import com.edmsplus.mobile.feature.inbox.resources.inbox_recipient_total
import com.edmsplus.mobile.feature.inbox.resources.inbox_remove_attachment
import com.edmsplus.mobile.feature.inbox.resources.inbox_remove_recipient
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_acknowledge
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_feedback
import com.edmsplus.mobile.feature.inbox.resources.inbox_response_none
import com.edmsplus.mobile.feature.inbox.resources.inbox_uploading
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
private fun MemoFieldError.text(): String = stringResource(
    when (this) {
        MemoFieldError.RecipientsRequired -> Res.string.inbox_error_to
        MemoFieldError.SubjectRequired -> Res.string.inbox_error_subject
        MemoFieldError.MessageRequired -> Res.string.inbox_error_message
        MemoFieldError.HoursInvalid -> Res.string.inbox_error_hours
    },
)

/** To or Cc: the chosen people as removable chips, an error line, and a button that opens the picker. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecipientField(
    label: String,
    addLabel: String,
    people: List<Person>,
    error: MemoFieldError?,
    onAdd: () -> Unit,
    onRemove: (Person) -> Unit,
    modifier: Modifier = Modifier,
    footer: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        Text(label, style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        if (people.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
            ) {
                people.forEach { person -> RecipientChipItem(person, onRemove = { onRemove(person) }) }
            }
        }
        EdmsButton(addLabel, onClick = onAdd, style = ButtonStyle.Secondary, leadingIcon = EdmsIcons.UserPlus)
        if (error != null) Text(error.text(), style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.danger.content)
        if (footer != null) Text(footer, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
    }
}

@Composable
private fun RecipientChipItem(person: Person, onRemove: () -> Unit) {
    val description = stringResource(Res.string.inbox_remove_recipient, person.name)
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(EdmsTheme.shapes.pill)
            .background(EdmsTheme.colors.raised)
            .clickable(onClick = onRemove)
            .semantics { contentDescription = description; role = Role.Button }
            .padding(start = EdmsTheme.spacing.sm, end = EdmsTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm),
    ) {
        Avatar(person.toUi(), size = 24.dp)
        Text(person.name, style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.text)
        Icon(EdmsIcons.X, contentDescription = null, tint = EdmsTheme.colors.textMuted, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun SubjectField(form: MemoForm, error: MemoFieldError?, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    EdmsTextField(
        value = form.subject,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = stringResource(Res.string.inbox_field_subject),
        error = error?.text(),
    )
}

@Composable
internal fun MessageField(form: MemoForm, error: MemoFieldError?, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    EdmsTextArea(
        value = form.message,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = stringResource(Res.string.inbox_field_message),
        helper = stringResource(Res.string.inbox_message_helper),
        error = error?.text(),
        minLines = 6,
    )
}

@Composable
internal fun AttachmentsField(
    form: MemoForm,
    onAdd: () -> Unit,
    onRemove: (DraftAttachment) -> Unit,
    modifier: Modifier = Modifier,
    uploading: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.sm)) {
        SectionHeader(stringResource(Res.string.inbox_attachments))
        form.attachments.forEach { attachment ->
            AttachmentRow(
                name = attachment.name,
                kind = FileKindUi.fromExtension(attachment.name.substringAfterLast('.', "")),
                supporting = formatFileSize(attachment.sizeBytes),
                onRemove = { onRemove(attachment) },
                removeDescription = stringResource(Res.string.inbox_remove_attachment, attachment.name),
            )
        }
        if (uploading != null) {
            Text(
                stringResource(Res.string.inbox_uploading, uploading),
                style = EdmsTheme.typography.bodySmall,
                color = EdmsTheme.colors.textMuted,
            )
            ProgressBar(progress = null, modifier = Modifier.fillMaxWidth())
        }
        EdmsButton(stringResource(Res.string.inbox_add_attachment), onClick = onAdd, style = ButtonStyle.Secondary, leadingIcon = EdmsIcons.Paperclip)
    }
}

@Composable
internal fun PriorityAndResponse(
    form: MemoForm,
    hoursError: MemoFieldError?,
    onPriority: (MemoPriority) -> Unit,
    onResponse: (RequiredResponse) -> Unit,
    onHours: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(EdmsTheme.spacing.md)) {
        Text(stringResource(Res.string.inbox_field_priority), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        FilterChipRow(
            items = MemoPriority.entries.map { ChipItem(it.name, priorityLabel(it)) },
            selectedId = form.priority.name,
            onSelect = { onPriority(MemoPriority.valueOf(it)) },
            contentPadding = PaddingValues(0.dp),
        )
        Text(stringResource(Res.string.inbox_field_response), style = EdmsTheme.typography.label, color = EdmsTheme.colors.textMuted)
        FilterChipRow(
            items = listOf(
                ChipItem(RequiredResponse.READ.name, stringResource(Res.string.inbox_response_none)),
                ChipItem(RequiredResponse.ACKNOWLEDGE.name, stringResource(Res.string.inbox_response_acknowledge)),
                ChipItem(RequiredResponse.FEEDBACK.name, stringResource(Res.string.inbox_response_feedback)),
            ),
            selectedId = form.requiredResponse.name,
            onSelect = { onResponse(RequiredResponse.valueOf(it)) },
            contentPadding = PaddingValues(0.dp),
        )
        if (form.needsHours) {
            EdmsTextField(
                value = form.respondWithinHours,
                onValueChange = onHours,
                label = stringResource(Res.string.inbox_hours_label),
                helper = stringResource(Res.string.inbox_hours_helper),
                error = hoursError?.text(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
}

@Composable
private fun priorityLabel(priority: MemoPriority): String = stringResource(
    when (priority) {
        MemoPriority.LOW -> Res.string.inbox_priority_low
        MemoPriority.NORMAL -> Res.string.inbox_priority_normal
        MemoPriority.HIGH -> Res.string.inbox_priority_high
        MemoPriority.URGENT -> Res.string.inbox_priority_urgent
    },
)

@Composable
internal fun recipientTotalText(count: Int): String = pluralStringResource(Res.plurals.inbox_recipient_total, count, count)
