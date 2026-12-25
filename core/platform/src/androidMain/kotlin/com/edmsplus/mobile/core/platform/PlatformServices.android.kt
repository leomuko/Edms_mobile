package com.edmsplus.mobile.core.platform

import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

internal actual fun platformServicesModule(): Module = module {
    // Created at start so the tracker sees the first Activity.
    single(createdAtStart = true) { ActivityTracker(androidApplication()) } bind AppForegroundObserver::class
    single<BiometricAuthenticator> { AndroidBiometricAuthenticator(androidContext(), get()) }
    single<Sharer> { AndroidSharer(androidContext(), get()) }
    single<ClipboardService> { AndroidClipboardService(androidContext()) }
    single<UrlOpener> { AndroidUrlOpener(get()) }
    single<Haptics> { AndroidHaptics(get()) }
    single<KeyValueStore> { AndroidKeyValueStore(androidContext()) }
    single<SecureStore> { AndroidSecureStore(androidContext()) }
    single<PdfRenderer> { AndroidPdfRenderer(androidContext()) }
    single<ImageDecoder> { AndroidImageDecoder() }
    single<ImagesToPdf> { AndroidImagesToPdf() }
    single { appInfoOf(androidContext()) }
}
