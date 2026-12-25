package com.edmsplus.mobile.feature.messages.newchat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.components.BottomActionBar
import com.edmsplus.mobile.core.designsystem.components.EdmsButton
import com.edmsplus.mobile.core.designsystem.components.EdmsScaffold
import com.edmsplus.mobile.core.designsystem.components.EdmsSearchField
import com.edmsplus.mobile.core.designsystem.components.EdmsSnackbarHost
import com.edmsplus.mobile.core.designsystem.components.EdmsTextField
import com.edmsplus.mobile.core.designsystem.components.EdmsTopBar
import com.edmsplus.mobile.core.designsystem.components.EmptyState
import com.edmsplus.mobile.core.designsystem.components.ListSkeleton
import com.edmsplus.mobile.core.designsystem.components.PersonRow
import com.edmsplus.mobile.core.designsystem.components.SectionHeader
import com.edmsplus.mobile.core.designsystem.components.StateHost
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.util.aboveKeyboard
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.messages.resources.Res
import com.edmsplus.mobile.feature.messages.resources.msg_create_group
import com.edmsplus.mobile.feature.messages.resources.msg_error_members
import com.edmsplus.mobile.feature.messages.resources.msg_error_name
import com.edmsplus.mobile.feature.messages.resources.msg_group_members
import com.edmsplus.mobile.feature.messages.resources.msg_group_name
import com.edmsplus.mobile.feature.messages.resources.msg_group_name_hint
import com.edmsplus.mobile.feature.messages.resources.msg_new_group
import com.edmsplus.mobile.feature.messages.resources.msg_people_empty_message
import com.edmsplus.mobile.feature.messages.resources.msg_people_empty_title
import com.edmsplus.mobile.feature.messages.resources.msg_search_people
import com.edmsplus.mobile.feature.messages.resources.msg_selected
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val GROUP_NAME_MAX = 60
private val StatusHeight = 360.dp

@Composable
fun NewGroupScreen(
    state: NewGroupUiState,
    onAction: (NewGroupAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    EdmsScaffold(
        modifier = modifier,
        topBar = { EdmsTopBar(stringResource(Res.string.msg_new_group), onBack = onBack) },
        bottomBar = {
            BottomActionBar {
                EdmsButton(
                    text = stringResource(Res.string.msg_create_group),
                    onClick = { onAction(NewGroupAction.Create) },
                    modifier = Modifier.weight(1f),
                    loading = state.submitting,
                    enabled = !state.submitting,
                )
            }
        },
        snackbarHost = { EdmsSnackbarHost(snackbarHostState) },
    ) { padding ->
        // The form scrolls with the people, so large text and an open keyboard never squeeze the list away.
        LazyColumn(Modifier.fillMaxSize().aboveKeyboard(padding)) {
            item(key = "form") { GroupForm(state, onAction) }
            val people = state.people
            if (people is LoadState.Content && people.value.isNotEmpty()) {
                items(people.value, key = { it.userNo.value }) { person -> MemberRow(person, state, onAction) }
            } else {
                item(key = "status") { PeopleStatus(people, onAction) }
            }
        }
    }
}

@Composable
private fun GroupForm(state: NewGroupUiState, onAction: (NewGroupAction) -> Unit) {
    val side = Modifier.fillMaxWidth().padding(horizontal = EdmsTheme.spacing.lg, vertical = EdmsTheme.spacing.sm)
    Column {
        EdmsTextField(
            value = state.name,
            onValueChange = { onAction(NewGroupAction.NameChanged(it)) },
            modifier = side,
            label = stringResource(Res.string.msg_group_name),
            placeholder = stringResource(Res.string.msg_group_name_hint),
            error = state.nameError?.let { stringResource(Res.string.msg_error_name) },
            maxLength = GROUP_NAME_MAX,
        )
        SectionHeader(stringResource(Res.string.msg_group_members), Modifier.padding(horizontal = EdmsTheme.spacing.lg))
        Row(side) {
            val error = state.membersError
            Text(
                if (error != null) {
                    stringResource(Res.string.msg_error_members)
                } else {
                    pluralStringResource(Res.plurals.msg_selected, state.selected.size, state.selected.size)
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = EdmsTheme.typography.bodySmall,
                color = if (error != null) EdmsTheme.colors.danger.content else EdmsTheme.colors.textMuted,
            )
        }
        EdmsSearchField(
            value = state.query,
            onValueChange = { onAction(NewGroupAction.QueryChanged(it)) },
            modifier = side,
            placeholder = stringResource(Res.string.msg_search_people),
        )
    }
}

@Composable
private fun MemberRow(person: Person, state: NewGroupUiState, onAction: (NewGroupAction) -> Unit) {
    PersonRow(
        person = person.toUi(),
        modifier = Modifier.padding(horizontal = EdmsTheme.spacing.lg),
        onClick = { onAction(NewGroupAction.Toggle(person.userNo)) },
        selected = person.userNo in state.selected,
    )
}

@Composable
private fun PeopleStatus(people: LoadState<List<Person>>, onAction: (NewGroupAction) -> Unit) {
    StateHost(
        state = people,
        onRetry = { onAction(NewGroupAction.Retry) },
        // The empty and error states fill and scroll, so inside a list they need a fixed height.
        modifier = Modifier.fillMaxWidth().height(StatusHeight),
        skeleton = { ListSkeleton(rows = 3) },
        emptyWhen = { it.isEmpty() },
        empty = {
            EmptyState(
                title = stringResource(Res.string.msg_people_empty_title),
                message = stringResource(Res.string.msg_people_empty_message),
                icon = EdmsIcons.Users,
            )
        },
    ) { }
}
