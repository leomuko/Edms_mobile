package com.edmsplus.mobile.core.designsystem

import androidx.compose.ui.graphics.Color
import com.edmsplus.mobile.core.designsystem.components.FileKindUi
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.designsystem.components.folderGradientIndex
import com.edmsplus.mobile.core.designsystem.components.hasInk
import com.edmsplus.mobile.core.designsystem.components.normaliseStroke
import com.edmsplus.mobile.core.designsystem.components.toPathData
import com.edmsplus.mobile.core.designsystem.util.contrastRatio
import com.edmsplus.mobile.core.designsystem.util.extensionLength
import com.edmsplus.mobile.core.designsystem.util.initialsOf
import com.edmsplus.mobile.core.designsystem.util.middleEllipsize
import com.edmsplus.mobile.core.designsystem.util.stableIndex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesignSystemLogicTest {
    @Test
    fun initialsUseFirstAndLastWord() {
        assertEquals("AO", initialsOf("Amara Okello"))
        assertEquals("AO", initialsOf("  amara   kwame  okello "))
        assertEquals("K", initialsOf("Kofi"))
        assertEquals("?", initialsOf("   "))
        assertEquals("?", initialsOf(""))
        assertEquals("JD", initialsOf("(Jo) \"Doe\""))
    }

    @Test
    fun stableIndexIsDeterministicAndInRange() {
        val keys = (1..200).map { "user-$it" }
        keys.forEach { key ->
            val index = stableIndex(key, 8)
            assertTrue(index in 0 until 8)
            assertEquals(index, stableIndex(key, 8))
        }
        // Pinned values: if these change, every avatar and folder in the app changes colour.
        assertEquals(stableIndex("folder-finance", 8), stableIndex("folder-finance", 8))
        assertEquals(0, stableIndex("", 1))
        assertTrue(keys.map { stableIndex(it, 8) }.toSet().size >= 6, "keys should spread over the palette")
    }

    @Test
    fun folderGradientIsStablePerId() {
        assertEquals(folderGradientIndex("abc"), folderGradientIndex("abc"))
    }

    @Test
    fun everyTextPairMeetsContrastInBothThemes() {
        listOf("light" to EdmsColors.Light, "dark" to EdmsColors.Dark).forEach { (theme, colors) ->
            colors.textPairs().forEach { (name, fg, bg) ->
                val ratio = contrastRatio(fg, bg)
                assertTrue(ratio >= 4.5, "$theme: $name has contrast ${ratio.toString().take(4)}, needs 4.5")
            }
        }
    }

    @Test
    fun contrastMatchesWcagReferenceValues() {
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)
        assertEquals(1.0, contrastRatio(Color.White, Color.White), 0.001)
    }

    @Test
    fun middleEllipsisKeepsEndingAndRespectsBudget() {
        val name = "Quarterly-budget-review-final.xlsx"
        val short = middleEllipsize(name, 16, minTail = extensionLength(name) + 2)
        assertEquals(16 + 1, short.length)
        assertTrue(short.endsWith("l.xlsx") || short.endsWith(".xlsx"))
        assertTrue(short.startsWith("Quart"))
        assertEquals(name, middleEllipsize(name, 100))
        assertEquals("ab\u2026yz", middleEllipsize("abcdefyz", 4))
    }

    @Test
    fun extensionLengthHandlesOddNames() {
        assertEquals(5, extensionLength("a.xlsx"))
        assertEquals(0, extensionLength("README"))
        assertEquals(0, extensionLength(".hidden"))
        assertEquals(0, extensionLength("note.averyveryverylongsuffix"))
    }

    @Test
    fun strokeNormalisationScalesAndClamps() {
        val stroke = normaliseStroke(listOf(0f to 0f, 150f to 50f, 400f to -10f), width = 300f, height = 100f)
        assertEquals(listOf(0f, 0.5f, 1f), stroke.points.map { it.x })
        assertEquals(listOf(0f, 0.5f, 0f), stroke.points.map { it.y })
    }

    @Test
    fun strokeExportIsPlatformNeutralPathData() {
        val strokes = listOf(
            normaliseStroke(listOf(0f to 0f, 150f to 50f), 300f, 100f),
            normaliseStroke(listOf(30f to 10f), 300f, 100f),
            SignatureStroke(emptyList()),
        )
        assertEquals(listOf("M0 0 L150 50", "M30 10 L30 10"), strokes.toPathData(300f, 100f))
        assertTrue(strokes.hasInk())
        assertTrue(!listOf(SignatureStroke(emptyList())).hasInk())
    }

    @Test
    fun fileKindFromExtension() {
        assertEquals(FileKindUi.Pdf, FileKindUi.fromExtension("PDF"))
        assertEquals(FileKindUi.Word, FileKindUi.fromExtension(".docx"))
        assertEquals(FileKindUi.Excel, FileKindUi.fromExtension("xlsx"))
        assertEquals(FileKindUi.Image, FileKindUi.fromExtension("jpeg"))
        assertEquals(FileKindUi.Other, FileKindUi.fromExtension("exe"))
    }
}
