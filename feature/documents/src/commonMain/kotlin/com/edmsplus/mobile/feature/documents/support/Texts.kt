package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.feature.documents.resources.Res
import com.edmsplus.mobile.feature.documents.resources.docs_items_count
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_inside
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_no_permission
import com.edmsplus.mobile.feature.documents.resources.docs_refuse_same
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Text for snackbars, built outside composition because effects are handled in a coroutine. */
suspend fun itemsText(count: Int, firstName: String): String =
    if (count == 1) "\u201C$firstName\u201D" else getPluralString(Res.plurals.docs_items_count, count, count)

suspend fun DestinationCheck.refusalText(): String = getString(
    when (this) {
        DestinationCheck.SameFolder -> Res.string.docs_refuse_same
        DestinationCheck.InsideItself -> Res.string.docs_refuse_inside
        DestinationCheck.NoPermission -> Res.string.docs_refuse_no_permission
        DestinationCheck.Allowed -> Res.string.docs_refuse_same
    },
)
