package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_next_month
import com.edmsplus.mobile.core.designsystem.resources.ds_previous_month
import com.edmsplus.mobile.core.designsystem.resources.ds_today
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_fri
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_mon
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_sat
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_sun
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_thu
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_tue
import com.edmsplus.mobile.core.designsystem.resources.ds_weekday_wed
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

private val MonthNames = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/**
 * Month grid (weeks start on Monday) with up to three marker dots per day, a selected day and today ring.
 * Shared by the task month view and the calendar. State is owned by the caller: [year] and [month] (1 to 12)
 * come from them and the three callbacks move it.
 */
@Composable
fun MonthCalendar(
    year: Int,
    month: Int,
    today: LocalDate,
    selected: LocalDate?,
    markers: Map<LocalDate, List<Tone>>,
    onDateClick: (LocalDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = EdmsTheme.colors
    val first = remember(year, month) { LocalDate(year, month, 1) }
    val daysInMonth = remember(first) { first.daysUntil(first.plus(1, DateTimeUnit.MONTH)) }
    val leading = first.dayOfWeek.isoDayNumber - 1
    val rows = (leading + daysInMonth + 6) / 7
    val weekdays = listOf(
        stringResource(Res.string.ds_weekday_mon), stringResource(Res.string.ds_weekday_tue),
        stringResource(Res.string.ds_weekday_wed), stringResource(Res.string.ds_weekday_thu),
        stringResource(Res.string.ds_weekday_fri), stringResource(Res.string.ds_weekday_sat),
        stringResource(Res.string.ds_weekday_sun),
    )
    val monthLabel = "${MonthNames[month - 1]} $year"

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                monthLabel,
                style = EdmsTheme.typography.heading,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            EdmsButton(stringResource(Res.string.ds_today), onToday, style = ButtonStyle.Text)
            EdmsIconButton(EdmsIcons.ChevronLeft, stringResource(Res.string.ds_previous_month), onPreviousMonth)
            EdmsIconButton(EdmsIcons.ChevronRight, stringResource(Res.string.ds_next_month), onNextMonth)
        }
        Row(Modifier.fillMaxWidth()) {
            weekdays.forEach {
                Text(
                    it,
                    style = EdmsTheme.typography.label,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                )
            }
        }
        repeat(rows) { row ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { col ->
                    val day = row * 7 + col - leading + 1
                    if (day < 1 || day > daysInMonth) {
                        Box(Modifier.weight(1f))
                    } else {
                        val date = LocalDate(year, month, day)
                        DayCell(
                            date = date,
                            isToday = date == today,
                            isSelected = date == selected,
                            dots = markers[date].orEmpty().distinct().take(3),
                            onClick = { onDateClick(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    dots: List<Tone>,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = EdmsTheme.colors
    val description = "${date.day} ${MonthNames[date.month.ordinal]}"
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(EdmsTheme.shapes.small)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                this.selected = isSelected
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 34.dp, minHeight = 34.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else Color.Transparent)
                .let { if (isToday && !isSelected) it.border(1.5.dp, colors.primary, CircleShape) else it }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.day.toString(),
                style = EdmsTheme.typography.body,
                color = if (isSelected) colors.onPrimary else colors.text,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.heightIn(min = 6.dp)) {
            dots.forEach { Box(Modifier.size(6.dp).clip(CircleShape).background(colors.tone(it).content)) }
        }
    }
}
