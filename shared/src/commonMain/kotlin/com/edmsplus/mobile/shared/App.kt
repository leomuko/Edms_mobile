package com.edmsplus.mobile.shared

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.PreferencesRepository
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.navigation.EntryContributor
import com.edmsplus.mobile.core.platform.Sharer
import org.koin.compose.koinInject

/**
 * The whole app. Koin must already be started (see [initKoin]).
 *
 * [extraEntries] lets the host add destinations, such as the demo controls. [onDarkThemeResolved] reports
 * the theme in use (the Appearance choice, else the system's) so the host can match the system bar icons.
 */
@Composable
fun App(extraEntries: List<EntryContributor> = emptyList(), onDarkThemeResolved: (Boolean) -> Unit = {}) {
    val preferences = koinInject<PreferencesRepository>()
    val appPreferences by preferences.appPreferences.collectAsStateWithLifecycle()
    val darkTheme = when (appPreferences.theme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
    }
    SideEffect { onDarkThemeResolved(darkTheme) }

    val sharer = koinInject<Sharer>()
    LaunchedEffect(sharer) { sharer.cleanUp() }

    EdmsTheme(darkTheme = darkTheme) {
        val sessionRepository = koinInject<SessionRepository>()
        val session by sessionRepository.session.collectAsStateWithLifecycle()
        val graph = remember(session) { session.toShellGraph() }
        when (graph) {
            is ShellGraph.Active -> SignedInGraph(graph, extraEntries)
            else -> SignedOutGraph(graph, extraEntries)
        }
    }
}
