package com.edmsplus.mobile.feature.websignin.common

import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.core.platform.SaveResult
import com.edmsplus.mobile.core.platform.Sharer

/** Copies or saves backup codes. The clipboard entry is marked sensitive; codes are never logged. */
internal class BackupCodeExporter(
    private val clipboard: ClipboardService,
    private val sharer: Sharer,
) {
    /** Returns what to tell the user: nothing when the system already shows its own confirmation. */
    fun copy(codes: List<BackupCode>): Feedback? {
        clipboard.copy(text(codes), sensitive = true, label = LABEL)
        return if (clipboard.showsSystemConfirmation) null else Feedback.Copied
    }

    suspend fun save(codes: List<BackupCode>): Feedback =
        when (sharer.saveToDownloads(text(codes).encodeToByteArray(), FILE_NAME, "text/plain")) {
            is SaveResult.Saved -> Feedback.Saved
            is SaveResult.Failed -> Feedback.SaveFailed
        }

    // Used codes stay out of the export, so the file never holds a code that no longer works.
    private fun text(codes: List<BackupCode>): String =
        codes.filter { !it.used }.joinToString("\n") { it.code }

    private companion object {
        const val LABEL = "Backup codes"
        const val FILE_NAME = "edms-backup-codes.txt"
    }
}
