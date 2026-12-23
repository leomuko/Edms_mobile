package com.edmsplus.mobile.feature.messages.newchat

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

private const val SEARCH_DELAY_MS = 250L

/** Colleagues matching [query], without the signed-in user. A change in [retries] loads again. */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
internal fun colleagues(
    query: Flow<String>,
    retries: Flow<Int>,
    directory: DirectoryRepository,
    session: SessionRepository,
): Flow<LoadState<List<Person>>> {
    val settled = query.map { it.trim() }.distinctUntilChanged()
        .debounce { if (it.isEmpty()) 0L else SEARCH_DELAY_MS }
    return combine(settled, retries) { q, _ -> q }
        .flatMapLatest { directory.people(it) }
        .map { result ->
            val me = (session.session.value as? Session.Active)?.user?.userNo
            if (result is LoadState.Content) LoadState.Content(result.value.filter { it.userNo != me }) else result
        }
}

/** Keeps the old rows while the next search loads, so typing never flashes a skeleton. */
internal fun <T> LoadState<T>.followedBy(next: LoadState<T>): LoadState<T> =
    if (next == LoadState.Loading && this is LoadState.Content) this else next
