package com.mobismish.app.sms

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony.Sms
import android.provider.Telephony.Threads
import com.mobismish.app.data.MessageWarning
import com.mobismish.app.data.WarningDao
import com.mobismish.app.detect.Verdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Reads and writes the phone's own SMS database (the Telephony provider). Messages are kept there
 * rather than in a private copy, so nothing is lost if the user switches to another SMS app.
 */
class SmsRepository(
    private val context: Context,
    private val contacts: ContactLookup,
    private val warnings: WarningDao,
) {
    private val resolver = context.contentResolver

    fun conversations(): Flow<List<Conversation>> = onEveryChange(::loadConversations)

    /** Newest first. */
    fun messages(threadId: Long): Flow<List<Message>> = onEveryChange { warned ->
        query("${Sms.THREAD_ID} = ? AND ${Sms.TYPE} != ${Sms.MESSAGE_TYPE_DRAFT}", threadId)
            .map { it.withWarning(warned[it.id]) }
    }

    /** Oldest first, for the notification. */
    fun unread(threadId: Long, limit: Int): List<Message> =
        query(
            "${Sms.THREAD_ID} = ? AND ${Sms.READ} = 0 AND ${Sms.TYPE} = ${Sms.MESSAGE_TYPE_INBOX}",
            threadId,
        ).take(limit).reversed().let { messages ->
            val warned = warnings.inThread(threadId).associateBy { it.messageId }
            messages.map { it.withWarning(warned[it.id]) }
        }

    fun message(uri: Uri): Message? =
        resolver.query(uri, MESSAGE_COLUMNS, null, null, null)
            ?.use { if (it.moveToFirst()) it.toMessage() else null }

    fun threadIdFor(address: String): Long = Threads.getOrCreateThreadId(context, address)

    fun saveIncoming(
        address: String,
        body: String,
        sentAt: Long,
        subscriptionId: Int,
        receivedAt: Long = System.currentTimeMillis(),
        read: Boolean = false,
    ): Uri? =
        resolver.insert(Sms.Inbox.CONTENT_URI, ContentValues().apply {
            put(Sms.THREAD_ID, threadIdFor(address))
            put(Sms.ADDRESS, address)
            put(Sms.BODY, body)
            put(Sms.DATE, receivedAt)
            put(Sms.DATE_SENT, sentAt)
            put(Sms.READ, if (read) 1 else 0)
            put(Sms.SEEN, if (read) 1 else 0)
            put(Sms.SUBSCRIPTION_ID, subscriptionId)
        })

    fun saveOutgoing(address: String, body: String, subscriptionId: Int): Uri? =
        resolver.insert(Sms.CONTENT_URI, ContentValues().apply {
            put(Sms.THREAD_ID, threadIdFor(address))
            put(Sms.ADDRESS, address)
            put(Sms.BODY, body)
            put(Sms.DATE, System.currentTimeMillis())
            put(Sms.TYPE, Sms.MESSAGE_TYPE_OUTBOX)
            put(Sms.READ, 1)
            put(Sms.SEEN, 1)
            put(Sms.SUBSCRIPTION_ID, subscriptionId)
        })

    fun markSending(uri: Uri) = setType(uri, Sms.MESSAGE_TYPE_OUTBOX)

    fun markFailed(uri: Uri) = setType(uri, Sms.MESSAGE_TYPE_FAILED)

    /** Only moves messages still being sent, so one failed part keeps a long SMS as failed. */
    fun markSent(uri: Uri) =
        setType(uri, Sms.MESSAGE_TYPE_SENT, "${Sms.TYPE} = ${Sms.MESSAGE_TYPE_OUTBOX}")

    private fun setType(uri: Uri, type: Int, where: String? = null) {
        resolver.update(uri, ContentValues().apply { put(Sms.TYPE, type) }, where, null)
    }

    fun markThreadRead(threadId: Long) {
        resolver.update(
            Sms.CONTENT_URI,
            ContentValues().apply {
                put(Sms.READ, 1)
                put(Sms.SEEN, 1)
            },
            "${Sms.THREAD_ID} = ? AND (${Sms.READ} = 0 OR ${Sms.SEEN} = 0)",
            arrayOf(threadId.toString()),
        )
    }

    fun deleteThread(threadId: Long) {
        resolver.delete(Sms.CONTENT_URI, "${Sms.THREAD_ID} = ?", arrayOf(threadId.toString()))
        warnings.deleteThread(threadId)
    }

    /** The user says a suspicious message is fine. */
    fun removeWarning(messageId: Long) = warnings.delete(messageId)

    fun deleteMessage(id: Long) {
        resolver.delete(ContentUris.withAppendedId(Sms.CONTENT_URI, id), null, null)
        warnings.delete(id)
    }

    private fun loadConversations(warned: Map<Long, MessageWarning>): List<Conversation> {
        val suspiciousThreads = mutableSetOf<Long>()
        val threads = LinkedHashMap<Long, Conversation>()
        resolver.query(
            Sms.CONTENT_URI,
            arrayOf(Sms.THREAD_ID, Sms.ADDRESS, Sms.BODY, Sms.DATE, Sms.TYPE, Sms.READ, Sms._ID),
            "${Sms.TYPE} != ${Sms.MESSAGE_TYPE_DRAFT}",
            null,
            "${Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val threadId = c.getLong(0)
                val incoming = c.getInt(4) == Sms.MESSAGE_TYPE_INBOX
                val unread = if (incoming && c.getInt(5) == 0) 1 else 0
                if (warned[c.getLong(6)]?.messageDate == c.getLong(3)) suspiciousThreads += threadId
                val known = threads[threadId]
                if (known == null) {
                    // Rows are newest first, so the first one seen is the latest message.
                    val address = c.getString(1).orEmpty()
                    threads[threadId] = Conversation(
                        threadId = threadId,
                        address = address,
                        name = contacts.nameFor(address),
                        snippet = c.getString(2).orEmpty(),
                        date = c.getLong(3),
                        lastIsOutgoing = !incoming,
                        unreadCount = unread,
                        suspicious = false,
                    )
                } else if (unread == 1) {
                    threads[threadId] = known.copy(unreadCount = known.unreadCount + 1)
                }
            }
        }
        return threads.values.map { it.copy(suspicious = it.threadId in suspiciousThreads) }
    }

    private fun query(where: String, threadId: Long): List<Message> {
        val result = mutableListOf<Message>()
        resolver.query(
            Sms.CONTENT_URI, MESSAGE_COLUMNS, where, arrayOf(threadId.toString()),
            "${Sms.DATE} DESC, ${Sms._ID} DESC",
        )?.use { while (it.moveToNext()) result += it.toMessage() }
        return result
    }

    private fun Cursor.toMessage() = Message(
        id = getLong(0),
        threadId = getLong(1),
        address = getString(2).orEmpty(),
        body = getString(3).orEmpty(),
        date = getLong(4),
        state = when (getInt(5)) {
            Sms.MESSAGE_TYPE_INBOX -> MessageState.RECEIVED
            Sms.MESSAGE_TYPE_OUTBOX, Sms.MESSAGE_TYPE_QUEUED -> MessageState.SENDING
            Sms.MESSAGE_TYPE_FAILED -> MessageState.FAILED
            else -> MessageState.SENT
        },
        read = getInt(6) == 1,
        subscriptionId = if (isNull(7)) -1 else getInt(7),
    )

    private fun Message.withWarning(warning: MessageWarning?): Message =
        if (warning?.messageDate == date) copy(warning = Verdict.decode(warning.reasons), checkMillis = warning.checkMillis) else this

    /** Runs [load] now and again each time the SMS database or the warnings change. */
    private fun <T> onEveryChange(load: (Map<Long, MessageWarning>) -> T): Flow<T> =
        combine(smsChanges(), warnings.observeAll()) { _, all -> all.associateBy { it.messageId } }
            .conflate().map { load(it) }.flowOn(Dispatchers.IO)

    private fun smsChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        resolver.registerContentObserver(Sms.CONTENT_URI, true, observer)
        trySend(Unit)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.conflate()

    private companion object {
        val MESSAGE_COLUMNS = arrayOf(
            Sms._ID, Sms.THREAD_ID, Sms.ADDRESS, Sms.BODY, Sms.DATE, Sms.TYPE, Sms.READ,
            Sms.SUBSCRIPTION_ID,
        )
    }
}
