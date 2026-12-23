package com.edmsplus.mobile.feature.auth.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_unlock_prompt_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun AppLockRoute() {
    val promptTitle = stringResource(Res.string.auth_unlock_prompt_title)
    val viewModel: AppLockViewModel = koinViewModel(parameters = { parametersOf(promptTitle) })
    val state by viewModel.state.collectAsStateWithLifecycle()
    AppLockScreen(state, viewModel::onAction)
}
