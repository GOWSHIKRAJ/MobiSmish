package com.mobismish.app.detect

/**
 * Looks at a message the user is about to send. Scams end with the victim sending something: an
 * OTP, a PIN, card details or money. Normal SMS apps only check messages that arrive.
 */
object OutgoingGuard {
    enum class Risk {
        /** An OTP, PIN, password, CVV or card number. */
        SECRET,

        /** Money, a payment or bank details. */
        MONEY,
    }

    /** Whole words in English and romanized text; anywhere in a word in Indian scripts. */
    private fun latin(vararg words: String) =
        Regex("(?<![\\p{L}0-9])(?:${words.joinToString("|")})(?![\\p{L}0-9])", RegexOption.IGNORE_CASE)

    private val secretWords = listOf(
        latin(
            "otp", "o\\.t\\.p", "one ?time ?(?:password|pin|code)", "verification code",
            "(?:upi|atm|card|mpin|m-pin) ?pin", "mpin", "pin(?! ?code)(?: number| no)?", "cvv", "cvc",
            "password", "passcode", "card (?:number|no|details)", "expiry",
        ),
        Regex("ओटीपी|पिन|पासवर्ड|सीवीवी|ஓடிபி|ஒடிபி|பின் நம்பர்|பின் எண்|கடவுச்சொல்|ఓటీపీ|ఓటిపి|పిన్|పాస్వర్డ్"),
    )

    /** A code on its own, such as "482913", or a card number. */
    private val code = Regex("(?<!\\d)\\d{4,8}(?!\\d)")
    private val cardNumber = Regex("(?<!\\d)(?:\\d{4}[ -]?){3}\\d{1,7}(?!\\d)")

    private val moneyWords = listOf(
        latin(
            "send(?:ing)? money", "transfer(?:red|ring)?", "pay(?:ing|ment)?", "paid", "upi(?: id)?",
            "g ?pay", "google ?pay", "phone ?pe", "paytm", "bhim", "account (?:number|no)", "a/c",
            "ifsc", "rupees?", "rs\\.? ?\\d+", "inr ?\\d+", "\\d+ ?(?:rs|rupees|inr)", "refund",
            "deposit", "fee", "paise", "paisa", "panam", "kaasu", "dabbulu",
        ),
        Regex("₹|पैसे|पैसा|भुगतान|रुपये|पेमेंट|பணம்|ரூபாய்|பேமெண்ட்|డబ్బు|రూపాయలు|పేమెంట్"),
    )

    fun check(text: String): Risk? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val looksLikeCode = trimmed.length <= 24 && code.containsMatchIn(trimmed)
        return when {
            secretWords.any { it.containsMatchIn(trimmed) } || looksLikeCode ||
                cardNumber.containsMatchIn(trimmed) -> Risk.SECRET
            moneyWords.any { it.containsMatchIn(trimmed) } -> Risk.MONEY
            else -> null
        }
    }

    /**
     * Whether to stop and ask before sending. Contacts are trusted unless they sent a scam before;
     * a known scammer gets a warning for any message.
     */
    fun shouldWarn(text: String, isContact: Boolean, isScamSender: Boolean): Boolean =
        isScamSender || (!isContact && check(text) != null)
}
