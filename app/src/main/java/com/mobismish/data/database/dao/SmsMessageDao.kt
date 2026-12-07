package com.mobismish.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mobismish.data.database.entity.SmsMessageEntity
import java.util.List
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsMessageDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: SmsMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<SmsMessageEntity>)

    @Delete
    suspend fun delete(message: SmsMessageEntity)

    @Query("DELETE FROM sms_messages")
    suspend fun deleteAll()

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun update(message: SmsMessageEntity)

    @Query("SELECT * FROM sms_messages WHERE id = :id")
    suspend fun findById(id: Int): SmsMessageEntity?

    @Query("SELECT * FROM sms_messages ORDER BY dateReceived DESC")
    fun getAll(): Flow<List<SmsMessageEntity>>

    @Query("SELECT * FROM sms_messages WHERE classification = 'safe' ORDER BY dateReceived DESC")
    fun getUnread(): Flow<List<SmsMessageEntity>>

    @Query("SELECT * FROM sms_messages WHERE classification = :classification ORDER BY dateReceived DESC")
    fun getByClassification(classification: String): Flow<List<SmsMessageEntity>>

    @Query("SELECT * FROM sms_messages ORDER BY dateReceived DESC LIMIT :limit")
    fun getRecent(limit: Int): Flow<List<SmsMessageEntity>>
}