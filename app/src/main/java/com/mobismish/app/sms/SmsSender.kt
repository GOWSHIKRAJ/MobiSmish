package com.mobismish.app.sms

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.launch

private const val TAG = "SmsSender"

/** Saves the message, then hands it to the radio. Call from a background thread. */
object SmsSender {
    fun send(context: Context, address: String, body: String, subscriptionId: Int) {
        val uri = context.mobiSmish.repository.saveOutgoing(address, body, subscriptionId)
        if (uri == null) {
            Log.e(TAG, "Could not save the outgoing message, so it was not sent")
            return
        }
        transmit(context, uri, address, body, subscriptionId)
    }

    fun retry(context: Context, uri: Uri) {
        val repository = context.mobiSmish.repository
        val message = repository.message(uri) ?: return
        if (message.state != MessageState.FAILED) return
        repository.markSending(uri)
        val sim = context.mobiSmish.simCards.choose(message.subscriptionId)
        transmit(context, uri, message.address, message.body, sim)
    }

    private fun transmit(context: Context, uri: Uri, address: String, body: String, sim: Int) {
        try {
            val manager = context.mobiSmish.simCards.smsManager(sim)
            val parts = manager.divideMessage(body)
            val sentIntents = List(parts.size) { part ->
                PendingIntent.getBroadcast(
                    context, part,
                    Intent(context, SmsSentReceiver::class.java).setData(uri),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            }
            manager.sendMultipartTextMessage(address, null, parts, ArrayList(sentIntents), null)
        } catch (e: RuntimeException) {
            // For example no SIM, SMS blocked by policy, or an invalid number.
            Log.e(TAG, "Sending failed", e)
            context.mobiSmish.repository.markFailed(uri)
        }
    }
}

/** Called by the system once per message part with the result of sending it. */
class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val uri = intent.data ?: return
        val sent = resultCode == Activity.RESULT_OK
        if (!sent) Log.w(TAG, "A message part was not sent, result code $resultCode")
        val pending = goAsync()
        context.mobiSmish.appScope.launch {
            try {
                val repository = context.mobiSmish.repository
                if (sent) repository.markSent(uri) else repository.markFailed(uri)
            } finally {
                pending.finish()
            }
        }
    }
}
