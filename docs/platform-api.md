# core:platform API

Package `com.edmsplus.mobile.core.platform`. Everything below is `commonMain`. Get services two ways:
- **Koin** (`single`, already in `platformModule`): inject into ViewModels or use `koinInject<T>()` in a Route.
- **Compose** `rememberXxx()`: anything that needs an Activity result or window. Call in the Route, not in a ViewModel; keep the returned object in the Route and call it from `LaunchedEffect` / a coroutine scope. Calls are `suspend` and cancellable.

iOS: biometrics, clipboard, URL, haptics, preferences, foreground, image decoding, share text are real. Everything else returns its `Unavailable`/`Failed` value. `SecureStore` on iOS stores nothing (put returns `Failed`).

## Biometrics (Koin)
```kotlin
enum class BiometricAvailability { Available, NotEnrolled, NoHardware }
sealed interface BiometricResult { Success; Cancelled; LockedOut; Unavailable(reason: BiometricAvailability); Failed(message: String?) }
interface BiometricAuthenticator { fun availability(): BiometricAvailability; suspend fun authenticate(title: String, subtitle: String? = null): BiometricResult }
```
`when (auth.authenticate("Unlock EDMS+")) { Success -> ... }`. Falls back to PIN/pattern/password. `Available` also covers "no biometric but a screen lock exists".

## Files (Compose)
```kotlin
class PickedFile(val name: String, val sizeBytes: Long?, val mimeType: String, reader) { val uri: String; suspend fun read(): ByteArray /* throws IOException if gone */; suspend fun readUpTo(maxBytes): ByteArray? /* null when larger */; val extension: String }
sealed interface PickResult { Picked(files: List<PickedFile>) /* never empty */; Cancelled; Unavailable }
interface FilePicker { suspend fun pickFiles(mimeTypes: List<String> = listOf("*/*"), allowMultiple: Boolean = true): PickResult
                       suspend fun pickPhotos(allowMultiple: Boolean = true, maxItems: Int = 20): PickResult }
@Composable fun rememberFilePicker(): FilePicker
```
`val picker = rememberFilePicker(); scope.launch { (picker.pickFiles() as? PickResult.Picked)?.files }`. Files stay readable for the app session. Names are sanitised.

## Scanning (Compose)
```kotlin
class ScannedDocument(val pages: List<ByteArray> /* JPEG */, val pdf: ByteArray?)
sealed interface ScanResult { Scanned(document: ScannedDocument); Cancelled; Unavailable(reason: String?) }
interface DocumentScanner { suspend fun scan(maxPages: Int = 20): ScanResult }
@Composable fun rememberDocumentScanner(): DocumentScanner

sealed interface QrScanResult { Scanned(value: String); Cancelled; Unavailable(reason: String?) }
interface QrScanner { suspend fun scan(): QrScanResult }
@Composable fun rememberQrScanner(): QrScanner
```
No camera permission needed (Google Play services UI). `Unavailable` also when Play services can't supply the module (offer photos / manual code).

## PDF and images (Koin)
```kotlin
data class PdfPageSize(val width: Float, val height: Float) { val aspectRatio: Float }   // points
enum class PdfError { Corrupt, PasswordProtected, Unsupported }
sealed interface PdfOpenResult { Opened(document: PdfDocument); Failed(error: PdfError) }
sealed interface PdfPageResult { Rendered(image: ImageBitmap); Closed; Failed }
interface PdfDocument { val pageCount: Int; val pageSizes: List<PdfPageSize>
                        suspend fun renderPage(pageIndex: Int, widthPx: Int): PdfPageResult   // 0-based, off main thread, thread-safe
                        fun close() }                                                          // idempotent; call in onCleared / DisposableEffect
interface PdfRenderer { suspend fun open(bytes: ByteArray): PdfOpenResult }

data class ImageSize(val width: Int, val height: Int)
sealed interface ImageDecodeResult { Decoded(image: ImageBitmap, originalSize: ImageSize); Failed }
interface ImageDecoder { suspend fun decode(bytes: ByteArray, maxDimensionPx: Int = 2048): ImageDecodeResult }  // downsampled, EXIF-rotated

sealed interface PdfBuildResult { Built(bytes: ByteArray); NoPages; UnreadablePage(index: Int); Unavailable }
interface ImagesToPdf { suspend fun shrink(photo: ByteArray): ByteArray? /* page-size JPEG */; suspend fun build(pages: List<ByteArray>): PdfBuildResult }   // one image per page, width A4, height follows image

object ImageSizing { fun sampleSize(w: Int, h: Int, maxDimensionPx: Int): Int; fun renderSize(page: PdfPageSize, widthPx: Int, maxPixels: Int = 16_000_000): ImageSize }
```
Render at `(screenWidthPx * zoom)`; use `pageSizes` to reserve list item heights. Render only visible pages and drop bitmaps for pages far away.

