package com.mobismish.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mobismish.app.ui.CheckScreen
import com.mobismish.app.ui.MobiSmishTheme

/**
 * Checks text shared from WhatsApp or any other app, text selected in another app, or text pasted
 * by the user. It also works when MobiSmish is not the default SMS app.
 */
class CheckActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val shared = when (intent.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> null
        }
        setContent {
            MobiSmishTheme { CheckScreen(shared?.toString().orEmpty(), onBack = ::finish) }
        }
    }
}
