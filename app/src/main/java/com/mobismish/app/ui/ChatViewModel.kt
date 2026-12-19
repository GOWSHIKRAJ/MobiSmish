package com.mobismish.app.ui

import android.app.Application
import android.content.ContentUris
import android.provider.Telephony
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.mobismish.app.mobiSmish
import com.mobismish.app.sms.Addresses
import com.mobismish.app.sms.Message
import com.mobismish.app.sms.Sim
import com.mobismish.app.sms.SmsSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(application: Application, saved: SavedStateHandle) :
    AndroidViewModel(application) {
    private val app = application.mobiSmish
    private val repository = app.repository

    val address: String = saved.get<String>("address").orEmpty()
    val initialText: String = saved.get<String>("body").orEmpty()
    val canReply = Addresses.canReplyTo(address)

    val threadId = MutableStateFlow<Long?>(null)
    val name = MutableStateFlow(address)

    /** False until the contacts have been checked, so the send guard errs on the safe side. */
    val isContact = MutableStateFlow(false)

    /** True if a message from this sender was quarantined as a scam. */
    val scamSender: StateFlow<Boolean> = app.scamSenders.observe(address)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Empty unless the phone has two SIMs to choose between. */
    val sims = MutableStateFlow<List<Sim>>(emptyList())
    val selectedSim = MutableStateFlow<Int?>(null)

    /** Newest first; null until loaded. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<Message>?> = threadId.filterNotNull()
        .flatMapLatest { repository.messages(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val known = saved.get<Long>("thread") ?: Routes.NO_THREAD
            threadId.value =
                if (known != Routes.NO_THREAD) known else repository.threadIdFor(address)
            name.value = app.contacts.nameFor(address)
            isContact.value = app.contacts.isContact(address)
            val active = app.simCards.active()
            if (active.size > 1) {
                sims.value = active
                val lastUsed = messages.filterNotNull().first().firstOrNull()?.subscriptionId
                selectedSim.compareAndSet(null, app.simCards.choose(lastUsed))
            }
        }
    }

    fun nextSim() {
        val ids = sims.value.map { it.subscriptionId }
        if (ids.isNotEmpty()) {
            selectedSim.value = ids[(ids.indexOf(selectedSim.value) + 1) % ids.size]
        }
    }

    fun send(text: String) {
        val number = Addresses.cleanNumber(address) ?: return
        val sim = selectedSim.value
        app.appScope.launch {
            SmsSender.send(app, number, text, sim ?: app.simCards.choose(null))
        }
    }

    fun retry(message: Message) {
        val uri = ContentUris.withAppendedId(Telephony.Sms.CONTENT_URI, message.id)
        app.appScope.launch { SmsSender.retry(app, uri) }
    }

    fun delete(message: Message) {
        app.appScope.launch { repository.deleteMessage(message.id) }
    }

    fun markSafe(message: Message) {
        app.appScope.launch { repository.removeWarning(message.id) }
    }

    fun deleteConversation() {
        val id = threadId.value ?: return
        app.appScope.launch { repository.deleteThread(id) }
    }

    fun onVisible(id: Long) {
        app.notifier.visibleThreadId = id
        app.appScope.launch {
            repository.markThreadRead(id)
            app.notifier.cancel(id)
        }
    }

    fun onHidden(id: Long) {
        if (app.notifier.visibleThreadId == id) app.notifier.visibleThreadId = null
    }
}
