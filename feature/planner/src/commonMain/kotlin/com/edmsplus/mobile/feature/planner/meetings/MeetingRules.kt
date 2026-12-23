package com.edmsplus.mobile.feature.planner.meetings

import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.planner.MeetingAction
import com.edmsplus.mobile.core.domain.planner.Minutes
import com.edmsplus.mobile.core.domain.planner.MinutesStatus

/** What the domain lets the user do on a meeting. */
object MeetingRules {
    /** Attendance is locked while the minutes are being approved. */
    fun canChangeAttendance(minutes: Minutes): Boolean =
        minutes.status != MinutesStatus.IN_REVIEW && minutes.status != MinutesStatus.APPROVED

    fun needsAcknowledgement(minutes: Minutes): Boolean =
        minutes.status == MinutesStatus.PUBLISHED && minutes.requiresAcknowledgement && minutes.acknowledgedAt == null

    fun canCompleteAction(action: MeetingAction, me: UserNo?): Boolean = action.owner.userNo == me
}
