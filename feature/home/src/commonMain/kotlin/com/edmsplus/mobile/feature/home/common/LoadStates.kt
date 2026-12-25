package com.edmsplus.mobile.feature.home.common

import com.edmsplus.mobile.core.common.LoadState

/**
 * The state to show after [next] arrives. A reload keeps the content already on screen instead of
 * flashing a skeleton, so refresh, retry of a sibling section and filter changes stay calm.
 */
internal fun <T> LoadState<T>.replacedBy(next: LoadState<T>): LoadState<T> =
    if (next is LoadState.Loading && this is LoadState.Content) this else next
