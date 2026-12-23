package com.edmsplus.mobile.feature.websignin

import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.RequestStatus
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.feature.websignin.overview.OverviewData
import com.edmsplus.mobile.feature.websignin.request.RequestPhase
import com.edmsplus.mobile.feature.websignin.request.RequestUiState
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val previewNow = Instant.parse("2026-12-14T09:30:00Z")

internal val previewBackupCodes = listOf(
    "R4KM-9TWD", "H7PX-2NQF", "B8LC-5VJR", "M3DS-6YKT", "Q9WF-4GHN", "T2ZB-8MPL", "K6NV-3RXC", "D5JH-7QSB",
).mapIndexed { index, code -> BackupCode(code, used = index == 1) }

private val previewThisPhone = WebSignInDevice(DeviceId("phone"), "Amara's phone", "Android 15", previewNow, true)

internal val previewDevices = listOf(
    previewThisPhone,
    WebSignInDevice(DeviceId("tablet"), "Operations tablet", "Android 14", previewNow, false),
)

internal val previewHistory = listOf(
    SignInHistoryEntry("1", SignInOutcome.APPROVED, "Firefox 140", "Windows 11", "Nairobi, Kenya", previewNow),
    SignInHistoryEntry("2", SignInOutcome.DENIED, "Chrome 131", "macOS 15", "Mombasa, Kenya", previewNow),
)

internal val previewOverview = OverviewData(
    enabled = true,
    enrolledAt = previewNow,
    thisPhone = previewThisPhone,
    deviceCount = previewDevices.size,
)

internal val previewActiveRequest = RequestUiState.Active(
    request = WebSignInRequest(
        id = SignInRequestId("preview"),
        browser = "Firefox 140",
        os = "Windows 11",
        location = "Nairobi, Kenya",
        ip = "203.0.113.24",
        requestedAt = previewNow,
        expiresAt = previewNow + 60.seconds,
        status = RequestStatus.PENDING,
        attemptsLeft = 3,
    ),
    digits = "47",
    secondsLeft = 42,
    fraction = 0.7f,
    phase = RequestPhase.Idle,
    notice = null,
    hasScreenLock = true,
    choosingDeny = false,
)
