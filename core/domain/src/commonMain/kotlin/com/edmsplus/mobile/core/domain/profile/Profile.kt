package com.edmsplus.mobile.core.domain.profile

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalTime

data class Profile(
    val userNo: UserNo,
    val name: String,
    val otherName: String?,
    /** Read only: sign-in identity. */
    val email: String,
    val phone: String?,
    /** Read only: set by an administrator. */
    val department: String,
    val jobTitle: String,
    /** BCP 47 tag, for example `en`. */
    val language: String,
    /** IANA id, for example `Africa/Nairobi`. */
    val timeZone: String,
    val avatarSeed: Int,
    val photo: FileContent.Bytes?,
)

/** The editable fields of [Profile]. `Validation(name)` when blank. */
data class ProfileEdit(
    val name: String,
    val otherName: String?,
    val phone: String?,
    val language: String,
    val timeZone: String,
)

interface ProfileRepository {
    fun profile(): Flow<LoadState<Profile>>

    suspend fun update(edit: ProfileEdit): DataResult<Profile>

    suspend fun changePhoto(photo: FileContent.Bytes): DataResult<Unit>
}

/** Drawn signatures are strokes of points as fractions (0..1) of the pad; uploaded ones are an image. */
sealed interface SignatureArtwork {
    data class Drawn(val strokes: List<List<StrokePoint>>) : SignatureArtwork

    data class Image(val content: FileContent.Bytes) : SignatureArtwork
}

data class StrokePoint(val x: Float, val y: Float)

data class SavedSignature(val artwork: SignatureArtwork, val updatedAt: Instant)

interface SignatureRepository {
    /** Null content means nothing is saved yet. */
    fun saved(): Flow<LoadState<SavedSignature?>>

    /** E-mails a 6-digit code, needed to replace an existing signature. Demo code: 123456. */
    suspend fun requestChangeCode(): DataResult<Unit>

    /**
     * Saves as "my signature". [code] is required when one is already saved: wrong or missing gives
     * `Validation(code)`. Artwork with no strokes gives `Validation(signature)`.
     */
    suspend fun save(artwork: SignatureArtwork, code: String?): DataResult<SavedSignature>
}

enum class AppTheme { SYSTEM, LIGHT, DARK }

enum class DocumentsLayout { LIST, GRID }

data class AppPreferences(
    val theme: AppTheme = AppTheme.SYSTEM,
    val biometricLock: Boolean = false,
    val documentsLayout: DocumentsLayout = DocumentsLayout.LIST,
    val documentsSortBy: SortBy = SortBy.NAME,
    val documentsSortDirection: SortDirection = SortDirection.ASCENDING,
)

enum class NotificationCategory { APPROVALS, MEMOS, LETTERS_AND_CIRCULARS, TASKS, MENTIONS }

data class QuietHours(val enabled: Boolean, val start: LocalTime, val end: LocalTime)

/** Web sign-in alerts are always on and not part of [categories]. */
data class NotificationPreferences(
    val pushEnabled: Boolean,
    val categories: Map<NotificationCategory, Boolean>,
    val quietHours: QuietHours,
)

/**
 * The demo implementation keeps these in memory. The real one must persist them: theme and documents
 * layout are expected to survive restarts.
 */
interface PreferencesRepository {
    /** Synchronous value so the theme applies on the first frame. */
    val appPreferences: StateFlow<AppPreferences>

    suspend fun setTheme(theme: AppTheme)

    /** The UI asks for biometrics first; this stores the result. */
    suspend fun setBiometricLock(enabled: Boolean)

    suspend fun setDocumentsLayout(layout: DocumentsLayout)

    suspend fun setDocumentsSort(by: SortBy, direction: SortDirection)

    fun notificationPreferences(): Flow<LoadState<NotificationPreferences>>

    suspend fun updateNotificationPreferences(update: (NotificationPreferences) -> NotificationPreferences): DataResult<Unit>
}
