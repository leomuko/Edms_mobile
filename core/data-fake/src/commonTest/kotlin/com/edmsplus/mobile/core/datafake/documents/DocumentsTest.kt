package com.edmsplus.mobile.core.datafake.documents

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.datafake.Env
import com.edmsplus.mobile.core.datafake.content
import com.edmsplus.mobile.core.datafake.error
import com.edmsplus.mobile.core.datafake.value
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.FilePreview
import com.edmsplus.mobile.core.domain.documents.ItemFilter
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

private val FINANCE = FolderId("fld-finance")
private val LEGAL = FolderId("fld-legal")
private val BUDGETS = FolderId("fld-finance-budgets")

class DocumentsTest {
    @Test
    fun `the seed has six root folders and breadcrumbs three levels deep`() = runTest {
        val env = Env(this, backgroundScope)
        val root = env.documents.folder(FolderId.Root).content()
        assertEquals(listOf("Finance", "Human Resources", "IT", "Legal", "Operations", "Procurement"), root.folders.map { it.name })
        val deep = env.documents.folder(FolderId("fld-finance-fy2026")).content()
        assertEquals(listOf("Finance", "Budgets", "FY2026"), deep.breadcrumbs.map { it.name })
        assertEquals(3, deep.fileCount)
    }

    @Test
    fun `filters keep the unfiltered totals and sorting follows the request`() = runTest {
        val env = Env(this, backgroundScope)
        val files = env.documents.folder(FINANCE, filter = ItemFilter.FILES).content()
        assertTrue(files.folders.isEmpty())
        assertEquals(3, files.folderCount)
        assertEquals(2, files.fileCount)
        val bySize = env.documents.folder(FolderId("fld-finance-fy2026"), SortBy.SIZE, SortDirection.DESCENDING).content()
        assertEquals(bySize.files.sortedByDescending { it.sizeBytes }, bySize.files)
        val newest = env.documents.folder(FolderId("fld-finance-reports"), SortBy.MODIFIED, SortDirection.DESCENDING).content()
        assertEquals(newest.files.sortedByDescending { it.modifiedAt }, newest.files)
    }

    @Test
    fun `new folder names are validated like the sheet does`() = runTest {
        val env = Env(this, backgroundScope)
        suspend fun fieldError(name: String) = (env.documents.createFolder(FolderId.Root, name).error() as DataError.Validation).fields.keys
        assertEquals(setOf("name"), fieldError(""))
        assertEquals(setOf("name"), fieldError("   "))
        assertEquals(setOf("name"), fieldError("a".repeat(121)))
        for (c in "/\\:*?\"<>|") assertEquals(setOf("name"), fieldError("Bad${c}name"))
        assertEquals(setOf("name"), fieldError("finance"))
        env.documents.createFolder(FolderId.Root, "a".repeat(120)).value()
        val created = env.documents.createFolder(FINANCE, "  2027 Audit  ").value()
        assertEquals("2027 Audit", created.name)
        assertEquals(created.id, env.documents.folder(FINANCE).content().folders.first { it.name == "2027 Audit" }.id)
        assertEquals(setOf("name"), fieldError("a".repeat(120)))
    }

