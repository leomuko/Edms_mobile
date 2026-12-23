package com.edmsplus.mobile.core.domain.session

/**
 * Something app-wide that keeps a person's work in memory: drafts, uploads, a signature.
 *
 * Bind it in Koin as a [SessionBound] as well as its own type. The shell calls [onOwnerChanged] whenever the
 * signed-in person or workspace changes, signing out included, and the holder drops what it has.
 */
interface SessionBound {
    /** Null means nobody was, or is, signed in. Called on the main thread. */
    fun onOwnerChanged(from: SessionOwner?, to: SessionOwner?)
}
