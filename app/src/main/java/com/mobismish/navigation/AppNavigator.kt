package com.mobismish.navigation

import androidx.navigation.NavController
import androidx.navigation.compose.NavHostController
import androidx.navigation.composable.ComposableDestination
import androidx.navigation.composable.navHost
import com.mobismish.ui.dashboard.DashboardScreen
import com.mobismish.ui.inbox.SafeInboxScreen
import com.mobismish.ui.quarantine.QuarantineScreen
import com.mobismish.ui.details.MessageDetailsScreen
import com.mobismish.ui.history.DetectionHistoryScreen
import com.mobismish.ui.settings.SettingsScreen
import com.mobismish.ui.about.AboutScreen
import com.mobismish.ui.theme.MobiSmishDarkTheme

@Composable
fun NavGraph(
    navController: NavController,
    onScreenChanged: (Destination) -> Unit = {},
) {
    MobiSmishDarkTheme {
        navController = navController
        navHost(
            startDestination = DashboardScreenRoute,
            route = "/mobismish",
            /* options */ {
                // Dashboard - main screen
                composable(DashboardScreenRoute) {
                    DashboardScreen(
                        onQuarantineClick = { message ->
                            navController.navigate(
                                "quarantine-${message.id}"
                            ) { back ->
                                // Pass message back if needed
                            }
                        },
                        onSafeInboxClick = { /* Handle safe inbox */ }
                    )
                }

                // Safe Inbox
                composable("safe-inbox") {
                    SafeInboxScreen(
                        onMessageOpen = { message ->
                            navController.navigate(
                                "details-${message.id}"
                            )
                        }
                    )
                }

                // Quarantine
                composable("quarantine") { QuarantineScreen(
                    onMessageRestore = { message ->
                        navController.navigateUp()
                        // Handle restore
                    },
                    onMessageDelete = { message ->
                        navController.navigateUp()
                        // Handle delete
                    },
                    onMessageDetails = { message ->
                        navController.navigate(
                            "details-${message.id}"
                        )
                    }
                )}

                // Message Details
                composable("details-{messageId}") { backStack ->
                    MessageDetailsScreen(
                        messageId = backStack.route.removeSuffix("-${backStack.route}")?.toInt()
                            ?: 0,
                        onRestore = { navController.navigateUp() },
                        onDelete = { navController.navigateUp() }
                    )
                }

                // Detection History
                composable("history") {
                    DetectionHistoryScreen()
                }

                // Settings
                composable("settings") {
                    SettingsScreen()
                }

                // About
                composable("about") {
                    AboutScreen()
                }
            })
    }
}

enum class Destination {
    Dashboard,
    SafeInbox,
    Quarantine,
    MessageDetails,
    History,
    Settings,
    About
}