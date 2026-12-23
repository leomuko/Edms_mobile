package com.edmsplus.mobile.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json

class NavKeySerializationTest {
    private val json = Json { serializersModule = NavKeySerializersModule }

    private fun roundTrip(key: NavKey): NavKey {
        val encoded = json.encodeToString(PolymorphicNavKey, key)
        return json.decodeFromString(PolymorphicNavKey, encoded)
    }

    @Test
    fun objectsSurviveTheRoundTrip() {
        assertEquals(SignIn, roundTrip(SignIn))
        assertEquals(HomeRoot, roundTrip(HomeRoot))
    }

    @Test
    fun keysWithArgumentsSurviveTheRoundTrip() {
        val keys = listOf(
            WorkflowDetail("w-1"),
            CheckEmail("amara@example.com", CheckEmailReason.PasswordReset),
            InboxRoot(InboxSegment.Letters),
            WorkRoot(WorkPane.Tasks),
            Preview("f-9", versionId = null),
            FolderPicker("request-1", FolderPickerPurpose.Move, startFolderId = "root", excludeItemId = "f-2"),
        )
        keys.forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun everyTabRootBelongsToItsTab() {
        assertEquals(Tab.Home, HomeRoot.tab)
        assertEquals(Tab.Documents, DocumentsRoot.tab)
        assertEquals(Tab.Inbox, InboxRoot().tab)
        assertEquals(Tab.Work, WorkRoot().tab)
        assertEquals(Tab.More, MoreRoot.tab)
    }
}
