package com.edmsplus.mobile.core.designsystem.catalog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.MonthCalendar
import com.edmsplus.mobile.core.designsystem.components.PersonGroupUi
import com.edmsplus.mobile.core.designsystem.components.PersonPicker
import com.edmsplus.mobile.core.designsystem.components.PersonUi
import com.edmsplus.mobile.core.designsystem.components.StageActorUi
import com.edmsplus.mobile.core.designsystem.components.StageState
import com.edmsplus.mobile.core.designsystem.components.StageTimeline
import com.edmsplus.mobile.core.designsystem.components.StageUi
import com.edmsplus.mobile.core.designsystem.components.SwipeToggleRow
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import kotlinx.datetime.LocalDate

internal val samplePeople = listOf(
    PersonUi("u1", "Amara Okello", "Operations Manager"),
    PersonUi("u2", "Kofi Mensah", "Finance"),
    PersonUi("u3", "Lena Fischer", "Legal"),
    PersonUi("u4", "Tariq Aziz", "IT"),
    PersonUi("u5", "Rosa Delgado", "Human Resources"),
)

@Composable
internal fun CatalogWorkflow() {
    var picked by remember { mutableStateOf(setOf("u2")) }
    var unread by remember { mutableStateOf(true) }
    var month by remember { mutableStateOf(12) }
    var selected by remember { mutableStateOf<LocalDate?>(LocalDate(2026, 12, 23)) }
    CatalogSection("Stage timeline") {
        StageTimeline(
            listOf(
                StageUi(
                    "Department review", StageState.Done, "Anyone can approve · 24 h",
                    listOf(StageActorUi(samplePeople[3], "Approved", Tone.Success, "2 h ago", "Looks good, budget is within limits.")),
                ),
                StageUi("Finance review", StageState.Current, "Everyone must approve · 48 h", listOf(StageActorUi(samplePeople[1]), StageActorUi(samplePeople[2], "Sent back", Tone.Warning, "Yesterday"))),
                StageUi("Executive sign-off", StageState.Upcoming, "Anyone can approve"),
            ),
        )
    }
    CatalogSection("Swipe to toggle read") {
        EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
            SwipeToggleRow(if (unread) "Mark read" else "Mark unread", if (unread) EdmsIcons.MailOpen else EdmsIcons.Mail, { unread = !unread }) {
                ListRow("Swipe this row left", subtitle = if (unread) "Unread" else "Read", titleStrong = unread)
            }
        }
    }
    CatalogSection("Person picker") {
        PersonPicker(
            people = samplePeople,
            selectedIds = picked,
            onSelectionChange = { picked = it },
            groups = listOf(PersonGroupUi("fin", "Finance", setOf("u2")), PersonGroupUi("it", "IT", setOf("u4"))),
            disabledIds = setOf("u1"),
            disabledReason = "You can't pick yourself",
            modifier = Modifier.heightIn(max = 420.dp),
        )
    }
    CatalogSection("Month calendar") {
        MonthCalendar(
            year = 2026,
            month = month,
            today = LocalDate(2026, 12, 23),
            selected = selected,
            markers = mapOf(
                LocalDate(2026, 12, 23) to listOf(Tone.Danger, Tone.Info),
                LocalDate(2026, 12, 9) to listOf(Tone.Warning),
                LocalDate(2026, 12, 30) to listOf(Tone.Info, Tone.Success, Tone.Danger, Tone.Neutral),
            ),
            onDateClick = { selected = it },
            onPreviousMonth = { month = if (month == 1) 12 else month - 1 },
            onNextMonth = { month = if (month == 12) 1 else month + 1 },
            onToday = { month = 12; selected = LocalDate(2026, 12, 23) },
        )
        Text("Selected: $selected", style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
    }
}
