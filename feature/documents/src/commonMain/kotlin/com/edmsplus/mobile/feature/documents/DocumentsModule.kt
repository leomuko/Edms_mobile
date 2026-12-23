package com.edmsplus.mobile.feature.documents

import com.edmsplus.mobile.core.common.AppDispatchers
import com.edmsplus.mobile.core.common.DefaultAppDispatchers
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.feature.documents.browse.BrowseViewModel
import com.edmsplus.mobile.feature.documents.detail.FileDetailViewModel
import com.edmsplus.mobile.feature.documents.picker.FolderPickerArgs
import com.edmsplus.mobile.feature.documents.picker.FolderPickerViewModel
import com.edmsplus.mobile.feature.documents.preview.PreviewViewModel
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_uploads_stopped
import com.edmsplus.mobile.feature.documents.scan.ScanViewModel
import com.edmsplus.mobile.feature.documents.search.SearchViewModel
import com.edmsplus.mobile.feature.documents.support.DeleteNotices
import com.edmsplus.mobile.feature.documents.support.PickedSourceHolder
import com.edmsplus.mobile.feature.documents.support.UploadManager
import com.edmsplus.mobile.feature.documents.upload.UploadViewModel
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module

/** The scope uploads run in. It lives as long as the app, so leaving the Upload screen does not stop them. */
internal val UploadScope = named("documents.uploads")

val documentsModule = module {
    single { PickedSourceHolder() } bind SessionBound::class
    single { DeleteNotices() } bind SessionBound::class
    single(UploadScope) {
        val dispatchers = getOrNull<AppDispatchers>() ?: DefaultAppDispatchers()
        CoroutineScope(SupervisorJob() + dispatchers.main)
    }
    single {
        val scope = get<CoroutineScope>(UploadScope)
        val messages = get<AppMessages>()
        UploadManager(get(), scope, onCutShort = { scope.launch { messages.show(getString(Res.string.docs_uploads_stopped)) } })
    } bind SessionBound::class

    viewModel { (folderId: String) -> BrowseViewModel(folderId, get(), get(), get(), get(), get()) }
    viewModel { (fileId: String) -> FileDetailViewModel(fileId, get(), get(), get(), get(), get()) }
    viewModel { (fileId: String, versionId: String?) -> PreviewViewModel(fileId, versionId, get(), get(), get()) }
    viewModel { (destination: String?) -> UploadViewModel(destination, get(), get(), get(), get()) }
    viewModel { ScanViewModel(Clock.System, get(), get()) }
    viewModel { SearchViewModel(get()) }
    viewModel { (args: FolderPickerArgs) -> FolderPickerViewModel(args, get(), get()) }
}
