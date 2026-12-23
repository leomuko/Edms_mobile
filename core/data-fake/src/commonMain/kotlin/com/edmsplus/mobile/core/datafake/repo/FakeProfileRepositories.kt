package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.MappedStateFlow
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.ProfileEdit
import com.edmsplus.mobile.core.domain.profile.ProfileRepository
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

internal class FakeProfileRepository(private val store: FakeStore) : ProfileRepository {
    override fun profile(): Flow<LoadState<Profile>> = store.observeEntity { it.profile }

    override suspend fun update(edit: ProfileEdit): DataResult<Profile> = store.act {
        if (edit.name.isBlank()) return@act DataResult.Failure(DataError.Validation(mapOf("name" to "Enter your name")))
        store.update { it.copy(profile = it.profile.copy(name = edit.name.trim(), otherName = edit.otherName?.trim()?.ifEmpty { null }, phone = edit.phone?.trim()?.ifEmpty { null }, language = edit.language, timeZone = edit.timeZone)) }
        DataResult.Success(store.world.value.profile)
    }

    override suspend fun changePhoto(photo: FileContent.Bytes): DataResult<Unit> = store.act {
        store.update { it.copy(profile = it.profile.copy(photo = photo)) }
        DataResult.Success(Unit)
    }
}

internal class FakeSignatureRepository(private val store: FakeStore) : SignatureRepository {
    override fun saved(): Flow<LoadState<SavedSignature?>> = store.observe<SavedSignature?> { it.signature }

    override suspend fun requestChangeCode(): DataResult<Unit> = store.act {
        store.update { it.copy(signatureCodeSent = true) }
        DataResult.Success(Unit)
    }

    override suspend fun save(artwork: SignatureArtwork, code: String?): DataResult<SavedSignature> = store.act {
        val blank = when (artwork) {
            is SignatureArtwork.Drawn -> artwork.strokes.none { it.size >= 2 }
            is SignatureArtwork.Image -> artwork.content.bytes.isEmpty()
        }
        if (blank) return@act DataResult.Failure(DataError.Validation(mapOf("signature" to "Draw or upload your signature")))
        val w = store.world.value
        if (w.signature != null && code?.trim() != CHANGE_CODE) {
            return@act DataResult.Failure(DataError.Validation(mapOf("code" to "That code is not correct")))
        }
        val saved = SavedSignature(artwork, store.now())
        store.update { it.copy(signature = saved) }
        DataResult.Success(saved)
    }

    companion object {
        const val CHANGE_CODE = "123456"
    }
}

internal class FakePreferencesRepository(private val store: FakeStore) : PreferencesRepository {
    override val appPreferences: StateFlow<AppPreferences> = MappedStateFlow(store.world) { it.appPreferences }

    private fun edit(transform: (AppPreferences) -> AppPreferences) = store.update { it.copy(appPreferences = transform(it.appPreferences)) }

    override suspend fun setTheme(theme: AppTheme) = edit { it.copy(theme = theme) }

    override suspend fun setBiometricLock(enabled: Boolean) = edit { it.copy(biometricLock = enabled) }

    override suspend fun setDocumentsLayout(layout: DocumentsLayout) = edit { it.copy(documentsLayout = layout) }

    override suspend fun setDocumentsSort(by: SortBy, direction: SortDirection) = edit { it.copy(documentsSortBy = by, documentsSortDirection = direction) }

    override fun notificationPreferences(): Flow<LoadState<NotificationPreferences>> = store.observeEntity { it.notificationPreferences }

    override suspend fun updateNotificationPreferences(update: (NotificationPreferences) -> NotificationPreferences): DataResult<Unit> = store.act {
        store.update { it.copy(notificationPreferences = update(it.notificationPreferences)) }
        DataResult.Success(Unit)
    }
}
