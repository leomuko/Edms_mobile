package com.edmsplus.mobile.feature.workspacetools

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.Assistant
import com.edmsplus.mobile.core.navigation.NewDelegation
import com.edmsplus.mobile.core.navigation.NewTeam
import com.edmsplus.mobile.core.navigation.OutOfOffice
import com.edmsplus.mobile.core.navigation.RecycleBin
import com.edmsplus.mobile.core.navigation.TeamDetail
import com.edmsplus.mobile.core.navigation.Teams
import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantRoute
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationRoute
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeRoute
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinRoute
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamRoute
import com.edmsplus.mobile.feature.workspacetools.teams.TeamDetailRoute
import com.edmsplus.mobile.feature.workspacetools.teams.TeamsRoute

/** Navigation entries owned by feature:workspace-tools (teams, out of office, recycle bin and assistant). */
fun EntryProviderScope<NavKey>.workspaceToolsEntries(navigator: AppNavigator) {
    entry<Teams> { TeamsRoute(navigator) }
    entry<TeamDetail> { key -> TeamDetailRoute(key.teamId, navigator) }
    entry<NewTeam> { NewTeamRoute(navigator) }
    entry<OutOfOffice> { OutOfOfficeRoute(navigator) }
    entry<NewDelegation> { NewDelegationRoute(navigator) }
    entry<RecycleBin> { RecycleBinRoute(navigator) }
    entry<Assistant> { AssistantRoute(navigator) }
}
