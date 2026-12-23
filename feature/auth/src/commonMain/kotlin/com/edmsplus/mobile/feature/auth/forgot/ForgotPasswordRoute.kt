package com.edmsplus.mobile.feature.auth.forgot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CheckEmail
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.core.ui.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ForgotPasswordRoute(navigator: AppNavigator, viewModel: ForgotPasswordViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is ForgotPasswordEffect.OpenCheckEmail ->
                navigator.navigate(CheckEmail(effect.email, CheckEmailReason.PasswordReset))
            ForgotPasswordEffect.Back -> navigator.back()
        }
    }
    ForgotPasswordScreen(state, viewModel::onAction)
}
