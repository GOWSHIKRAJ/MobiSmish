package com.mobismish.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import com.mobismish.app.AppLanguage
import com.mobismish.app.MainActivity
import com.mobismish.app.R
import com.mobismish.app.mobiSmish
import com.mobismish.app.sms.Addresses
import com.mobismish.app.sms.Message

class MessageNotifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    /** Read each time, because the user can change the language while the app is running. */
    private val texts: Context get() = AppLanguage.wrap(context)

    /** The conversation on screen right now; it needs no notification. */
    @Volatile
    var visibleThreadId: Long? = null

    fun createChannels() {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    texts.getString(R.string.channel_messages),
                    NotificationManager.IMPORTANCE_HIGH,
                ),
                // Low importance: no sound, no vibration, no pop-up.
                NotificationChannel(
                    CHANNEL_QUARANTINE,
                    texts.getString(R.string.channel_quarantine),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            ),
        )
    }

    private val allowed: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked through `allowed`
    fun showMessage(message: Message, suspicious: Boolean) {
        if (!allowed || message.threadId == visibleThreadId) return
        val threadId = message.threadId
        val app = context.mobiSmish
        val sender = Person.Builder()
            .setName(app.contacts.nameFor(message.address))
            .setKey(message.address)
            .build()
        val me = Person.Builder().setName(texts.getString(R.string.notify_me)).build()
        val style = NotificationCompat.MessagingStyle(me)
        app.repository.unread(threadId, limit = 6).ifEmpty { listOf(message) }
            .forEach { style.addMessage(notificationText(it), it.date, sender) }

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.brand))
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openThread(threadId, message.address))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(texts.getString(R.string.notify_hidden))
                    .build(),
            )
            .addAction(
                0, texts.getString(R.string.notify_mark_read),
                action(NotificationActionReceiver.MARK_READ, message, PendingIntent.FLAG_IMMUTABLE),
            )
        if (suspicious) {
            // No quick reply: opening the chat shows the warning first.
            notification.setSubText(texts.getString(R.string.suspicious_title))
        } else if (Addresses.canReplyTo(message.address)) {
            notification.addAction(replyAction(message))
        }
        manager.notify(TAG_THREAD, threadId.toInt(), notification.build())
    }

    private fun notificationText(message: Message): String =
        if (message.warning.isEmpty()) message.body
        else texts.getString(R.string.notify_suspicious, message.body)

    /** One silent notification for the whole quarantine. It never shows the scam text itself. */
    @SuppressLint("MissingPermission") // checked through `allowed`
    fun showQuarantined(count: Int) {
        if (!allowed) return
        manager.notify(
            TAG_QUARANTINE, 0,
            NotificationCompat.Builder(context, CHANNEL_QUARANTINE)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.brand))
                .setContentTitle(
                    texts.resources.getQuantityString(R.plurals.notify_quarantine, count, count),
                )
                .setContentText(texts.getString(R.string.notify_quarantine_body))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, 0, MainActivity.quarantineIntent(context),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
                .build(),
        )
    }

    fun cancelQuarantined() = manager.cancel(TAG_QUARANTINE, 0)

    @SuppressLint("MissingPermission") // checked through `allowed`
    fun showMmsNotSupported() {
        if (!allowed) return
        val text = texts.getString(R.string.notify_mms_body)
        manager.notify(
            TAG_MMS, 0,
            NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.brand))
                .setContentTitle(texts.getString(R.string.notify_mms_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .build(),
        )
    }

    /**
     * A quick reply that looked like a code or a payment to a stranger. Notification replies
     * cannot ask first, so it was not sent; tapping this opens the chat with the text filled in,
     * where the send guard asks.
     */
    @SuppressLint("MissingPermission") // checked through `allowed`
    fun showReplyHeld(threadId: Long, address: String, reply: String) {
        if (!allowed) return
        val text = texts.getString(R.string.notify_held_body)
        manager.notify(
            TAG_THREAD, threadId.toInt(),
            NotificationCompat.Builder(context, CHANNEL_MESSAGES)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.brand))
                .setContentTitle(texts.getString(R.string.notify_held_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, threadId.toInt(),
                        MainActivity.threadIntent(context, threadId, address, reply),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    ),
                )
                .setAutoCancel(true)
                .build(),
        )
    }

    fun cancel(threadId: Long) = manager.cancel(TAG_THREAD, threadId.toInt())

    private fun openThread(threadId: Long, address: String): PendingIntent =
        PendingIntent.getActivity(
            context, threadId.toInt(),
            MainActivity.threadIntent(context, threadId, address),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun replyAction(message: Message): NotificationCompat.Action {
        val label = texts.getString(R.string.notify_reply)
        // Must be mutable so that the system can add the typed text.
        val mutable =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return NotificationCompat.Action.Builder(
            0, label, action(NotificationActionReceiver.REPLY, message, mutable),
        )
            .addRemoteInput(
                RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY).setLabel(label).build(),
            )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .build()
    }

    private fun action(name: String, message: Message, mutability: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, message.threadId.toInt(),
            Intent(context, NotificationActionReceiver::class.java)
                .setAction(name)
                .putExtra(NotificationActionReceiver.EXTRA_THREAD, message.threadId)
                .putExtra(NotificationActionReceiver.EXTRA_ADDRESS, message.address)
                .putExtra(NotificationActionReceiver.EXTRA_SIM, message.subscriptionId),
            mutability or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private companion object {
        const val CHANNEL_MESSAGES = "messages"
        const val CHANNEL_QUARANTINE = "quarantine"
        const val TAG_QUARANTINE = "quarantine"
        const val TAG_THREAD = "thread"
        const val TAG_MMS = "mms"
    }
}
