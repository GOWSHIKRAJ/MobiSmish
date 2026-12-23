package com.mobismish.app

import com.mobismish.app.detect.Level
import com.mobismish.app.detect.Links
import com.mobismish.app.detect.Reason
import com.mobismish.app.detect.RuleEngine
import com.mobismish.app.detect.Signal
import com.mobismish.app.detect.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** These check that the rules behave as designed. They are not a measure of accuracy. */
class RuleEngineTest {
    private val stranger = "+910000000001"

    private fun expect(level: Level, sender: String, vararg messages: String) {
        val wrong = messages.mapNotNull { body ->
            val verdict = RuleEngine.check(sender, body)
            if (verdict.level == level) null
            else "$body\n   -> ${verdict.level} ${verdict.score} ${verdict.reasons}"
        }
        assertTrue("Expected $level from $sender:\n" + wrong.joinToString("\n"), wrong.isEmpty())
    }

    @Test
    fun `scams in English are quarantined`() = expect(
        Level.SCAM, stranger,
        "Dear SBI user, your YONO account will be blocked today. Update your PAN card: http://sbi-kyc-update.xyz/login",
        "Dear customer your electricity power will be disconnected tonight at 9.30 pm. Contact electricity officer 9876543210",
        "Congratulations! You have won Rs 25,00,000 in KBC lucky draw. WhatsApp 9876543210 to claim",
        "Hi I am HR from Amazon. Part time job, earn Rs 5000 daily. Message https://wa.me/919876543210",
        "India Post: your parcel could not be delivered, incomplete address. Update: https://indiapost-in.top/a",
        "Vehicle e-challan pending. Download apk http://parivahan-challan.com/challan.apk",
        "Your bank account is suspended. Share OTP to verify immediately",
    )

    @Test
    fun `scams in Indian languages are quarantined`() = expect(
        Level.SCAM, stranger,
        "प्रिय ग्राहक, आपका बैंक खाता आज बंद हो जाएगा। तुरंत केवाईसी अपडेट करें bit.ly/abc12",
        "आपकी बिजली आज रात काट दी जाएगी। तुरंत 9876543210 पर कॉल करें",
        "உங்கள் வங்கி கணக்கு இன்று முடக்கப்படும். உடனே KYC புதுப்பிக்கவும் bit.ly/abc12",
        "உங்கள் மின்சார இணைப்பு இன்று இரவு துண்டிக்கப்படும். 9876543210 அழைக்கவும்",
        "మీ బ్యాంక్ ఖాతా ఈరోజు బ్లాక్ అవుతుంది. వెంటనే KYC అప్‌డేట్ చేయండి bit.ly/abc12",
        "మీ కరెంట్ ఈరోజు రాత్రి కట్ చేస్తాము. వెంటనే 9876543210 కాల్ చేయండి",
    )

    @Test
    fun `romanized scams are quarantined`() = expect(
        Level.SCAM, stranger,
        "Aapka SBI khata aaj band ho jayega, turant KYC update kare bit.ly/abc12",
        "Ungal bank account block aagidum, udane KYC update pannunga bit.ly/abc12",
        "Mee bank account block avuthundi, ventane KYC update cheyandi bit.ly/abc12",
        "Aapki bijli aaj raat kat jayegi, turant 9876543210 par call kare",
    )

    @Test
    fun `wording alone is suspicious but not hidden`() = expect(
        Level.SUSPICIOUS, stranger,
        "Part time job available, earn 3000 per day",
        "You have won a lottery",
        "Guaranteed returns, join us",
    )

