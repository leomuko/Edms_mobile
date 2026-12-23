package com.edmsplus.mobile.feature.documents

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.FileDetail
import com.edmsplus.mobile.core.navigation.Folder
import com.edmsplus.mobile.core.navigation.FolderPicker
import com.edmsplus.mobile.core.navigation.Preview
import com.edmsplus.mobile.core.navigation.ScanDocument
import com.edmsplus.mobile.core.navigation.Search
import com.edmsplus.mobile.core.navigation.Upload
import com.edmsplus.mobile.feature.documents.browse.BrowseRoute
import com.edmsplus.mobile.feature.documents.detail.FileDetailRoute
import com.edmsplus.mobile.feature.documents.picker.FolderPickerRoute
import com.edmsplus.mobile.feature.documents.preview.PreviewRoute
import com.edmsplus.mobile.feature.documents.scan.ScanRoute
import com.edmsplus.mobile.feature.documents.search.SearchRoute
import com.edmsplus.mobile.feature.documents.upload.UploadRoute

/** Navigation entries owned by feature:documents: folders, file detail, preview, upload, scan, search and the folder picker. */
fun EntryProviderScope<NavKey>.documentsEntries(navigator: AppNavigator) {
    entry<DocumentsRoot> { BrowseRoute(FolderId.Root.value, navigator) }
    entry<Folder> { key -> BrowseRoute(key.folderId, navigator) }
    entry<FileDetail> { key -> FileDetailRoute(key.fileId, navigator) }
    entry<Preview> { key -> PreviewRoute(key, navigator) }
    entry<Upload> { key -> UploadRoute(key, navigator) }
    entry<ScanDocument> { key -> ScanRoute(key, navigator) }
    entry<Search> { SearchRoute(navigator) }
    entry<FolderPicker> { key -> FolderPickerRoute(key, navigator) }
}
