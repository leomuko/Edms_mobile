@file:OptIn(ExperimentalCoroutinesApi::class)

package com.edmsplus.mobile.feature.documents

import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.core.platform.ImagesToPdf
import com.edmsplus.mobile.core.platform.PdfBuildResult
import com.edmsplus.mobile.core.platform.PdfOpenResult
import com.edmsplus.mobile.core.platform.PdfRenderer
import com.edmsplus.mobile.core.platform.Sharer
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.feature.documents.browse.BrowseViewModel
import com.edmsplus.mobile.feature.documents.detail.FileDetailViewModel
import com.edmsplus.mobile.feature.documents.picker.FolderPickerArgs
import com.edmsplus.mobile.feature.documents.picker.FolderPickerViewModel
import com.edmsplus.mobile.feature.documents.preview.PreviewViewModel
import com.edmsplus.mobile.feature.documents.scan.ScanViewModel
import com.edmsplus.mobile.feature.documents.search.SearchViewModel
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.upload.UploadViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module

private val dependencies = module {
    single<DocumentsRepository> { FakeDocumentsRepository() }
    single<PreferencesRepository> { FakePreferences() }
    single<SearchRepository> { FakeSearchRepository() }
    single { NavResults() }
    single { AppMessages() }
    single<Sharer> { FakeSharer() }
    single<ClipboardService> { FakeClipboard() }
    single<PdfRenderer> {
        object : PdfRenderer {
            override suspend fun open(bytes: ByteArray): PdfOpenResult = error("not opened here")
        }
    }
    single<ImagesToPdf> {
        object : ImagesToPdf {
            override suspend fun shrink(photo: ByteArray): ByteArray? = photo
            override suspend fun build(pages: List<ByteArray>): PdfBuildResult = PdfBuildResult.NoPages
        }
    }
}

internal class DocumentsModuleTest : MainDispatcherTest() {
    private val koin = koinApplication { modules(documentsModule, dependencies) }.koin

    @Test
    fun sharedServicesAreSingletons() {
        assertSame(koin.get<PickedSourceHolder>(), koin.get<PickedSourceHolder>())
        assertSame(koin.get<DeleteNotices>(), koin.get<DeleteNotices>())
        assertSame(koin.get<UploadManager>(), koin.get<UploadManager>())
    }

    @Test
    fun theShellCanReachEverythingThatHoldsTheUsersFiles() {
        val holders = setOf<SessionBound>(koin.get<PickedSourceHolder>(), koin.get<DeleteNotices>(), koin.get<UploadManager>())
        assertEquals(holders, koin.getAll<SessionBound>().toSet())
    }

    @Test
    fun thePickerGetsItsArgumentsWhetherOrNotTheIdsAreNull() = runTest(dispatcher) {
        for (purpose in FolderPickerPurpose.entries) {
            for (start in listOf(null, "finance")) {
                for (exclude in listOf(null, "plan")) {
                    val picker = koin.get<FolderPickerViewModel> { parametersOf(FolderPickerArgs("req", purpose, start, exclude)) }
                    advanceUntilIdle()
                    assertEquals(purpose, picker.state.value.purpose)
                    assertEquals(start?.let(::FolderId) ?: FolderId.Root, picker.state.value.current, "start $start")
                }
            }
        }
    }

    @Test
    fun everyOtherViewModelCanBeCreatedWithAndWithoutItsOptionalIds() = runTest(dispatcher) {
        koin.get<BrowseViewModel> { parametersOf("finance") }
        koin.get<FileDetailViewModel> { parametersOf("plan") }
        koin.get<PreviewViewModel> { parametersOf("plan", null) }
        koin.get<PreviewViewModel> { parametersOf("plan", "v1") }
        koin.get<ScanViewModel>()
        koin.get<SearchViewModel>()
        advanceUntilIdle()
        for (destination in listOf(null, "finance")) {
            val upload = koin.get<UploadViewModel> { parametersOf(destination) }
            assertEquals(destination?.let(::FolderId) ?: FolderId.Root, upload.state.value.destination.id)
        }
    }
}