    @Test
    fun `genuine business messages are safe`() {
        expect(
            Level.SAFE, "AX-SBIINB-T",
            "Your A/c X1234 debited by Rs.500.00 on 16Dec26 transfer to RAVI. If not done by you call 1800111109 -SBI",
            "123456 is your OTP for txn of Rs 999 at AMAZON. Do not share OTP with anyone. -SBI",
            "Your KYC is due for periodic update. Please visit your home branch or https://sbi.bank.in",
            "Dear Customer, your card ending 1234 is blocked as requested.",
            "आपका ओटीपी 123456 है। इसे किसी के साथ साझा न करें।",
            "உங்கள் OTP 123456. இதை யாருடனும் பகிர வேண்டாம்.",
            "మీ OTP 123456. దీన్ని ఎవరితోనూ పంచుకోవద్దు.",
        )
        expect(
            Level.SAFE, "VM-TNEBLT-S",
            "Your electricity bill of Rs 1200 is due on 20 Dec. Pay to avoid disconnection.",
        )
        expect(
            Level.SAFE, "AD-FLPKRT-S",
            "Your package is out for delivery. Share OTP 4321 with the delivery agent. https://fkrt.it/abc",
        )
        expect(
            Level.SAFE, "JD-JIOINF-P",
            "Your plan expires today. Recharge immediately at https://www.jio.com/recharge to enjoy benefits",
        )
    }

    @Test
    fun `everyday messages from strangers are safe`() = expect(
        Level.SAFE, stranger,
        "Hi, this is Ravi from college. Call me on 9876543210",
        "I will reach the bank in 10 minutes, come immediately",
        "Power cut at home, coming late tonight",
        "Doing work from home today, let's meet tomorrow",
        "Photos are here https://photos.example.com/album",
        "அம்மா, நான் வங்கிக்கு போன பின் வருகிறேன்",
        "कल बैंक बंद है, परसों चलते हैं",
        "Amma, bank ki velli vasthanu",
    )

    @Test
    fun `contacts are warned about but never quarantined`() {
        val body = "Your SBI account will be blocked, update KYC http://sbi-kyc.xyz immediately"
        assertEquals(Level.SCAM, RuleEngine.check(stranger, body).level)
        assertEquals(Level.SUSPICIOUS, RuleEngine.check(stranger, body, senderIsContact = true).level)
    }

    @Test
    fun `a registered sender ID does not excuse a fake link`() {
        val verdict = RuleEngine.check("VM-HDFCBK-S", "Update details at http://hdfc-verify.com/x")
        assertEquals(Level.SUSPICIOUS, verdict.level)
    }

    @Test
    fun `hidden characters and fancy letters do not avoid the rules`() = expect(
        Level.SCAM, stranger,
        "Your ba​nk acc​ount will be blo​cked, update K.Y.C bit.ly/abc12",
        "Your bank 𝐚𝐜𝐜𝐨𝐮𝐧𝐭 will be 𝐛𝐥𝐨𝐜𝐤𝐞𝐝 bit.ly/abc12",
    )

    @Test
    fun `links are judged by their real host`() {
        assertEquals(null, Links.inspect("https://www.sbi.co.in/web"))
        assertEquals(null, Links.inspect("https://netbanking.hdfc.bank.in/x"))
        assertEquals(Signal.LOOKALIKE_LINK, Links.inspect("https://sbi.co.in.verify-user.com"))
        assertEquals(Signal.HIDDEN_ADDRESS_LINK, Links.inspect("https://sbi.co.in@evil.com/a"))
        assertEquals(Signal.HIDDEN_ADDRESS_LINK, Links.inspect("http://192.168.4.5/login"))
        assertEquals(Signal.SHORT_LINK, Links.inspect("bit.ly/xyz"))
        assertEquals(Signal.APK_LINK, Links.inspect("http://example.com/app.apk"))
        assertEquals(listOf("bit.ly/ab"), Links.find("Pay Rs.500.In case of doubt see bit.ly/ab."))
    }

