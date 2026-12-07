package com.mobismish.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ActionIcon
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobismish.domain.model.SmsMessage
import com.mobismish.ui.theme.MobiSmishDarkTheme
import com.mobismish.ui.theme.PrimaryButton
import com.mobismish.ui.theme.SecondaryButton

@Composable
fun SettingsScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var protectionEnabled by remember { mutableStateOf(true) }
    var detectionSensitivity by remember { mutableStateOf(5) }
    var languagePreference by remember { mutableStateOf("English") }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var autoRestoreEnabled by remember { mutableStateOf(false) }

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
                        onClick = {}
                    ) {
                        Text(text = "Dashboard")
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
                    title = { Text(text = "Settings") },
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
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.Start,
                horizontalAlignment = Alignment.Start
            ) {
                // Protection section
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Protection",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Switch(
                            checked = protectionEnabled,
                            onCheckedChange = { protectionEnabled = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Text(
                                text = "Enable SMS protection",
                                style = MaterialTheme.typography.body1,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Detection sensitivity
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Detection Sensitivity",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        // Slider-like selection
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterIn
                        ) {
                            Text(
                                text = "Low (0.3)",
                                style = MaterialTheme.typography.body2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            OutlinedButton(
                                selected = detectionSensitivity == 1,
                                onClick = { detectionSensitivity = 1 }
                            ) {
                                Text(text = "1")
                            }

                            OutlinedButton(
                                selected = detectionSensitivity == 3,
                                onClick = { detectionSensitivity = 3 }
                            ) {
                                Text(text = "3")
                            }

                            OutlinedButton(
                                selected = detectionSensitivity == 5,
                                onClick = { detectionSensitivity = 5 }
                            ) {
                                Text(text = "5")
                            }

                            OutlinedButton(
                                selected = detectionSensitivity == 7,
                                onClick = { detectionSensitivity = 7 }
                            ) {
                                Text(text = "7")
                            }

                            OutlinedButton(
                                selected = detectionSensitivity == 9,
                                onClick = { detectionSensitivity = 9 }
                            ) {
                                Text(text = "9 (High)")
                            }
                        }

                        Text(
                            text = "Higher sensitivity = more messages flagged",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Language preference
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Language",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterIn
                        ) {
                            OutlinedButton(onClick = { languagePreference = "English" }) {
                                Text(
                                    text = "English",
                                    style = MaterialTheme.typography.body2,
                                    color = if (languagePreference == "English")
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            OutlinedButton(onClick = { languagePreference = "Tamil" }) {
                                Text(
                                    text = "Tamil",
                                    style = MaterialTheme.typography.body2,
                                    color = if (languagePreference == "Tamil")
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            OutlinedButton(onClick = { languagePreference = "Tanglish" }) {
                                Text(
                                    text = "Tanglish",
                                    style = MaterialTheme.typography.body2,
                                    color = if (languagePreference == "Tanglish")
                                        MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Notification preferences
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Notifications",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { notificationsEnabled = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Text(
                                text = "Enable quarantine notifications",
                                style = MaterialTheme.typography.body1,
                            )
                        }

                        Switch(
                            checked = autoRestoreEnabled,
                            onCheckedChange = { autoRestoreEnabled = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Text(
                                text = "Auto-restore safe messages",
                                style = MaterialTheme.typography.body1,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Data and privacy
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Data & Privacy",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Text(
                            text = "• Messages stored locally only",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "• No data uploaded to external servers",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Text(
                            text = "• Detection runs on-device",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Default SMS status
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = 2.dp,
                    colors = CardDefaults.colors(
                        defaultColor = MaterialTheme.colorScheme.surface,
                        overlayColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Default SMS App",
                            style = MaterialTheme.typography.subtitle1,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Text(
                            text = "MobiSmish is not currently set as default",
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colorScheme.error,
                        )

                        Button(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Set as Default SMS App",
                                style = MaterialTheme.typography.body1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit,
    supportiveActions: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    androidx.compose.material3.TopAppBar(
        modifier = modifier
            .height(56.dp),
        title = { title },
        navigationIcon = { navigationIcon },
        actions = { supportiveActions }
    )
}