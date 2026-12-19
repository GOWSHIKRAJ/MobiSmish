package com.mobismish.app

import android.app.Application
import android.content.Context
import com.mobismish.app.data.AppDatabase
import com.mobismish.app.data.Quarantine
import com.mobismish.app.data.QuarantineCleanupJob
import com.mobismish.app.data.ScamSenders
import com.mobismish.app.detect.ScamDetector
import com.mobismish.app.detect.ScamModel
import com.mobismish.app.notify.MessageNotifier
import com.mobismish.app.sms.ContactLookup
import com.mobismish.app.sms.IncomingMessages
import com.mobismish.app.sms.SimCards
import com.mobismish.app.sms.SmsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Holds the few objects that live as long as the app process. */
class MobiSmishApp : Application() {
    /** For work that must finish even if the screen that started it is closed. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.open(this) }
    val contacts by lazy { ContactLookup(this) }
    val simCards by lazy { SimCards(this) }
    val repository by lazy { SmsRepository(this, contacts, database.warnings()) }
    val scamSenders by lazy { ScamSenders(database.scamSenders()) }
    val quarantine by lazy { Quarantine(this, database.quarantine(), repository, scamSenders) }
    private val model = lazy { ScamModel(this) }
    val detector by lazy { ScamDetector(model.value) }
    val incoming by lazy { IncomingMessages(this) }
    val notifier by lazy { MessageNotifier(this) }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        QuarantineCleanupJob.schedule(this)
        // Also clean up now, because some phones stop background jobs to save battery.
        appScope.launch { quarantine.deleteExpired() }
        val unfinished = incoming.unfinished()
        appScope.launch { incoming.recover(unfinished) }
    }

    /** Frees the model's memory when the app is not on screen and the phone asks for it. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Not at TRIM_MEMORY_BACKGROUND: some phones send it after every message, and then each new
        // message waits 2-3 seconds for the model to load again. The model also unloads itself
        // after a minute without messages.
        if (level >= TRIM_MEMORY_MODERATE && model.isInitialized()) {
            appScope.launch { model.value.unload() }
        }
    }
}

val Context.mobiSmish: MobiSmishApp
    get() = applicationContext as MobiSmishApp
