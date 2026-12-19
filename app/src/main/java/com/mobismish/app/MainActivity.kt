package com.mobismish.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobismish.app.sms.Addresses
import com.mobismish.app.ui.AppNavigation
import com.mobismish.app.ui.MobiSmishTheme
import com.mobismish.app.ui.Routes
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    /** A screen asked for by a notification or another app, until it has been opened. */
    private val requestedRoute = MutableStateFlow<String?>(null)

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After a rotation the navigation state is restored, so the old intent must not be reused.
        if (savedInstanceState == null) requestedRoute.value = routeFrom(intent)
        setContent {
            MobiSmishTheme { AppNavigation(requestedRoute) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFrom(intent)?.let { requestedRoute.value = it }
    }

    override fun onResume() {
        super.onResume()
        mobiSmish.contacts.refresh()
    }

    private fun routeFrom(intent: Intent): String? = when (intent.action) {
        ACTION_OPEN_THREAD -> Routes.chat(
            address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty(),
            threadId = intent.getLongExtra(EXTRA_THREAD, Routes.NO_THREAD),
            body = intent.getStringExtra(EXTRA_BODY).orEmpty(),
        )

        ACTION_OPEN_QUARANTINE -> Routes.QUARANTINE

        Intent.ACTION_SENDTO -> {
            val link = Addresses.parseSmsLink(intent.dataString.orEmpty())
            val body = intent.getStringExtra("sms_body")
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)
                ?: link.body
            // The text is only filled in. The user always presses Send.
            val number = Addresses.cleanNumber(link.number)
            if (number != null) Routes.chat(number, body = body) else Routes.newMessage(body)
        }

        else -> null
    }

    companion object {
        private const val ACTION_OPEN_THREAD = "com.mobismish.app.OPEN_THREAD"
        private const val ACTION_OPEN_QUARANTINE = "com.mobismish.app.OPEN_QUARANTINE"
        private const val EXTRA_THREAD = "thread"
        private const val EXTRA_ADDRESS = "address"
        private const val EXTRA_BODY = "body"

        fun quarantineIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_QUARANTINE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        /** [body] fills in the text box; the user still has to press Send. */
        fun threadIntent(context: Context, threadId: Long, address: String, body: String = ""): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_THREAD)
                .putExtra(EXTRA_THREAD, threadId)
                .putExtra(EXTRA_ADDRESS, address)
                .putExtra(EXTRA_BODY, body)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
