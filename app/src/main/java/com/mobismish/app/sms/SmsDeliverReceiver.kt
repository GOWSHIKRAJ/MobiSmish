package com.mobismish.app.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telephony.SubscriptionManager
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.launch

/**
 * Every incoming SMS arrives here while MobiSmish is the default SMS app. The default app is
 * responsible for storing the message; if it does not, the message is lost.
 */
class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        // A long SMS arrives as several parts in one broadcast.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)?.filterNotNull().orEmpty()
        if (parts.isEmpty()) return

        val address = parts.first().displayOriginatingAddress.orEmpty().ifBlank { "Unknown" }
        val body = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        val sentAt = parts.first().timestampMillis
        val subscriptionId = intent.getIntExtra(
            SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
            intent.getIntExtra("subscription", SubscriptionManager.INVALID_SUBSCRIPTION_ID),
        )

        val pending = goAsync()
        val app = context.mobiSmish
        app.appScope.launch {
            try {
                app.incoming.handle(address, body, sentAt, subscriptionId)
            } finally {
                pending.finish()
            }
        }
    }
}

/** MMS is out of scope, but the user should still know that one arrived. */
class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) {
            context.mobiSmish.notifier.showMmsNotSupported()
        }
    }
}
