package com.edmsplus.mobile.core.datafake.repo

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.datafake.store.WebSignInData
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.security.Base32
import com.edmsplus.mobile.core.domain.security.Totp
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

@OptIn(ExperimentalCoroutinesApi::class)
internal class FakeWebSignInRepository(private val store: FakeStore) : WebSignInRepository {
    override fun status(): Flow<LoadState<WebSignInStatus>> = store.observeEntity { WebSignInStatus(it.webSignIn.enabled, it.webSignIn.enrolledAt) }

    override fun devices(): Flow<LoadState<List<WebSignInDevice>>> = store.observe(empty = emptyList()) { w ->
        w.webSignIn.devices.sortedWith(compareByDescending<WebSignInDevice> { it.isThisPhone }.thenByDescending { it.lastUsedAt })
    }

    override fun pendingRequest(): Flow<WebSignInRequest?> =
        combine(store.world.map { w -> w.webSignIn.requests.lastOrNull { it.status == RequestStatus.PENDING } }, store.scenario) { r, s ->
            if (s == Scenario.Normal || s == Scenario.Slow) r else null
        }.distinctUntilChanged().transformLatest { r ->
            val remaining = r?.let { it.expiresAt - store.now() }
            if (r == null || remaining == null || remaining <= Duration.ZERO) {
                emit(null)
            } else {
                emit(r)
                delay(remaining)
                emit(null)
            }
        }

    override fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>> =
        store.observeEntity { w -> w.webSignIn.requests.firstOrNull { it.id == id }?.expiredIfDue(store.now()) }
            .transformLatest { state ->
                emit(state)
                val request = (state as? LoadState.Content)?.value
                if (request != null && request.status == RequestStatus.PENDING) {
                    delay(request.expiresAt - store.now())
                    emit(LoadState.Content(request.copy(status = RequestStatus.EXPIRED)))
                }
            }

    private fun WebSignInRequest.expiredIfDue(now: Instant) = if (status == RequestStatus.PENDING && expiresAt <= now) copy(status = RequestStatus.EXPIRED) else this

    override suspend fun enrol(setupCode: String): DataResult<List<BackupCode>> = store.act {
        if (setupCode.uppercase().filter { it.isLetterOrDigit() } != SETUP_CODE.filter { it.isLetterOrDigit() }) {
            return@act DataResult.Failure(DataError.Validation(mapOf("code" to "That setup code isn't valid. Check it on the web and try again.")))
        }
        val codes = BACKUP_CODES.map { BackupCode(it, false) }
        store.update { w ->
            val phone = WebSignInDevice(DeviceId("dev-phone"), "This phone", "Android 16", store.now(), true)
            w.copy(webSignIn = w.webSignIn.copy(enabled = true, enrolledAt = store.now(), devices = w.webSignIn.devices.filter { !it.isThisPhone } + phone, backupCodes = codes))
        }
        DataResult.Success(codes)
    }

    override suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome> = store.act {
        if (number.length != 2 || !number.all { it.isDigit() }) {
            return@act DataResult.Failure(DataError.Validation(mapOf("number" to "Enter the two-digit number")))
        }
        val now = store.now()
        val data = store.world.value.webSignIn
        val request = data.requests.firstOrNull { it.id == id }?.expiredIfDue(now) ?: return@act DataResult.Failure(DataError.NotFound)
        when (request.status) {
            RequestStatus.EXPIRED -> {
                finish(request.copy(status = RequestStatus.EXPIRED), SignInOutcome.EXPIRED, now, addHistory = true)
                DataResult.Success(ApprovalOutcome.Expired)
            }
            RequestStatus.PENDING -> if (data.numbers[id] == number) {
                finish(request.copy(status = RequestStatus.APPROVED), SignInOutcome.APPROVED, now)
                DataResult.Success(ApprovalOutcome.Approved)
            } else {
                val left = request.attemptsLeft - 1
                if (left <= 0) {
                    finish(request.copy(status = RequestStatus.CANCELLED, attemptsLeft = 0), SignInOutcome.DENIED, now)
                    DataResult.Success(ApprovalOutcome.Cancelled)
                } else {
                    replace(request.copy(attemptsLeft = left))
                    DataResult.Success(ApprovalOutcome.WrongNumber(left))
                }
            }
            else -> DataResult.Failure(DataError.Conflict)
        }
    }

