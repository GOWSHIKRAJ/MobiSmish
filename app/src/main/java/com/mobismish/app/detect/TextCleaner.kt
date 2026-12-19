package com.mobismish.app.detect

import java.text.Normalizer

/**
 * Prepares a message for the AI model. This must do exactly the same as ml/scripts/text_cleaning.py,
 * which prepared the training data; TextCleanerTest compares the two.
 *
 * Character classes are spelled out because \w and \s mean different things in Python, on Android
 * and in Java.
 */
object TextCleaner {
    private const val WORD = "\\p{L}\\p{N}_"
    private const val SPACE = "\\p{Z}\\t\\n\\r\\u000B\\f\\u001C-\\u001F\\u0085"
    private const val TLDS =
        "com|in|org|net|co|io|me|ly|gl|gd|gy|to|xyz|top|click|icu|vip|cc|buzz|live|online|site|" +
            "shop|store|club|info|link|work|life|fun|win|pw|tk|ml|ga|cf|gq|app|dev|bank|sbi"

    private val invisible = Regex("[\\u200B-\\u200F\\u2060\\uFEFF\\u00AD]")
    private val spaces = Regex("[$SPACE]+")
    private val email = Regex("<EMAIL_ADDRESS>|[$WORD.+-]+@[$WORD-]+(?:\\.[$WORD-]+)+")
    private val url = Regex(
        "<URL>|(?:[hH][tT][tT][pP][sS]?://|[wW][wW][wW]\\.)[^$SPACE<>\"']+" +
            "|(?<![@$WORD.-])(?:[A-Za-z0-9-]+\\.)+(?:$TLDS)(?![$WORD-])(?:/[^$SPACE<>\"']*)?",
    )
    private val phone = Regex("<PHONE_NUMBER>|(?<![0-9])\\+?[0-9](?:[ -]?[0-9]){9,13}(?![0-9])")
    private val number = Regex("<NUMBER>|(?<![0-9])[0-9]{5,}(?![0-9])")

    fun clean(message: String): String = Normalizer.normalize(message, Normalizer.Form.NFKC)
        .replace(invisible, "")
        .replace(email, " <email> ")
        .replace(url, " <url> ")
        .replace(phone, " <phone> ")
        .replace(number, " <number> ")
        .replace(spaces, " ")
        .trim(' ')
}
