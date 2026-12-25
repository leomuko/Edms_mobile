package com.edmsplus.mobile.core.common

/** What a screen shows for data it loads: a skeleton, the content, or an error with retry. */
sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>

    data class Content<out T>(val value: T) : LoadState<T>

    data class Failed(val error: DataError) : LoadState<Nothing>
}

fun <T> LoadState<T>.contentOrNull(): T? = (this as? LoadState.Content)?.value

fun <T> DataResult<T>.toLoadState(): LoadState<T> = when (this) {
    is DataResult.Success -> LoadState.Content(value)
    is DataResult.Failure -> LoadState.Failed(error)
}

fun <T, R> LoadState<T>.map(transform: (T) -> R): LoadState<R> = when (this) {
    is LoadState.Content -> LoadState.Content(transform(value))
    is LoadState.Failed -> this
    LoadState.Loading -> LoadState.Loading
}

/** The [next] state, unless it would replace content already on screen with a skeleton or an error. */
fun <T> LoadState<T>.updatedWith(next: LoadState<T>): LoadState<T> =
    if (this is LoadState.Content && next !is LoadState.Content) this else next
