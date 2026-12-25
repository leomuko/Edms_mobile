package com.edmsplus.mobile.feature.documents.support

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.navigation.DocumentsRoot
import com.edmsplus.mobile.core.navigation.Folder

/** Where a folder opens. The top one is the Documents tab itself, not another screen on top of it. */
internal fun folderKey(id: FolderId): NavKey = if (id == FolderId.Root) DocumentsRoot else Folder(id.value)
