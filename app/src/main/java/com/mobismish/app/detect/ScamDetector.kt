package com.mobismish.app.detect

import android.util.Log
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** The answer for a shared or pasted text. [modelUsed] is false if only the rules could check it. */
class TextCheck(val verdict: Verdict, val modelUsed: Boolean)

/** Runs both detection layers on a message and combines their answers. */
class ScamDetector(private val model: ScamModel) {
    private val modelThread = Executors.newSingleThreadScheduledExecutor()
    private var unloading: ScheduledFuture<*>? = null

    fun check(sender: String, body: String, senderIsContact: Boolean): Verdict {
        val rules = RuleEngine.check(sender, body, senderIsContact)
        // The operator's own recharge and plan reminders ("your plan expired, service will stop")
        // read like SIM-block scams to the AI. Its sender ID cannot be faked, so when the rules
        // find nothing wrong, the AI is not asked. This also saves loading the model.
        if (rules.level == Level.SAFE && RuleEngine.isOperatorSender(sender)) return rules
        val score = modelScore(body, SMS_TIME_LIMIT_SECONDS) ?: return rules
        val known = senderIsContact || RuleEngine.isRegisteredSender(sender)
        val stranger = !senderIsContact && RuleEngine.isPersonalNumber(sender)
        return combine(rules, score, known, senderIsContact, model.settings, stranger)
    }

    /** For text from other apps, where the sender is not known and the user is waiting. */
    fun checkText(text: String): TextCheck {
        val rules = RuleEngine.check(sender = "", text)
        val score = modelScore(text, TEXT_TIME_LIMIT_SECONDS)
            ?: return TextCheck(rules, modelUsed = false)
        // The sender of shared text is unknown, so it is judged like a stranger's message.
        val verdict = combine(rules, score, false, false, model.settings, senderIsStranger = true)
        return TextCheck(verdict, modelUsed = true)
    }

    /** Null if the model cannot run or is too slow. The rules still protect the user then. */
    private fun modelScore(body: String, limitSeconds: Long): Float? {
        if (body.isBlank()) return null
        return try {
            modelThread.submit<Float> { score(body) }.get(limitSeconds, TimeUnit.SECONDS)
        } catch (e: ExecutionException) {
            Log.e(TAG, "The model failed; using the rules only", e)
            null
        } catch (e: TimeoutException) {
            Log.w(TAG, "The model was too slow; using the rules only", e)
            null
        }
    }

    /** Runs on [modelThread]. The model uses about 200 MB, so it is not kept longer than needed. */
    private fun score(body: String): Float {
        unloading?.cancel(false)
        try {
            return model.score(body)
        } finally {
            unloading = modelThread.schedule(model::unload, KEEP_LOADED_SECONDS, TimeUnit.SECONDS)
        }
    }

    companion object {
        private const val TAG = "ScamDetector"

        /** Android may stop the app when handling a new SMS takes more than about 10 seconds. */
        private const val SMS_TIME_LIMIT_SECONDS = 6L
        private const val TEXT_TIME_LIMIT_SECONDS = 30L
        private const val KEEP_LOADED_SECONDS = 60L

        /**
         * A message is hidden in quarantine only when the layers do not contradict each other:
         *
         * - rules say scam: hidden, unless the model thinks it is genuine; then only a warning
         * - rules say suspicious and the model agrees: hidden
         * - only the model objects: a warning. For contacts and registered sender IDs, whose honest
         *   messages often look like scams, the model must be very sure.
         * - only the model objects, it is very sure, and the sender is a personal number that is not
         *   a contact: hidden. Indian banks and companies must send from registered sender IDs, so
         *   their messages are never hidden this way. On the validation set this moved 55% of
         *   scams to quarantine instead of 15%, and hid 1 more honest message out of 700.
         * - contacts are never hidden
         */
        fun combine(
            rules: Verdict,
            score: Float,
            senderIsKnown: Boolean,
            senderIsContact: Boolean,
            settings: ModelSettings,
            senderIsStranger: Boolean = false,
        ): Verdict {
            val modelObjects =
                score >= if (senderIsKnown) settings.scamFrom else settings.suspiciousFrom
            val level = when (rules.level) {
                Level.SCAM -> if (score >= settings.likelyScamFrom) Level.SCAM else Level.SUSPICIOUS
                Level.SUSPICIOUS ->
                    if (modelObjects && !senderIsContact) Level.SCAM else Level.SUSPICIOUS
                Level.SAFE -> when {
                    senderIsStranger && score >= settings.scamFrom -> Level.SCAM
                    modelObjects -> Level.SUSPICIOUS
                    else -> Level.SAFE
                }
            }
            if (level == Level.SAFE) return Verdict.SAFE
            val reasons =
                if (modelObjects) rules.reasons + Reason(Signal.AI_MODEL, "") else rules.reasons
            return Verdict(level, rules.score, reasons)
        }
    }
}
