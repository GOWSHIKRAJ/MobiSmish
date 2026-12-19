package com.mobismish.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony.Sms
import android.util.Log
import com.mobismish.app.data.QuarantinedMessage
import com.mobismish.app.detect.RuleEngine
import com.mobismish.app.detect.Verdict
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Pretends that an SMS has arrived, for testing and for the project demo. Debug builds only.
 *
 *   adb shell am broadcast -n com.mobismish.app/.DemoMessageReceiver --es sample scam_hi
 *   adb shell am broadcast -n com.mobismish.app/.DemoMessageReceiver --es sample check
 *   adb shell am broadcast -n com.mobismish.app/.DemoMessageReceiver --es sample clear
 *
 * "expiry" adds scams dated 31 and 7 days ago, runs the clean-up and logs what is left.
 * "check" only logs the verdict for every sample. "clear" removes the demo messages again.
 */
class DemoMessageReceiver : BroadcastReceiver() {
    private class Sample(val from: String, val body: String)

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.mobiSmish
        val name = intent.getStringExtra("sample").orEmpty()
        Log.i(TAG, "received $name")
        val pending = goAsync()
        app.appScope.launch {
            try {
                when (name) {
                    "check" -> samples.forEach { (key, sample) ->
                        val verdict = app.detector.check(sample.from, sample.body, false)
                        Log.i(TAG, "$key ${verdict.level} ${verdict.score} " +
                            verdict.reasons.joinToString { it.signal.name })
                    }

                    "expiry" -> testExpiry(app)
                    "clear" -> clear(app)
                    else -> {
                        val sample = samples[name] ?: error("Use one of ${samples.keys}")
                        val level = app.incoming.handle(
                            sample.from, sample.body, System.currentTimeMillis(), -1,
                        )
                        Log.i(TAG, "$name delivered as $level")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Demo failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun testExpiry(app: MobiSmishApp) {
        val sample = samples.getValue("scam_en")
        val verdict = RuleEngine.check(sample.from, sample.body)
        for (days in listOf(31L, 7L)) {
            val time = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days)
            app.quarantine.add(
                QuarantinedMessage(
                    address = sample.from, body = sample.body, receivedAt = time, sentAt = time,
                    subscriptionId = -1, score = verdict.score, reasons = Verdict.encode(verdict.reasons),
                ),
            )
        }
        val deleted = app.quarantine.deleteExpired()
        val ages = app.quarantine.messages.first()
            .map { TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - it.receivedAt) }
        Log.i(TAG, "Keep ${app.quarantine.keepDays.value} days: deleted $deleted, ages left $ages")
    }

    /** Matches both the demo sender and the exact text, so no real message can be deleted. */
    private suspend fun clear(app: MobiSmishApp) {
        samples.values.forEach { sample ->
            app.contentResolver.delete(
                Sms.CONTENT_URI, "${Sms.ADDRESS} = ? AND ${Sms.BODY} = ?",
                arrayOf(sample.from, sample.body),
            )
        }
        app.quarantine.messages.first()
            .filter { row -> samples.values.any { it.from == row.address && it.body == row.body } }
            .forEach(app.quarantine::delete)
        // So the next demo starts fresh: the demo numbers are no longer remembered as scammers.
        samples.values.map { it.from }.distinct().forEach { app.scamSenders.forget(it) }
        Log.i(TAG, "Demo messages removed")
    }

    private companion object {
        const val TAG = "MobiSmishDemo"

        // Numbers starting with 0000 cannot belong to a real person.
        const val STRANGER = "+910000000001"

        val samples = mapOf(
            "scam_en" to Sample(
                STRANGER,
                "Dear SBI user, your YONO account will be blocked today. Update your PAN card: " +
                    "http://sbi-kyc-update.xyz/login",
            ),
            "scam_hi" to Sample(
                STRANGER, "प्रिय ग्राहक, आपका बैंक खाता आज बंद हो जाएगा। तुरंत केवाईसी अपडेट करें bit.ly/abc12",
            ),
            "scam_ta" to Sample(
                STRANGER, "உங்கள் வங்கி கணக்கு இன்று முடக்கப்படும். உடனே KYC புதுப்பிக்கவும் bit.ly/abc12",
            ),
            "scam_te" to Sample(
                STRANGER, "మీ బ్యాంక్ ఖాతా ఈరోజు బ్లాక్ అవుతుంది. వెంటనే KYC అప్‌డేట్ చేయండి bit.ly/abc12",
            ),
            "scam_romanized" to Sample(
                STRANGER, "Ungal bank account block aagidum, udane KYC update pannunga bit.ly/abc12",
            ),
            "scam_job" to Sample(
                "+910000000002", "Part time job available, earn 3000 per day from your phone",
            ),
            "suspicious" to Sample(
                "+910000000003", "Your parcel could not be delivered. Reply with a convenient time.",
            ),
            "suspicious_2" to Sample(
                "+910000000003", "Get a personal loan up to 5 lakh. Visit our branch for details.",
            ),
            "safe_otp" to Sample(
                "AX-DEMOBK-T", "123456 is your OTP for a payment of Rs 999. Do not share OTP with anyone.",
            ),
            "safe_ta" to Sample("AX-DEMOBK-T", "உங்கள் OTP 123456. இதை யாருடனும் பகிர வேண்டாம்."),
        )
    }
}
