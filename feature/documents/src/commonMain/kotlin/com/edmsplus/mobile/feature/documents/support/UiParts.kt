package com.edmsplus.mobile.feature.documents.support

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.domain.documents.AccessLevel
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.NameError
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_access_edit
import com.edmsplus.mobile.feature.documents.resources.docs_access_owner
import com.edmsplus.mobile.feature.documents.resources.docs_access_view
import com.edmsplus.mobile.feature.documents.resources.docs_kind_archive
import com.edmsplus.mobile.feature.documents.resources.docs_kind_excel
import com.edmsplus.mobile.feature.documents.resources.docs_kind_other
import com.edmsplus.mobile.feature.documents.resources.docs_kind_pdf
import com.edmsplus.mobile.feature.documents.resources.docs_kind_picture
import com.edmsplus.mobile.feature.documents.resources.docs_kind_powerpoint
import com.edmsplus.mobile.feature.documents.resources.docs_kind_text
import com.edmsplus.mobile.feature.documents.resources.docs_kind_word
import com.edmsplus.mobile.feature.documents.resources.docs_name_duplicate
import com.edmsplus.mobile.feature.documents.resources.docs_name_empty
import com.edmsplus.mobile.feature.documents.resources.docs_name_invalid
import com.edmsplus.mobile.feature.documents.resources.docs_name_too_long
import org.jetbrains.compose.resources.stringResource

@Composable
fun AccessLevel.label(): String = stringResource(
    when (this) {
        AccessLevel.VIEW -> Res.string.docs_access_view
        AccessLevel.EDIT -> Res.string.docs_access_edit
        AccessLevel.OWNER -> Res.string.docs_access_owner
    },
)

/** "PDF", "Word" and so on, as shown under a file name. */
@Composable
fun FileKind.label(): String = stringResource(
    when (this) {
        FileKind.PDF -> Res.string.docs_kind_pdf
        FileKind.WORD -> Res.string.docs_kind_word
        FileKind.EXCEL -> Res.string.docs_kind_excel
        FileKind.POWERPOINT -> Res.string.docs_kind_powerpoint
        FileKind.IMAGE -> Res.string.docs_kind_picture
        FileKind.ARCHIVE -> Res.string.docs_kind_archive
        FileKind.TEXT -> Res.string.docs_kind_text
        FileKind.OTHER -> Res.string.docs_kind_other
    },
)

@Composable
fun NameError.message(): String = stringResource(
    when (this) {
        NameError.EMPTY -> Res.string.docs_name_empty
        NameError.TOO_LONG -> Res.string.docs_name_too_long
        NameError.INVALID_CHARACTERS -> Res.string.docs_name_invalid
        NameError.DUPLICATE -> Res.string.docs_name_duplicate
    },
)

/** A fixed extension at the end of a name box, such as ".pdf". Null when the file has none. */
fun extensionLabel(extension: String): (@Composable () -> Unit)? = extension.takeIf { it.isNotEmpty() }?.let {
    { Text(".$it", style = EdmsTheme.typography.body, color = EdmsTheme.colors.textMuted) }
}
