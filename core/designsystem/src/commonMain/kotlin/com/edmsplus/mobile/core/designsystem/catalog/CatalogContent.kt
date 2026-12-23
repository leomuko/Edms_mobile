package com.edmsplus.mobile.core.designsystem.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.AttachmentRow
import com.edmsplus.mobile.core.designsystem.components.AttachmentStatus
import com.edmsplus.mobile.core.designsystem.components.Avatar
import com.edmsplus.mobile.core.designsystem.components.AvatarStack
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CardSkeleton
import com.edmsplus.mobile.core.designsystem.components.ConfirmDialog
import com.edmsplus.mobile.core.designsystem.components.CountBadge
import com.edmsplus.mobile.core.designsystem.components.CountdownRing
import com.edmsplus.mobile.core.designsystem.components.DetailSkeleton
import com.edmsplus.mobile.core.designsystem.components.EdmsBottomSheet
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCard
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsDivider
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.FileCard
import com.edmsplus.mobile.core.designsystem.components.FileIcon
import com.edmsplus.mobile.core.designsystem.components.FileKindUi
import com.edmsplus.mobile.core.designsystem.components.FileRow
import com.edmsplus.mobile.core.designsystem.components.FolderIcon
import com.edmsplus.mobile.core.designsystem.components.FolderTile
import com.edmsplus.mobile.core.designsystem.components.IconTile
import com.edmsplus.mobile.core.designsystem.components.InfoBanner
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.MiddleEllipsisText
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.PriorityLevel
import com.edmsplus.mobile.core.designsystem.components.PriorityTag
import com.edmsplus.mobile.core.designsystem.components.ProgressBar
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.components.StatusPill
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogContent() {
    CatalogSection("Cards, rows, pills") {
        EdmsCard(Modifier.fillMaxWidth()) {
            Text("Laptop procurement request", style = EdmsTheme.typography.bodyStrong)
            Text("IT · Approval · Stage 2 of 4: Finance review", style = EdmsTheme.typography.bodySmall, color = EdmsTheme.colors.textMuted)
            Box(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill("In progress", tone = Tone.Info)
                PriorityTag(PriorityLevel.High)
                StatusPill("Overdue", tone = Tone.Danger, icon = EdmsIcons.Clock)
            }
        }
        EdmsCard(Modifier.fillMaxWidth(), onClick = {}, contentPadding = PaddingValues(0.dp)) {
            ListRow(
                "Quarterly all-hands: attendance and agenda for the whole of the operations division",
                subtitle = "From Kofi Mensah, Finance",
                meta = "Acknowledge by 14:00",
                leading = { IconTile(EdmsIcons.NotebookText) },
                trailing = { CountBadge(3) },
                titleStrong = true,
            )
            EdmsDivider()
            ListRow("Annual leave policy", subtitle = "Circular", leading = { IconTile(EdmsIcons.Megaphone, tone = Tone.Warning) }, trailing = {
                Icon(EdmsIcons.ChevronRight, null, tint = EdmsTheme.colors.textMuted)
            })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Tone.entries.forEach { StatusPill(it.name, tone = it) }
            PriorityLevel.entries.forEach { PriorityTag(it) }
            CountBadge(120)
        }
        InfoBanner("Nothing you type is sent anywhere.", title = "Demo build", tone = Tone.Info)
        InfoBanner("Your approval is needed. Amara Okello is waiting.", tone = Tone.Warning, actionLabel = "Review", onAction = {})
        ProgressBar(0.6f)
        ProgressBar(null)
        CountdownRing(0.7f, size = 96.dp) { Text("42 s", style = EdmsTheme.typography.bodyStrong) }
    }
    CatalogSection("Icons (${EdmsIcons.all.size})") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EdmsIcons.all.forEach { (name, icon) ->
                Column(Modifier.width(60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, contentDescription = name, modifier = Modifier.size(24.dp), tint = EdmsTheme.colors.text)
                    Text(name, style = EdmsTheme.typography.label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = EdmsTheme.colors.textMuted)
                }
            }
        }
    }
}