    @Test
    fun `folders without permission refuse changes`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(DataError.Forbidden, env.documents.createFolder(LEGAL, "Notes").error())
        val file = ItemRef.File(FileId("file-renewal-letter"))
        assertEquals(DataError.Forbidden, env.documents.rename(ItemRef.Folder(LEGAL), "Law").error())
        assertTrue(env.documents.folder(LEGAL).content().folder.permissions.canEdit.not())
        // The letter was uploaded by the user, so the user owns it even in a read-only folder.
        env.documents.rename(file, "Bluewater Renewal Letter v2.pdf").value()
    }

    @Test
    fun `deleting moves to the recycle bin and restoring brings the file back`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.documents.folder(FolderId("fld-ops-facilities")).content().files.first { it.name.endsWith(".docx") }
        val binBefore = env.recycleBin.items().content().size

        env.documents.delete(listOf(ItemRef.File(file.id))).value()

        assertFalse(env.documents.folder(FolderId("fld-ops-facilities")).content().files.any { it.id == file.id })
        assertFalse(env.documents.recentFiles(100).content().any { it.id == file.id })
        val bin = env.recycleBin.items().content()
        assertEquals(binBefore + 1, bin.size)
        assertEquals("Operations / Facilities", bin.first { it.id == DeletedItemId(file.id.value) }.originalPath)

        env.recycleBin.restore(DeletedItemId(file.id.value)).value()
        assertTrue(env.documents.folder(FolderId("fld-ops-facilities")).content().files.any { it.id == file.id })
        assertEquals(binBefore, env.recycleBin.items().content().size)
    }

    @Test
    fun `undo delete restores a folder with its contents`() = runTest {
        val env = Env(this, backgroundScope)
        val ref = ItemRef.Folder(FolderId("fld-finance-tax"))
        val before = env.documents.folder(FolderId("fld-finance-tax")).content().fileCount
        env.documents.delete(listOf(ref)).value()
        assertEquals(DataError.NotFound, (env.documents.folder(FolderId("fld-finance-tax")).first { it !is com.edmsplus.mobile.core.common.LoadState.Loading } as com.edmsplus.mobile.core.common.LoadState.Failed).error)
        env.documents.undoDelete(listOf(ref)).value()
        assertEquals(before, env.documents.folder(FolderId("fld-finance-tax")).content().fileCount)
        assertEquals("Finance", env.documents.folder(FolderId("fld-finance-tax")).content().breadcrumbs.first().name)
    }

    @Test
    fun `viewers cannot delete and permanent delete respects legal hold`() = runTest {
        val env = Env(this, backgroundScope)
        val viewerFile = env.documents.folder(FolderId("fld-legal-suppliers")).content().files.first { it.name.startsWith("Standard NDA") }
        assertEquals(DataError.Forbidden, env.documents.delete(listOf(ItemRef.File(viewerFile.id))).error())

        assertEquals(DataError.Forbidden, env.recycleBin.deletePermanently(DeletedItemId("del-falcon-draft")).error())
        assertEquals(DataError.Forbidden, env.recycleBin.deletePermanently(DeletedItemId("del-board-pack")).error())
        env.recycleBin.deletePermanently(DeletedItemId("del-screenshot")).value()
        assertFalse(env.recycleBin.items().content().any { it.id == DeletedItemId("del-screenshot") })
        assertEquals(9 - 1, env.recycleBin.items().content().size)
    }

    @Test
    fun `restoring when the original folder is gone goes to the top level`() = runTest {
        val env = Env(this, backgroundScope)
        env.documents.delete(listOf(ItemRef.Folder(FolderId("fld-finance-tax")))).value()
        env.recycleBin.restore(DeletedItemId("del-vendor-list")).value()
        env.documents.delete(listOf(ItemRef.Folder(FolderId("fld-proc-vendors")))).value()
        env.recycleBin.restore(DeletedItemId("fld-proc-vendors")).value()
        assertTrue(env.documents.folder(FolderId("fld-proc-vendors")).content().files.isNotEmpty())
    }

    @Test
    fun `an upload shows in the folder and in recent files`() = runTest {
        val env = Env(this, backgroundScope)
        val states = env.documents.upload(UploadItem("Site Report.pdf", 12_000, "application/pdf", FileContent.Reference("content://x", null)), BUDGETS).toList()
        assertIs<UploadState.Progress>(states.first())
        val done = states.last()
        assertIs<UploadState.Done>(done)
        assertTrue(env.documents.folder(BUDGETS).content().files.any { it.id == done.file.id })
        assertEquals(done.file.id, env.documents.recentFiles(1).content().single().id)
        assertEquals(2, env.documents.versions(done.file.id).content().size + 1)
    }

    @Test
    fun `names containing fail fail and a taken name gets a number`() = runTest {
        val env = Env(this, backgroundScope)
        val failing = env.documents.upload(UploadItem("This will FAIL.pdf", 1, null, FileContent.Reference("x", null)), BUDGETS).toList()
        assertIs<UploadState.Failed>(failing.last())
        assertFalse(env.documents.folder(BUDGETS).content().files.any { it.name.contains("FAIL") })

        val first = env.documents.upload(UploadItem("Budget Approval Matrix.pdf", 1, null, FileContent.Reference("x", null)), BUDGETS).toList().last()
        assertEquals("Budget Approval Matrix (1).pdf", (first as UploadState.Done).file.name)
    }

    @Test
    fun `repeated uploads of one name count up`() = runTest {
        val env = Env(this, backgroundScope)
        suspend fun upload() = (env.documents.upload(UploadItem("note.txt", 1, null, FileContent.Reference("x", null)), BUDGETS).toList().last() as UploadState.Done).file.name
        assertEquals(listOf("note.txt", "note (1).txt", "note (2).txt", "note (3).txt"), List(4) { upload() })
    }

    @Test
    fun `uploading needs edit permission in the destination`() = runTest {
        val env = Env(this, backgroundScope)
        val result = env.documents.upload(UploadItem("a.pdf", 1, null, FileContent.Reference("x", null)), LEGAL).toList().last()
        assertEquals(UploadState.Failed(DataError.Forbidden), result)
        assertEquals(UploadState.Failed(DataError.NotFound), env.documents.upload(UploadItem("a.pdf", 1, null, FileContent.Reference("x", null)), FolderId("nope")).toList().last())
    }

    @Test
    fun `destination checks explain why a folder is not allowed`() = runTest {
        val env = Env(this, backgroundScope)
        val budgets = ItemRef.Folder(BUDGETS)
        assertEquals(DestinationCheck.SameFolder, env.documents.checkDestination(listOf(budgets), FINANCE))
        assertEquals(DestinationCheck.InsideItself, env.documents.checkDestination(listOf(budgets), FolderId("fld-finance-fy2026")))
        assertEquals(DestinationCheck.InsideItself, env.documents.checkDestination(listOf(budgets), BUDGETS))
        assertEquals(DestinationCheck.NoPermission, env.documents.checkDestination(listOf(budgets), LEGAL))
        assertEquals(DestinationCheck.Allowed, env.documents.checkDestination(listOf(budgets), FolderId("fld-it")))
        assertEquals(DestinationCheck.Allowed, env.documents.checkDestination(emptyList(), FINANCE))
        assertEquals(DataError.Validation::class, env.documents.move(listOf(budgets), FolderId("fld-finance-fy2026")).error()!!::class)
    }

    @Test
    fun `move and copy change the tree and rename rejects duplicates`() = runTest {
        val env = Env(this, backgroundScope)
        val file = env.documents.folder(FolderId("fld-finance-tax")).content().files.first()
        env.documents.move(listOf(ItemRef.File(file.id)), FolderId("fld-finance-reports")).value()
        assertTrue(env.documents.folder(FolderId("fld-finance-reports")).content().files.any { it.id == file.id })
        env.documents.copy(listOf(ItemRef.File(file.id)), FolderId("fld-finance-reports")).value()
        assertTrue(env.documents.folder(FolderId("fld-finance-reports")).content().files.any { it.name.contains("(copy)") })
        val other = env.documents.folder(FolderId("fld-finance-reports")).content().files.first { it.id != file.id && !it.name.contains("copy") }
        assertIs<DataError.Validation>(env.documents.rename(ItemRef.File(file.id), other.name.uppercase()).error())
        env.documents.copy(listOf(ItemRef.Folder(BUDGETS)), FolderId("fld-it")).value()
        assertEquals(1, env.documents.folder(FolderId("fld-it")).content().folders.count { it.name == "Budgets" })
        assertEquals(env.documents.folder(BUDGETS).content().folderCount, env.documents.folder(FolderId("fld-it")).content().folders.first { it.name == "Budgets" }.itemCount - 1)
    }

    @Test
    fun `preview matches the file kind`() = runTest {
        val env = Env(this, backgroundScope)
        assertEquals(6, SamplePdf.pages(env.documents.previewOf(FileId("file-travel-policy")).value() as FilePreview.Pdf))
        assertEquals(1, SamplePdf.pages(env.documents.previewOf(FileId("file-renewal-letter")).value() as FilePreview.Pdf))
        assertIs<FilePreview.Image>(env.documents.previewOf(FileId("file-warehouse-photo")).value())
        assertIs<FilePreview.Image>(env.documents.previewOf(FileId("file-ticket-chart")).value())
        assertIs<FilePreview.Text>(env.documents.previewOf(FileId("file-walkround-notes")).value())
        val word = env.documents.folder(FolderId("fld-ops-facilities")).content().files.first { it.name.endsWith(".docx") }
        assertIs<FilePreview.External>(env.documents.previewOf(word.id).value())
        assertEquals(DataError.NotFound, env.documents.previewOf(FileId("missing")).error())
    }

    @Test
    fun `the seed has the edge case files`() = runTest {
        val env = Env(this, backgroundScope)
        val longName = env.documents.file(FileId("file-long-name")).content().file.name
        assertTrue(longName.length > 150)
        val share = env.documents.shareInfo(FileId("file-travel-policy")).value()
        assertTrue(share.link != null && share.people.isNotEmpty())
    }
}

private object SamplePdf {
    /** Counts `/Type /Page` objects (not `/Pages`) in the PDF bytes. */
    fun pages(pdf: FilePreview.Pdf): Int = pdf.content.bytes.decodeToString().split("/Type /Page ").size - 1
}
