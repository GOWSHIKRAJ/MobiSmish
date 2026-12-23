package com.mobismish.app.detect

import com.mobismish.app.sms.Addresses

/**
 * Detection layer 1. Looks at the sender, the links and the wording, adds up points, and turns the
 * total into Safe, Suspicious or Scam. Plain Kotlin with no Android code, so it is unit tested.
 *
 * A message is only called a scam, and so hidden in quarantine, when at least two different kinds of
 * evidence agree. Wording alone can never hide a message.
 */
object RuleEngine {
    const val SUSPICIOUS_FROM = 30
    const val SCAM_FROM = 60

    /** Points taken off for a sender ID registered under the TRAI/DLT rules, e.g. "AX-SBIINB-S". */
    private const val REGISTERED_SENDER_TRUST = 20
    private const val PROMOTIONAL_SENDER_TRUST = 10
    private const val CONTACT_TRUST = 20

    private val registeredSender = Regex("[A-Za-z]{2}-[A-Za-z0-9]{3,9}(-[PSTGpstg])?")

    /** A registered sender or a contact does not make these links acceptable. */
    private val alwaysDangerous =
        setOf(Signal.APK_LINK, Signal.LOOKALIKE_LINK, Signal.HIDDEN_ADDRESS_LINK)

    fun isRegisteredSender(sender: String): Boolean = registeredSender.matches(sender.trim())

    /**
     * A sender ID of the user's mobile operator, such as "JT-JIOINF-S". Sender IDs are registered
     * with TRAI, so only Jio, Airtel or BSNL can send from these.
     */
    fun isOperatorSender(sender: String): Boolean {
        val id = sender.trim()
        if (!registeredSender.matches(id)) return false
        val name = id.split('-')[1].uppercase()
        return operatorNames.any { name.startsWith(it) }
    }

    private val operatorNames = listOf("JIO", "AIRTEL", "BSNL")

    /** A full phone number, as people use. Businesses in India must use registered sender IDs. */
    fun isPersonalNumber(sender: String): Boolean =
        Addresses.cleanNumber(sender)?.let { number -> number.count(Char::isDigit) >= 10 } == true

    fun check(sender: String, body: String, senderIsContact: Boolean = false): Verdict {
        val text = ScamPhrases.clean(body)
        // With no sender-ID or contact to go on, this is the number a stranger is writing from.
        val stranger = if (senderIsContact) null
        else Addresses.cleanNumber(sender)?.takeIf { it.count(Char::isDigit) >= 10 }

        val hasLink = Links.find(body).isNotEmpty() || "<url>" in text
        val found = wording(text, hasLink) + links(body, stranger)
        if (found.none { !it.signal.supporting }) return Verdict.SAFE
        val reasons = sender(stranger, text) + found

        val (dangerous, ordinary) = reasons.partition { it.signal in alwaysDangerous }
        val score = (points(dangerous) + (points(ordinary) - trust(sender, senderIsContact))
            .coerceAtLeast(0)).coerceAtMost(100)
        val kinds = reasons.map { it.signal.evidence }.distinct().size
        val level = when {
            score < SUSPICIOUS_FROM -> return Verdict.SAFE
            score >= SCAM_FROM && kinds >= 2 && !senderIsContact -> Level.SCAM
            else -> Level.SUSPICIOUS
        }
        return Verdict(level, score, reasons)
    }

    private fun points(reasons: List<Reason>) = reasons.sumOf { it.signal.points }

    private fun trust(sender: String, isContact: Boolean): Int {
        if (isContact) return CONTACT_TRUST
        val id = registeredSender.matchEntire(sender.trim()) ?: return 0
        return if (id.groupValues[1].equals("-P", ignoreCase = true)) PROMOTIONAL_SENDER_TRUST
        else REGISTERED_SENDER_TRUST
    }

    private fun sender(stranger: String?, text: String): List<Reason> {
        if (stranger == null) return emptyList()
        val organisation = ScamPhrases.organisation.firstNotNullOfOrNull { it.find(text)?.value }
        val foreign = stranger.startsWith("+") && !stranger.startsWith("+91")
        return buildList {
            if (organisation != null) {
                add(Reason(Signal.PERSONAL_NUMBER_AS_ORGANISATION, organisation))
            }
            if (foreign) add(Reason(Signal.FOREIGN_NUMBER, stranger))
        }
    }

    /** Only the worst link counts, so a message is not punished for repeating one. */
    private fun links(body: String, stranger: String?): List<Reason> =
        Links.find(body)
            .mapNotNull { link -> Links.inspect(link)?.let { Reason(it, link) } }
            // Honest companies use many different sites, so an unknown one only matters from a stranger.
            .filter { it.signal != Signal.UNKNOWN_LINK || stranger != null }
            .maxByOrNull { it.signal.points }
            .let(::listOfNotNull)

    private fun wording(text: String, hasLink: Boolean): List<Reason> {
        // Safety tips ("we will never ask for your OTP or offer a lucky draw") are not scams.
        val withoutTips = ScamPhrases.safetyTips.fold(text) { rest, tip -> rest.replace(tip, " ") }
        val withoutWarnings = (ScamPhrases.warningNotToShare + ScamPhrases.deliveryCode)
            .fold(withoutTips) { rest, clause -> rest.replace(clause, " ") }
        val withoutRequests =
            ScamPhrases.atYourRequest.fold(withoutTips) { rest, clause -> rest.replace(clause, " ") }
        // Honest KYC reminders send people to the branch or the official app, not to a link.
        val officialOnly = !hasLink && ScamPhrases.officialChannel.any { it.containsMatchIn(text) }
        return ScamPhrases.bySignal.mapNotNull { (signal, patterns) ->
            if (signal == Signal.KYC_UPDATE && officialOnly) return@mapNotNull null
            val searched = when (signal) {
                Signal.ASKS_FOR_SECRET -> withoutWarnings
                Signal.ACCOUNT_THREAT -> withoutRequests
                else -> withoutTips
            }
            patterns.firstNotNullOfOrNull { it.find(searched)?.value }
                ?.let { Reason(signal, it.trim()) }
        }
    }
}
