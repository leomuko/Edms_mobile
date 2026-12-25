package com.edmsplus.mobile.feature.workflows.sign

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val A4 = 1.414f
private const val LANDSCAPE = 0.707f
private const val EPS = 0.0001f

class PlacementMathTest {
    private fun assertInside(box: PlacementBox, aspect: Float) {
        val h = PlacementMath.height(box.width, aspect)
        assertTrue(box.x >= 0f && box.y >= 0f, "origin $box")
        assertTrue(box.x + box.width <= 1f + EPS, "right edge $box")
        assertTrue(box.y + h <= 1f + EPS, "bottom edge $box")
    }

    @Test
    fun `height keeps the 3 to 1 ink shape on any page shape`() {
        // 30% of an A4 width is 30 x 141.4 -> ink 30 wide, 10 tall in page-width units, which is 7.07% of the height.
        assertEquals(0.30f / 3f / A4, PlacementMath.height(0.30f, A4), EPS)
        // On a landscape page the same width is a larger share of the height.
        assertTrue(PlacementMath.height(0.30f, LANDSCAPE) > PlacementMath.height(0.30f, A4))
    }

    @Test
    fun `a tap centres the signature on the point`() {
        val box = PlacementMath.centredAt(0.5f, 0.5f, 0.3f, A4)
        assertEquals(0.35f, box.x, EPS)
        assertEquals(0.5f - PlacementMath.height(0.3f, A4) / 2f, box.y, EPS)
    }

    @Test
    fun `a tap near an edge is pulled inside the page`() {
        assertInside(PlacementMath.centredAt(0.99f, 0.99f, 0.3f, A4), A4)
        assertInside(PlacementMath.centredAt(0f, 0f, 0.3f, A4), A4)
        assertEquals(0f, PlacementMath.centredAt(0f, 0f, 0.3f, A4).x, EPS)
    }

    @Test
    fun `dragging cannot leave the page`() {
        val start = PlacementBox(0.4f, 0.4f, 0.3f)
        assertInside(PlacementMath.moved(start, 2f, 2f, A4), A4)
        assertInside(PlacementMath.moved(start, -2f, -2f, A4), A4)
        assertEquals(0.5f, PlacementMath.moved(start, 0.1f, 0f, A4).x, EPS)
    }

    @Test
    fun `resizing respects the size limits`() {
        val start = PlacementBox(0.1f, 0.1f, 0.3f)
        assertEquals(PlacementMath.MIN_WIDTH, PlacementMath.resized(start, -1f, A4).width, EPS)
        assertEquals(PlacementMath.MAX_WIDTH, PlacementMath.resized(start, 1f, A4).width, EPS)
        assertEquals(0.35f, PlacementMath.resized(start, 0.05f, A4).width, EPS)
    }

    @Test
    fun `resizing keeps the corner while there is room`() {
        val grown = PlacementMath.resized(PlacementBox(0.1f, 0.1f, 0.3f), 0.1f, A4)
        assertEquals(0.1f, grown.x, EPS)
        assertEquals(0.1f, grown.y, EPS)
    }

    @Test
    fun `from a bottom right preset the signature keeps growing towards free space up to the limit`() {
        var box = PlacementMath.preset(PlacementPreset.BottomRight, PlacementMath.DEFAULT_WIDTH, A4)
        var steps = 0
        while (PlacementMath.canGrow(box, A4) && steps < 20) {
            val next = PlacementMath.resized(box, PlacementMath.SIZE_STEP, A4)
            assertTrue(next.width > box.width, "step $steps did nothing")
            assertInside(next, A4)
            box = next
            steps++
        }
        assertEquals(PlacementMath.MAX_WIDTH, box.width, EPS)
        assertFalse(PlacementMath.canGrow(box, A4))
        assertTrue(PlacementMath.canShrink(box, A4))
    }

