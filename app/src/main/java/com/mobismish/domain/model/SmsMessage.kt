package com.mobismish.domain.model

data class SmsMessage(
    val id: Int,
    val sender: String,
    val content: String,
    val timestamp: Long,
    val dateReceived: Long,
    var classification: String, // "safe" or "suspicious"
    val riskScore: Float,
    val detectionReason: String,
    var isRestored: Boolean,
    var isFromQuarantine: Boolean
)