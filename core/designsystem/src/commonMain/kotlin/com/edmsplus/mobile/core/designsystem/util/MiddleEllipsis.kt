package com.edmsplus.mobile.core.designsystem.util

private const val ELLIPSIS = "\u2026"

/**
 * Keeps at most [visibleChars] characters of [text], cutting from the middle so the end survives.
 * The tail is at least [minTail] characters long, which is how a file extension stays readable.
 */
fun middleEllipsize(text: String, visibleChars: Int, minTail: Int = 0): String {
    if (text.length <= visibleChars) return text
    val keep = visibleChars.coerceAtLeast(2)
    val tail = maxOf(minTail, keep / 2).coerceAtMost(keep - 1)
    val head = keep - tail
    return text.take(head) + ELLIPSIS + text.takeLast(tail)
}

/** Length of the extension including its dot, or 0 when there is none. */
fun extensionLength(fileName: String): Int {
    val dot = fileName.lastIndexOf('.')
    return if (dot <= 0 || fileName.length - dot > 8) 0 else fileName.length - dot
}
