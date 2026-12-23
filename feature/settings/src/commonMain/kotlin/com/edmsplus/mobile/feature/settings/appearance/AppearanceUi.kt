package com.edmsplus.mobile.feature.settings.appearance

import com.edmsplus.mobile.core.domain.profile.AppTheme

data class AppearanceUiState(val theme: AppTheme = AppTheme.SYSTEM)

sealed interface AppearanceAction {
    data class Select(val theme: AppTheme) : AppearanceAction
}
