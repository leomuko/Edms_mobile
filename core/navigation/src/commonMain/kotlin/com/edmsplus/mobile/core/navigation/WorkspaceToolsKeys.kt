package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/** feature:workspace-tools (wave 2). */
@Serializable
data object Teams : EdmsKey

@Serializable
data class TeamDetail(val teamId: String) : EdmsKey

@Serializable
data object NewTeam : EdmsKey

@Serializable
data object OutOfOffice : EdmsKey

@Serializable
data object NewDelegation : EdmsKey

@Serializable
data object RecycleBin : EdmsKey

@Serializable
data object Assistant : EdmsKey
