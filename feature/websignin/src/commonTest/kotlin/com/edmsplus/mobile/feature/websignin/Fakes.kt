package com.edmsplus.mobile.feature.websignin

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.core.platform.ClipboardService
import com.edmsplus.mobile.core.platform.SaveResult
import com.edmsplus.mobile.core.platform.ShareResult
import com.edmsplus.mobile.core.platform.Sharer
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

val T0: Instant = Instant.fromEpochSeconds(1_800_000_000)

class TestClock(var instant: Instant = T0) : Clock {
    override fun now(): Instant = instant
    fun advance(seconds: Long) {
        instant += seconds.seconds
    }
}

/** Every call that matters is written to [log], so tests can check the order of lock prompt and repository. */
class CallLog {
    val entries = mutableListOf<String>()
    fun add(entry: String) {
        entries += entry
    }
}

class FakeBiometric(private val log: CallLog = CallLog()) : BiometricAuthenticator {
    var availability = BiometricAvailability.Available
    var result: BiometricResult = BiometricResult.Success

    /** When set, the prompt stays open until it is completed. */
    var gate: CompletableDeferred<BiometricResult>? = null
    var prompts = 0

    override fun availability() = availability

    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        prompts++
        log.add("biometric")
        return gate?.await() ?: result
    }
}

class FakeClipboard : ClipboardService {
    override var showsSystemConfirmation = false
    var copied: String? = null
    var wasSensitive: Boolean? = null

    override fun copy(text: String, sensitive: Boolean, label: String) {
        copied = text
        wasSensitive = sensitive
    }
}

class FakeSharer : Sharer {
    var savedName: String? = null
    var savedText: String? = null
    var saveResult: SaveResult = SaveResult.Saved("edms-backup-codes.txt")

    override suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String) = ShareResult.Launched
    override fun shareText(text: String, subject: String?) = ShareResult.Launched
    override suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String) = ShareResult.Launched
    override suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult {
        savedName = fileName
        savedText = bytes.decodeToString()
        return saveResult
    }

    override suspend fun cleanUp() = Unit
}

fun sampleRequest(
    id: String = "req-1",
    status: RequestStatus = RequestStatus.PENDING,
    attemptsLeft: Int = 3,
    requestedAt: Instant = T0,
) = WebSignInRequest(
    id = SignInRequestId(id),
    browser = "Firefox 140",
    os = "Windows 11",
    location = "Nairobi, Kenya",
    ip = "203.0.113.24",
    requestedAt = requestedAt,
    expiresAt = requestedAt + 60.seconds,
    status = status,
    attemptsLeft = attemptsLeft,
)

val SampleBackupCodes = listOf("AAAA-1111", "BBBB-2222", "CCCC-3333", "DDDD-4444").map { BackupCode(it, false) }

class FakeRepository(private val log: CallLog = CallLog()) : WebSignInRepository {
    val request = MutableStateFlow<LoadState<WebSignInRequest>>(LoadState.Content(sampleRequest()))
    val statusFlow = MutableStateFlow<LoadState<WebSignInStatus>>(LoadState.Content(WebSignInStatus(true, T0)))
    val devicesFlow = MutableStateFlow<LoadState<List<WebSignInDevice>>>(LoadState.Content(emptyList()))
    val offline = MutableSharedFlow<OfflineCode>(replay = 1)
    val backup = MutableStateFlow<LoadState<List<BackupCode>>>(LoadState.Content(SampleBackupCodes))

    /** What [approve] answers, in order. The last one repeats. */
    var approvals: MutableList<DataResult<ApprovalOutcome>> = mutableListOf(DataResult.Success(ApprovalOutcome.Approved))
    var enrolResult: DataResult<List<BackupCode>> = DataResult.Success(SampleBackupCodes)
    var simpleResult: DataResult<Unit> = DataResult.Success(Unit)

    var approveCalls = 0
    var approvedNumber: String? = null
    var enrolCalls = 0
    var denied = 0
    var reported = 0
    var turnedOff = 0
    var removed = mutableListOf<DeviceId>()

    override fun status(): Flow<LoadState<WebSignInStatus>> = statusFlow
    override fun devices(): Flow<LoadState<List<WebSignInDevice>>> = devicesFlow
    override fun pendingRequest(): Flow<WebSignInRequest?> = flowOf(null)
    override fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>> = request

    override suspend fun enrol(setupCode: String): DataResult<List<BackupCode>> {
        log.add("enrol")
        enrolCalls++
        return enrolResult
    }

    override suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome> {
        log.add("approve")
        approveCalls++
        approvedNumber = number
        val result = if (approvals.size > 1) approvals.removeAt(0) else approvals.first()
        val current = (request.value as LoadState.Content).value
        when ((result as? DataResult.Success)?.value) {
            ApprovalOutcome.Approved -> request.value = LoadState.Content(current.copy(status = RequestStatus.APPROVED))
            is ApprovalOutcome.WrongNumber -> request.value = LoadState.Content(current.copy(attemptsLeft = current.attemptsLeft - 1))
            ApprovalOutcome.Cancelled -> request.value = LoadState.Content(current.copy(status = RequestStatus.CANCELLED, attemptsLeft = 0))
            ApprovalOutcome.Expired -> request.value = LoadState.Content(current.copy(status = RequestStatus.EXPIRED))
            null -> Unit
        }
        return result
    }

    override suspend fun deny(id: SignInRequestId): DataResult<Unit> {
        denied++
        if (simpleResult is DataResult.Success) setStatus(RequestStatus.DENIED)
        return simpleResult
    }

    override suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit> {
        reported++
        if (simpleResult is DataResult.Success) setStatus(RequestStatus.REPORTED)
        return simpleResult
    }

    private fun setStatus(status: RequestStatus) {
        val current = (request.value as LoadState.Content).value
        request.value = LoadState.Content(current.copy(status = status))
    }

    override fun offlineCode(): Flow<OfflineCode> = offline
    override fun backupCodes(): Flow<LoadState<List<BackupCode>>> = backup

    override suspend fun removeDevice(id: DeviceId): DataResult<Unit> {
        removed += id
        return simpleResult
    }

    override suspend fun turnOff(): DataResult<Unit> {
        log.add("turnOff")
        turnedOff++
        return simpleResult
    }

    override fun history(): Flow<LoadState<List<SignInHistoryEntry>>> = flowOf(LoadState.Content(emptyList()))
}

val Offline = DataResult.Failure(DataError.Offline)
