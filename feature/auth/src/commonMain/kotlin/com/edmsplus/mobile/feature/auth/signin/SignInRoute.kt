package com.edmsplus.mobile.feature.auth.signin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.ForgotPassword
import com.edmsplus.mobile.core.navigation.Register
import com.edmsplus.mobile.core.ui.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SignInRoute(navigator: AppNavigator, viewModel: SignInViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            SignInEffect.OpenForgotPassword -> navigator.navigate(ForgotPassword)
            SignInEffect.OpenRegister -> navigator.navigate(Register)
        }
    }
    SignInScreen(state, viewModel::onAction)
}
