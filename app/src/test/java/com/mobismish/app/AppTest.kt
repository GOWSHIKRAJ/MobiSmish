package com.mobismish.app

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.provider.Telephony.Sms
import androidx.compose.ui.platform.ViewRootForTest
import androidx.core.app.RemoteInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mobismish.app.detect.Level
import com.mobismish.app.detect.Signal
import com.mobismish.app.detect.Verdict
import com.mobismish.app.notify.NotificationActionReceiver
import com.mobismish.app.sms.PendingMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Uses the whole app, with the real AI model, on a simulated phone with Android 12. The only fake part
 * is Android's own SMS storage.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], qualifiers = "w360dp-h760dp-xhdpi")
class AppTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MobiSmishApp>()
    private var scenario: ActivityScenario<out Activity>? = null

    private val stranger = "+910000000001"
    private val scam = "Dear SBI user, your YONO account will be blocked today. Update your PAN card: " +
        "http://sbi-kyc-update.xyz/login"
    private val tamilScam =
        "உங்கள் வங்கி கணக்கு இன்று முடக்கப்படும். உடனே KYC புதுப்பிக்கவும் bit.ly/abc12"
    private val parcel = "Your parcel could not be delivered. Reply with a convenient time."
    private val otp = "123456 is your OTP for a payment of Rs 999. Do not share OTP with anyone."

    @Before
    fun setUp() = FakeSmsProvider.install(app)

    @After
    fun tearDown() {
        scenario?.close()
    }

    /** The app never uses its database on the main thread, and neither may the tests. */
    private fun <T> background(work: () -> T): T = runBlocking(Dispatchers.IO) { work() }

    private fun text(id: Int) = app.getString(id)

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun picture(name: String) {
        val folder = File(System.getProperty("screenshots")!!).apply { mkdirs() }
        compose.waitForIdle()
        val overlay = compose.onAllNodes(isDialog() or isPopup())
        val node = if (overlay.fetchSemanticsNodes().isEmpty()) compose.onAllNodes(isRoot()).onFirst()
        else overlay.onLast()
        val view = (node.fetchSemanticsNode().root as ViewRootForTest).view.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        File(folder, "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun deliver(sender: String, body: String) = background {
        app.incoming.handle(sender, body, System.currentTimeMillis(), -1)
    }

    private fun inboxTexts(): List<String> =
        app.contentResolver.query(Sms.CONTENT_URI, arrayOf(Sms.BODY), null, null, null)!!.use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }

    private fun quarantined() = runBlocking { app.quarantine.messages.first() }

    private fun openApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun share(text: String) {
        scenario = ActivityScenario.launch(
            Intent(app, CheckActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text),
        )
    }

    @Test
    fun `the app cannot use the internet`() {
        val asked = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions!!
        assertFalse(Manifest.permission.INTERNET in asked)
        assertFalse(Manifest.permission.ACCESS_NETWORK_STATE in asked)
    }

    @Test
    fun `messages go to the right place`() {
        assertEquals(Level.SCAM, deliver(stranger, scam))
        assertEquals(Level.SCAM, deliver(stranger, tamilScam))
        assertEquals(Level.SUSPICIOUS, deliver("+910000000003", parcel))
        assertEquals(Level.SAFE, deliver("AX-DEMOBK-T", otp))

        assertEquals(setOf(scam, tamilScam), quarantined().map { it.body }.toSet())
        assertEquals(setOf(parcel, otp), inboxTexts().toSet())
        val reasons = Verdict.decode(quarantined().first { it.body == scam }.reasons).map { it.signal }
        assertTrue("$reasons", Signal.AI_MODEL in reasons && Signal.LOOKALIKE_LINK in reasons)
        assertEquals(emptyList<File>(), app.incoming.unfinished())
    }

    @Test
    fun `a scammer's next message goes straight to quarantine`() {
        assertEquals(Level.SCAM, deliver(stranger, scam))
        assertTrue(quarantined().single().checkMillis > 0)
        // Harmless on its own, but it comes from the same number, written differently.
        assertEquals(Level.SCAM, deliver("+91 00000 00001", "Hi, did you get my message?"))
        val reasons = Verdict.decode(quarantined().first().reasons).map { it.signal }
        assertEquals(Signal.KNOWN_SCAM_SENDER, reasons.first())
        assertEquals(Level.SAFE, deliver("+910000000002", "Hi, did you get my message?"))

        // Restoring says the sender is not a scammer, so it is forgotten.
        assertTrue(background { app.quarantine.restore(quarantined().first()) })
        assertFalse(background { app.scamSenders.contains(stranger) })
        assertEquals(Level.SAFE, deliver(stranger, "Ok, thanks"))
    }

    @Test
    fun `sending a code to a stranger asks first`() {
        deliver("+910000000003", parcel)
        openApp()
        waitFor(parcel)
        compose.onNodeWithText(parcel).performClick()
        waitFor(text(R.string.why_flagged))
        compose.onNode(hasSetTextAction()).performTextInput("482913")
        compose.onNodeWithContentDescription(text(R.string.chat_send)).performClick()
        waitFor(text(R.string.guard_title_secret))
        picture("send_guard")
        compose.onNodeWithText(text(R.string.guard_dont_send)).performClick()
        compose.waitForIdle()
        assertFalse("482913" in inboxTexts())

        compose.onNodeWithContentDescription(text(R.string.chat_send)).performClick()
        waitFor(text(R.string.guard_send_anyway))
        compose.onNodeWithText(text(R.string.guard_send_anyway)).performClick()
        compose.waitUntil(10_000) { "482913" in inboxTexts() }
    }

    @Test
    fun `the operator's own reminders are trusted, fake Jio messages are not`() {
        val expired = "Your plan has expired. Outgoing calls and data services on your Jio number will be " +
            "stopped. Recharge immediately: https://www.jio.com/recharge"
        assertEquals(Level.SAFE, deliver("JA-JIOINF-S", expired))
        assertEquals(
            Level.SAFE,
            deliver("JX-JIOMRT-P", "Mega sale on JioMart! Up to 80% off today. Shop now https://www.jiomart.com/sale"),
        )
        assertEquals(
            Level.SAFE,
            deliver("AD-AIRTEL-S", "Your Airtel pack expires tomorrow. Recharge now with Rs 299. https://www.airtel.in/recharge"),
        )
        // The same worry from an ordinary number is a scam.
        val fake = "Dear Customer, your Jio SIM KYC is pending. Your SIM will be blocked within 24 hours. " +
            "Call customer care 9876543210 immediately"
        assertEquals(Level.SCAM, deliver(stranger, fake))
        // And a fake link still counts, even from the operator's sender ID.
        assertEquals(Level.SCAM, deliver("JX-JIOSVC-S", "Your Jio SIM will be blocked today. Update KYC at http://jio-kyc.top/update"))
    }

    @Test
    fun `a link shows where it goes, then can be copied or opened`() {
        val link = "https://www.jio.com/dl/my_usage"
        val body = "Recharge successful. View details at $link"
        deliver("JT-JIOPAY-S", body)
        openApp()
        waitFor(body)
        compose.onNodeWithText(body).performClick()
        // A sender ID cannot get replies, so this text shows that the chat is open.
        waitFor(text(R.string.chat_no_reply))
        fun tapLink() {
            // On the first word: a long press on the link itself is the link's own.
            compose.onNodeWithText(body).performTouchInput { longClick(topLeft + Offset(20f, 20f)) }
            waitFor(text(R.string.links_in_message))
            compose.onNodeWithText(link).performClick()
            waitFor(text(R.string.link_official))
        }
        tapLink()
        compose.onNodeWithText("jio.com").assertExists()
        picture("link_dialog")
        compose.onNodeWithText(text(R.string.link_copy)).performClick()
        compose.waitForIdle()
        val clipboard = app.getSystemService(ClipboardManager::class.java)
        assertEquals(link, clipboard.primaryClip!!.getItemAt(0).text.toString())
        // Nothing opens until the user taps Open.
        assertEquals(null, shadowOf(app).nextStartedActivity)

        tapLink()
        compose.onNodeWithText(text(R.string.link_open)).performClick()
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals(link, opened.dataString)
    }

    @Test
    fun `a scam's link warns before opening`() {
        deliver(stranger, scam)
        openApp()
        waitFor(text(R.string.inbox_empty))
        compose.onNodeWithContentDescription(text(R.string.quarantine_title), useUnmergedTree = true)
            .performClick()
        waitFor(text(R.string.restore))
        compose.onNodeWithText(scam).performTouchInput {
            // The link is the last word of the message.
            click(Offset(left + 40f, bottom - 10f))
        }
        waitFor(text(R.string.link_danger))
        compose.onNodeWithText("sbi-kyc-update.xyz").assertExists()
        compose.onNodeWithText(text(R.string.link_open_anyway)).assertExists()
        picture("link_danger")
    }

    @Test
    fun `translate asks first, then hands the text to Google Translate`() {
        deliver(stranger, tamilScam)
        openApp()
        waitFor(text(R.string.inbox_empty))
        compose.onNodeWithContentDescription(text(R.string.quarantine_title), useUnmergedTree = true)
            .performClick()
        waitFor(text(R.string.translate))
        compose.onNodeWithText(text(R.string.translate)).performClick()
        waitFor(text(R.string.translate_title))
        picture("translate")
        // Nothing leaves the app before the user agrees.
        assertEquals(null, shadowOf(app).nextStartedActivity)
        compose.onAllNodesWithText(text(R.string.translate)).onLast().performClick()
        val sent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_SEND, sent.action)
        assertEquals("com.google.android.apps.translate", sent.`package`)
        assertEquals(tamilScam, sent.getStringExtra(Intent.EXTRA_TEXT))
    }

    @Test
    fun `a risky quick reply from a notification is held back`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        deliver("+910000000004", "Hi, which code did you get?")
        val threadId = background { app.repository.threadIdFor("+910000000004") }
        fun reply(text: String) {
            val intent = Intent(app, NotificationActionReceiver::class.java)
                .setAction(NotificationActionReceiver.REPLY)
                .putExtra(NotificationActionReceiver.EXTRA_THREAD, threadId)
                .putExtra(NotificationActionReceiver.EXTRA_ADDRESS, "+910000000004")
                .putExtra(NotificationActionReceiver.EXTRA_SIM, -1)
            RemoteInput.addResultsToIntent(
                arrayOf(RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY).build()),
                intent,
                Bundle().apply { putCharSequence(NotificationActionReceiver.KEY_REPLY, text) },
            )
            app.sendBroadcast(intent)
            shadowOf(Looper.getMainLooper()).idle()
        }
        val manager = app.getSystemService(NotificationManager::class.java)
        fun titles() = manager.activeNotifications.map { it.notification.extras.getString("android.title") }

        reply("482913")
        compose.waitUntil(10_000) { text(R.string.notify_held_title) in titles() }
        assertFalse("482913" in inboxTexts())

        reply("On my way")
        compose.waitUntil(10_000) { "On my way" in inboxTexts() }
    }

    @Test
    @Config(fontScale = 2f)
    fun `screens still work with very large text`() {
        deliver("+910000000003", parcel)
        deliver(stranger, scam)
        openApp()
        waitFor(parcel)
        picture("large_inbox")
        compose.onNodeWithText(parcel).performClick()
        waitFor(text(R.string.why_flagged))
        picture("large_chat")
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription(text(R.string.quarantine_title), useUnmergedTree = true)
            .performClick()
        waitFor(text(R.string.restore))
        picture("large_quarantine")
    }

    @Test
    fun `a message is recovered after the app was stopped`() {
        val copies = PendingMessages(File(app.filesDir, "pending"))
        copies.add(stranger, scam, 1L, -1)
        copies.add("AX-DEMOBK-T", otp, 2L, -1)
        background { app.incoming.recover(app.incoming.unfinished()) }
        assertEquals(listOf(scam), quarantined().map { it.body })
        assertEquals(listOf(otp), inboxTexts())
        assertEquals(emptyList<File>(), app.incoming.unfinished())
    }

    @Test
    fun `old scams are deleted after the chosen number of days`() {
        deliver(stranger, scam)
        val day = 24 * 60 * 60 * 1000L
        val sample = quarantined().single()
        listOf(7L, 31L).forEach {
            val old = sample.copy(id = 0, receivedAt = System.currentTimeMillis() - it * day)
            background { app.quarantine.add(old) }
        }
        assertEquals(1, background { app.quarantine.deleteExpired() })
        background { app.quarantine.setKeepDays(6) }
        assertEquals(1, quarantined().size)
    }

    @Test
    fun `inbox, warning, quarantine and restore work on screen`() {
        deliver("AX-DEMOBK-T", otp)
        deliver("+910000000003", parcel)
        deliver(stranger, scam)
        openApp()
        waitFor(parcel)
        compose.onNodeWithText(text(R.string.suspicious_title)).assertExists()
        assertTrue(compose.onAllNodesWithText(scam).fetchSemanticsNodes().isEmpty())
        picture("inbox")

        compose.onNodeWithText(parcel).performClick()
        waitFor(text(R.string.why_flagged))
        picture("warning")
        compose.onNodeWithText(text(R.string.why_flagged)).performClick()
        waitFor(text(R.string.reason_model))
        compose.onNode(hasText("seconds", substring = true)).assertExists()
        picture("why")
        compose.onNodeWithText(text(R.string.mark_safe)).performScrollTo().performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text(R.string.why_flagged)).fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription(text(R.string.back)).performClick()

        compose.waitForIdle()
        compose.onNodeWithContentDescription(text(R.string.quarantine_title), useUnmergedTree = true)
            .performClick()
        waitFor(scam)
        picture("quarantine")
        compose.onNodeWithText(text(R.string.restore)).performClick()
        compose.onAllNodesWithText(text(R.string.restore)).onLast().performClick()
        compose.waitUntil(10_000) { scam in inboxTexts() }
        assertEquals(0, quarantined().size)
    }

    @Test
    fun `shared text is checked and never stored`() {
        share(tamilScam)
        waitFor(text(R.string.check_scam))
        compose.onNodeWithText(text(R.string.reason_model)).assertExists()
        picture("check_scam")
        assertEquals(0, quarantined().size)
        assertEquals(0, inboxTexts().size)

        // Changing the text must remove the old answer.
        compose.onNodeWithText(text(R.string.check_clear)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.check_scam)).assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("Hi, are we still meeting for lunch today?")
        compose.onNodeWithText(text(R.string.check_button)).performClick()
        waitFor(text(R.string.check_safe))
        picture("check_safe")
    }

    @Test
    fun `checking text works when MobiSmish is not the SMS app`() {
        shadowOf(app).denyPermissions(Manifest.permission.READ_SMS)
        openApp()
        waitFor(text(R.string.setup_title))
        picture("setup")
        scenario?.close()
        share(scam)
        waitFor(text(R.string.check_scam))
    }

    @Test
    fun `the language can be changed in settings`() {
        openApp()
        waitFor(text(R.string.inbox_empty))
        compose.onNodeWithContentDescription(text(R.string.more)).performClick()
        compose.onNodeWithText(text(R.string.settings_title)).performClick()
        waitFor(text(R.string.language_title))
        picture("settings")
        compose.onNodeWithText(text(R.string.language_title)).performClick()
        picture("languages")
        compose.onNodeWithText("தமிழ்").performClick()
        compose.onNodeWithText(text(R.string.save)).performClick()
        waitFor("அமைப்புகள்")
        picture("settings_tamil")

        // Notifications use the chosen language too.
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        deliver(stranger, scam)
        val manager = app.getSystemService(NotificationManager::class.java)
        val title = manager.activeNotifications.map { it.notification.extras.getString("android.title") }
        assertTrue("$title", title.any { it?.contains("மோசடிச் செய்தி") == true })
    }

    @Test
    fun `every language has every screen`() {
        deliver("+910000000003", parcel)
        for (code in listOf("hi", "te")) {
            app.getSharedPreferences("settings", 0).edit().putString("language", code).commit()
            val words = AppLanguage.wrap(app)
            openApp()
            waitFor(words.getString(R.string.suspicious_title))
            picture("inbox_$code")
            scenario?.close()
            share(scam)
            waitFor(words.getString(R.string.check_scam))
            compose.onNode(hasText(words.getString(R.string.reason_lookalike_link))).assertExists()
            picture("check_$code")
            scenario?.close()
        }
    }

    /** The messages in docs/DEMO_SCRIPT.md, so the script never promises a wrong result. */
    @Test
    fun `the demo script messages land where the script says`() {
        val sender1 = "+910000000011"
        val sender2 = "+910000000012"
        val results = listOf(
            deliver(sender1, "Hi, are we still meeting for lunch today?"),
            deliver(sender1, "Your parcel could not be delivered. Reply with a convenient time."),
            deliver(
                sender1,
                "Dear SBI user, your YONO account will be blocked today. Update your PAN card: " +
                    "http://sbi-kyc-update.test/login",
            ),
            deliver(sender1, "Hi, did you get my message?"),
            deliver(
                sender2,
                "உங்கள் வங்கி கணக்கு இன்று முடக்கப்படும். உடனே KYC புதுப்பிக்கவும் http://kyc-update.test/ta",
            ),
        )
        assertEquals(listOf(Level.SAFE, Level.SUSPICIOUS, Level.SCAM, Level.SCAM, Level.SCAM), results)
        // Checked one by one, as if each were the first scam from a new sender.
        val others = listOf(
            "प्रिय ग्राहक, आपका बैंक खाता आज बंद हो जाएगा। तुरंत केवाईसी अपडेट करें http://kyc-update.test/hi",
            "Ungal bank account block aagidum, udane KYC update pannunga http://kyc-update.test/tg",
        ).mapIndexed { i, body -> deliver("+91000000002$i", body) }
        assertEquals(listOf(Level.SCAM, Level.SCAM), others)
        val whatsapp = background {
            app.detector.checkText("Part time job available, earn 3000 per day from your phone. Contact on Telegram")
        }
        println("WhatsApp job message: ${whatsapp.verdict.level}")
        assertTrue(whatsapp.verdict.level != Level.SAFE)
    }
}
