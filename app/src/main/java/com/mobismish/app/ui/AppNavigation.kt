package com.mobismish.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mobismish.app.CheckActivity
import com.mobismish.app.sms.DefaultSmsApp
import kotlinx.coroutines.flow.MutableStateFlow

object Routes {
    const val NO_THREAD = -1L
    const val INBOX = "inbox"
    const val QUARANTINE = "quarantine"
    const val SETTINGS = "settings"
    const val NEW_MESSAGE = "new?body={body}"
    const val CHAT = "chat?address={address}&thread={thread}&body={body}"

    fun newMessage(body: String = "") = "new?body=${Uri.encode(body)}"

    fun chat(address: String, threadId: Long = NO_THREAD, body: String = "") =
        "chat?address=${Uri.encode(address)}&thread=$threadId&body=${Uri.encode(body)}"
}

@Composable
fun AppNavigation(requestedRoute: MutableStateFlow<String?>) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(DefaultSmsApp.isReady(context)) }
    // Checked on every return to the app because the user can change the default SMS app anytime.
    LifecycleResumeEffect(Unit) {
        ready = DefaultSmsApp.isReady(context)
        onPauseOrDispose { }
    }
    if (!ready) {
        SetupScreen(onChanged = { ready = DefaultSmsApp.isReady(context) })
        return
    }

    AskForNotifications()

    val navController = rememberNavController()
    val request by requestedRoute.collectAsStateWithLifecycle()

    NavHost(navController, startDestination = Routes.INBOX) {
        composable(Routes.INBOX) {
            InboxScreen(
                onOpen = { navController.navigate(Routes.chat(it.address, it.threadId)) },
                onNewMessage = { navController.navigate(Routes.newMessage()) },
                onQuarantine = { navController.navigate(Routes.QUARANTINE) },
                onCheck = { context.startActivity(Intent(context, CheckActivity::class.java)) },
                onSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.QUARANTINE) {
            QuarantineScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.NEW_MESSAGE, listOf(textArgument("body"))) { entry ->
            val body = entry.arguments?.getString("body").orEmpty()
            NewMessageScreen(
                onBack = { navController.popBackStack() },
                onChosen = { number ->
                    navController.navigate(Routes.chat(number, body = body)) {
                        popUpTo(Routes.INBOX)
                    }
                },
            )
        }
        composable(
            Routes.CHAT,
            listOf(
                textArgument("address"),
                textArgument("body"),
                navArgument("thread") {
                    type = NavType.LongType
                    defaultValue = Routes.NO_THREAD
                },
            ),
        ) {
            ChatScreen(onBack = { navController.popBackStack() })
        }
    }

    LaunchedEffect(request) {
        request?.let { route ->
            navController.navigate(route) { popUpTo(Routes.INBOX) }
            requestedRoute.value = null
        }
    }
}

private fun textArgument(name: String) = navArgument(name) {
    type = NavType.StringType
    defaultValue = ""
}

@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