    @Test
    fun `shrinking stops at the smallest size`() {
        val box = PlacementMath.resized(PlacementBox(0.1f, 0.1f, 0.3f), -1f, A4)
        assertFalse(PlacementMath.canShrink(box, A4))
        assertTrue(PlacementMath.canGrow(box, A4))
    }

    @Test
    fun `each caption line adds a tenth of the width to the stored height`() {
        val pageWidth = 600f
        val pageHeight = pageWidth * A4
        for (lines in 0..2) {
            val aspect = PlacementMath.placementAspect(A4, lines)
            val placement = PlacementMath.toPlacement(1, PlacementBox(0.1f, 0.1f, 0.3f), aspect)
            val inkPlusCaption = placement.width * pageWidth * (1f / 3f + lines * PlacementMath.CAPTION_LINE)
            assertEquals(inkPlusCaption, placement.height * pageHeight, 0.01f)
        }
    }

    @Test
    fun `a signature with a caption placed at the bottom stays inside the page`() {
        val aspect = PlacementMath.placementAspect(LANDSCAPE, 2)
        for (preset in PlacementPreset.entries) {
            assertTrue(PlacementMath.toPlacement(1, PlacementMath.preset(preset, PlacementMath.MAX_WIDTH, aspect), aspect).isValid)
        }
    }

    @Test
    fun `every preset is inside the page on tall and wide pages`() {
        for (aspect in listOf(A4, LANDSCAPE, 1f)) {
            for (preset in PlacementPreset.entries) {
                assertInside(PlacementMath.preset(preset, PlacementMath.DEFAULT_WIDTH, aspect), aspect)
                assertInside(PlacementMath.preset(preset, PlacementMath.MAX_WIDTH, aspect), aspect)
            }
        }
    }

    @Test
    fun `presets sit where they say`() {
        val w = PlacementMath.DEFAULT_WIDTH
        val topLeft = PlacementMath.preset(PlacementPreset.TopLeft, w, A4)
        val bottomRight = PlacementMath.preset(PlacementPreset.BottomRight, w, A4)
        val center = PlacementMath.preset(PlacementPreset.Center, w, A4)
        assertEquals(PlacementMath.MARGIN, topLeft.x, EPS)
        assertEquals(PlacementMath.MARGIN, topLeft.y, EPS)
        assertEquals(1f - w - PlacementMath.MARGIN, bottomRight.x, EPS)
        assertEquals(0.5f, center.x + w / 2f, EPS)
        assertEquals(0.5f, center.y + PlacementMath.height(w, A4) / 2f, EPS)
    }

    @Test
    fun `pixels convert to page fractions`() {
        assertEquals(0.25f, PlacementMath.fraction(90f, 360f), EPS)
        assertEquals(0f, PlacementMath.fraction(50f, 0f), EPS)
    }

    @Test
    fun `the stored placement is valid and matches what is drawn`() {
        val box = PlacementMath.centredAt(0.3f, 0.8f, 0.3f, A4)
        val placement = PlacementMath.toPlacement(2, box, A4)
        assertTrue(placement.isValid)
        assertEquals(2, placement.page)
        assertEquals(box.x, placement.x, EPS)
        assertEquals(box.width, placement.width, EPS)
        // Drawn size in page pixels is width x (width / 3): the stored fractions must give the same.
        val pageWidth = 600f
        val pageHeight = pageWidth * A4
        assertEquals(placement.width * pageWidth / 3f, placement.height * pageHeight, 0.01f)
    }

    @Test
    fun `placements from presets and clamped drags are always valid`() {
        for (preset in PlacementPreset.entries) {
            assertTrue(PlacementMath.toPlacement(1, PlacementMath.preset(preset, 0.3f, A4), A4).isValid, "$preset")
        }
        assertTrue(PlacementMath.toPlacement(1, PlacementMath.moved(PlacementBox(0.5f, 0.5f, 0.6f), 5f, 5f, A4), A4).isValid)
    }
}
