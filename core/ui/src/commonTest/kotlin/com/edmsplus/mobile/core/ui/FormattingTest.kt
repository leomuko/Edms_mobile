package com.edmsplus.mobile.core.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class FormattingTest {
    @Test
    fun fileSizes() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("1023 B", formatFileSize(1023))
        assertEquals("1 KB", formatFileSize(1024))
        assertEquals("12 KB", formatFileSize(12_300))
        assertEquals("1 MB", formatFileSize(1_048_575)) // never "1024 KB"
        assertEquals("3.4 MB", formatFileSize(3_565_158))
        assertEquals("1 GB", formatFileSize(1_073_741_823)) // never "1024 MB"
        assertEquals("2.5 GB", formatFileSize(2_684_354_560))
    }

    @Test
    fun datesUseTheGivenZone() {
        val lateEvening = Instant.parse("2026-12-31T23:05:00Z")
        assertEquals("31 Dec 2026, 23:05", DateText.dateTime(lateEvening, TimeZone.UTC))
        assertEquals("1 Jan 2027, 02:05", DateText.dateTime(lateEvening, TimeZone.of("UTC+3")))
    }
}
