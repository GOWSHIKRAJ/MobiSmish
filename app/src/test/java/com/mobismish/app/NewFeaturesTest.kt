package com.mobismish.app

import com.mobismish.app.data.ScamSenders
import com.mobismish.app.detect.OutgoingGuard
import com.mobismish.app.detect.OutgoingGuard.Risk
import com.mobismish.app.detect.Reason
import com.mobismish.app.detect.Signal
import com.mobismish.app.ui.dangerRanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Version 1.1: the send guard, scam number memory and highlighted words. */
class NewFeaturesTest {
    @Test
    fun `codes, passwords and card numbers are caught before sending`() {
        listOf(
            "482913",
            "OTP is 4829",
            "my otp 739201",
            "UPI PIN 1234",
            "card number 4111 1111 1111 1111",
            "cvv 123",
            "ஓடிபி 482913",
            "ओटीपी भेज दिया",
            "ఓటీపీ ఇదే",
        ).forEach { assertEquals(it, Risk.SECRET, OutgoingGuard.check(it)) }
    }

    @Test
    fun `money is caught before sending`() {
        listOf(
            "I will transfer the amount now",
            "sent ₹500",
            "paid Rs 2000 to your upi id",
            "naan panam anuppuren",
            "पैसे भेज रहा हूँ",
            "డబ్బు పంపాను",
        ).forEach { assertEquals(it, Risk.MONEY, OutgoingGuard.check(it)) }
    }

    @Test
    fun `everyday messages are not stopped`() {
        listOf(
            "Hi, are we meeting for lunch today?",
            "Call me when you reach home",
            "My pin code is 600001 and I will be late, sorry about that",
            "Ok",
            "",
        ).forEach { assertNull(it, OutgoingGuard.check(it)) }
    }

    @Test
    fun `contacts are trusted unless they scammed before`() {
        assertFalse(OutgoingGuard.shouldWarn("482913", isContact = true, isScamSender = false))
        assertTrue(OutgoingGuard.shouldWarn("482913", isContact = false, isScamSender = false))
        assertFalse(OutgoingGuard.shouldWarn("See you soon", isContact = false, isScamSender = false))
        assertTrue(OutgoingGuard.shouldWarn("See you soon", isContact = false, isScamSender = true))
    }

    @Test
    fun `one sender written in different ways is remembered once`() {
        val key = ScamSenders.key("+91 98765-43210")
        assertEquals(key, ScamSenders.key("09876543210"))
        assertEquals(key, ScamSenders.key("9876543210"))
        assertEquals(ScamSenders.key("VM-FAKEBK-S"), ScamSenders.key("ad-fakebk"))
    }

    @Test
    fun `the risky parts of a message are marked`() {
        val body = "Your account is BLOCKED.\nUpdate KYC at http://sbi-kyc.xyz/login now"
        val reasons = listOf(
            Reason(Signal.ACCOUNT_THREAT, "account is blocked"),
            Reason(Signal.LOOKALIKE_LINK, "http://sbi-kyc.xyz/login"),
            Reason(Signal.AI_MODEL, ""),
            Reason(Signal.FOREIGN_NUMBER, "+447700900000"),
        )
        val marked = dangerRanges(body, reasons).map { body.substring(it) }
        assertEquals(listOf("account is BLOCKED", "http://sbi-kyc.xyz/login"), marked)
    }

    @Test
    fun `links are found where they are, without the full stop after them`() {
        val text = "Pay at https://www.jio.com/pay. Or see bit.ly/ab1, then reply."
        val spans = com.mobismish.app.detect.Links.spans(text)
        assertEquals(listOf("https://www.jio.com/pay", "bit.ly/ab1"), spans.map { it.second })
        spans.forEach { (range, link) -> assertEquals(link, text.substring(range)) }
        assertEquals("https://bit.ly/ab1", com.mobismish.app.detect.Links.openable("bit.ly/ab1"))
        assertEquals("https://www.jio.com/pay", com.mobismish.app.detect.Links.openable("https://www.jio.com/pay"))
        // The real site, not what the start of the address pretends.
        assertEquals("evil.top", com.mobismish.app.detect.Links.host("https://sbi.co.in@evil.top/login"))
    }
}
