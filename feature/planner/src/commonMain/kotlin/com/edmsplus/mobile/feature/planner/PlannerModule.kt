package com.edmsplus.mobile.feature.planner

import com.edmsplus.mobile.feature.planner.calendar.CalendarViewModel
import com.edmsplus.mobile.feature.planner.event.EventDetailViewModel
import com.edmsplus.mobile.feature.planner.event.EventEditViewModel
import com.edmsplus.mobile.feature.planner.meetings.MeetingDetailViewModel
import com.edmsplus.mobile.feature.planner.meetings.MeetingsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:planner. */
val plannerModule = module {
    viewModel { CalendarViewModel(calendar = get()) }
    viewModel { params -> EventDetailViewModel(eventId = params.get(), calendar = get(), session = get()) }
    viewModel { params -> EventEditViewModel(args = params.get(), calendar = get()) }
    viewModel { MeetingsViewModel(meetings = get()) }
    viewModel { params -> MeetingDetailViewModel(meetingId = params.get(), meetings = get(), session = get()) }
}
