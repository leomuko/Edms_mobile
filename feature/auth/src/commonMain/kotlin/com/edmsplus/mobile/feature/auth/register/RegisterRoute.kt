package com.edmsplus.mobile.feature.auth.register

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CheckEmail
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.core.ui.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun RegisterRoute(navigator: AppNavigator, viewModel: RegisterViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is RegisterEffect.OpenCheckEmail -> navigator.navigate(CheckEmail(effect.email, CheckEmailReason.Registration))
            RegisterEffect.Back -> navigator.back()
        }
    }
    RegisterScreen(state, viewModel::onAction)
}
