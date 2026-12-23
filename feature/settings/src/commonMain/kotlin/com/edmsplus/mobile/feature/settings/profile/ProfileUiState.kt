package com.edmsplus.mobile.feature.settings.profile

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.profile.Profile

data class ProfileUiState(
    val profile: LoadState<Profile> = LoadState.Loading,
    val editing: Boolean = false,
    val form: ProfileForm? = null,
    val errors: ProfileErrors = ProfileErrors(),
    val showErrors: Boolean = false,
    val saving: Boolean = false,
    val changingPhoto: Boolean = false,
    val confirmingDiscard: Boolean = false,
) {
    val hasChanges: Boolean
        get() {
            val loaded = (profile as? LoadState.Content)?.value ?: return false
            return editing && form != ProfileForm.of(loaded)
        }
}

sealed interface ProfileAction {
    data object StartEdit : ProfileAction
    data class NameChanged(val value: String) : ProfileAction
    data class OtherNameChanged(val value: String) : ProfileAction
    data class PhoneChanged(val value: String) : ProfileAction
    data class LanguageChanged(val value: String) : ProfileAction
    data class TimeZoneChanged(val value: String) : ProfileAction
    data object Save : ProfileAction
    data class PhotoPicked(val photo: FileContent.Bytes) : ProfileAction
    data object PhotoRejected : ProfileAction
    data object OpenSignature : ProfileAction
    data object Back : ProfileAction
    data object ConfirmDiscard : ProfileAction
    data object KeepEditing : ProfileAction
    data object Retry : ProfileAction
}

sealed interface ProfileEffect {
    data class Navigate(val key: NavKey) : ProfileEffect
    data object Close : ProfileEffect
    data object Saved : ProfileEffect
    data object PhotoUpdated : ProfileEffect
    data object PhotoNotAccepted : ProfileEffect
    data class Failed(val error: DataError) : ProfileEffect
}
