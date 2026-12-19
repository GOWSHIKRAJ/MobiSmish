package com.mobismish.app.data

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import androidx.core.content.edit
import com.mobismish.app.mobiSmish
import com.mobismish.app.sms.SmsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** Scam messages, kept away from the inbox until they are restored, deleted or too old. */
class Quarantine(
    context: Context,
    private val dao: QuarantineDao,
    private val sms: SmsRepository,
    private val scamSenders: ScamSenders,
) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val days = MutableStateFlow(preferences.getInt(KEY_DAYS, DEFAULT_DAYS))

    val keepDays: StateFlow<Int> = days
    val unseenCount: Flow<Int> = dao.observeUnseenCount()

    /** Leaves out expired messages even if the phone has delayed the daily clean-up. */
    val messages: Flow<List<QuarantinedMessage>> =
        combine(dao.observeAll(), days) { all, _ -> all.filter { it.receivedAt >= cutoff() } }

    fun add(message: QuarantinedMessage) = dao.add(message)

    fun unseen(): Int = dao.unseenCount()

    fun markAllSeen() = dao.markAllSeen()

    fun delete(message: QuarantinedMessage) = dao.delete(message.id)

    /** Moves a message to the normal inbox. Returns false, and keeps it here, if that fails. */
    fun restore(message: QuarantinedMessage): Boolean {
        val uri = sms.saveIncoming(
            message.address, message.body, message.sentAt, message.subscriptionId,
            receivedAt = message.receivedAt, read = true,
        )
        val saved = uri?.let(sms::message)?.body == message.body
        if (saved) {
            dao.delete(message.id)
            // The user says this sender is not a scammer.
            scamSenders.forget(message.address)
        }
        return saved
    }

    fun setKeepDays(value: Int) {
        preferences.edit { putInt(KEY_DAYS, value) }
        days.value = value
        deleteExpired()
    }

    fun deleteExpired(): Int = dao.deleteReceivedBefore(cutoff())

    private fun cutoff() = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days.value.toLong())

    companion object {
        const val DEFAULT_DAYS = 30
        const val SHORT_DAYS = 6
        private const val KEY_DAYS = "quarantine_days"
    }
}

/**
 * Deletes expired messages once a day. Android's own JobScheduler is used because WorkManager would
 * add a network permission to an app that is meant to be visibly offline.
 */
class QuarantineCleanupJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        mobiSmish.appScope.launch {
            try {
                mobiSmish.quarantine.deleteExpired()
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val JOB_ID = 1

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(JOB_ID) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(context, QuarantineCleanupJob::class.java))
                    .setPeriodic(TimeUnit.DAYS.toMillis(1))
                    .build(),
            )
        }
    }
}
