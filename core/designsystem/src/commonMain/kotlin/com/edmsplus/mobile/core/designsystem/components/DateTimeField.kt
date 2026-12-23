package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_cancel
import com.edmsplus.mobile.core.designsystem.resources.ds_clear
import com.edmsplus.mobile.core.designsystem.resources.ds_date_none
import com.edmsplus.mobile.core.designsystem.resources.ds_date_select
import com.edmsplus.mobile.core.designsystem.resources.ds_ok
import com.edmsplus.mobile.core.designsystem.resources.ds_time_select
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

private val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "23 Dec 2026" or "23 Dec 2026, 14:30" in the device time zone. */
internal fun formatDateTime(value: Instant, includeTime: Boolean, zone: TimeZone): String {
    val local = value.toLocalDateTime(zone)
    val date = "${local.date.day} ${Months[local.date.month.ordinal]} ${local.date.year}"
    if (!includeTime) return date
    return "$date, ${local.time.hour.toString().padStart(2, '0')}:${local.time.minute.toString().padStart(2, '0')}"
}

/**
 * Read-only field that opens Material date and time pickers. Values are instants, shown in the device time zone.
 * With [includeTime] false the value is midnight of the chosen day. Validation (due after start) stays with the caller via [error].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(
    label: String,
    value: Instant?,
    onValueChange: (Instant?) -> Unit,
    modifier: Modifier = Modifier,
    includeTime: Boolean = true,
    placeholder: String = stringResource(Res.string.ds_date_none),
    helper: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    clearable: Boolean = false,
) {
    val colors = EdmsTheme.colors
    val zone = remember { TimeZoneContext.System.currentTimeZone() }
    var step by rememberSaveable { mutableStateOf(Step.Closed) }
    var pickedDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }

    FieldContainer(
        modifier = modifier,
        label = label,
        helper = helper,
        error = error,
        counter = null,
        focused = step != Step.Closed,
        enabled = enabled,
        onClick = { step = Step.Date },
    ) {
        val text = value?.let { formatDateTime(it, includeTime, zone) } ?: placeholder
        Text(
            text = text,
            style = EdmsTheme.typography.body,
            color = if (value == null) colors.textMuted else colors.text,
            modifier = Modifier.weight(1f).padding(vertical = 12.dp).semantics {
                contentDescription = "$label, $text"
                if (error != null) error(error)
            },
        )
        if (clearable && value != null) {
            EdmsIconButton(EdmsIcons.X, stringResource(Res.string.ds_clear), { onValueChange(null) }, tint = colors.textMuted)
        } else {
            Icon(EdmsIcons.CalendarDays, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
        }
    }

    if (step == Step.Date) {
        val initialDate = value?.toLocalDateTime(zone)?.date?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
        val dateState = rememberDatePickerState(initialSelectedDateMillis = initialDate)
        val pickerColors = DatePickerDefaults.colors(containerColor = colors.surface)
        DatePickerDialog(
            onDismissRequest = { step = Step.Closed },
            confirmButton = {
                EdmsButton(
                    stringResource(Res.string.ds_ok),
                    style = ButtonStyle.Text,
                    enabled = dateState.selectedDateMillis != null,
                    onClick = {
                        val millis = dateState.selectedDateMillis ?: return@EdmsButton
                        if (includeTime) {
                            pickedDateMillis = millis
                            step = Step.Time
                        } else {
                            onValueChange(dateFromPicker(millis).atStartOfDayIn(zone))
                            step = Step.Closed
                        }
                    },
                )
            },
            dismissButton = { EdmsButton(stringResource(Res.string.ds_cancel), { step = Step.Closed }, style = ButtonStyle.Text) },
            colors = pickerColors,
        ) {
            DatePicker(state = dateState, colors = pickerColors, title = { Text(stringResource(Res.string.ds_date_select), modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) })
        }
    }

    if (step == Step.Time) {
        val initial = value?.toLocalDateTime(zone)?.time ?: LocalTime(9, 0)
        val timeState = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { step = Step.Closed },
            containerColor = colors.surface,
            title = { Text(stringResource(Res.string.ds_time_select), style = EdmsTheme.typography.heading) },
            text = {
                Row(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    TimePicker(state = timeState)
                }
            },
            confirmButton = {
                EdmsButton(stringResource(Res.string.ds_ok), style = ButtonStyle.Text, onClick = {
                    val date = dateFromPicker(pickedDateMillis ?: 0L)
                    onValueChange(LocalDateTime(date, LocalTime(timeState.hour, timeState.minute)).toInstant(zone))
                    step = Step.Closed
                })
            },
            dismissButton = { EdmsButton(stringResource(Res.string.ds_cancel), { step = Step.Closed }, style = ButtonStyle.Text) },
        )
    }
}

private enum class Step { Closed, Date, Time }

/** The Material date picker reports midnight UTC of the chosen day. */
private fun dateFromPicker(millis: Long): LocalDate =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date
