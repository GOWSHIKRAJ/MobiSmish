package com.mobismish.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberClickableNumeratedItems
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.size
import androidx.compose.ui.unit.dp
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
fun SafeInboxScreen(
    onMessageRestore: (SmsMessage) -> Unit = {},
    onMessageDelete: (SmsMessage) -> Unit = {},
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

    // Collect messages from repository
    LaunchedEffect(Unit) {
        flow {
            smsRepository.getAllMessages().collect { messageList ->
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
                        text = "Safe Inbox - ${messages.size} messages",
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
                            isSelected = true,
                            onClick = {}
                        )
                        BottomNavItem(
                            icon = "⚠️",
                            title = "Quarantine",
                            isSelected = false,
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
                                imageVector = androidx.compose.material.icons.FoldedInbox,
                                "sms",
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No messages in Safe Inbox",
                                style = MaterialTheme.typography.body1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Messages classified as genuine will appear here",
                                style = MaterialTheme.typography.body2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Safe Inbox (${messages.size})",
                        style = MaterialTheme.typography.h6,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )

                    // Message list with swipe actions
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
                                // Navigate to details
                            }
                        )

                        // Swipe to delete
                        SwipeToAction(
                            modifier = Modifier.fillMaxWidth(),
                            action = {
                                // Delete message
                                onMessageDelete(message)
                            },
                            actionText = "Delete",
                            actionColor = MaterialTheme.colorScheme.error,
                        )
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
fun SwipeToAction(
    modifier: Modifier = Modifier,
    action: () -> Unit,
    actionText: String,
    actionColor: Color,
    dragThreshold: Int = 50,
) {
    var dragOffset by remember { mutableStateOf(0) }

    dragAndDrop(
        onDrag = { offset ->
            dragOffset = offset
        },
        onComplete = {
            if (dragOffset < -dragThreshold) {
                action()
            }
            dragOffset = 0
        }
    )

    Box(
        modifier = modifier
            .offset(dx = 0, dy = dragOffset)
    ) {
        // Delete overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .align(Alignment.CenterRight)
                .offset(x = 50.dp),
            // background color for the action
            background = actionColor,
        ) {
            Text(
                text = actionText,
                color = Color.White,
                style = MaterialTheme.typography.body2,
            )
        }

        // Content
        Box(Modifier.fillMaxSize()) {
            // Content will be drawn here
        }
    }
}