package com.edmsplus.mobile.shared

import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.navigation.AppLockController
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.platform.AppForegroundObserver
import com.edmsplus.mobile.core.platform.LockTimeout
import com.edmsplus.mobile.core.platform.platformModule
import com.edmsplus.mobile.core.ui.AppMessages
import com.edmsplus.mobile.feature.auth.authModule
import com.edmsplus.mobile.feature.documents.documentsModule
import com.edmsplus.mobile.feature.home.homeModule
import com.edmsplus.mobile.feature.inbox.inboxModule
import com.edmsplus.mobile.feature.messages.messagesModule
import com.edmsplus.mobile.feature.planner.plannerModule
import com.edmsplus.mobile.feature.settings.settingsModule
import com.edmsplus.mobile.feature.tasks.tasksModule
import com.edmsplus.mobile.feature.websignin.webSignInModule
import com.edmsplus.mobile.feature.workflows.workflowsModule
import com.edmsplus.mobile.feature.workspacetools.workspaceToolsModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

private val shellModule = module {
    single { NavResults() }
    single { AppMessages() } bind SessionBound::class
    single { LockTimeout() }
    // Created at start so the time spent in the background is counted from the first moment.
    single(createdAtStart = true) {
        AppLockCoordinator(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            preferences = get<PreferencesRepository>().appPreferences,
            session = get<SessionRepository>().session,
            foreground = get<AppForegroundObserver>().isForeground,
            timeout = get(),
        )
    } bind AppLockController::class
    single(createdAtStart = true) {
        SessionBoundCleaner(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            session = get<SessionRepository>().session,
            holders = { getKoin().getAll<SessionBound>() },
        )
    }
}

/** Every module the app always needs. Data sources (fake or real) and `feature:demo` come from the host app. */
val sharedModules: List<Module> = listOf(
    shellModule,
    platformModule,
    authModule,
    homeModule,
    documentsModule,
    workflowsModule,
    inboxModule,
    tasksModule,
    settingsModule,
    webSignInModule,
    messagesModule,
    plannerModule,
    workspaceToolsModule,
)

/**
 * Starts Koin once. [extraModules] carries what the host adds: the data layer and, in the demo flavor, the
 * demo controls. [configure] is for platform setup such as `androidContext`.
 */
fun initKoin(extraModules: List<Module> = emptyList(), configure: KoinApplication.() -> Unit = {}) {
    if (KoinPlatform.getKoinOrNull() != null) return
    startKoin {
        configure()
        modules(sharedModules + extraModules)
    }
}
