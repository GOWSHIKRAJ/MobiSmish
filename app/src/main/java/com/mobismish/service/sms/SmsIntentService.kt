package com.mobismish.service.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.telephony.SmsMessage
import android.util.Log
import com.mobismish.data.repository.SmsMessageRepository
import com.mobismish.domain.model.SmsMessage
import com.mobismish.detection.preprocessing.SmsPreprocessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll

class SmsIntentService : Service() {

    private lateinit var smsRepository: SmsMessageRepository
    private val preprocessor = SmsPreprocessor()

    override fun onCreate() {
        super.onCreate()
        smsRepository = SmsMessageRepository(AppDatabase.getInstance(this).smsMessageRepository())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /** Process incoming SMS message */
    fun processIncomingSms(pdus: Array<out Any?>) {
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val messages = extractSmsMessages(pdus)
                for (message in messages) {
                    processSms(message)
                }
            } catch (e: Exception) {
                Log.e("SmsIntentService", "Error processing SMS", e)
            }
        }
        return START_STICKY
    }

    private fun extractSmsMessages(pdus: Array<out Any?>): List<SmsMessage> {
        val messages = mutableListOf<SmsMessage>()
        for (pdusElement in pdus) {
            if (pdusElement is SmsMessage) {
                messages.add(SmsMessage(
                    id = 0,
                    sender = pdusElement.originatingAddress,
                    content = pdusMessage.body,
                    timestamp = pdusMessage.timestamp,
                    dateReceived = System.currentTimeMillis(),
                    classification = "pending",
                    riskScore = 0.0f,
                    detectionReason = "",
                    isRestored = false,
                    isFromQuarantine = false
                ))
            }
        }
        return messages
    }

    private fun processSms(message: SmsMessage) {
        // Preprocess the message text
        val cleanedText = preprocessor.preprocess(message.content)
        val urls = preprocessor.extractUrls(message.content)

        // Calculate risk score
        val riskScore = SmsPreprocessor.calculateRiskScore(cleanedText, urls)

        // Determine classification
        val classification = if (riskScore >= 0.3f) {
            "suspicious"
        } else {
            "safe"
        }

        // Generate detection reasons
        val reasons = mutableListOf<String>()
        if (SmsPreprocessor.containsUrgency(cleanedText)) {
            reasons.add("urgent account-verification language")
        }
        if (SmsPreprocessor.containsKycLanguage(cleanedText)) {
            reasons.add("KYC/account verification impersonation")
        }
        if (SmsPreprocessor.containsSuspiciousUrl(cleanedText) || urls.isNotEmpty()) {
            reasons.add("contains external URL")
        }
        if (SmsPreprocessor.containsOtpManipulation(cleanedText)) {
            reasons.add("OTP verification request")
        }
        if (SmsPreprocessor.containsFakeReward(cleanedText)) {
            reasons.add("fake reward or prize notification")
        }

        val detectionReason = if (reasons.isEmpty()) {
            "classified as safe"
        } else {
            "Suspicious because: ${reasons.joinToString(", ")}"
        }

        // Update the message with classification
        val classifiedMessage = message.apply {
            this.classification = classification
            this.riskScore = riskScore
            this.detectionReason = detectionReason
        }

        // Save to database
        smsRepository.saveMessage(classifiedMessage)

        // Route based on classification
        routeMessage(classifiedMessage)
    }

    private fun routeMessage(message: SmsMessage) {
        when (message.classification) {
            "suspicious" -> {
                // Move to quarantine
                message.isFromQuarantine = true
                smsRepository.saveMessage(message)
                // TODO: Notify quarantine UI
            }
            "safe" -> {
                // Keep in safe inbox
                message.isRestored = false
                smsRepository.saveMessage(message)
                // TODO: Notify safe inbox UI
            }
        }
    }
}