    private fun replace(request: WebSignInRequest) = store.update { w ->
        w.copy(webSignIn = w.webSignIn.copy(requests = w.webSignIn.requests.map { if (it.id == request.id) request else it }))
    }

    private fun finish(request: WebSignInRequest, outcome: SignInOutcome, now: Instant, addHistory: Boolean = true) = store.update { w ->
        val d = w.webSignIn
        val entry = SignInHistoryEntry("h-${request.id.value}", outcome, request.browser, request.os, request.location, now)
        w.copy(
            webSignIn = d.copy(
                requests = d.requests.map { if (it.id == request.id) request else it },
                history = if (addHistory && d.history.none { it.id == entry.id }) listOf(entry) + d.history else d.history,
                devices = if (outcome == SignInOutcome.APPROVED) d.devices.map { if (it.isThisPhone) it.copy(lastUsedAt = now) else it } else d.devices,
            ),
        )
    }

    private fun end(id: SignInRequestId, status: RequestStatus, outcome: SignInOutcome): DataResult<Unit> {
        val request = store.world.value.webSignIn.requests.firstOrNull { it.id == id } ?: return DataResult.Failure(DataError.NotFound)
        if (request.status != RequestStatus.PENDING) return DataResult.Failure(DataError.Conflict)
        finish(request.copy(status = status), outcome, store.now())
        return DataResult.Success(Unit)
    }

    override suspend fun deny(id: SignInRequestId): DataResult<Unit> = store.act { end(id, RequestStatus.DENIED, SignInOutcome.DENIED) }

    override suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit> = store.act { end(id, RequestStatus.REPORTED, SignInOutcome.REPORTED) }

    override fun offlineCode(): Flow<OfflineCode> = flow {
        val secret = Base32.decode(DEMO_SECRET)
        while (true) {
            val now = store.now()
            val seconds = now.epochSeconds
            val validUntil = Instant.fromEpochSeconds((seconds / PERIOD + 1) * PERIOD)
            emit(OfflineCode(Totp.generate(secret, seconds, 6, PERIOD), validUntil, PERIOD))
            delay(validUntil - now)
        }
    }

    override fun backupCodes(): Flow<LoadState<List<BackupCode>>> = store.observe(empty = emptyList()) { it.webSignIn.backupCodes }

    override suspend fun removeDevice(id: DeviceId): DataResult<Unit> = store.act {
        val device = store.world.value.webSignIn.devices.firstOrNull { it.id == id } ?: return@act DataResult.Failure(DataError.NotFound)
        if (device.isThisPhone) {
            turnOffNow()
        } else {
            store.update { w -> w.copy(webSignIn = w.webSignIn.copy(devices = w.webSignIn.devices.filter { it.id != id })) }
        }
        DataResult.Success(Unit)
    }

    private fun turnOffNow() = store.update { w ->
        w.copy(webSignIn = w.webSignIn.copy(enabled = false, enrolledAt = null, devices = emptyList(), backupCodes = emptyList()))
    }

    override suspend fun turnOff(): DataResult<Unit> = store.act {
        turnOffNow()
        DataResult.Success(Unit)
    }

    override fun history(): Flow<LoadState<List<SignInHistoryEntry>>> = store.observe(empty = emptyList()) { w ->
        val now = store.now()
        val expired = w.webSignIn.requests.filter { it.status == RequestStatus.PENDING && it.expiresAt <= now }
            .filter { r -> w.webSignIn.history.none { it.id == "h-${r.id.value}" } }
            .map { SignInHistoryEntry("h-${it.id.value}", SignInOutcome.EXPIRED, it.browser, it.os, it.location, it.expiresAt) }
        (w.webSignIn.history + expired).sortedByDescending { it.at }
    }

    companion object {
        const val SETUP_CODE = "NWH4-7QK2"
        const val PERIOD = 30

        /** Base32 secret of the demo authenticator. */
        const val DEMO_SECRET = "NWHQK2PLMRVT3XZ6ADBCEF4G"
        val BACKUP_CODES = listOf("R4KM-9TWD", "J7XQ-2BNA", "C8VE-5LHP", "Z3GD-6YRU", "W9TS-1MCF", "N2AB-8QJK", "F5LY-4XEH", "U6PV-3DZG")
    }
}

internal fun WebSignInData.latestPendingNumber(): String? =
    requests.lastOrNull { it.status == RequestStatus.PENDING }?.let { numbers[it.id] }
