package com.mobismish.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.size
import androidx.compose.ui.unit.dp
import com.mobismish.domain.model.SmsMessage
import com.mobismish.ui.theme.MessageCard
import com.mobismish.ui.theme.PrimaryButton
import com.mobismish.ui.theme.SecondaryButton
import com.mobismish.ui.theme.MobiSmishDarkTheme
import com.mobismish.ui.theme.MobiSmishLightTheme
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.merge

@Composable
fun DashboardScreen(
    varargs uiModels: Any,
    onQuarantineClick: (SmsMessage) -> Unit = {},
    onSafeInboxClick: () -> Unit = {}
) {
    var selectedIndex by remember { mutableStateOf(0) }
    val viewModel: DashboardViewModel = viewModel()

    var quarantineMessages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var safeMessages by remember { mutableStateOf<List<SmsMessage>>(emptyList()) }
    var totalCount by remember { mutableStateOf(0) }
    var safeCount by remember { mutableStateOf(0) }
    var quarantinedCount by remember { mutableStateOf(0) }

    // Collect flows
    val kotlinx.coroutines.flow.launch {
        viewModel.totalMessages.collect { totalCount = it }
        viewModel.safeMessages.collect { safeCount = it }
        viewModel.quarantinedMessages.collect { quarantinedCount = it }
        viewModel.recentActivity.collect { quarantineMessages = it }
        // Also get safe messages
        viewModel.getAllMessages().collect { messages ->
            safeMessages = messages.filter { it.classification == "safe" }
        }
    }

    MobiSmishDarkTheme {
        Scaffold(
            scaffoldState = null,
            topBar = {
                TopAppBar(
                    title = { Text(text = "MobiSmish", style = MaterialTheme.typography.h6) },
                    navigationIcon = {
                        Button(
                            onClick = { /* Open navigation drawer */ }
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Filled.Menu,
                                contentDescription = null
                            )
                        }
                    },
                    supportiveActions = {
                        Button(onClick = onSafeInboxClick) {
                            Text(text = "Safe Inbox")
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { /* Add action */ }) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Filled.Add,
                        contentDescription = "Add message"
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                arrangement = Arrangement.Center,
                verticalArrangement = Arrangement.Start
            ) {
                // Dashboard Stats
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                        .height(120.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Protection Status",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterIn
                        ) {
                            StatCard(
                                title = "Total analysed",
                                value = totalCount.toString(),
                                icon = "📊",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            StatCard(
                                title = "Safe",
                                value = safeCount.toString(),
                                icon = "✅",
                                color = MaterialTheme.colorScheme.primary
                            )

                            StatCard(
                                title = "Quarantined",
                                value = quarantinedCount.toString(),
                                icon = "⚠️",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                // Quick Access Cards
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Quick Access",
                    style = MaterialTheme.typography.h6,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalArrangement = Arrangement.Center
                ) {
                    QuickActionCard(
                        onClick = onSafeInboxClick,
                        title = "Safe Inbox",
                        subtitle = "${safeCount} messages",
                        icon = "📥",
                        color = MaterialTheme.colorScheme.primary
                    )

                    QuickActionCard(
                        onClick = { /* Show quarantine */ },
                        title = "Quarantine",
                        subtitle = "${quarantinedCount} messages",
                        icon = "⚠️",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Recent Activity
                if (quarantineMessages.isNotEmpty()) {
                    Text(
                        text = "Recent Detection Activity",
                        style = MaterialTheme.typography.h6,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    expandedQuarantineMessages = remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = if (expandedQuarantineMessages) CenterElseStart else Start
                    ) {
                        Text(
                            text = "Quarantined Messages",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        if (quarantineMessages.isEmpty()) {
                            Text(
                                text = "No quarantined messages",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(32.dp)
                            )
                        } else {
                            quarantineMessages.take(5).reversed().mapIndexed { index, message ->
                                MessageCard(
                                    sender = message.sender,
                                    contentPreview = message.content.length > 50
                                        ? message.content.substring(0, 50) + "..."
                                        : message.content,
                                    timestamp = formatTimestamp(message.dateReceived),
                                    classification = message.classification,
                                    onViewDetails = {
                                        onQuarantineClick(message)
                                    }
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
fun StatCard(
    title: String,
    value: String,
    icon: String,
    color: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.3f)
            .padding(4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontal
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.h5,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.body2,
            color = color,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = value,
            style = MaterialTheme.typography.h4,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun QuickActionCard(
    onClick: () -> Unit,
    title: String,
    subtitle: String,
    icon: String,
    color: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth(0.45f)
            .padding(4.dp),
        elevation = 2.dp,
        colors = CardDefaults.colors(
            defaultColor = MaterialTheme.colorScheme.surface,
            overlayColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontal
        ) {
            Text(
                text = icon,
                style = MaterialTheme.typography.h5,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.body1,
                color = color,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.body2,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Add click ripple
        Modifier.clickable(onClick = onClick)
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