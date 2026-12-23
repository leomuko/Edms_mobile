package com.edmsplus.mobile.feature.home.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.feature.home.common.weekdayAndDay
import com.edmsplus.mobile.feature.home.home.GreetingPeriod
import com.edmsplus.mobile.feature.home.home.HomeUiState
import com.edmsplus.mobile.feature.home.resources.Res
import com.edmsplus.mobile.feature.home.resources.home_greeting_afternoon
import com.edmsplus.mobile.feature.home.resources.home_greeting_evening
import com.edmsplus.mobile.feature.home.resources.home_greeting_morning
import com.edmsplus.mobile.feature.home.resources.home_workspace_date
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun GreetingHeader(state: HomeUiState, modifier: Modifier = Modifier) {
    val greeting = stringResource(
        when (state.period) {
            GreetingPeriod.Morning -> Res.string.home_greeting_morning
            GreetingPeriod.Afternoon -> Res.string.home_greeting_afternoon
            GreetingPeriod.Evening -> Res.string.home_greeting_evening
        },
        state.firstName,
    )
    Column(modifier.fillMaxWidth()) {
        Text(
            greeting,
            style = EdmsTheme.typography.title,
            color = EdmsTheme.colors.text,
            modifier = Modifier.semantics { heading() },
        )
        val date = state.today?.weekdayAndDay()
        if (date != null) {
            Text(
                stringResource(Res.string.home_workspace_date, state.workspaceName, date),
                style = EdmsTheme.typography.body,
                color = EdmsTheme.colors.textMuted,
            )
        }
    }
}
