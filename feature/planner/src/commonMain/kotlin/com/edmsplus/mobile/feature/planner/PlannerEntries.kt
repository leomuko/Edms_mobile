package com.edmsplus.mobile.feature.planner

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Calendar
import com.edmsplus.mobile.core.navigation.EventDetail
import com.edmsplus.mobile.core.navigation.EventEdit
import com.edmsplus.mobile.core.navigation.MeetingDetail
import com.edmsplus.mobile.core.navigation.Meetings
import com.edmsplus.mobile.feature.planner.calendar.CalendarRoute
import com.edmsplus.mobile.feature.planner.event.EventDetailRoute
import com.edmsplus.mobile.feature.planner.event.EventEditArgs
import com.edmsplus.mobile.feature.planner.event.EventEditRoute
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailRoute
import com.edmsplus.mobile.feature.planner.meetings.MeetingsRoute

/** Navigation entries owned by feature:planner (calendar, events and meetings). */
fun EntryProviderScope<NavKey>.plannerEntries(navigator: AppNavigator) {
    entry<Calendar> { CalendarRoute(navigator) }
    entry<EventDetail> { key -> EventDetailRoute(key.eventId, navigator) }
    entry<EventEdit> { key -> EventEditRoute(EventEditArgs(key.eventId, key.date), navigator) }
    entry<Meetings> { MeetingsRoute(navigator) }
    entry<MeetingDetail> { key -> MeetingDetailRoute(key.meetingId, navigator) }
}
