package com.mobismish.data.database.dao

import com.mobismish.data.database.entity.SmsMessageEntity
import com.mobismish.data.repository.SmsMessageRepository
import java.util.List
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface SmsMessageDao {
    suspend fun insert(message: SmsMessageEntity)
    suspend fun insertAll(messages: List<SmsMessageEntity>)
    suspend fun delete(message: SmsMessageEntity)
    suspend fun deleteAll()
    suspend fun update(message: SmsMessageEntity)

    suspend fun findById(id: Int): SmsMessageEntity?

    fun getAll(): Flow<List<SmsMessageEntity>>
    fun getUnread(): Flow<List<SmsMessageEntity>>
    fun getByClassification(classification: String): Flow<List<SmsMessageEntity>>
    fun getRecent(limit: Int): Flow<List<SmsMessageEntity>>
}