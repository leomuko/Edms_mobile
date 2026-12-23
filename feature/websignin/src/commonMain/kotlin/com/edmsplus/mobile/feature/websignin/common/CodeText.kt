package com.edmsplus.mobile.feature.websignin.common

/** "482913" shown as "482 913". */
internal fun groupCode(code: String): String =
    if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

/** "482913" read by TalkBack as "4 8 2 9 1 3", not "four hundred eighty-two thousand". */
internal fun spokenDigits(code: String): String = code.toList().joinToString(" ")
