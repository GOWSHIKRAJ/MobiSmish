package com.mobismish.data.repository

import com.mobismish.domain.model.SmsMessage
import kotlinx.coroutines.flow.Flow

interface SmsMessageRepository {
    suspend fun saveMessage(message: SmsMessage)
    suspend fun saveMessages(messages: List<SmsMessage>)
    fun getAllMessages(): Flow<List<SmsMessage>>
    fun getUnreadMessages(): Flow<List<SmsMessage>>
    fun getByClassification(classification: String): Flow<List<SmsMessage>>
    fun getRecentMessages(limit: Int): Flow<List<SmsMessage>>
    fun restoreMessage(message: SmsMessage)
    fun deleteMessage(message: SmsMessage)
    suspend fun getById(id: Int): SmsMessage?
}