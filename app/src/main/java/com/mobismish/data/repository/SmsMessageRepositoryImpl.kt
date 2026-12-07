package com.mobismish.data.repository

import com.mobismish.data.database.AppDatabase
import com.mobismish.data.database.dao.SmsMessageDao
import com.mobismish.data.database.entity.SmsMessageEntity
import com.mobismish.domain.model.SmsMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SmsMessageRepositoryImpl(
    private val dao: SmsMessageDao
) : SmsMessageRepository {

    override suspend fun saveMessage(message: SmsMessage) {
        val entity = SmsMessageEntity(
            id = 0,
            sender = message.sender,
            content = message.content,
            timestamp = message.timestamp,
            dateReceived = message.dateReceived,
            classification = message.classification,
            riskScore = message.riskScore,
            detectionReason = message.detectionReason,
            isRestored = message.isRestored,
            isFromQuarantine = message.isFromQuarantine
        )
        dao.insert(entity)
    }

    override suspend fun saveMessages(messages: List<SmsMessage>) {
        val entities = messages.map { SmsMessageEntity(
            id = 0,
            sender = it.sender,
            content = it.content,
            timestamp = it.timestamp,
            dateReceived = it.dateReceived,
            classification = it.classification,
            riskScore = it.riskScore,
            detectionReason = it.detectionReason,
            isRestored = it.isRestored,
            isFromQuarantine = it.isFromQuarantine
        )}
        dao.insertAll(entities)
    }

    override fun getAllMessages(): Flow<List<SmsMessage>> {
        return dao.getAll().map { entities ->
            entities.map { entity ->
                SmsMessage(
                    id = entity.id,
                    sender = entity.sender,
                    content = entity.content,
                    timestamp = entity.timestamp,
                    dateReceived = entity.dateReceived,
                    classification = entity.classification,
                    riskScore = entity.riskScore,
                    detectionReason = entity.detectionReason,
                    isRestored = entity.isRestored,
                    isFromQuarantine = entity.isFromQuarantine
                )
            }
        }
    }

    override fun getUnreadMessages(): Flow<List<SmsMessage>> {
        return dao.getUnread().map { entities ->
            entities.map { entity ->
                SmsMessage(
                    id = entity.id,
                    sender = entity.sender,
                    content = entity.content,
                    timestamp = entity.timestamp,
                    dateReceived = entity.dateReceived,
                    classification = entity.classification,
                    riskScore = entity.riskScore,
                    detectionReason = entity.detectionReason,
                    isRestored = entity.isRestored,
                    isFromQuarantine = entity.isFromQuarantine
                )
            }
        }
    }

    override fun getByClassification(classification: String): Flow<List<SmsMessage>> {
        return dao.getByClassification(classification).map { entities ->
            entities.map { entity ->
                SmsMessage(
                    id = entity.id,
                    sender = entity.sender,
                    content = entity.content,
                    timestamp = entity.timestamp,
                    dateReceived = entity.dateReceived,
                    classification = entity.classification,
                    riskScore = entity.riskScore,
                    detectionReason = entity.detectionReason,
                    isRestored = entity.isRestored,
                    isFromQuarantine = entity.isFromQuarantine
                )
            }
        }
    }

    override fun getRecentMessages(limit: Int): Flow<List<SmsMessage>> {
        return dao.getRecent(limit).map { entities ->
            entities.map { entity ->
                SmsMessage(
                    id = entity.id,
                    sender = entity.sender,
                    content = entity.content,
                    timestamp = entity.timestamp,
                    dateReceived = entity.dateReceived,
                    classification = entity.classification,
                    riskScore = entity.riskScore,
                    detectionReason = entity.detectionReason,
                    isRestored = entity.isRestored,
                    isFromQuarantine = entity.isFromQuarantine
                )
            }
        }
    }

    override fun restoreMessage(message: SmsMessage) {
        dao.update(SmsMessageEntity(
            id = message.id,
            sender = message.sender,
            content = message.content,
            timestamp = message.timestamp,
            dateReceived = message.dateReceived,
            classification = "safe",
            riskScore = 0.0f,
            detectionReason = "",
            isRestored = true,
            isFromQuarantine = false
        ))
    }

    override fun deleteMessage(message: SmsMessage) {
        dao.delete(SmsMessageEntity(id = message.id))
    }

    override suspend fun getById(id: Int): SmsMessage? {
        val entity = dao.findById(id)
        return entity?.let {
            SmsMessage(
                id = it.id,
                sender = it.sender,
                content = it.content,
                timestamp = it.timestamp,
                dateReceived = it.dateReceived,
                classification = it.classification,
                riskScore = it.riskScore,
                detectionReason = it.detectionReason,
                isRestored = it.isRestored,
                isFromQuarantine = it.isFromQuarantine
            )
        }
    }
}