package com.mobismish.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** A scam message. It is kept only here, so it never reaches the phone's shared SMS storage. */
@Entity(tableName = "quarantine")
data class QuarantinedMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String,
    val body: String,
    val receivedAt: Long,
    val sentAt: Long,
    val subscriptionId: Int,
    val score: Int,
    /** See Verdict.encode. */
    val reasons: String,
    val seen: Boolean = false,
    /** How long the check took on the phone; 0 for messages from version 1.0. */
    @ColumnInfo(defaultValue = "0") val checkMillis: Long = 0,
)

/** The warning attached to a suspicious message that is in the normal inbox. */
@Entity(tableName = "warnings")
data class MessageWarning(
    @PrimaryKey val messageId: Long,
    val threadId: Long,
    /** Android can reuse the ID of a deleted SMS; the date shows that it is still the same one. */
    val messageDate: Long,
    val score: Int,
    val reasons: String,
    @ColumnInfo(defaultValue = "0") val checkMillis: Long = 0,
)

/** A sender that sent a scam. Its later messages go straight to quarantine. */
@Entity(tableName = "scam_senders")
data class ScamSender(
    /** See ScamSenders.key. */
    @PrimaryKey val sender: String,
    val addedAt: Long,
)

@Dao
interface QuarantineDao {
    @Query("SELECT * FROM quarantine ORDER BY receivedAt DESC")
    fun observeAll(): Flow<List<QuarantinedMessage>>

    @Query("SELECT COUNT(*) FROM quarantine WHERE seen = 0")
    fun observeUnseenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM quarantine WHERE seen = 0")
    fun unseenCount(): Int

    @Insert
    fun add(message: QuarantinedMessage): Long

    @Query("UPDATE quarantine SET seen = 1 WHERE seen = 0")
    fun markAllSeen()

    @Query("DELETE FROM quarantine WHERE id = :id")
    fun delete(id: Long)

    @Query("DELETE FROM quarantine WHERE receivedAt < :time")
    fun deleteReceivedBefore(time: Long): Int
}

@Dao
interface WarningDao {
    @Query("SELECT * FROM warnings")
    fun observeAll(): Flow<List<MessageWarning>>

    @Query("SELECT * FROM warnings WHERE threadId = :threadId")
    fun inThread(threadId: Long): List<MessageWarning>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun put(warning: MessageWarning)

    @Query("DELETE FROM warnings WHERE messageId = :messageId")
    fun delete(messageId: Long)

    @Query("DELETE FROM warnings WHERE threadId = :threadId")
    fun deleteThread(threadId: Long)
}

@Dao
interface ScamSenderDao {
    @Query("SELECT EXISTS(SELECT 1 FROM scam_senders WHERE sender = :sender)")
    fun contains(sender: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM scam_senders WHERE sender = :sender)")
    fun observe(sender: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun add(sender: ScamSender)

    @Query("DELETE FROM scam_senders WHERE sender = :sender")
    fun delete(sender: String)
}

@Database(
    entities = [QuarantinedMessage::class, MessageWarning::class, ScamSender::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun quarantine(): QuarantineDao
    abstract fun warnings(): WarningDao
    abstract fun scamSenders(): ScamSenderDao

    companion object {
        /** Version 1.1: check times and remembered scam senders. Keeps every stored message. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE quarantine ADD COLUMN checkMillis INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "ALTER TABLE warnings ADD COLUMN checkMillis INTEGER NOT NULL DEFAULT 0",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `scam_senders` " +
                        "(`sender` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`sender`))",
                )
            }
        }

        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "mobismish.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
