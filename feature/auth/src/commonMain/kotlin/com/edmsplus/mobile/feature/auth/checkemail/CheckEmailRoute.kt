package com.edmsplus.mobile.feature.auth.checkemail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CheckEmailReason
import com.edmsplus.mobile.core.ui.CollectEffects
import com.edmsplus.mobile.feature.auth.resources.Res
import com.edmsplus.mobile.feature.auth.resources.auth_resend_failed
import com.edmsplus.mobile.feature.auth.resources.auth_resent
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun CheckEmailRoute(
    email: String,
    reason: CheckEmailReason,
    navigator: AppNavigator,
    viewModel: CheckEmailViewModel = koinViewModel(parameters = { parametersOf(email, reason) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            CheckEmailEffect.Resent -> scope.launch { snackbar.showSnackbar(getString(Res.string.auth_resent)) }
            CheckEmailEffect.ResendFailed -> scope.launch { snackbar.showSnackbar(getString(Res.string.auth_resend_failed)) }
            // The stack is SignIn, then Register or Forgot password, then this screen.
            CheckEmailEffect.BackToSignIn -> {
                navigator.back()
                navigator.back()
            }
        }
    }
    CheckEmailScreen(state, snackbar, viewModel::onAction)
}
