package com.edmsplus.mobile.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImageSizingTest {
    @Test fun sampleSizeKeepsLongestSideAtLeastTarget() {
        assertEquals(1, ImageSizing.sampleSize(1000, 800, 2048))
        assertEquals(2, ImageSizing.sampleSize(4000, 3000, 2000))
        assertEquals(4, ImageSizing.sampleSize(8000, 6000, 2000))
        assertEquals(1, ImageSizing.sampleSize(3999, 3000, 2000))
    }

    @Test fun sampleSizeIgnoresBadInput() {
        assertEquals(1, ImageSizing.sampleSize(0, 0, 100))
        assertEquals(1, ImageSizing.sampleSize(100, 100, 0))
    }

    @Test fun renderSizeFollowsAspectRatio() {
        val size = ImageSizing.renderSize(PdfPageSize(595f, 842f), 1000)
        assertEquals(1000, size.width)
        assertEquals(1415, size.height)
    }

    @Test fun renderSizeIsCappedByPixelBudget() {
        val size = ImageSizing.renderSize(PdfPageSize(100f, 200f), 10_000, maxPixels = 1_000_000)
        assertTrue(size.width.toLong() * size.height <= 1_000_000)
        assertEquals(2.0, size.height.toDouble() / size.width, 0.01)
    }
}
