package com.edmsplus.mobile.feature.websignin.common

import com.edmsplus.mobile.core.common.LoadState

/** Content only when both are content; the first failure wins, then loading. */
internal fun <A, B, R> combineLoad(a: LoadState<A>, b: LoadState<B>, transform: (A, B) -> R): LoadState<R> = when {
    a is LoadState.Failed -> a
    b is LoadState.Failed -> b
    a is LoadState.Content && b is LoadState.Content -> LoadState.Content(transform(a.value, b.value))
    else -> LoadState.Loading
}
