package com.edmsplus.mobile.core.platform

interface Haptics {
    /** Success: approved, signed, copied. */
    fun confirm()
    /** Failure: wrong number, rejected. */
    fun reject()
    /** Light tick: selection changes, toggles. */
    fun select()
}
