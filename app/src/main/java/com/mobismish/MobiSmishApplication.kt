package com.mobismish

import android.app.Application
import com.mobismish.data.database.AppDatabase

class MobiSmishApplication : Application() {
    companion object {
        lateinit var database: AppDatabase
            private set
    }

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(applicationContext)
    }
}