@Composable
internal fun CatalogPeopleAndFiles() {
    CatalogSection("People") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            samplePeople.forEach { Avatar(it) }
        }
        AvatarStack(samplePeople + samplePeople)
        EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
            PersonRow(samplePeople[0], selected = true, onClick = {})
            PersonRow(samplePeople[1], selected = false, onClick = {})
            PersonRow(samplePeople[2], selected = false, enabled = false, disabledReason = "You can't delegate to yourself")
        }
    }
    CatalogSection("Files and folders") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileKindUi.entries.forEach { FileIcon(it, size = 36.dp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Finance", "Human Resources", "Legal", "Procurement").forEach { FolderTile(it, it, {}) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("a", "b", "c", "d", "e", "f", "g", "h").forEach { FolderIcon(it, size = 32.dp) } }
        EdmsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp)) {
            FileRow("Q3 Budget Review and Forecast for Operations 2026 final.xlsx", FileKindUi.Excel, "Today · 245 KB · Amara Okello", onClick = {})
            EdmsDivider()
            FileRow("Employee Handbook.docx", FileKindUi.Word, "28 Jul · 890 KB", onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FileCard("Annual Report 2025.pdf", FileKindUi.Pdf, "Yesterday · 1.2 MB", {}, Modifier.weight(1f))
            FileCard("Org chart.png", FileKindUi.Image, "20 Jul · 156 KB", {}, Modifier.weight(1f))
        }
        AttachmentRow("Supplier-agreement-final-signed-copy.pdf", FileKindUi.Pdf, supporting = "1.4 MB", status = AttachmentStatus("Signature needed", Tone.Warning), onClick = {})
        AttachmentRow("Scope.docx", FileKindUi.Word, supporting = "88 KB", onRemove = {}, removeDescription = "Remove Scope.docx")
        MiddleEllipsisText("A-very-long-document-name-for-the-board-meeting-minutes-2026.pdf")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CatalogStates() {
    var scenario by remember { mutableStateOf(0) }
    val states: List<Pair<String, LoadState<List<String>>>> = listOf(
        "Loading" to LoadState.Loading,
        "Content" to LoadState.Content(listOf("One", "Two")),
        "Empty" to LoadState.Content(emptyList()),
        "Offline" to LoadState.Failed(DataError.Offline),
        "Forbidden" to LoadState.Failed(DataError.Forbidden),
        "Error" to LoadState.Failed(DataError.Unknown()),
        "Conflict" to LoadState.Failed(DataError.Conflict),
    )
    CatalogSection("States") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            states.forEachIndexed { i, (name, _) ->
                EdmsChip(name, i == scenario, { scenario = i })
            }
        }
        StateHost(
            state = states[scenario].second,
            onRetry = {},
            modifier = Modifier.fillMaxWidth().height(320.dp),
            emptyWhen = { it.isEmpty() },
            empty = { EmptyState("No memos yet", message = "Memos sent to you will appear here.", icon = EdmsIcons.NotebookText, actionLabel = "New memo", onAction = {}) },
        ) { items -> Column { items.forEach { ListRow(it) } } }
        Caption("Skeletons")
        ListSkeleton(rows = 2)
        CardSkeleton()
        DetailSkeleton()
    }
}

@Composable
internal fun CatalogOverlays() {
    var sheet by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CatalogSection("Overlays") {
        EdmsButton("Show bottom sheet", { sheet = true }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        EdmsButton("Show confirm dialog", { dialog = true }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        EdmsButton("Show snackbar", { scope.launch { snackbar.showSnackbar("Memo acknowledged", actionLabel = "Undo") } }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        EdmsSnackbarHost(snackbar)
    }
    if (sheet) {
        EdmsBottomSheet(onDismiss = { sheet = false }, title = "New folder", subtitle = "Create a folder here", icon = EdmsIcons.FolderPlus) {
            Text("Sheet content goes here.", style = EdmsTheme.typography.body)
            Box(Modifier.height(16.dp))
            EdmsButton("Create folder", { sheet = false }, Modifier.fillMaxWidth())
        }
    }
    if (dialog) {
        ConfirmDialog(
            title = "Delete Employee Handbook.docx?",
            message = "It moves to the recycle bin.",
            confirmLabel = "Delete",
            onConfirm = { dialog = false },
            onDismiss = { dialog = false },
            destructive = true,
        )
    }
}
