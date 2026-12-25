package com.edmsplus.mobile.core.ui

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.ui.resources.Res
import com.edmsplus.mobile.core.ui.resources.ui_error_conflict
import com.edmsplus.mobile.core.ui.resources.ui_error_forbidden
import com.edmsplus.mobile.core.ui.resources.ui_error_generic
import com.edmsplus.mobile.core.ui.resources.ui_error_not_found
import com.edmsplus.mobile.core.ui.resources.ui_error_offline
import com.edmsplus.mobile.core.ui.resources.ui_error_unauthorized
import com.edmsplus.mobile.core.ui.resources.ui_error_validation
import org.jetbrains.compose.resources.StringResource

/**
 * Snackbar text for a failed action. Screens that can say something more specific should do so.
 * Whole-screen load failures use `StateHost` instead.
 */
val DataError.messageRes: StringResource
    get() = when (this) {
        DataError.Offline -> Res.string.ui_error_offline
        DataError.Unauthorized -> Res.string.ui_error_unauthorized
        DataError.Forbidden -> Res.string.ui_error_forbidden
        DataError.NotFound -> Res.string.ui_error_not_found
        DataError.Conflict -> Res.string.ui_error_conflict
        is DataError.Validation -> Res.string.ui_error_validation
        is DataError.Unknown -> Res.string.ui_error_generic
    }
