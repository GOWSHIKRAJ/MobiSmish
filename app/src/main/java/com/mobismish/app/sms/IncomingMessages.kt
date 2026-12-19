package com.mobismish.app.sms

import android.util.Log
import com.mobismish.app.MobiSmishApp
import com.mobismish.app.data.MessageWarning
import com.mobismish.app.data.QuarantinedMessage
import com.mobismish.app.detect.Level
import com.mobismish.app.detect.Reason
import com.mobismish.app.detect.RuleEngine
import com.mobismish.app.detect.Signal
import com.mobismish.app.detect.Verdict
import java.io.File

private const val TAG = "IncomingMessages"

/**
 * Checks a new message, then puts it in the inbox or in quarantine. If any part of the checking
 * fails, the message still goes to the inbox: losing a real message is worse than missing a scam.
 */
class IncomingMessages(private val app: MobiSmishApp) {

    private val pending = PendingMessages(File(app.filesDir, "pending"))

    /** Time of each step of a message, for the log. One per thread, as messages can overlap. */
    private val steps = ThreadLocal.withInitial { StringBuilder() }

    private fun millisSince(start: Long) = (System.nanoTime() - start) / 1_000_000

    /** Returns null if the message could not be stored; its private copy is then kept. */
    fun handle(address: String, body: String, sentAt: Long, subscriptionId: Int): Level? {
        val started = System.nanoTime()
        val copy = pending.add(address, body, sentAt, subscriptionId)
        val level = deliver(address, body, sentAt, subscriptionId, copy, useModel = true)
        // Only the times are logged, never the sender or the text.
        Log.i(TAG, "Handled in ${millisSince(started)} ms (${steps.get()})")
        return level
    }

    /** Copies left behind by an earlier run of the app. Call before new messages are handled. */
    fun unfinished(): List<File> = pending.files()

    /** Uses the rules only, in case the model is what stopped the app. */
    fun recover(files: List<File>) {
        if (files.isEmpty() || !DefaultSmsApp.isReady(app)) return
        files.mapNotNull(pending::read).sortedBy { it.sentAt }.forEach {
            val level =
                deliver(it.address, it.body, it.sentAt, it.subscriptionId, it.file, useModel = false)
            Log.i(TAG, "Recovered an unfinished message: $level")
        }
    }

    private fun deliver(
        address: String, body: String, sentAt: Long, subscriptionId: Int,
        copy: File?, useModel: Boolean,
    ): Level? {
        val started = System.nanoTime()
        steps.get().clear()
        var isContact = false
        val verdict = try {
            isContact = app.contacts.isContact(address)
            steps.get().append("contacts ${millisSince(started)}")
            val checked = if (useModel) {
                app.detector.check(address, body, isContact)
            } else {
                RuleEngine.check(address, body, isContact)
            }
            if (!isContact && app.scamSenders.contains(address)) knownScammer(checked, address) else checked
        } catch (e: RuntimeException) {
            Log.e(TAG, "Checking failed; treating the message as unchecked", e)
            Verdict.SAFE
        }
        val checkMillis = millisSince(started)
        steps.get().append(", check $checkMillis")
        val saving = System.nanoTime()
        if (verdict.level == Level.SCAM &&
            quarantine(address, body, sentAt, subscriptionId, verdict, checkMillis)
        ) {
            copy?.delete()
            // Only remembered when the rules saw scam signs too: the AI alone can be wrong, and a
            // remembered sender's later messages are all hidden.
            if (!isContact && verdict.reasons.any { it.signal != Signal.AI_MODEL }) remember(address)
            app.notifier.showQuarantined(app.quarantine.unseen())
            return Level.SCAM
        }

        val message = app.repository.saveIncoming(address, body, sentAt, subscriptionId)
            ?.let(app.repository::message)
        if (message == null) {
            Log.e(TAG, "Incoming message could not be stored")
            return null
        }
        // Deleted before the notification, which can be slow, so it is never delivered twice.
        copy?.delete()
        steps.get().append(", save ${millisSince(saving)}")
        val notifying = System.nanoTime()
        val flagged = verdict.level != Level.SAFE
        if (flagged) {
            try {
                app.database.warnings().put(
                    MessageWarning(
                        message.id, message.threadId, message.date,
                        verdict.score, Verdict.encode(verdict.reasons), checkMillis,
                    ),
                )
            } catch (e: RuntimeException) {
                Log.e(TAG, "Could not store the warning", e)
            }
        }
        app.notifier.showMessage(message, suspicious = flagged)
        steps.get().append(", notify ${millisSince(notifying)}")
        return verdict.level
    }

    /** A sender that scammed before is not trusted again, whatever this message says. */
    private fun knownScammer(verdict: Verdict, address: String) = Verdict(
        Level.SCAM,
        verdict.score + Signal.KNOWN_SCAM_SENDER.points,
        listOf(Reason(Signal.KNOWN_SCAM_SENDER, address)) + verdict.reasons,
    )

    private fun remember(address: String) = try {
        app.scamSenders.remember(address)
    } catch (e: RuntimeException) {
        Log.e(TAG, "Could not remember the scam sender", e)
    }

    private fun quarantine(
        address: String, body: String, sentAt: Long, subscriptionId: Int, verdict: Verdict,
        checkMillis: Long,
    ): Boolean = try {
        app.quarantine.add(
            QuarantinedMessage(
                address = address,
                body = body,
                receivedAt = System.currentTimeMillis(),
                sentAt = sentAt,
                subscriptionId = subscriptionId,
                score = verdict.score,
                reasons = Verdict.encode(verdict.reasons),
                checkMillis = checkMillis,
            ),
        )
        true
    } catch (e: RuntimeException) {
        Log.e(TAG, "Quarantine failed; delivering to the inbox with a warning", e)
        false
    }
}
