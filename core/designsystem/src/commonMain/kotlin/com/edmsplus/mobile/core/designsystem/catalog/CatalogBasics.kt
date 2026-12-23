package com.edmsplus.mobile.core.designsystem.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.ButtonStyle
import com.edmsplus.mobile.core.designsystem.components.CheckCircle
import com.edmsplus.mobile.core.designsystem.components.ChipItem
import com.edmsplus.mobile.core.designsystem.components.DateTimeField
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsCheckbox
import com.edmsplus.mobile.core.designsystem.components.EdmsChip
import com.edmsplus.mobile.core.designsystem.components.EdmsIconButton
import com.edmsplus.mobile.core.designsystem.components.EdmsRadioRow
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsSwitchRow
import com.edmsplus.mobile.core.designsystem.components.EdmsTextArea
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EdmsWordmark
import com.edmsplus.mobile.core.designsystem.components.FilterChipRow
import com.edmsplus.mobile.core.designsystem.components.HomeTopBar
import com.edmsplus.mobile.core.designsystem.components.MenuAction
import com.edmsplus.mobile.core.designsystem.components.OverflowMenu
import com.edmsplus.mobile.core.designsystem.components.SegmentedTab
import com.edmsplus.mobile.core.designsystem.components.SegmentedTabs
import com.edmsplus.mobile.core.designsystem.components.SignaturePad
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import kotlin.time.Instant

@Composable
internal fun CatalogTokens() {
    val c = EdmsTheme.colors
    CatalogSection("Colour") {
        val swatches = listOf(
            "background" to c.background, "surface" to c.surface, "raised" to c.raised, "border" to c.border,
            "primary" to c.primary, "danger" to c.dangerSolid, "navy" to c.brandNavy,
        )
        FlowSwatches(swatches)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Tone.Info, Tone.Success, Tone.Warning, Tone.Danger, Tone.Neutral).forEach { tone ->
                val tint = c.tone(tone)
                Box(
                    Modifier.weight(1f).clip(EdmsTheme.shapes.small).background(tint.container).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(tone.name, style = EdmsTheme.typography.label, color = tint.content, textAlign = TextAlign.Center) }
            }
        }
    }
    CatalogSection("Typography") {
        val t = EdmsTheme.typography
        Text("Display 28 Welcome back", style = t.display)
        Text("Title 22 Approvals", style = t.title)
        Text("Heading 18 Needs your action", style = t.heading)
        Text("Subheading 16 Finance review", style = t.subheading)
        Text("Body 15 Approve the Q3 budget before Friday.", style = t.body)
        Text("Body small 13 Amara Okello, Finance", style = t.bodySmall, color = c.textMuted)
        Text("Label 12 Due in 2 h", style = t.label)
        Text("OVERLINE 11 SECTION", style = t.overline, color = c.textMuted)
        Text("482 913", style = t.numeral)
    }
}

