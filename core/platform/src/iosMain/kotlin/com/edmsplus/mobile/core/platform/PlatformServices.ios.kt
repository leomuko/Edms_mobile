package com.edmsplus.mobile.core.platform

import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

// iOS: real where it takes a few lines (biometrics, clipboard, URLs, haptics, preferences, foreground,
// images). The rest returns a typed "unavailable" until the iOS screens are built.
internal actual fun platformServicesModule(): Module = module {
    single(createdAtStart = true) { IosForegroundObserver() } bind AppForegroundObserver::class
    single<BiometricAuthenticator> { IosBiometricAuthenticator() }
    single<Sharer> { IosSharer() }
    single<ClipboardService> { IosClipboardService() }
    single<UrlOpener> { IosUrlOpener() }
    single<Haptics> { IosHaptics() }
    single<KeyValueStore> { IosKeyValueStore() }
    single<SecureStore> { IosSecureStore() }
    single<PdfRenderer> { IosPdfRenderer() }
    single<ImageDecoder> { IosImageDecoder() }
    single<ImagesToPdf> { IosImagesToPdf() }
    single { iosAppInfo() }
}
