package com.edmsplus.mobile.core.datafake

import com.edmsplus.mobile.core.datafake.repo.FakeAssistantRepository
import com.edmsplus.mobile.core.datafake.repo.FakeBadgeRepository
import com.edmsplus.mobile.core.datafake.repo.FakeCalendarRepository
import com.edmsplus.mobile.core.datafake.repo.FakeCircularRepository
import com.edmsplus.mobile.core.datafake.repo.FakeConversationRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDelegationRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDemoController
import com.edmsplus.mobile.core.datafake.repo.FakeDirectoryRepository
import com.edmsplus.mobile.core.datafake.repo.FakeDocumentsRepository
import com.edmsplus.mobile.core.datafake.repo.FakeHomeRepository
import com.edmsplus.mobile.core.datafake.repo.FakeLetterRepository
import com.edmsplus.mobile.core.datafake.repo.FakeMeetingRepository
import com.edmsplus.mobile.core.datafake.repo.FakeMemoRepository
import com.edmsplus.mobile.core.datafake.repo.FakeNotificationRepository
import com.edmsplus.mobile.core.datafake.repo.FakePreferencesRepository
import com.edmsplus.mobile.core.datafake.repo.FakeProfileRepository
import com.edmsplus.mobile.core.datafake.repo.FakeRecycleBinRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSearchRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSessionRepository
import com.edmsplus.mobile.core.datafake.repo.FakeSignatureRepository
import com.edmsplus.mobile.core.datafake.repo.FakeTaskRepository
import com.edmsplus.mobile.core.datafake.repo.FakeTeamRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWebSignInRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWorkflowRepository
import com.edmsplus.mobile.core.datafake.repo.FakeWorkspaceRepository
import com.edmsplus.mobile.core.datafake.store.DemoPersistence
import com.edmsplus.mobile.core.datafake.store.FakeStore
import com.edmsplus.mobile.core.domain.communications.CircularRepository
import com.edmsplus.mobile.core.domain.communications.LetterRepository
import com.edmsplus.mobile.core.domain.communications.MemoRepository
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.SearchRepository
import com.edmsplus.mobile.core.domain.home.BadgeRepository
import com.edmsplus.mobile.core.domain.home.HomeRepository
import com.edmsplus.mobile.core.domain.messages.ConversationRepository
import com.edmsplus.mobile.core.domain.notifications.NotificationRepository
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.planner.CalendarRepository
import com.edmsplus.mobile.core.domain.planner.MeetingRepository
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.profile.ProfileRepository
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.WorkspaceRepository
import com.edmsplus.mobile.core.domain.tasks.TaskRepository
import com.edmsplus.mobile.core.domain.tools.AssistantRepository
import com.edmsplus.mobile.core.domain.tools.DelegationRepository
import com.edmsplus.mobile.core.domain.tools.RecycleBinRepository
import com.edmsplus.mobile.core.domain.tools.TeamRepository
import com.edmsplus.mobile.core.domain.websignin.WebSignInRepository
import com.edmsplus.mobile.core.domain.workflows.WorkflowRepository
import com.edmsplus.mobile.core.platform.KeyValueStore
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * Binds every repository interface of core:domain, plus [DemoController], to the in-memory implementation.
 * All of them share one store, so a change through one is visible through the others.
 */
fun createFakeDataModule(
    clock: Clock = Clock.System,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    config: FakeConfig = FakeConfig(),
): Module = module {
    // The key-value store is optional so tests (and previews) can build the module without one.
    single { FakeStore(clock, scope, config, getOrNull<KeyValueStore>()?.let(::DemoPersistence)) }
    single<DemoController> { FakeDemoController(get()) }
    single<SessionRepository> { FakeSessionRepository(get()) }
    single<WorkspaceRepository> { FakeWorkspaceRepository(get()) }
    single<DirectoryRepository> { FakeDirectoryRepository(get()) }
    single<DocumentsRepository> { FakeDocumentsRepository(get()) }
    single<SearchRepository> { FakeSearchRepository(get()) }
    single<WorkflowRepository> { FakeWorkflowRepository(get()) }
    single<MemoRepository> { FakeMemoRepository(get()) }
    single<LetterRepository> { FakeLetterRepository(get()) }
    single<CircularRepository> { FakeCircularRepository(get()) }
    single<TaskRepository> { FakeTaskRepository(get()) }
    single<NotificationRepository> { FakeNotificationRepository(get()) }
    single<HomeRepository> { FakeHomeRepository(get()) }
    single<BadgeRepository> { FakeBadgeRepository(get()) }
    single<ProfileRepository> { FakeProfileRepository(get()) }
    single<SignatureRepository> { FakeSignatureRepository(get()) }
    single<PreferencesRepository> { FakePreferencesRepository(get()) }
    single<WebSignInRepository> { FakeWebSignInRepository(get()) }
    single<ConversationRepository> { FakeConversationRepository(get()) }
    single<CalendarRepository> { FakeCalendarRepository(get()) }
    single<MeetingRepository> { FakeMeetingRepository(get()) }
    single<TeamRepository> { FakeTeamRepository(get()) }
    single<DelegationRepository> { FakeDelegationRepository(get()) }
    single<RecycleBinRepository> { FakeRecycleBinRepository(get()) }
    single<AssistantRepository> { FakeAssistantRepository(get()) }
}

/** The module the demo app loads: real clock, real latency. */
val fakeDataModule: Module = createFakeDataModule()
