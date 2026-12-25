package com.edmsplus.mobile.feature.messages.newchat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.ListRow
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_new_group
import com.edmsplus.mobile.feature.messages.resources.msg_new_message
import com.edmsplus.mobile.feature.messages.resources.msg_people_empty_message
import com.edmsplus.mobile.feature.messages.resources.msg_people_empty_title
import com.edmsplus.mobile.feature.messages.resources.msg_search_people
import org.jetbrains.compose.resources.stringResource

@Composable
fun NewMessageScreen(
    state: NewMessageUiState,
    onAction: (NewMessageAction) -> Unit,
    onBack: () -> Unit,
    onNewGroup: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.msg_new_message), onBack = onBack) },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            EdmsSearchField(
                value = state.query,
                onValueChange = { onAction(NewMessageAction.QueryChanged(it)) },
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm),
                placeholder = stringResource(Res.string.msg_search_people),
            )
            ListRow(
                title = stringResource(Res.string.msg_new_group),
                leading = { Icon(EdmsIcons.Users, null, tint = EdmsTheme.colors.primary) },
                onClick = onNewGroup,
            )
            StateHost(
                state = state.people,
                onRetry = { onAction(NewMessageAction.Retry) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                emptyWhen = { it.isEmpty() },
                empty = {
                    EmptyState(
                        title = stringResource(Res.string.msg_people_empty_title),
                        message = stringResource(Res.string.msg_people_empty_message),
                        icon = EdmsIcons.Users,
                    )
                },
            ) { people ->
                LazyColumn(Modifier.fillMaxSize()) {
                    items(people, key = { it.userNo.value }) { person ->
                        PersonRow(
                            person = person.toUi(),
                            modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
                            onClick = { onAction(NewMessageAction.Pick(person.userNo)) },
                            enabled = state.opening == null,
                        )
                    }
                }
            }
        }
    }
}