    @Test
    fun `misspelled company names are found`() {
        for (link in listOf(
            "http://amaz0n-offers.com", "https://paytrn.com/kyc", "flipkrt.com/win", "www.whatsap.net",
            "http://netfl1x.com", "http://phnoepe.com", "http://аmazon.com/x", "http://hdfс.com",
        )) {
            val signal = Links.inspect(link)
            assertTrue(
                "$link gave $signal",
                signal == Signal.LOOKALIKE_LINK || signal == Signal.HIDDEN_ADDRESS_LINK,
            )
        }
        for (link in listOf(
            "http://amazing-places.com", "https://modern-kitchen.com", "https://example.com/amaz0n",
            "https://swiggy.com", "https://zomato.com", "https://www.tnebnet.org", "https://nykaa.com",
        )) {
            assertEquals(link, Signal.UNKNOWN_LINK, Links.inspect(link))
        }
        assertEquals(null, Links.inspect("https://www.amazon.in/orders"))
    }

    @Test
    fun `reasons survive being stored`() {
        val reasons = listOf(Reason(Signal.SHORT_LINK, "bit.ly/a|b"), Reason(Signal.URGENCY, "உடனே"))
        assertEquals(reasons, Verdict.decode(Verdict.encode(reasons)))
        assertEquals(emptyList<Reason>(), Verdict.decode(""))
    }

    @Test
    fun `safety tips, delivery codes and confirmations are not scams`() = expect(
        Level.SAFE, stranger,
        "Ditto. And you won't have to worry about me saying anything to you anymore.",
        "Amazon Pay will never call you with lucky draw offers or ask you to pay in advance. Stay safe!",
        "Flipkart: your order is out for delivery today. Share OTP 7429 with the delivery boy only.",
        "உங்கள் கோரிக்கையின்படி XX1188 கார்டு தடை செய்யப்பட்டுள்ளது. புதிய கார்டு 7 நாட்களில் வந்து சேரும்.",
        "आपके अनुरोध पर कार्ड XX1188 ब्लॉक कर दिया गया है। नया कार्ड 7 दिन में पहुंचेगा।",
        "ICICI Bank: OTP holo 4821. Ei OTP karo sathe share korben na.",
        "Kotak Bank: your video KYC is pending. Please complete it in the official app or at your home branch.",
    )

    @Test
    fun `the same words with a link or a stranger's request are still caught`() = expect(
        Level.SCAM, stranger,
        "Your KYC is pending, account will be blocked today. Update at http://kyc-update.top/a",
        "You have won Rs 25,00,000 in KBC lucky draw. WhatsApp 9876543210 to claim",
    )

    @Test
    fun `the operators' own sites are not copies of their names`() {
        listOf(
            "https://www.jiocinema.com/sports", "https://www.jiomart.com/sale", "https://www.jiosaavn.com/new",
            "https://www.jiohotstar.com", "https://www.ajio.com/sale", "https://www.airtelxstream.in/plans",
            "https://tiny.jio.com/myjio",
        ).forEach { assertEquals(it, null, Links.inspect(it)) }
        expect(
            Level.SAFE, "JM-JIOJCN",
            "Watch the final LIVE and free tonight only on JioCinema. Click https://www.jiocinema.com/sports",
            "Mega sale on JioMart! Up to 80% off on groceries today. Shop now https://www.jiomart.com/sale",
        )
        // A copy of the name is still caught.
        assertEquals(Signal.LOOKALIKE_LINK, Links.inspect("http://jio-free-recharge.xyz"))
        assertEquals(Signal.LOOKALIKE_LINK, Links.inspect("https://myjio-kyc.com/update"))
    }

    @Test
    fun `operator sender IDs are recognised, look-alikes and numbers are not`() {
        listOf("JT-JioPay", "JT-JIOPAY-S", "JA-JIOINF-S", "JM-JIOJCN", "AD-AIRTEL-S", "BP-BSNLIN-S")
            .forEach { assertTrue(it, RuleEngine.isOperatorSender(it)) }
        listOf("JioPay", "+919876543210", "AX-SBIINB-S", "JX-MYJIO-S", "JIO-INF-S")
            .forEach { assertTrue(it, !RuleEngine.isOperatorSender(it)) }
    }
}
