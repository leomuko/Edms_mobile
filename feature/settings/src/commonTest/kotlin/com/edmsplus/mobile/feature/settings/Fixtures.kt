package com.edmsplus.mobile.feature.settings

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.SignInRequestId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.ProfileEdit
import com.edmsplus.mobile.core.domain.profile.ProfileRepository
import com.edmsplus.mobile.core.domain.profile.QuietHours
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.websignin.ApprovalOutcome
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.OfflineCode
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRequest
import com.edmsplus.mobile.core.domain.websignin.WebSignInStatus
import com.edmsplus.mobile.core.platform.BiometricAuthenticator
import com.edmsplus.mobile.core.platform.BiometricAvailability
import com.edmsplus.mobile.core.platform.BiometricResult
import com.edmsplus.mobile.core.platform.OpenUrlResult
import com.edmsplus.mobile.core.platform.UrlOpener
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalTime

val Me = Person(
    userNo = UserNo(1), name = "Amara Okello", email = "amara@example.com", jobTitle = "Operations Manager",
    department = "Operations", departmentId = DepartmentId(1), avatarSeed = 1,
)

fun profile() = Profile(
    userNo = UserNo(1), name = "Amara Okello", otherName = null, email = "amara@example.com", phone = "+254 700 111 222",
    department = "Operations", jobTitle = "Operations Manager", language = "en", timeZone = "Africa/Nairobi",
    avatarSeed = 1, photo = null,
)

fun prefs() = NotificationPreferences(
    pushEnabled = true,
    categories = NotificationCategory.entries.associateWith { true },
    quietHours = QuietHours(false, LocalTime(22, 0), LocalTime(7, 0)),
)

class FakeProfiles(initial: Profile = profile()) : ProfileRepository {
    val current = MutableStateFlow(initial)
    var failNext: DataError? = null
    val edits = mutableListOf<ProfileEdit>()
    val photos = mutableListOf<FileContent.Bytes>()

    /** Set to make loads fail, also for a screen that is already open. */
    val loadFailure = MutableStateFlow<DataError?>(null)

    override fun profile(): Flow<LoadState<Profile>> = combine(current, loadFailure) { profile, failure ->
        if (failure != null) LoadState.Failed(failure) else LoadState.Content(profile)
    }

    override suspend fun update(edit: ProfileEdit): DataResult<Profile> {
        failNext?.let { failNext = null; return DataResult.Failure(it) }
        edits += edit
        val updated = current.value.copy(name = edit.name, otherName = edit.otherName, phone = edit.phone, language = edit.language, timeZone = edit.timeZone)
        current.value = updated
        return DataResult.Success(updated)
    }

    override suspend fun changePhoto(photo: FileContent.Bytes): DataResult<Unit> {
        failNext?.let { failNext = null; return DataResult.Failure(it) }
        photos += photo
        return DataResult.Success(Unit)
    }
}

class FakePreferences : PreferencesRepository {
    private val app = MutableStateFlow(AppPreferences())
    override val appPreferences: StateFlow<AppPreferences> = app.asStateFlow()
    val notifications = MutableStateFlow(prefs())
    var failNext: DataError? = null

    override suspend fun setTheme(theme: AppTheme) { app.value = app.value.copy(theme = theme) }
    override suspend fun setBiometricLock(enabled: Boolean) { app.value = app.value.copy(biometricLock = enabled) }
    override suspend fun setDocumentsLayout(layout: DocumentsLayout) { app.value = app.value.copy(documentsLayout = layout) }
    override suspend fun setDocumentsSort(by: SortBy, direction: SortDirection) {
        app.value = app.value.copy(documentsSortBy = by, documentsSortDirection = direction)
    }

    override fun notificationPreferences(): Flow<LoadState<NotificationPreferences>> = kotlinx.coroutines.flow.flow {
        notifications.collect { emit(LoadState.Content(it)) }
    }

    override suspend fun updateNotificationPreferences(update: (NotificationPreferences) -> NotificationPreferences): DataResult<Unit> {
        failNext?.let { failNext = null; return DataResult.Failure(it) }
        notifications.value = update(notifications.value)
        return DataResult.Success(Unit)
    }
}

class FakeBiometrics(
    var availability: BiometricAvailability = BiometricAvailability.Available,
    var result: BiometricResult = BiometricResult.Success,
) : BiometricAuthenticator {
    var prompts = 0
    override fun availability() = availability
    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult {
        prompts++
        return result
    }
}

class FakeUrlOpener(var result: OpenUrlResult = OpenUrlResult.Opened) : UrlOpener {
    val opened = mutableListOf<String>()
    override fun open(url: String): OpenUrlResult {
        opened += url
        return result
    }
}

class FakeSession : SessionRepository {
    private val flow = MutableStateFlow<Session>(Session.Active(Me, Workspace(WorkspaceId(104), "Northwind Holdings", WorkspaceRole.NORMAL, 40)))
    override val session: StateFlow<Session> = flow
    var signedOut = false
    override suspend fun signOut() { signedOut = true; flow.value = Session.SignedOut }
    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean) = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean) = unused()
    override suspend fun register(fullName: String, email: String, password: String) = unused()
    override suspend fun resendVerification(email: String) = unused()
    override suspend fun requestPasswordReset(email: String) = unused()
    override suspend fun selectWorkspace(id: WorkspaceId) = unused()
    override suspend fun switchWorkspace(id: WorkspaceId) = unused()
    private fun unused(): DataResult<Unit> = error("not used by these tests")
}

class FakeWebSignIn(enabled: Boolean = true) : WebSignInRepository {
    private val status = MutableStateFlow(WebSignInStatus(enabled, null))
    override fun status(): Flow<LoadState<WebSignInStatus>> = kotlinx.coroutines.flow.flow {
        status.collect { emit(LoadState.Content(it)) }
    }
    override fun devices(): Flow<LoadState<List<WebSignInDevice>>> = unused()
    override fun pendingRequest(): Flow<WebSignInRequest?> = unused()
    override fun request(id: SignInRequestId): Flow<LoadState<WebSignInRequest>> = unused()
    override suspend fun enrol(setupCode: String): DataResult<List<BackupCode>> = unused()
    override suspend fun approve(id: SignInRequestId, number: String): DataResult<ApprovalOutcome> = unused()
    override suspend fun deny(id: SignInRequestId): DataResult<Unit> = unused()
    override suspend fun reportNotMe(id: SignInRequestId): DataResult<Unit> = unused()
    override fun offlineCode(): Flow<OfflineCode> = unused()
    override fun backupCodes(): Flow<LoadState<List<BackupCode>>> = unused()
    override suspend fun removeDevice(id: DeviceId): DataResult<Unit> = unused()
    override suspend fun turnOff(): DataResult<Unit> = unused()
    override fun history(): Flow<LoadState<List<SignInHistoryEntry>>> = unused()
    private fun unused(): Nothing = error("not used by these tests")
}
