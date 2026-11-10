package com.ricardofrango.firebook.common

/** Outcome of loading something from the server. */
sealed interface LoadResult<out T> {
    data class Loaded<T>(val value: T) : LoadResult<T>
    data object NotFound : LoadResult<Nothing>
    data object NoConnection : LoadResult<Nothing>
    data object UnexpectedError : LoadResult<Nothing>
}
