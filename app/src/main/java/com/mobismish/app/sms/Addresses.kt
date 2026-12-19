package com.mobismish.app.sms

import java.net.URLDecoder

/** Helpers for phone numbers and sender IDs. Plain Kotlin, so they can be unit tested. */
object Addresses {
    private val separators = Regex("[\\s().-]")
    private val phoneNumber = Regex("\\+?[0-9*#]{3,20}")

    /** Business sender IDs such as "VM-HDFCBK" contain letters and cannot receive replies. */
    fun canReplyTo(address: String): Boolean = cleanNumber(address) != null

    /** Returns the number without spaces and dashes, or null if it is not a phone number. */
    fun cleanNumber(input: String): String? =
        input.trim().replace(separators, "").takeIf { phoneNumber.matches(it) }

    /**
     * Reads the recipient and text from an "smsto:+9198...?body=Hello" link.
     * Only the first recipient is used because group SMS is not supported.
     */
    fun parseSmsLink(link: String): SmsLink {
        val rest = link.substringAfter(':', "").removePrefix("//")
        val number = decode(rest.substringBefore('?')).split(',', ';').first().trim()
        val body = rest.substringAfter('?', "")
            .split('&')
            .firstOrNull { it.startsWith("body=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.let(::decode)
            .orEmpty()
        return SmsLink(number, body)
    }

    // A plain '+' is part of the phone number here, not an encoded space.
    private fun decode(text: String): String =
        try {
            URLDecoder.decode(text.replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            text
        }
}

data class SmsLink(val number: String, val body: String)
