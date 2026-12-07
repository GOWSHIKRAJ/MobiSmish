package com.mobismish.service.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.SmsMessage
import android.util.Log
import androidx.annotation.Nullable

class DefaultSmsService : Service() {

    override fun onCreate() {
        super.onCreate()
        Log.d("DefaultSmsService", "Default SMS service created")
    }

    @Nullable
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "android.telephony.action.DEFAULT_SMS_CHANGED") {
            // Handle default SMS app change
            val isDefault = intent.getBooleanExtra("android.telephony.extra.IS_DEFAULT", false)
            Log.d("DefaultSmsService", "Default SMS app changed: $isDefault")
        }
        return START_STICKY
    }

    /** Handle incoming SMS when app is default SMS app */
    fun handleIncomingSms(smsMessage: SmsMessage) {
        // Process through our classification engine
        val serviceIntent = Intent(this, SmsIntentService::class.java)
        serviceIntent.putExtra("sms_message", smsMessage)
        startService(serviceIntent)
    }

    /** Handle outgoing SMS (for completeness) */
    fun handleOutgoingSms(smsMessage: SmsMessage) {
        Log.d("DefaultSmsService", "Outgoing SMS to: ${smsMessage.destinationAddress}")
    }
}