@Composable
private fun FlowSwatches(swatches: List<Pair<String, Color>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        swatches.forEach { (name, color) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().size(36.dp).clip(EdmsTheme.shapes.small).background(color).border(1.dp, EdmsTheme.colors.border, EdmsTheme.shapes.small))
                Text(name, style = EdmsTheme.typography.label.copy(fontSize = EdmsTheme.typography.label.fontSize * 0.8f), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun CatalogActions() {
    CatalogSection("Buttons") {
        EdmsButton("Approve", {}, Modifier.fillMaxWidth(), leadingIcon = EdmsIcons.Check)
        EdmsButton("Reject", {}, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        EdmsButton("Reject workflow", {}, Modifier.fillMaxWidth(), style = ButtonStyle.Danger)
        EdmsButton("Forgot password?", {}, style = ButtonStyle.Text)
        EdmsButton("Sending", {}, Modifier.fillMaxWidth(), loading = true)
        EdmsButton("Disabled", {}, Modifier.fillMaxWidth(), enabled = false)
        Row {
            EdmsIconButton(EdmsIcons.Share2, "Share", {})
            EdmsIconButton(EdmsIcons.Download, "Download", {}, filled = true)
            EdmsIconButton(EdmsIcons.Trash, "Delete", {}, tint = EdmsTheme.colors.danger.content)
        }
    }
}

@Composable
internal fun CatalogInputs() {
    var text by remember { mutableStateOf("") }
    var area by remember { mutableStateOf("Please review.") }
    var query by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("secret123") }
    var date by remember { mutableStateOf<Instant?>(null) }
    var strokes by remember { mutableStateOf(emptyList<SignatureStroke>()) }
    var check by remember { mutableStateOf(true) }
    var switch by remember { mutableStateOf(true) }
    var radio by remember { mutableStateOf(1) }
    var done by remember { mutableStateOf(false) }
    CatalogSection("Text fields") {
        EdmsTextField(text, { text = it }, Modifier.fillMaxWidth(), label = "Email", placeholder = "name@example.com", helper = "We never share it")
        EdmsTextField("not-an-email", {}, Modifier.fillMaxWidth(), label = "Email", error = "Enter a valid email address")
        EdmsTextField(password, { password = it }, Modifier.fillMaxWidth(), label = "Password", isPassword = true)
        EdmsTextArea(area, { area = it }, Modifier.fillMaxWidth(), label = "Comment", maxLength = 200, minLines = 3)
        EdmsSearchField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = "Search files")
        DateTimeField("Due", date, { date = it }, Modifier.fillMaxWidth(), clearable = true)
    }
    CatalogSection("Selection") {
        EdmsCheckbox(check, { check = it }, "Keep me signed in")
        EdmsSwitchRow("Push notifications", switch, { switch = it }, subtitle = "Approvals, memos and tasks", icon = EdmsIcons.Bell)
        Column(Modifier.selectableGroup()) {
            EdmsRadioRow("Stage 1: Finance review", radio == 0, { radio = 0 }, subtitle = "Kofi Mensah")
            EdmsRadioRow("Stage 2: Legal review", radio == 1, { radio = 1 }, subtitle = "Everyone must approve")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckCircle(done, { done = it }, "Review budget")
            Text("Review budget", style = EdmsTheme.typography.body)
        }
    }
    CatalogSection("Signature pad") {
        SignaturePad(strokes, { strokes = it })
        Caption("${strokes.size} strokes")
    }
}

@Composable
internal fun CatalogNavigation() {
    var tab by remember { mutableStateOf(0) }
    var chip by remember { mutableStateOf<String?>("all") }
    var multi by remember { mutableStateOf(true) }
    CatalogSection("Tabs and chips") {
        SegmentedTabs(listOf(SegmentedTab("Memos", 3), SegmentedTab("Letters", 12), SegmentedTab("Circulars")), tab, { tab = it })
        FilterChipRow(
            listOf(ChipItem("all", "All"), ChipItem("folders", "Folders", 2), ChipItem("files", "Files", 14), ChipItem("x", "Overdue", 1)),
            chip, { chip = it },
            contentPadding = PaddingValues(0.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EdmsChip("PDF", multi, { multi = !multi }, leadingIcon = EdmsIcons.FileText)
            EdmsChip("Word", !multi, { multi = !multi })
        }
    }
    CatalogSection("Bars") {
        Box(Modifier.consumeWindowInsets(WindowInsets.safeDrawing)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EdmsWordmark()
                EdmsTopBar("Q3 budget approval request for the Finance department", onBack = {}, actions = {
                    EdmsIconButton(EdmsIcons.Share2, "Share", {})
                    OverflowMenu(listOf(MenuAction("Send back", {}, EdmsIcons.Undo2), MenuAction("Delete", {}, EdmsIcons.Trash, destructive = true)))
                })
                HomeTopBar("Amara Okello", 3, {}, {})
                BottomActionBar {
                    EdmsButton("Reject", {}, Modifier.weight(1f), style = ButtonStyle.Secondary)
                    EdmsButton("Approve", {}, Modifier.weight(1f))
                }
            }
        }
    }
}
