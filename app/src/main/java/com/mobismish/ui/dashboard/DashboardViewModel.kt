package com.mobismish.ui.dashboard

import com.mobismish.data.repository.SmsMessageRepository
import com.mobismish.domain.model.SmsMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import androidx.lifecycle.viewmodel.compose.viewModel

class DashboardViewModel : ViewModel() {
    private val smsRepository = SmsMessageRepository(
        com.mobismish.data.database.AppDatabase
            .getInstance(androidx.lifecycle.LifecycleOwner)
            .smsMessageRepository()
    )

    val totalMessages: Flow<Int>
        get() = smsRepository.getAllMessages()
            .map { messages -> messages.size }

    val safeMessages: Flow<Int>
        get() = smsRepository.getByClassification("safe")
            .map { messages -> messages.size }

    val quarantinedMessages: Flow<Int>
        get() = smsRepository.getByClassification("suspicious")
            .map { messages -> messages.size }

    val recentActivity: Flow<List<SmsMessage>>
        get() = smsRepository.getRecentMessages(5)

    init {
        // ViewModel initialization - data will be observed via Compose
    }
}