package com.mobismish.app.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.launch

/** Sends the quick reply a user picks when declining a phone call. */
class HeadlessSmsSendService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val number = intent?.dataString?.let { Addresses.parseSmsLink(it).number }
            ?.let(Addresses::cleanNumber)
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT)
        if (number == null || text.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val app = mobiSmish
        app.appScope.launch {
            try {
                SmsSender.send(app, number, text, app.simCards.choose(null))
            } finally {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }
}
