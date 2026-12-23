package com.edmsplus.mobile.feature.workspacetools.recyclebin

import com.edmsplus.mobile.core.domain.tools.DeletedItem
import kotlin.time.Instant

object BinRules {
    private const val SECONDS_PER_DAY = 86_400L
    private const val CONFIRM_WORD = "delete"

    /** Capitals and stray spaces from the keyboard do not matter. */
    fun confirmsFolderDelete(typed: String): Boolean = typed.trim().equals(CONFIRM_WORD, ignoreCase = true)

    /** Items under legal hold or retention can only be restored. */
    fun canDeletePermanently(item: DeletedItem): Boolean = item.protection == null

    /** Whole days until the bin empties the item, counting a part day as a day. */
    fun daysLeft(purgeAt: Instant, now: Instant): Int {
        val seconds = (purgeAt - now).inWholeSeconds.coerceAtLeast(0)
        return ((seconds + SECONDS_PER_DAY - 1) / SECONDS_PER_DAY).toInt()
    }
}
