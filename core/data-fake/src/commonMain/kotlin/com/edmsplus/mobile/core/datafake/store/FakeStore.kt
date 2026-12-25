package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.datafake.FakeConfig
import com.edmsplus.mobile.core.datafake.Scenario
import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.domain.session.Session
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/**
 * The single source of truth behind every fake repository. [world] is one immutable value that is replaced
 * atomically, so a change made through one repository is seen by all the others.
 */
internal class FakeStore(
    val clock: Clock,
    val scope: CoroutineScope,
    val config: FakeConfig,
    persistence: DemoPersistence? = null,
) {
    val zone: TimeZone get() = config.timeZone
    val world = MutableStateFlow(Seed.world(clock.now(), config.timeZone).let { persistence?.restore(it) ?: it })
    val scenario = MutableStateFlow(Scenario.Normal)

    /** Whether the user ticked "Keep me signed in" (or restored a saved sign-in); only then is the session saved. */
    val keepSignedIn = MutableStateFlow(persistence?.hasSavedSignIn() == true)

    init {
        if (persistence != null) {
            scope.launch {
                combine(world, keepSignedIn) { w, keep -> w to keep }
                    .distinctUntilChanged { a, b -> a.second == b.second && a.first.session == b.first.session && a.first.appPreferences == b.first.appPreferences }
                    .collect { (w, keep) -> persistence.save(w, keep) }
            }
        }
    }

    private var idCounter = 0
    private var retryAllowed = false

    fun now(): Instant = clock.now()

    fun today(): LocalDate = now().toLocalDateTime(zone).date

    fun startOfToday(): Instant = today().atStartOfDayIn(zone)

    fun newId(prefix: String): String = "$prefix-${(++idCounter).toString().padStart(4, '0')}"

    fun update(transform: (World) -> World) = world.update(transform)

    /** Changes the data of the active workspace. */
    fun updateWs(transform: (WorkspaceData) -> WorkspaceData) = world.update { w ->
        val id = w.activeWorkspaceId ?: return@update w
        w.copy(data = w.data + (id to transform(w.ws)))
    }

    /**
     * A list or aggregate read. Emits `Loading` while the simulated call runs (when it takes time), then
     * `Content` that follows the data. [empty] is what the Empty scenario returns instead of the projection.
     */
    fun <T> observe(empty: T? = null, project: (World) -> T): Flow<LoadState<T>> = flow {
        val wait = config.latency.delayFor(scenario.value)
        if (wait > Duration.ZERO) {
            emit(LoadState.Loading)
            delay(wait)
        }
        emitAll(
            combine(world, scenario) { w, s ->
                when (s) {
                    Scenario.Error -> LoadState.Failed(DataError.Offline)
                    Scenario.NoPermission -> LoadState.Failed(DataError.Forbidden)
                    Scenario.Empty -> LoadState.Content(empty ?: project(w))
                    else -> LoadState.Content(project(w))
                }
            }.distinctUntilChanged(),
        )
    }

    /** A single item read; null from [project] gives `Failed(NotFound)`. Not emptied by the Empty scenario. */
    fun <T> observeEntity(project: (World) -> T?): Flow<LoadState<T>> = flow {
        val wait = config.latency.delayFor(scenario.value)
        if (wait > Duration.ZERO) {
            emit(LoadState.Loading)
            delay(wait)
        }
        emitAll(
            combine(world, scenario) { w, s ->
                when (s) {
                    Scenario.Error -> LoadState.Failed(DataError.Offline)
                    Scenario.NoPermission -> LoadState.Failed(DataError.Forbidden)
                    else -> project(w)?.let { LoadState.Content(it) } ?: LoadState.Failed(DataError.NotFound)
                }
            }.distinctUntilChanged(),
        )
    }

    /** A value that never fails or waits (badges, pending requests). Non-Normal scenarios give [quiet]. */
    fun <T> watch(quiet: T, project: (World) -> T): Flow<T> =
        combine(world, scenario) { w, s ->
            when (s) {
                Scenario.Normal, Scenario.Slow -> project(w)
                else -> quiet
            }
        }.distinctUntilChanged()

    /**
     * Waits for the simulated call and applies the scenario to an action: returns the error it must fail
     * with, or null to proceed. In the Error scenario every other call fails with Offline so retry paths
     * can be tried.
     */
    suspend fun gate(): DataError? {
        delay(config.latency.delayFor(scenario.value))
        return when (scenario.value) {
            Scenario.NoPermission -> DataError.Forbidden
            Scenario.Error -> if (!retryAllowed) {
                retryAllowed = true
                DataError.Offline
            } else {
                retryAllowed = false
                null
            }
            else -> null
        }
    }

    /** A one-shot action: [gate], then [block]. [block] runs without suspending, so it sees a consistent world. */
    suspend fun <T> act(block: () -> DataResult<T>): DataResult<T> = gate()?.let { DataResult.Failure(it) } ?: block()

    /** Restores the seeded data, keeping the signed-in state (and the workspace when it still exists). */
    fun reset() {
        // Preferences are the user's own, not demo data, so they survive a reset.
        val fresh = Seed.world(now(), zone).copy(appPreferences = world.value.appPreferences)
        world.value = when (val previous = world.value.session) {
            Session.SignedOut -> fresh
            is Session.NeedsWorkspace -> fresh.copy(session = Session.NeedsWorkspace(Seed.me(fresh, Seed.NORTHWIND)))
            is Session.Active -> {
                val workspace = fresh.workspaces.firstOrNull { it.id == previous.workspace.id } ?: fresh.workspaces.first()
                fresh.copy(session = Session.Active(Seed.me(fresh, workspace.id), workspace))
            }
        }
    }
}
