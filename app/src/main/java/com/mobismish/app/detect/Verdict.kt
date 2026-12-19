package com.mobismish.app.detect

enum class Level { SAFE, SUSPICIOUS, SCAM }

/** Where a reason comes from: three independent places the rules look at, and the AI model. */
enum class Evidence { SENDER, LINK, WORDING, MODEL }

/**
 * Everything the rules can notice, with the points each one adds. The points were chosen by hand;
 * see RuleEngine for how they are combined.
 */
enum class Signal(val evidence: Evidence, val points: Int) {
    PERSONAL_NUMBER_AS_ORGANISATION(Evidence.SENDER, 25),
    FOREIGN_NUMBER(Evidence.SENDER, 20),

    /** This sender's earlier message was quarantined. Added by IncomingMessages, not the rules. */
    KNOWN_SCAM_SENDER(Evidence.SENDER, 50),

    APK_LINK(Evidence.LINK, 45),
    LOOKALIKE_LINK(Evidence.LINK, 45),
    HIDDEN_ADDRESS_LINK(Evidence.LINK, 40),
    RISKY_LINK(Evidence.LINK, 25),
    SHORT_LINK(Evidence.LINK, 20),
    CHAT_LINK(Evidence.LINK, 15),
    UNKNOWN_LINK(Evidence.LINK, 10),

    ASKS_FOR_SECRET(Evidence.WORDING, 40),
    REMOTE_APP(Evidence.WORDING, 35),
    LEGAL_THREAT(Evidence.WORDING, 35),
    PRIZE(Evidence.WORDING, 35),
    ACCOUNT_THREAT(Evidence.WORDING, 30),
    UTILITY_THREAT(Evidence.WORDING, 30),
    EASY_MONEY_JOB(Evidence.WORDING, 30),
    INVESTMENT(Evidence.WORDING, 30),
    KYC_UPDATE(Evidence.WORDING, 20),
    PARCEL_PROBLEM(Evidence.WORDING, 20),
    REFUND(Evidence.WORDING, 20),
    LOAN(Evidence.WORDING, 20),
    URGENCY(Evidence.WORDING, 10),
    CALL_NUMBER(Evidence.WORDING, 10),

    /** Layer 2. Its points only decide where it is listed; see ScamDetector. */
    AI_MODEL(Evidence.MODEL, 28),
    ;

    /** Common in honest messages too, so these only count next to a stronger signal. */
    val supporting: Boolean get() = this == URGENCY || this == CALL_NUMBER || this == UNKNOWN_LINK
}

/** One reason for a verdict and the part of the message that triggered it. */
data class Reason(val signal: Signal, val match: String)

data class Verdict(val level: Level, val score: Int, val reasons: List<Reason>) {
    companion object {
        val SAFE = Verdict(Level.SAFE, 0, emptyList())

        /** One reason per line, for the database. */
        fun encode(reasons: List<Reason>): String =
            reasons.joinToString("\n") { "${it.signal.name}|${it.match.replace('\n', ' ')}" }

        fun decode(text: String): List<Reason> = text.lines().mapNotNull { line ->
            val signal = Signal.entries.find { it.name == line.substringBefore('|') }
            signal?.let { Reason(it, line.substringAfter('|', "")) }
        }
    }
}
