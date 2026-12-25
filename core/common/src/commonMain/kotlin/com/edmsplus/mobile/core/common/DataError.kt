package com.edmsplus.mobile.core.common

/**
 * Why a repository call failed, in terms the UI can act on.
 * Mapping from the API: 401 [Unauthorized], 403 [Forbidden], 404 [NotFound], 409 [Conflict].
 */
sealed interface DataError {
    /** No connection, or the server could not be reached. Retrying may help. */
    data object Offline : DataError

    /** The session is missing or expired. */
    data object Unauthorized : DataError

    /** Signed in, but not allowed to do this. */
    data object Forbidden : DataError

    data object NotFound : DataError

    /** The item changed since it was loaded, for example a workflow another approver already acted on. */
    data object Conflict : DataError

    /** Input rejected by the server; [fields] maps a field name to a message. */
    data class Validation(val fields: Map<String, String>) : DataError

    data class Unknown(val message: String? = null) : DataError
}
