package com.edmsplus.mobile.feature.inbox.memos.compose

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.communications.DraftAttachment
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.UploadItem
import com.edmsplus.mobile.core.domain.documents.UploadState
import com.edmsplus.mobile.core.platform.PickedFile
import com.edmsplus.mobile.core.ui.sizeOr
import com.edmsplus.mobile.core.ui.toContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * A memo attaches EDMS files, so a file from the device is uploaded first.
 * ASSUMPTION(api): there is no attachment-only upload, so the file lands at the top of Documents.
 */
internal suspend fun DocumentsRepository.uploadAttachment(file: PickedFile): DataResult<DraftAttachment> {
    val content = try {
        file.toContent()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (unreadable: Exception) {
        // The platform reader throws when the file has gone or the permission expired.
        return DataResult.Failure(DataError.Unknown(unreadable.message))
    }
    val item = UploadItem(file.name, content.sizeOr(file.sizeBytes), file.mimeType, content)
    return when (val end = upload(item, FolderId.Root).first { it !is UploadState.Progress }) {
        is UploadState.Done -> DataResult.Success(DraftAttachment(end.file.id, end.file.name, end.file.sizeBytes))
        is UploadState.Failed -> DataResult.Failure(end.error)
        is UploadState.Progress -> DataResult.Failure(DataError.Unknown())
    }
}
