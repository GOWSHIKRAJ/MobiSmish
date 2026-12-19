package com.mobismish.app.sms

import com.mobismish.app.detect.Reason

enum class MessageState { RECEIVED, SENDING, SENT, FAILED }

data class Message(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val state: MessageState,
    val read: Boolean,
    val subscriptionId: Int,
    /** Why this message was marked suspicious; empty when it was not. */
    val warning: List<Reason> = emptyList(),
    /** How long checking it took on the phone, for a suspicious message; otherwise 0. */
    val checkMillis: Long = 0,
) {
    val incoming: Boolean get() = state == MessageState.RECEIVED
}

data class Conversation(
    val threadId: Long,
    val address: String,
    /** Contact name, or the address when the sender is not in contacts. */
    val name: String,
    val snippet: String,
    val date: Long,
    val lastIsOutgoing: Boolean,
    val unreadCount: Int,
    /** True while the conversation contains a message marked suspicious. */
    val suspicious: Boolean,
)
