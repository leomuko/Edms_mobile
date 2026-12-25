package com.edmsplus.mobile.feature.settings

import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.QuietHours
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.platform.ImageDecodeResult
import com.edmsplus.mobile.core.platform.ImageDecoder
import com.edmsplus.mobile.feature.settings.more.MoreUiState
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import org.koin.dsl.module

internal val previewMoreState = MoreUiState(
    name = "Amara Okello",
    jobTitle = "Operations Manager",
    workspaceName = "Northwind Holdings",
    webSignInOn = true,
    appLockOn = true,
    versionName = "1.0.0",
    isDemo = true,
)

internal val previewNotificationPreferences = NotificationPreferences(
    pushEnabled = true,
    categories = NotificationCategory.entries.associateWith { it != NotificationCategory.MENTIONS },
    quietHours = QuietHours(enabled = true, start = LocalTime(20, 0), end = LocalTime(7, 0)),
)

internal val previewProfile = Profile(
    userNo = UserNo(1),
    name = "Amara Okello",
    otherName = null,
    email = "amara.okello@example.com",
    phone = "+254 700 000 000",
    department = "Operations",
    jobTitle = "Operations Manager",
    language = "en",
    timeZone = "Africa/Nairobi",
    avatarSeed = 1,
    photo = null,
)

internal val previewSignature = SavedSignature(
    artwork = SignatureArtwork.Drawn(
        listOf(listOf(StrokePoint(0.1f, 0.7f), StrokePoint(0.3f, 0.3f), StrokePoint(0.5f, 0.7f), StrokePoint(0.9f, 0.4f))),
    ),
    updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
)

/** Previews have no app-wide Koin, and the sample profile has no photo to decode. */
internal val previewImageModule = module {
    single<ImageDecoder> {
        object : ImageDecoder {
            override suspend fun decode(bytes: ByteArray, maxDimensionPx: Int) = ImageDecodeResult.Failed
        }
    }
}
