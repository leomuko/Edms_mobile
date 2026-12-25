package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:planner (wave 2). */
@Serializable
data object Calendar : EdmsKey

@Serializable
data class EventDetail(val eventId: String) : EdmsKey

/** New or edit event. [eventId] null means create; [date] is an ISO date (yyyy-MM-dd) to start on. */
@Serializable
data class EventEdit(val eventId: String? = null, val date: String? = null) : EdmsKey

@Serializable
data object Meetings : EdmsKey

@Serializable
data class MeetingDetail(val meetingId: String) : EdmsKey
