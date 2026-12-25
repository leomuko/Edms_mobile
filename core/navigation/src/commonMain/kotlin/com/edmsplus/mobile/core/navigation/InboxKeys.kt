package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:inbox. */
@Serializable
data class InboxRoot(
    val segment: InboxSegment = InboxSegment.Memos,
    val filter: InboxFilter = InboxFilter.Default,
) : TabRoot {
    override val tab: Tab get() = Tab.Inbox
}

@Serializable
enum class InboxSegment { Memos, Letters, Circulars }

/** Filter the segment opens with, for example from the Home counters. */
@Serializable
enum class InboxFilter { Default, Unread, NeedsAction }

@Serializable
data class MemoDetail(val memoId: String) : EdmsKey

/** Compose a memo. [draftId] resumes an autosaved draft. */
@Serializable
data class NewMemo(val draftId: String? = null) : EdmsKey

@Serializable
data class LetterDetail(val letterId: String) : EdmsKey

@Serializable
data class CircularDetail(val circularId: String) : EdmsKey
