package com.mobismish.ui.quarantine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberClickableNumeratedItems
import androidx.compose.material3.ActionButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3 OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.mobismish.data.repository.SmsMessageRepository
import com.mobismish.domain.model.SmsMessage
import com.mobismish.ui.theme.MessageCard
import com.mobismish.ui.theme.MobiSmishDarkTheme
import com.mobismish.ui.theme.PrimaryButton
import com.mobismish.ui.theme.SecondaryButton
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.latest

@Composable
fun QuarantineScreen(
    onMessageRestore: (SmsMessage) -> Unit = {},
    onMessageDelete: (SmsMessage) -> Unit = {},
    onMessageDetails: (SmsMessage) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val smsRepository = SmsMessageRepository(
        com.mobismish.data.database.AppDatabase
            .getInstance(androidx.lifecycle.LifecycleOwner)
            .smsMessageRepository()
    )

    var messages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Collect quarantined messages
    LaunchedEffect(Unit) {
        flow {
            smsRepository.getByClassification("suspicious").collect { messageList ->
                messages = messageList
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
                    Text(
                        text = "Quarantine - ${messages.size} messages",
                        style = MaterialTheme.typography.body1,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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
            bottomBar = {
                BottomAppBar(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterIn
                    ) {
                        BottomNavItem(
                            icon = "📥",
                            title = "Inbox",
                            isSelected = false,
                            onClick = {}
                        )
                        BottomNavItem(
                            icon = "⚠️",
                            title = "Quarantine",
                            isSelected = true,
                            onClick = {}
                        )
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                arrangement = Arrangement.Start,
                verticalArrangement = Arrangement.Start
            ) {
                if (isLoading) {
                    Spacer(modifier = Modifier.height(120.dp))
                    CircularProgressIndicator()
                } else if (messages.isEmpty()) {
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
                                imageVector = androidx.compose.material.icons.FolderLocked,
                                "sms",
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No quarantined messages",
                                style = MaterialTheme.typography.body1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Suspicious messages are moved here for your safety",
                                style = MaterialTheme.typography.body2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Quarantine (${messages.size})",
                        style = MaterialTheme.typography.h6,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )

                    // Message list with action buttons
                    rememberClickableNumeratedItems(
                        items = messages,
                        homeIndex = 0
                    ) { index, clickable ->
                        val message = messages[index]

                        MessageCard(
                            sender = message.sender,
                            contentPreview = message.content.length > 60
                                ? message.content.substring(0, 60) + "..."
                                : message.content,
                            timestamp = formatTimestamp(message.dateReceived),
                            classification = message.classification,
                            onViewDetails = {
                                onMessageDetails(message)
                            }
                        )

                        // Action buttons row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onMessageRestore(message)
                                },
                                modifier = Modifier.padding(4.dp)
                            ) {
                                Text(
                                    text = "Restore",
                                    style = MaterialTheme.typography.body2,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onMessageDelete(message)
                                },
                                modifier = Modifier.padding(4.dp)
                            ) {
                                Text(
                                    text = "Delete",
                                    style = MaterialTheme.typography.body2,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BottomNavItem(
    icon: String,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.5f)
            .padding(4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontal
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.h5,
        )

        Spacer(modifier = Modifier.height(4.dp))

        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .size(60.dp)
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surface
                )
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.body2,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
            )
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