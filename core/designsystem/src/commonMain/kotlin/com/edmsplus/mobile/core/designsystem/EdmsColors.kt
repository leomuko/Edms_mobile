package com.edmsplus.mobile.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** A tinted surface and the text or icon colour that sits on it. Always at least 4.5:1. */
@Immutable
data class SemanticColor(val container: Color, val content: Color)

/** Meaning carried by a pill, banner or tag. Never rely on colour alone: pair it with text or an icon. */
enum class Tone { Neutral, Info, Success, Warning, Danger }

@Immutable
class EdmsColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    /** Fields, chips and nested panels sitting on a surface. */
    val raised: Color,
    val border: Color,
    val text: Color,
    val textMuted: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    /** Solid fill for destructive buttons. */
    val dangerSolid: Color,
    val onDangerSolid: Color,
    val brandNavy: Color,
    val scrim: Color,
    val info: SemanticColor,
    val success: SemanticColor,
    val warning: SemanticColor,
    val danger: SemanticColor,
    val neutral: SemanticColor,
    val violet: SemanticColor,
    val orange: SemanticColor,
    val teal: SemanticColor,
    val pink: SemanticColor,
) {
    fun tone(tone: Tone): SemanticColor = when (tone) {
        Tone.Neutral -> neutral
        Tone.Info -> info
        Tone.Success -> success
        Tone.Warning -> warning
        Tone.Danger -> danger
    }

    /** Palette for avatars and other stable, decorative tints. */
    val tints: List<SemanticColor> = listOf(info, success, warning, danger, violet, orange, teal, pink)

    /** Every foreground/background pair that carries text, with a name for test failures. */
    internal fun textPairs(): List<Triple<String, Color, Color>> = buildList {
        for ((n, bg) in listOf("background" to background, "surface" to surface, "raised" to raised)) {
            add(Triple("text on $n", text, bg))
            add(Triple("textMuted on $n", textMuted, bg))
            add(Triple("primary on $n", primary, bg))
        }
        add(Triple("onPrimary on primary", onPrimary, primary))
        add(Triple("onPrimaryContainer on primaryContainer", onPrimaryContainer, primaryContainer))
        add(Triple("onDangerSolid on dangerSolid", onDangerSolid, dangerSolid))
        add(Triple("danger text on surface", danger.content, surface))
        add(Triple("danger text on background", danger.content, background))
        val named = listOf(
            "info" to info, "success" to success, "warning" to warning, "danger" to danger, "neutral" to neutral,
            "violet" to violet, "orange" to orange, "teal" to teal, "pink" to pink,
        )
        named.forEach { (n, s) -> add(Triple("$n content on container", s.content, s.container)) }
    }

    companion object {
        val Light = EdmsColors(
            isDark = false,
            background = Color(0xFFF5F8FE),
            surface = Color(0xFFFFFFFF),
            raised = Color(0xFFEFF3FA),
            border = Color(0xFFE2E8F0),
            text = Color(0xFF0B1220),
            textMuted = Color(0xFF5B6779),
            primary = Color(0xFF2563EB),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE3ECFF),
            onPrimaryContainer = Color(0xFF1B47B5),
            dangerSolid = Color(0xFFDC2626),
            onDangerSolid = Color(0xFFFFFFFF),
            brandNavy = Color(0xFF080F20),
            scrim = Color(0x990B1220),
            info = SemanticColor(Color(0xFFDBEAFE), Color(0xFF1E40AF)),
            success = SemanticColor(Color(0xFFDCFCE7), Color(0xFF166534)),
            warning = SemanticColor(Color(0xFFFEF3C7), Color(0xFF92400E)),
            danger = SemanticColor(Color(0xFFFEE2E2), Color(0xFFB91C1C)),
            neutral = SemanticColor(Color(0xFFE8EDF5), Color(0xFF3B4658)),
            violet = SemanticColor(Color(0xFFEDE9FE), Color(0xFF5B21B6)),
            orange = SemanticColor(Color(0xFFFFEDD5), Color(0xFF9A3412)),
            teal = SemanticColor(Color(0xFFCCFBF1), Color(0xFF115E59)),
            pink = SemanticColor(Color(0xFFFCE7F3), Color(0xFF9D174D)),
        )

        val Dark = EdmsColors(
            isDark = true,
            background = Color(0xFF080F20),
            surface = Color(0xFF111A2E),
            raised = Color(0xFF182338),
            border = Color(0xFF24314B),
            text = Color(0xFFEAF0FF),
            textMuted = Color(0xFF9AA8C0),
            primary = Color(0xFF5B8DEF),
            onPrimary = Color(0xFF080F20),
            primaryContainer = Color(0xFF16305F),
            onPrimaryContainer = Color(0xFFBBD0FF),
            dangerSolid = Color(0xFFF87171),
            onDangerSolid = Color(0xFF080F20),
            brandNavy = Color(0xFF080F20),
            scrim = Color(0xB3000000),
            info = SemanticColor(Color(0xFF15284F), Color(0xFFA9C4FF)),
            success = SemanticColor(Color(0xFF0F2E22), Color(0xFF86E0A8)),
            warning = SemanticColor(Color(0xFF3A2A0B), Color(0xFFF8CB6B)),
            danger = SemanticColor(Color(0xFF3F1520), Color(0xFFFCA5A5)),
            neutral = SemanticColor(Color(0xFF1F2A42), Color(0xFFB7C3DA)),
            violet = SemanticColor(Color(0xFF2A1F54), Color(0xFFC9BBFF)),
            orange = SemanticColor(Color(0xFF3C2111), Color(0xFFFDBA8C)),
            teal = SemanticColor(Color(0xFF0C3330), Color(0xFF7DE3D6)),
            pink = SemanticColor(Color(0xFF45172F), Color(0xFFF9A8D4)),
        )
    }
}
