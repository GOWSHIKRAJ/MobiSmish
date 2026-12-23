package com.mobismish.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mobismish.app.R
import com.mobismish.app.detect.Links
import com.mobismish.app.detect.Signal
import kotlinx.coroutines.launch

/**
 * Shown when a link in a message is tapped. Says where the link really goes and whether it looks
 * safe, then lets the user copy it or open it in the browser. MobiSmish itself has no internet
 * permission; the browser opens the page.
 *
 * [fromFlaggedMessage] is true for a message that got a warning or went to quarantine: its links
 * count as dangerous even if the address itself looks fine.
 */
@Composable
fun LinkDialog(link: String, fromFlaggedMessage: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val problem = remember(link) { Links.inspect(link) }
    val danger = fromFlaggedMessage || (problem != null && problem != Signal.UNKNOWN_LINK)
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            when {
                danger -> Icon(Icons.Default.Warning, null, tint = colors.error)
                problem == null -> Icon(Icons.Default.CheckCircle, null, tint = colors.primary)
                else -> Icon(Icons.Default.Info, null)
            }
        },
        title = { Text(stringResource(R.string.link_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.link_goes_to))
                Text(
                    Links.host(link),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (danger) colors.error else colors.onSurface,
                )
                Text(link, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                Text(
                    when {
                        danger -> stringResource(R.string.link_danger)
                        problem == null -> stringResource(R.string.link_official)
                        else -> stringResource(R.string.link_unknown)
                    },
                )
                if (problem != null && problem != Signal.UNKNOWN_LINK) {
                    Text(
                        stringResource(explanation(problem)),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDismiss(); openInBrowser(context, link) },
                colors = if (danger) {
                    ButtonDefaults.buttonColors(colors.error, colors.onError)
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(stringResource(if (danger) R.string.link_open_anyway else R.string.link_open))
            }
        },
        dismissButton = {
            TextButton(onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Link", link)))
                    // Android 13 and later show their own message when something is copied.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(context, R.string.link_copied, Toast.LENGTH_SHORT).show()
                    }
                    onDismiss()
                }
            }) { Text(stringResource(R.string.link_copy)) }
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

private fun openInBrowser(context: Context, link: String) {
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(Links.openable(link)))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.link_no_browser, Toast.LENGTH_SHORT).show()
    }
}