## Sharing, clipboard, links (Koin)
```kotlin
sealed interface ShareResult { Launched; NoAppAvailable; Failed(message: String?) }
sealed interface SaveResult { Saved(fileName: String); Failed(message: String?) }
interface Sharer {
  suspend fun shareFile(bytes: ByteArray, fileName: String, mimeType: String): ShareResult   // system share sheet via FileProvider
  fun shareText(text: String, subject: String? = null): ShareResult
  suspend fun openInOtherApp(bytes: ByteArray, fileName: String, mimeType: String): ShareResult // ACTION_VIEW
  suspend fun saveToDownloads(bytes: ByteArray, fileName: String, mimeType: String): SaveResult // Android 10+; older: Failed
  suspend fun cleanUp() }                                                                       // also runs on every share; deletes copies older than 1 h
interface ClipboardService { val showsSystemConfirmation: Boolean   // false => show your own snackbar
                             fun copy(text: String, sensitive: Boolean = false, label: String = "") }
sealed interface OpenUrlResult { Opened; NoAppAvailable; Rejected }   // only http, https, mailto, tel
interface UrlOpener { fun open(url: String): OpenUrlResult }
object UrlPolicy { fun isAllowed(url: String): Boolean }
```
Use `clipboard.copy(code, sensitive = true)` for sign-in codes, backup codes, TOTP.

## Screen security (Compose)
```kotlin
@Composable fun SecureScreen(enabled: Boolean = true)   // FLAG_SECURE while composed; no-op on iOS
```
`SecureScreen(enabled = !appInfo.isDemo)` at the top of F2 (codes), F3, F4. Nested uses are reference counted.

## Storage (Koin)
```kotlin
interface KeyValueStore { fun get(key: String): String?; fun put(key: String, value: String); fun remove(key: String); fun observe(key: String): Flow<String?> }
fun KeyValueStore.getBoolean/putBoolean/observeBoolean, getInt/putInt, getLong/putLong, getEnum/putEnum/observeEnum(key, default)
interface SecureStore { fun get(key: String): String?; fun put(key: String, value: String): SecureWrite /* Saved|Failed */; fun remove(key: String); fun clear() }
class InMemoryKeyValueStore : KeyValueStore ; class InMemorySecureStore : SecureStore      // for tests and previews
```
`KeyValueStore`: unencrypted prefs (theme, lock switch, view mode). `SecureStore`: AES-GCM with an Android Keystore key (signature, TOTP secret, tokens); `get` returns null if missing or unreadable. Keys are plain strings: keep them as constants in your module.

## App state (Koin)
```kotlin
data class AppInfo(val versionName: String, val versionCode: Long, val isDemo: Boolean)
interface AppForegroundObserver { val isForeground: StateFlow<Boolean> }
class LockTimeout(timeout: Duration = 5.minutes, now: () -> Instant = Clock.System::now) { fun onBackgrounded(); fun onForegrounded(): Boolean /* true => show lock */ }
```
App lock: collect `isForeground`; `false` -> `lockTimeout.onBackgrounded()`, `true` -> `if (lockTimeout.onForegrounded()) lock()`. Uses wall clock (monotonic stops in sleep); a clock moved back locks.

## Notifications permission (Compose) and haptics (Koin)
```kotlin
enum class NotificationPermissionStatus { Granted, NotAsked, Denied, Blocked, Unavailable }
interface NotificationPermission { val status: NotificationPermissionStatus /* observable, refreshed on resume */
                                   suspend fun request(): NotificationPermissionStatus; fun openSettings() }
@Composable fun rememberNotificationPermission(): NotificationPermission
interface Haptics { fun confirm(); fun reject(); fun select() }
```
`Blocked` -> show "Open settings" calling `openSettings()`. `request()` returns the current status unchanged unless the dialog can be shown.

## Pure helpers
```kotlin
object FileNames { fun sanitize(name, fallback = "file"): String; fun extensionOf(name): String; fun baseNameOf(name): String
                   fun uniqueName(name, taken: Collection<String>): String   // "a.pdf" -> "a (1).pdf"
                   fun mimeTypeForExtension(ext): String; fun extensionForMimeType(mime): String? }
```
