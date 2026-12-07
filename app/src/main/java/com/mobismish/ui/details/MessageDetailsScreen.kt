package com.mobismish.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberClickable
import androidx.compose.material3.ActionButtonConfig
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.size
import androidx.compose.ui.unit.dp
import com.mobismish.data.repository.SmsMessageRepository
import com.mobismish.domain.model.SmsMessage
import com.mobismish.ui.theme.MobiSmishDarkTheme
import com.mobismish.ui.theme.MessageCard
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.latest

@Composable
fun MessageDetailsScreen(
    messageId: Int,
    onRestore: () -> Unit = {},
    onDelete: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val smsRepository = SmsMessageRepository(
        com.mobismish.data.database.AppDatabase
            .getInstance(androidx.lifecycle.LifecycleOwner)
            .smsMessageRepository()
    )

    var message by remember { mutableStateOf<SmsMessage?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    // Load message from repository
    LaunchedEffect(Unit) {
        flow {
            smsRepository.getById(messageId).collect { msg ->
                message = msg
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
                        Text(text = "Back")
                    }
                }
            },
            topBar = {
                TopAppBar(
                    title = { Text(text = "Message Details") },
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
            } else if (message != null) {
                Card(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(vertical = 16.dp),
                    elevation = 4.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.Start
                    ) {
                        // Sender and timestamp
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = message!!.sender,
                                style = MaterialTheme.typography.headline6,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = formatTimestamp(message.dateReceived),
                                style = MaterialTheme.typography.body2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Message content
                        Text(
                            text = "Content:",
                            style = MaterialTheme.typography.subtitle2,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.body1,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = Int.MAX_VALUE,
                            overflow = TextOverflow.Visible,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Classification info
                        Text(
                            text = "Classification: ${message.classification}",
                            style = MaterialTheme.typography.body2,
                            color = when (message.classification) {
                                "suspicious" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.primary
                            },
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Risk Score: ${message.riskScore}",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Detection Reason: ${message.detectionReason}",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Suspicious URLs identified
                        if (message.content.contains("http", ignoreCase = true)) {
                            Text(
                                text = "Suspicious URLs:",
                                style = MaterialTheme.typography.subtitle2,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            // Simple URL extraction
                            val urlPattern = """(https?|ftp)://[^\s/$.?#].[^\s]*"""
                            val urls = message.content.extractRegex(urlPattern)

                            if (urls.isNotEmpty()) {
                                urls.forEachIndexed { index, url ->
                                    Text(
                                        text = "$url",
                                        style = MaterialTheme.typography.body2,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Text(
                                    text = "No URLs detected",
                                    style = MaterialTheme.typography.body2,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Action buttons
                        if (message.classification == "suspicious") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onRestore,
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Text(
                                        text = "Restore to Safe Inbox",
                                        style = MaterialTheme.typography.body2,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }

                                OutlinedButton(
                                    onClick = onDelete,
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Text(
                                        text = "Delete Permanently",
                                        style = MaterialTheme.typography.body2,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Message not found",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
fun formatTimestamp(date: Long): String {
    val calendar = java.util.Calendar.getInstance()
    calendar.timeInMillis = date
    val now = System.currentTimeMillis()
    val diffMinutes = (now - date) / 60000

    return when {
        diffMinutes < 1 -> "Just now"
        diffMinutes < 60 -> "${diffMinutes} min ago"
        diffHours < 24 -> "${diffHours} hour ago"
        else -> "${calendar.get(java.util.Calendar.MONTH) + 1}/${calendar.get(java.util.Calendar.DAY_OF_MONTH)}/${calendar.get(java.util.Calendar.YEAR)}"
    }
}