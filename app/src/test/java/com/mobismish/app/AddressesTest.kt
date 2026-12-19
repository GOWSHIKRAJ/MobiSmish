package com.mobismish.app

import com.mobismish.app.sms.Addresses
import com.mobismish.app.sms.SmsLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressesTest {
    @Test
    fun `phone numbers can be replied to`() {
        assertTrue(Addresses.canReplyTo("+91 98765 43210"))
        assertTrue(Addresses.canReplyTo("1930"))
    }

    @Test
    fun `business sender IDs cannot be replied to`() {
        assertFalse(Addresses.canReplyTo("VM-HDFCBK"))
        assertFalse(Addresses.canReplyTo("AX-SBIINB-S"))
        assertFalse(Addresses.canReplyTo(""))
    }

    @Test
    fun `numbers are cleaned`() {
        assertEquals("+919876543210", Addresses.cleanNumber(" +91 (98765) 43-210 "))
        assertNull(Addresses.cleanNumber("Amma"))
    }

    @Test
    fun `sms links are parsed`() {
        assertEquals(SmsLink("+919876543210", ""), Addresses.parseSmsLink("smsto:+919876543210"))
        assertEquals(
            SmsLink("+919876543210", "நலம் a+b"),
            Addresses.parseSmsLink(
                "sms:%2B919876543210?body=%E0%AE%A8%E0%AE%B2%E0%AE%AE%E0%AF%8D%20a+b",
            ),
        )
        assertEquals("98765", Addresses.parseSmsLink("smsto:98765,12345").number)
        assertEquals("100%", Addresses.parseSmsLink("sms:1?body=100%").body)
    }
}
