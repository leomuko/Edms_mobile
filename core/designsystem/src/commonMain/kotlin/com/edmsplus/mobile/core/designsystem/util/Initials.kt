package com.edmsplus.mobile.core.designsystem.util

/** Up to two upper-case initials: first letters of the first and last word. "Amara Okello" gives "AO". */
fun initialsOf(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val letters = when (words.size) {
        0 -> return "?"
        1 -> listOf(words.first())
        else -> listOf(words.first(), words.last())
    }.mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
    return if (letters.isEmpty()) "?" else letters.joinToString("") { it.uppercase() }
}

/**
 * Maps a key to an index in `0 until size` that never changes between runs or platforms,
 * so a person or folder keeps its colour everywhere.
 */
fun stableIndex(key: String, size: Int): Int {
    require(size > 0) { "size must be positive" }
    // FNV-1a: String.hashCode is stable too, but this does not depend on that staying true.
    var hash = 2166136261L
    for (ch in key) {
        hash = (hash xor ch.code.toLong()) * 16777619L and 0xFFFFFFFFL
    }
    return (hash % size).toInt()
}
