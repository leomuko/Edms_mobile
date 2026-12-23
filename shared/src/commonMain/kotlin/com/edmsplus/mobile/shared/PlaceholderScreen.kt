package com.edmsplus.mobile.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.SelectWorkspace
import com.edmsplus.mobile.core.navigation.SignIn
import com.edmsplus.mobile.core.navigation.TabRoot
import com.edmsplus.mobile.shared.resources.Res
import com.edmsplus.mobile.shared.resources.placeholder_back
import com.edmsplus.mobile.shared.resources.placeholder_not_built
import org.jetbrains.compose.resources.stringResource

/** Shown for every key that has no entry yet, so the whole graph can be walked before features land. */
@Composable
internal fun PlaceholderScreen(key: NavKey, navigator: AppNavigator) {
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // "WorkflowDetail(workflowId=w1)" reads better than the fully qualified name.
        Text(key.toString(), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(Res.string.placeholder_not_built), style = MaterialTheme.typography.bodyMedium)

        if (key !is TabRoot && key !is SignIn && !(key is SelectWorkspace && !key.fromSettings)) {
            OutlinedButton(onClick = navigator::back) { Text(stringResource(Res.string.placeholder_back)) }
        }
    }
}
