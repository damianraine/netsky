package tv.netsky.core.net

/**
 * Television keyboards often commit a newline or a zero-width character with the password.
 * That extra mark makes TVHeadend accept the form and then refuse the channel list.
 */
object SignInText {
    fun clean(value: String): String = value
        .replace("\u200B", "")
        .replace("\uFEFF", "")
        .replace("\u00A0", " ")
        .replace("\r", "")
        .replace("\n", "")
        .trim()
}
