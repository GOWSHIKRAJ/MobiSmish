package com.mobismish.app

import com.mobismish.app.detect.Level
import com.mobismish.app.detect.ModelSettings
import com.mobismish.app.detect.Reason
import com.mobismish.app.detect.ScamDetector
import com.mobismish.app.detect.Signal
import com.mobismish.app.detect.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class ScamDetectorTest {
    private val settings = ModelSettings(
        "prefix=query:\nmaxTokens=128\nlikelyScamFrom=0.3\nsuspiciousFrom=0.96\nscamFrom=0.97".reader(),
    )
    private val safe = Verdict.SAFE
    private val suspicious = Verdict(Level.SUSPICIOUS, 40, listOf(Reason(Signal.LOAN, "loan")))
    private val scam = Verdict(Level.SCAM, 80, listOf(Reason(Signal.PRIZE, "lottery")))

    private fun level(rules: Verdict, score: Float, known: Boolean = false, contact: Boolean = false) =
        ScamDetector.combine(rules, score, known || contact, contact, settings).level

    @Test
    fun `a message is hidden only when the layers agree`() {
        assertEquals(Level.SCAM, level(scam, 0.99f))
        assertEquals(Level.SCAM, level(scam, 0.5f))
        assertEquals(Level.SCAM, level(suspicious, 0.965f))
        assertEquals(Level.SUSPICIOUS, level(scam, 0.1f))
        assertEquals(Level.SUSPICIOUS, level(suspicious, 0.5f))
        assertEquals(Level.SUSPICIOUS, level(safe, 0.99f))
        assertEquals(Level.SAFE, level(safe, 0.9f))
    }

    @Test
    fun `the model must be surer about known senders and never hides contacts`() {
        assertEquals(Level.SAFE, level(safe, 0.965f, known = true))
        assertEquals(Level.SUSPICIOUS, level(safe, 0.98f, known = true))
        assertEquals(Level.SUSPICIOUS, level(suspicious, 0.99f, contact = true))
    }

    @Test
    fun `a very sure model hides a stranger's message, but never a business's`() {
        fun alone(score: Float, stranger: Boolean) =
            ScamDetector.combine(safe, score, false, false, settings, stranger).level
        assertEquals(Level.SCAM, alone(0.975f, stranger = true))
        assertEquals(Level.SUSPICIOUS, alone(0.965f, stranger = true))
        assertEquals(Level.SUSPICIOUS, alone(0.975f, stranger = false))
        assertEquals(
            Level.SUSPICIOUS,
            ScamDetector.combine(safe, 0.99f, true, false, settings, senderIsStranger = false).level,
        )
    }

    @Test
    fun `the model is listed as a reason only when it objects`() {
        assertEquals(
            listOf(Signal.AI_MODEL),
            ScamDetector.combine(safe, 0.99f, false, false, settings).reasons.map { it.signal },
        )
        assertEquals(scam.reasons, ScamDetector.combine(scam, 0.5f, false, false, settings).reasons)
    }
}
