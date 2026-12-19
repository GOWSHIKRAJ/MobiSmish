package com.mobismish.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mobismish.app.R

/**
 * MobiSmish has no internet permission and keeps it that way. To read a message in another
 * language, the user can hand it to the Google Translate app, but only after this question.
 */
@Composable
fun TranslateDialog(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Info, contentDescription = null) },
        title = { Text(stringResource(R.string.translate_title)) },
        text = { Text(stringResource(R.string.translate_body)) },
        confirmButton = {
            Button(onClick = { onDismiss(); openInTranslate(context, text) }) {
                Text(stringResource(R.string.translate))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

const val TRANSLATE_PACKAGE = "com.google.android.apps.translate"

/** Opens Google Translate with the text, or its Play Store page if it is not installed. */
fun openInTranslate(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(TRANSLATE_PACKAGE)
        .putExtra(Intent.EXTRA_TEXT, text)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(send)
    } catch (_: ActivityNotFoundException) {
        openStorePage(context)
    }
}

private fun openStorePage(context: Context) {
    val pages = listOf(
        "market://details?id=$TRANSLATE_PACKAGE",
        "https://play.google.com/store/apps/details?id=$TRANSLATE_PACKAGE",
    )
    for (page in pages) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next way; with neither a store nor a browser there is nothing to open.
        }
    }
}
