package com.edmsplus.mobile.feature.home.needsaction

import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.home.ActionBucket
import com.edmsplus.mobile.core.domain.home.NeedsActionItem
import com.edmsplus.mobile.core.domain.home.NeedsActionKind
import com.edmsplus.mobile.core.domain.home.NeedsActionList
import com.edmsplus.mobile.feature.home.common.isOverdueAt
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

internal data class NeedsActionUiState(
    /** Null shows every type. */
    val kind: NeedsActionKind? = null,
    val list: LoadState<NeedsActionList> = LoadState.Loading,
    val now: Instant = Instant.fromEpochSeconds(0),
    val zone: TimeZone = TimeZone.UTC,
) {
    /** The groups to show, in the order overdue, today, later; empty groups are left out. */
    val groups: List<NeedsActionGroup>
        get() = (list as? LoadState.Content)?.value?.items.orEmpty().groupedByBucket(now)
}

internal data class NeedsActionGroup(val bucket: ActionBucket, val items: List<NeedsActionItem>)

/** An item whose deadline passed since loading moves to overdue. */
internal fun List<NeedsActionItem>.groupedByBucket(now: Instant): List<NeedsActionGroup> {
    val byBucket = groupBy { if (it.isOverdueAt(now)) ActionBucket.OVERDUE else it.bucket }
    return ActionBucket.entries.mapNotNull { bucket -> byBucket[bucket]?.let { NeedsActionGroup(bucket, it) } }
}

internal sealed interface NeedsActionAction {
    data class SelectKind(val kind: NeedsActionKind?) : NeedsActionAction
    data class Open(val item: NeedsActionItem) : NeedsActionAction
    data object Retry : NeedsActionAction
    /** Sent when the screen comes to the front and every minute after. */
    data object Tick : NeedsActionAction
    data object Back : NeedsActionAction
}

internal sealed interface NeedsActionEffect {
    data class Open(val key: NavKey) : NeedsActionEffect
    data object Back : NeedsActionEffect
}
