package com.edmsplus.mobile.core.datafake.store

import com.edmsplus.mobile.core.datafake.seed.Seed
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.SortBy
import com.edmsplus.mobile.core.domain.documents.SortDirection
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.AppTheme
import com.edmsplus.mobile.core.domain.profile.DocumentsLayout
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.platform.KeyValueStore
import com.edmsplus.mobile.core.platform.getBoolean
import com.edmsplus.mobile.core.platform.getEnum
import com.edmsplus.mobile.core.platform.getLong
import com.edmsplus.mobile.core.platform.putBoolean
import com.edmsplus.mobile.core.platform.putEnum
import com.edmsplus.mobile.core.platform.putLong

/**
 * What the demo keeps across process death: the signed-in state with its workspace (only when "Keep me
 * signed in" was ticked), theme, the app lock switch and the documents layout and sort. Everything else
 * resets, which is what a demo wants.
 */
internal class DemoPersistence(private val store: KeyValueStore) {
    /** Applies saved preferences, and the saved sign-in when its workspace still exists. */
    fun restore(world: World): World {
        val restored = world.copy(appPreferences = readPreferences())
        val workspaceId = store.getLong(KEY_WORKSPACE, NO_WORKSPACE).takeIf { it != NO_WORKSPACE }?.let(::WorkspaceId)
        val workspace = workspaceId?.let { id -> restored.workspaces.firstOrNull { it.id == id } } ?: return restored
        return restored.copy(session = Session.Active(Seed.me(restored, workspace.id), workspace))
    }

    /** True when the saved sign-in was restored by [restore]. */
    fun hasSavedSignIn(): Boolean = store.getLong(KEY_WORKSPACE, NO_WORKSPACE) != NO_WORKSPACE

    fun save(world: World, keepSignedIn: Boolean) {
        writePreferences(world.appPreferences)
        val session = world.session
        if (session is Session.Active && keepSignedIn) {
            store.putLong(KEY_WORKSPACE, session.workspace.id.value)
        } else {
            store.remove(KEY_WORKSPACE)
        }
    }

    private fun readPreferences() = AppPreferences(
        theme = store.getEnum(KEY_THEME, AppTheme.SYSTEM),
        biometricLock = store.getBoolean(KEY_LOCK),
        documentsLayout = store.getEnum(KEY_LAYOUT, DocumentsLayout.LIST),
        documentsSortBy = store.getEnum(KEY_SORT_BY, SortBy.NAME),
        documentsSortDirection = store.getEnum(KEY_SORT_DIRECTION, SortDirection.ASCENDING),
    )

    private fun writePreferences(preferences: AppPreferences) {
        store.putEnum(KEY_THEME, preferences.theme)
        store.putBoolean(KEY_LOCK, preferences.biometricLock)
        store.putEnum(KEY_LAYOUT, preferences.documentsLayout)
        store.putEnum(KEY_SORT_BY, preferences.documentsSortBy)
        store.putEnum(KEY_SORT_DIRECTION, preferences.documentsSortDirection)
    }

    companion object {
        const val KEY_WORKSPACE = "demo.workspace_id"
        const val KEY_THEME = "demo.theme"
        const val KEY_LOCK = "demo.app_lock"
        const val KEY_LAYOUT = "demo.documents_layout"
        const val KEY_SORT_BY = "demo.documents_sort_by"
        const val KEY_SORT_DIRECTION = "demo.documents_sort_direction"
        private const val NO_WORKSPACE = -1L
    }
}
