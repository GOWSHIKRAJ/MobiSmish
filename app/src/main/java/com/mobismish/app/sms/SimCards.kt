package com.mobismish.app.sms

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager

data class Sim(val subscriptionId: Int, val slot: Int)

class SimCards(private val context: Context) {
    @SuppressLint("MissingPermission") // checked on the first line
    fun active(): List<Sim> {
        if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) return emptyList()
        return context.getSystemService(SubscriptionManager::class.java)
            .activeSubscriptionInfoList.orEmpty()
            .map { Sim(it.subscriptionId, it.simSlotIndex + 1) }
            .sortedBy { it.slot }
    }

    /**
     * Picks the SIM to send from: the one this conversation last used, then the phone's default,
     * then the first SIM (the phone has no default when it is set to "ask every time").
     */
    fun choose(lastUsed: Int?): Int {
        val ids = active().map { it.subscriptionId }
        val default = SubscriptionManager.getDefaultSmsSubscriptionId()
        return when {
            lastUsed != null && lastUsed in ids -> lastUsed
            default in ids || ids.isEmpty() -> default
            else -> ids.first()
        }
    }

    fun smsManager(subscriptionId: Int): SmsManager {
        val valid = subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(SmsManager::class.java)
            if (valid) manager.createForSubscriptionId(subscriptionId) else manager
        } else {
            @Suppress("DEPRECATION")
            if (valid) SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            else SmsManager.getDefault()
        }
    }
}
