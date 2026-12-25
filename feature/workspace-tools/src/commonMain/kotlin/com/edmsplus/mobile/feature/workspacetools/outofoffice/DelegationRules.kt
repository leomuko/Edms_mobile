package com.edmsplus.mobile.feature.workspacetools.outofoffice

import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.tools.DelegateChoice
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.WorkType
import kotlin.time.Instant

enum class DelegateError { Missing, Self }

enum class UntilError { Missing, NotAfterStart, InThePast }

data class DelegationErrors(
    val delegate: DelegateError? = null,
    val coverageEmpty: Boolean = false,
    val fromMissing: Boolean = false,
    val until: UntilError? = null,
    /** The delegation whose period the new one would share. */
    val overlaps: Delegation? = null,
) {
    val any: Boolean
        get() = delegate != null || coverageEmpty || fromMissing || until != null || overlaps != null
}

object DelegationRules {
    fun validate(
        draft: DelegationDraft,
        now: Instant,
        me: UserNo?,
        existing: List<Delegation> = emptyList(),
    ): DelegationErrors {
        val choice = draft.delegate
        val from = draft.validFrom
        val until = draft.validUntil
        return DelegationErrors(
            delegate = when {
                choice == null -> DelegateError.Missing
                choice is DelegateChoice.User && choice.userNo == me -> DelegateError.Self
                else -> null
            },
            coverageEmpty = draft.coverage.isEmpty(),
            fromMissing = from == null,
            until = when {
                until == null -> UntilError.Missing
                from != null && until <= from -> UntilError.NotAfterStart
                until <= now -> UntilError.InThePast
                else -> null
            },
            overlaps = if (from != null && until != null) overlapping(from, until, existing) else null,
        )
    }

    // ASSUMPTION(api): two delegations at once would leave it unclear who acts, so periods may only touch.
    fun overlapping(from: Instant, until: Instant, existing: List<Delegation>): Delegation? =
        existing.filter { from < it.validUntil && until > it.validFrom }.minByOrNull { it.validFrom }

    fun toggle(coverage: Set<WorkType>, type: WorkType): Set<WorkType> =
        if (type in coverage) coverage - type else coverage + type
}
