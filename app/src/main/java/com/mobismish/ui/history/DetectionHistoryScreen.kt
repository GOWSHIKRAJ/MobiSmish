package com.mobismish.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.size
import androidx.compose.ui.unit.dp
import com.mobismish.data.repository.SmsMessageRepository
import com.mobismish.domain.model.SmsMessage
import com.mobismish.ui.theme.MobiSmishDarkTheme
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.latest

@Composable
fun DetectionHistoryScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val smsRepository = SmsMessageRepository(
        com.mobismish.data.database.AppDatabase
            .getInstance(androidx.lifecycle.LifecycleOwner)
            .smsMessageRepository()
    )

    var allMessages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Collect all messages
    LaunchedEffect(Unit) {
        flow {
            smsRepository.getAllMessages().collect { messageList ->
                allMessages = messageList
            }
        }.launchIn(scope = LocalContext)
        isLoading = false
    }

    MobiSmishDarkTheme {
        Scaffold(
            drawerContent = {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "MobiSmish",
                        style = MaterialTheme.typography.h6,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { /* Navigate to settings */ }
                    ) {
                        Text(text = "Settings")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onBack
                    ) {
                        Text(text = "Back to Dashboard")
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = { Text(text = "Detection History") },
                    navigationIcon = {
                        Button(onClick = onBack) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Filled.ArrowBack,
                                contentDescription = null
                            )
                        }
                    }
                )
            }
        ) { padding ->
            if (isLoading) {
                Spacer(modifier = Modifier.height(80.dp))
                CircularProgressIndicator()
            } else if (allMessages.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontal
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.FolderSearch,
                            "history",
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No detection history",
                            style = MaterialTheme.typography.body1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Messages will appear here as they are classified",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Text(
                    text = "Detection History (${allMessages.size})",
                    style = MaterialTheme.typography.h6,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )

                // Group messages by classification
                val safeMessages = allMessages.filter { it.classification == "safe" }
                val suspiciousMessages = allMessages.filter { it.classification == "suspicious" }

                // Safe messages section
                if (safeMessages.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        elevation = 2.dp,
                        colors = CardDefaults.colors(
                            defaultColor = MaterialTheme.colorScheme.surface,
                            overlayColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterIn
                        ) {
                            Text(
                                text = "Safe (${safeMessages.size})",
                                style = MaterialTheme.typography.body1,
                                color = MaterialTheme.colorScheme.primary,
                            )

                            OutlinedButton(
                                onClick = {},
                                modifier = Modifier.size(32.dp)
                            ) {
                                Text(text = "All")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        RememberClickableNumeratedItems(
                            items = safeMessages,
                            homeIndex = 0
                        ) { index, clickable ->
                            val msg = safeMessages[index]

                            MessageCard(
                                sender = msg.sender,
                                contentPreview = msg.content.length > 40
                                    ? msg.content.substring(0, 40) + "..."
                                    : msg.content,
                                timestamp = formatTimestamp(msg.dateReceived),
                                classification = msg.classification,
                                onViewDetails = {},
                            )
                        }
                    }
                }

                // Suspicious messages section
                if (suspiciousMessages.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        elevation = 2.dp,
                        colors = CardDefaults.colors(
                            defaultColor = MaterialTheme.colorScheme.surface,
                            overlayColor = Color(0xFFFFF0F0),
                            overlayColor2 = Color(0xFFFFCCCC)
                        )
    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterIn
                        ) {
                            Text(
                                text = "Suspicious (${suspiciousMessages.size})",
                                style = MaterialTheme.typography.body1,
                                color = MaterialTheme.colorScheme.error,
                            )

                            OutlinedButton(
                                onClick = {},
                                modifier = Modifier.size(32.dp)
                            ) {
                                Text(text = "All")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        RememberClickableNumeratedItems(
                            items = suspiciousMessages,
                            homeIndex = 0
                        ) { index, clickable ->
                            val msg = suspiciousMessages[index]

                            MessageCard(
                                sender = msg.sender,
                                contentPreview = msg.content.length > 40
                                    ? msg.content.substring(0, 40) + "..."
                                    : msg.content,
                                timestamp = formatTimestamp(msg.dateReceived),
                                classification = msg.classification,
                                onViewDetails = {},
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "No suspicious messages detected",
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}