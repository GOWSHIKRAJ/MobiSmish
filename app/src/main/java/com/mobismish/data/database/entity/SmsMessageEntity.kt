package com.mobismish.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sms_messages")
data class SmsMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    @ColumnInfo(name = "sender")
    val sender: String,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    @ColumnInfo(name = "date_received")
    val dateReceived: Long,

    @ColumnInfo(name = "classification")
    val classification: String, // "safe" or "suspicious"

    @ColumnInfo(name = "risk_score")
    val riskScore: Float = 0.0f,

    @ColumnInfo(name = "detection_reason")
    val detectionReason: String = "",

    @ColumnInfo(name = "is_restored")
    val isRestored: Boolean = false,

    @ColumnInfo(name = "is_from_quarantine")
    val isFromQuarantine: Boolean = false
)