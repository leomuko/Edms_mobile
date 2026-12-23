package com.edmsplus.mobile.feature.settings.more

import androidx.navigation3.runtime.NavKey

data class MoreUiState(
    val name: String = "",
    val jobTitle: String = "",
    /** The same key `Person.toUi()` uses, so the avatar has one colour across the app. */
    val avatarKey: String = "",
    val workspaceName: String = "",
    /** Null until known, so the row shows no status rather than a wrong one. */
    val webSignInOn: Boolean? = null,
    val appLockOn: Boolean = false,
    val versionName: String = "",
    val isDemo: Boolean = false,
    val confirmingSignOut: Boolean = false,
)

/** Where a row of the More screen leads. Kept apart from the keys so rows can be listed in the UI and tested. */
sealed interface MoreAction {
    data class Open(val key: NavKey) : MoreAction
    data object OpenHelp : MoreAction
    data object OpenWeb : MoreAction
    data object AskSignOut : MoreAction
    data object CancelSignOut : MoreAction
    data object ConfirmSignOut : MoreAction
}

sealed interface MoreEffect {
    data class Navigate(val key: NavKey) : MoreEffect
    data object NoBrowser : MoreEffect
}
