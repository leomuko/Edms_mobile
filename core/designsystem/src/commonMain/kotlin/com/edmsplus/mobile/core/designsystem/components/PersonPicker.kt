package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_people_none
import com.edmsplus.mobile.core.designsystem.resources.ds_people_none_hint
import com.edmsplus.mobile.core.designsystem.resources.ds_people_search
import org.jetbrains.compose.resources.stringResource

/** A shortcut that selects many people at once, such as a department. */
@Immutable
data class PersonGroupUi(val id: String, val label: String, val memberIds: Set<String>)

/**
 * Searchable single or multi select list of people, meant to sit inside `EdmsBottomSheet(scrollable = false)`.
 * Selection state is owned by the caller. The search text is kept here. Give it a height (for example
 * `Modifier.fillMaxHeight(0.7f)`) or a weight so the list can scroll.
 * Ids in [disabledIds] show [disabledReason] and cannot be chosen (for example yourself when delegating).
 */
@Composable
fun PersonPicker(
    people: List<PersonUi>,
    selectedIds: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    multiSelect: Boolean = true,
    groups: List<PersonGroupUi> = emptyList(),
    disabledIds: Set<String> = emptySet(),
    disabledReason: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(people, query) {
        val q = query.trim()
        if (q.isEmpty()) people
        else people.filter { it.name.contains(q, ignoreCase = true) || it.subtitle?.contains(q, ignoreCase = true) == true }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EdmsSearchField(query, { query = it }, placeholder = stringResource(Res.string.ds_people_search))
        if (multiSelect && groups.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                items(groups, key = { it.id }) { group ->
                    val selectable = group.memberIds - disabledIds
                    val allSelected = selectable.isNotEmpty() && selectedIds.containsAll(selectable)
                    EdmsChip(
                        label = group.label,
                        selected = allSelected,
                        count = selectable.size,
                        onClick = {
                            onSelectionChange(if (allSelected) selectedIds - selectable else selectedIds + selectable)
                        },
                    )
                }
            }
        }
        if (visible.isEmpty()) {
            EmptyState(
                title = stringResource(Res.string.ds_people_none),
                message = stringResource(Res.string.ds_people_none_hint),
                icon = EdmsIcons.Search,
                modifier = Modifier.weight(1f, fill = false),
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(visible, key = { it.id }) { person ->
                    val enabled = person.id !in disabledIds
                    PersonRow(
                        person = person,
                        selected = person.id in selectedIds,
                        enabled = enabled,
                        disabledReason = disabledReason,
                        onClick = {
                            onSelectionChange(
                                when {
                                    !multiSelect -> setOf(person.id)
                                    person.id in selectedIds -> selectedIds - person.id
                                    else -> selectedIds + person.id
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
