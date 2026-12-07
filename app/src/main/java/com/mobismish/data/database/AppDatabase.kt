package com.mobismish.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mobismish.data.database.entity.SmsMessageEntity
import com.mobismish.data.repository.SmsMessageRepository

@Database(entities = [SmsMessageEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun smsMessageRepository(): SmsMessageRepository

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            if (INSTANCE == null) {
                synchronized(AppDatabase::class) {
                    if (INSTANCE == null) {
                        INSTANCE = Room.databaseBuilder(
                            context.applicationContext,
                            AppDatabase::class.java,
                            "mobismish_database"
                        ).build()
                    }
                }
            }
            return INSTANCE!!
        }
    }
}