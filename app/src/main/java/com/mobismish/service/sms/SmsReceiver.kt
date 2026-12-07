package com.mobismish.service.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.telephony.SmsMessage
import android.util.Log
import com.mobismish.service.sms.SmsIntentService

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "android.provider.Telephony.SMS_RECEIVED") {
            return
        }

        val bundle: Bundle? = intent.extras
        if (bundle == null) return

        val pdus = bundle.get("pdus") as Array<out Any?>?
        if (pdus == null || pdus.isEmpty()) return

        // Extract SMS messages
        val messages = mutableListOf<SmsMessage>()
        val format = bundle.getString("format")

        for (pdu in pdus) {
            val smsMessage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && format != null) {
                SmsMessage.createFromPdu(pdu as ByteArray, format)
            } else {
                SmsMessage.createFromPdu(pdu as ByteArray)
            }
            messages.add(smsMessage)
        }

        // Process the SMS
        val serviceIntent = Intent(context, SmsIntentService::class.java)
        serviceIntent.putExtra("sms_messages", messages.toTypedArray())
        context.startService(serviceIntent)

        // For Android 12+, also use JobIntentService or WorkManager if needed
        Log.d("SmsReceiver", "Received ${messages.size} SMS message(s)")
    }
}