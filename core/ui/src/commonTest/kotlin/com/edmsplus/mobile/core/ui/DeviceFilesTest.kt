package com.edmsplus.mobile.core.ui

import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.platform.PickedFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest

class DeviceFilesTest {
    private fun file(size: Int) = PickedFile("x.pdf", size.toLong(), "application/pdf", "content://x") { max ->
        if (size > max) null else ByteArray(size)
    }

    @Test
    fun aSmallFileIsLoaded() = runTest {
        val content = assertIs<FileContent.Bytes>(file(3).toContent())
        assertEquals(3, content.sizeOr(reported = 99))
    }

    @Test
    fun aLargeFileIsHandedOverByReference() = runTest {
        val size = MAX_BYTES_IN_MEMORY.toInt() + 1
        val content = file(size).toContent()
        assertEquals(FileContent.Reference("content://x", "application/pdf"), content)
        assertEquals(size.toLong(), content.sizeOr(reported = size.toLong()))
    }
}
