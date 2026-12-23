package com.edmsplus.mobile.feature.settings.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.common.updatedWith
import com.edmsplus.mobile.core.domain.profile.ProfileRepository
import com.edmsplus.mobile.core.navigation.MySignature
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(private val profiles: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state = _state.asStateFlow()
    private val _effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()
    private val reload = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            reload.flatMapLatest { profiles.profile() }.collect { result ->
                // Only the loaded profile changes here; what the user is typing lives in `form`.
                // A profile already on screen stays when a later load fails, so the form never disappears mid-edit.
                _state.update { it.copy(profile = it.profile.updatedWith(result)) }
            }
        }
    }

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.StartEdit -> startEdit()
            ProfileAction.Back -> leave()
            is ProfileAction.NameChanged -> edit { it.copy(name = action.value) }
            is ProfileAction.OtherNameChanged -> edit { it.copy(otherName = action.value) }
            is ProfileAction.PhoneChanged -> edit { it.copy(phone = action.value) }
            is ProfileAction.LanguageChanged -> edit { it.copy(language = action.value) }
            is ProfileAction.TimeZoneChanged -> edit { it.copy(timeZone = action.value) }
            ProfileAction.Save -> save()
            is ProfileAction.PhotoPicked -> changePhoto(action)
            ProfileAction.PhotoRejected -> send(ProfileEffect.PhotoNotAccepted)
            ProfileAction.OpenSignature -> send(ProfileEffect.Navigate(MySignature))
            ProfileAction.ConfirmDiscard -> {
                _state.update { it.copy(confirmingDiscard = false) }
                stopEditing()
            }
            ProfileAction.KeepEditing -> _state.update { it.copy(confirmingDiscard = false) }
            ProfileAction.Retry -> {
                _state.update { it.copy(profile = LoadState.Loading) }
                reload.update { it + 1 }
            }
        }
    }

    private fun startEdit() {
        val loaded = (_state.value.profile as? LoadState.Content)?.value ?: return
        _state.update { it.copy(editing = true, form = ProfileForm.of(loaded), errors = ProfileErrors(), showErrors = false) }
    }

    /** Back: leave edit mode (asking first when there are changes), or the screen when not editing. */
    private fun leave() {
        val current = _state.value
        when {
            current.hasChanges && !current.saving -> _state.update { it.copy(confirmingDiscard = true) }
            current.editing -> stopEditing()
            else -> send(ProfileEffect.Close)
        }
    }

    private fun stopEditing() = _state.update {
        it.copy(editing = false, form = null, errors = ProfileErrors(), showErrors = false)
    }

    private fun edit(change: (ProfileForm) -> ProfileForm) = _state.update {
        val form = change(it.form ?: return@update it)
        it.copy(form = form, errors = if (it.showErrors) ProfileRules.validate(form) else it.errors)
    }

    private fun save() {
        val current = _state.value
        val form = current.form ?: return
        if (current.saving) return
        val errors = ProfileRules.validate(form)
        if (errors.any) {
            _state.update { it.copy(errors = errors, showErrors = true) }
            return
        }
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = profiles.update(form.toEdit())
            _state.update { it.copy(saving = false) }
            when (result) {
                is DataResult.Success -> {
                    stopEditing()
                    send(ProfileEffect.Saved)
                }
                is DataResult.Failure -> onSaveFailed(result.error)
            }
        }
    }

    private fun onSaveFailed(error: DataError) {
        if (error is DataError.Validation && "name" in error.fields) {
            _state.update { it.copy(errors = ProfileErrors(name = NameError.Required), showErrors = true) }
        } else {
            send(ProfileEffect.Failed(error))
        }
    }

    private fun changePhoto(action: ProfileAction.PhotoPicked) {
        if (_state.value.changingPhoto) return
        _state.update { it.copy(changingPhoto = true) }
        viewModelScope.launch {
            val result = profiles.changePhoto(action.photo)
            _state.update { it.copy(changingPhoto = false) }
            when (result) {
                is DataResult.Success -> send(ProfileEffect.PhotoUpdated)
                is DataResult.Failure -> send(ProfileEffect.Failed(result.error))
            }
        }
    }

    private fun send(effect: ProfileEffect) {
        _effects.trySend(effect)
    }
}
