package com.edmsplus.mobile.feature.workspacetools.teams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.tools.TeamRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TeamsViewModel(private val teams: TeamRepository) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<List<Team>>>(LoadState.Loading)
    val state = _state.asStateFlow()
    private var loading: Job? = null

    init {
        retry()
    }

    fun retry() {
        loading?.cancel()
        _state.value = LoadState.Loading
        loading = viewModelScope.launch { teams.teams().collect { _state.value = it } }
    }
}

class TeamDetailViewModel(private val teamId: String, private val teams: TeamRepository) : ViewModel() {
    private val _state = MutableStateFlow<LoadState<Team>>(LoadState.Loading)
    val state = _state.asStateFlow()
    private var loading: Job? = null

    init {
        retry()
    }

    fun retry() {
        loading?.cancel()
        _state.value = LoadState.Loading
        loading = viewModelScope.launch { teams.team(TeamId(teamId)).collect { _state.value = it } }
    }
}
