package com.edmsplus.mobile.feature.workspacetools

import com.edmsplus.mobile.feature.workspacetools.assistant.AssistantViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.NewDelegationViewModel
import com.edmsplus.mobile.feature.workspacetools.outofoffice.OutOfOfficeViewModel
import com.edmsplus.mobile.feature.workspacetools.recyclebin.RecycleBinViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.NewTeamViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.TeamDetailViewModel
import com.edmsplus.mobile.feature.workspacetools.teams.TeamsViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:workspace-tools. */
val workspaceToolsModule = module {
    viewModel { TeamsViewModel(teams = get()) }
    viewModel { params -> TeamDetailViewModel(teamId = params.get(), teams = get()) }
    viewModel { NewTeamViewModel(teams = get(), directory = get(), session = get()) }
    viewModel { OutOfOfficeViewModel(repository = get()) }
    viewModel { NewDelegationViewModel(repository = get(), directory = get(), session = get()) }
    viewModel { RecycleBinViewModel(bin = get()) }
    viewModel { AssistantViewModel(assistant = get()) }
}
