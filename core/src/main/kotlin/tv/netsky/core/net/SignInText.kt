package tv.netsky.core.net

/**
 * Television keyboards often commit a newline or a zero-width character with the password.
 * That extra mark makes TVHeadend accept the form and then refuse the channel list.
 */
object SignInText {
    fun clean(value: String): String = buildString {
        value.forEach { character ->
            when {
                character == '\u00A0' -> append(' ')
                character.code < 32 || character.code == 127 -> Unit
                character == '\uFEFF' || character == '\u2060' || character == '\u00AD' -> Unit
                character in '\u200B'..'\u200F' -> Unit
                else -> append(character)
            }
        }
    }.trim()
}
