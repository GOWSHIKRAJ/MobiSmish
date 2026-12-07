package com.mobismish

import android.app.Application
import com.mobismish.data.database.AppDatabase

class MobiSmishApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize Room database
        AppDatabase = AppDatabase.getInstance(applicationContext)
    }
}