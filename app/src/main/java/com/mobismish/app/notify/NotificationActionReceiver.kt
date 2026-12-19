package com.mobismish.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.mobismish.app.detect.OutgoingGuard
import com.mobismish.app.mobiSmish
import com.mobismish.app.sms.SmsSender
import kotlinx.coroutines.launch

/** Handles "Reply" and "Mark as read" in a message notification. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getLongExtra(EXTRA_THREAD, -1)
        val address = intent.getStringExtra(EXTRA_ADDRESS) ?: return
        val sim = intent.getIntExtra(EXTRA_SIM, -1)
        val reply = if (intent.action == REPLY) {
            RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()
        } else null

        val app = context.mobiSmish
        val pending = goAsync()
        app.appScope.launch {
            try {
                val risky = !reply.isNullOrBlank() && OutgoingGuard.shouldWarn(
                    reply,
                    isContact = app.contacts.isContact(address),
                    isScamSender = app.scamSenders.contains(address),
                )
                app.repository.markThreadRead(threadId)
                when {
                    risky -> app.notifier.showReplyHeld(threadId, address, reply!!)
                    else -> {
                        if (!reply.isNullOrBlank()) {
                            SmsSender.send(app, address, reply, app.simCards.choose(sim))
                        }
                        app.notifier.cancel(threadId)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val REPLY = "com.mobismish.app.REPLY"
        const val MARK_READ = "com.mobismish.app.MARK_READ"
        const val KEY_REPLY = "reply"
        const val EXTRA_THREAD = "thread"
        const val EXTRA_ADDRESS = "address"
        const val EXTRA_SIM = "sim"
    }
}
