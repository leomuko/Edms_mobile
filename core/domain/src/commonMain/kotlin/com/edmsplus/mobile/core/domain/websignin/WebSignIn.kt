package com.edmsplus.mobile.core.domain.websignin

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.SignInRequestId
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** The whole feature is simulated. ASSUMPTION(api): none of this exists in the collection. */
data class WebSignInStatus(
    val enabled: Boolean,
    val enrolledAt: Instant?,
)

data class WebSignInDevice(
    val id: DeviceId,
    val name: String,
    val platform: String,
    val lastUsedAt: Instant,
    val isThisPhone: Boolean,
)

enum class RequestStatus { PENDING, APPROVED, DENIED, REPORTED, CANCELLED, EXPIRED }

data class WebSignInRequest(
    val id: SignInRequestId,
    val browser: String,
    val os: String,
    val location: String,
    val ip: String,
    val requestedAt: Instant,
    /** Requests live 60 seconds. */
    val expiresAt: Instant,
    val status: RequestStatus,
    /** Wrong numbers allowed before the request is cancelled; starts at 3. */
    val attemptsLeft: Int,
)

/** Result of typing the number shown on the computer. */
sealed interface ApprovalOutcome {
    data object Approved : ApprovalOutcome

    /** "That number doesn't match", [attemptsLeft] tries remain (2, then 1). */
    data class WrongNumber(val attemptsLeft: Int) : ApprovalOutcome

    /** The third wrong number cancels the request. */
    data object Cancelled : ApprovalOutcome

    data object Expired : ApprovalOutcome
}

data class BackupCode(val code: String, val used: Boolean)

data class OfflineCode(val code: String, val validUntil: Instant, val periodSeconds: Int)

enum class SignInOutcome { APPROVED, DENIED, REPORTED, EXPIRED }

data class SignInHistoryEntry(
    val id: String,
    val outcome: SignInOutcome,
    val browser: String,
    val os: String,
    val location: String,
    val at: Instant,
)

interface WebSignInRepository {
    fun status(): Flow<LoadState<WebSignInStatus>>

    fun devices(): Flow<LoadState<List<WebSignInDevice>>>

    /**
     * The request waiting for the user, or null. Emits null again when it expires or is answered.
     * Never fails, so Home can ignore it when quiet.
     */
    fun pendingRequest(): Flow<WebSignInRequest?>

    /** A specific request, also after it ended (to show expired or cancelled states). */
    fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>>

    /**
     * Enrols this phone. Demo setup code: `NWH4-7QK2` (case, spaces and dashes ignored). Anything else gives
     * `Validation(code)`. On success returns the 8 backup codes (also readable via [backupCodes]).
     */
    suspend fun enrol(setupCode: String): DataResult<List<BackupCode>>

    /** The caller has already done the biometric check. `Validation(number)` unless it is two digits. */
    suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome>

    suspend fun deny(id: SignInRequestId): DataResult<Unit>

    /** Denies and records "reported". */
    suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit>

    /** TOTP (RFC 6238, SHA-1, 6 digits, 30 s). Emits a new code every period. */
    fun offlineCode(): Flow<OfflineCode>

    fun backupCodes(): Flow<LoadState<List<BackupCode>>>

    suspend fun removeDevice(id: DeviceId): DataResult<Unit>

    /** Removing this phone turns the feature off. */
    suspend fun turnOff(): DataResult<Unit>

    fun history(): Flow<LoadState<List<SignInHistoryEntry>>>
}
