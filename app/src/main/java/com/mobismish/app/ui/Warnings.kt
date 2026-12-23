package com.mobismish.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mobismish.app.R
import com.mobismish.app.detect.Evidence
import com.mobismish.app.detect.Links
import com.mobismish.app.detect.OutgoingGuard
import com.mobismish.app.detect.Reason
import com.mobismish.app.detect.Signal
import java.util.Locale

internal val warningContainer: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFF4A3500) else Color(0xFFFFE3A8)
internal val warningContent: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFFDE9C) else Color(0xFF3D2B00)

/** Shown in the inbox above the latest message of a conversation that contains a warning. */
@Composable
fun SuspiciousLabel() {
    Surface(
        color = warningContainer,
        contentColor = warningContent,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.padding(vertical = 3.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, Modifier.size(14.dp))
            Text(
                stringResource(R.string.suspicious_title),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/** Shown under a suspicious message in a chat. */
@Composable
fun SuspiciousBox(onWhy: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = warningContainer,
        contentColor = warningContent,
        shape = shape,
        modifier = Modifier
            .padding(top = 4.dp)
            .widthIn(max = 300.dp)
            .clip(shape)
            .clickable(onClick = onWhy),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.Warning, contentDescription = null)
            Column {
                Text(
                    stringResource(R.string.suspicious_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.suspicious_advice),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    stringResource(R.string.why_flagged),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** "Why was this flagged?" */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhySheet(
    title: String,
    reasons: List<Reason>,
    onDismiss: () -> Unit,
    onMarkSafe: (() -> Unit)? = null,
    checkMillis: Long = 0,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    stringResource(R.string.why_flagged),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Reasons(reasons)
            CheckSpeed(checkMillis)
            Text(
                stringResource(R.string.why_advice),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column {
                HelplineButton()
                if (onMarkSafe != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onDismiss(); onMarkSafe() },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.mark_safe)) }
                }
            }
        }
    }
}

/** The strongest reason comes first. */
@Composable
fun Reasons(reasons: List<Reason>) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        reasons.sortedByDescending { it.signal.points }.forEach { ReasonRow(it) }
    }
}

/** "Checked on this phone in 0.31 seconds, without internet." Nothing is shown for 0. */
@Composable
fun CheckSpeed(millis: Long) {
    if (millis <= 0) return
    val seconds = String.format(Locale.getDefault(), "%.2f", millis / 1000.0)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.CheckCircle, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp),
        )
        Text(
            stringResource(R.string.checked_in, seconds),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * The message with the words and links that made it look like a scam marked in red, so the danger
 * is visible without opening "Why was this flagged?".
 */
@Composable
fun highlighted(
    body: String,
    reasons: List<Reason>,
    onLink: ((String) -> Unit)? = null,
): AnnotatedString {
    val style = SpanStyle(
        background = MaterialTheme.colorScheme.errorContainer,
        color = MaterialTheme.colorScheme.onErrorContainer,
        fontWeight = FontWeight.Bold,
    )
    // Underlined in the text's own colour, so links show in both incoming and sent bubbles.
    val linkStyle = TextLinkStyles(
        SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium),
    )
    val currentOnLink by rememberUpdatedState(onLink)
    val tappable = onLink != null
    return remember(body, reasons, style, linkStyle, tappable) {
        buildAnnotatedString {
            append(body)
            dangerRanges(body, reasons).forEach { addStyle(style, it.first, it.last + 1) }
            // A tap only opens LinkDialog, which shows where the link goes before anything opens.
            if (tappable) {
                Links.spans(body).forEach { (range, link) ->
                    val annotation = LinkAnnotation.Clickable(link, linkStyle) {
                        currentOnLink?.invoke(link)
                    }
                    addLink(annotation, range.first, range.last + 1)
                }
            }
        }
    }
}

/**
 * Where each reason's text appears in the message. The rules saw a cleaned copy of the text, so
 * case and spacing may differ.
 */
internal fun dangerRanges(body: String, reasons: List<Reason>): List<IntRange> =
    // Sender reasons name the sender, which is not in the text, except a bank name used by a
    // personal number.
    reasons.filter {
        it.signal.evidence != Evidence.SENDER || it.signal == Signal.PERSONAL_NUMBER_AS_ORGANISATION
    }
        .map { it.match.trim() }
        .filter { it.length >= 2 }
        .distinct()
        .flatMap { match ->
            val pattern = match.split(Regex("\\s+")).joinToString("\\s+") { Regex.escape(it) }
            Regex(pattern, RegexOption.IGNORE_CASE).findAll(body).map { it.range }.toList()
        }

/** Shown above the composer in a chat with a sender whose scam was quarantined. */
@Composable
fun ScamSenderBanner() {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Warning, contentDescription = null)
            Text(stringResource(R.string.scam_sender_banner), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Asks before a code, a payment or any reply goes to someone who may be a scammer. */
@Composable
fun SendGuardDialog(
    risk: OutgoingGuard.Risk?,
    scamSender: Boolean,
    onDontSend: () -> Unit,
    onSendAnyway: () -> Unit,
) {
    val (title, text) = when {
        scamSender -> R.string.guard_title_scammer to R.string.guard_body_scammer
        risk == OutgoingGuard.Risk.MONEY -> R.string.guard_title_money to R.string.guard_body_money
        else -> R.string.guard_title_secret to R.string.guard_body_secret
    }
    AlertDialog(
        onDismissRequest = onDontSend,
        icon = { Icon(Icons.Default.Warning, contentDescription = null) },
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        // The safe choice is the main button.
        confirmButton = { Button(onClick = onDontSend) { Text(stringResource(R.string.guard_dont_send)) } },
        dismissButton = {
            TextButton(onClick = onSendAnyway) {
                Text(stringResource(R.string.guard_send_anyway), color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
fun HelplineButton() {
    val context = LocalContext.current
    Button(onClick = { dialHelpline(context) }, Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Phone, contentDescription = null, Modifier.size(18.dp))
        Text(stringResource(R.string.call_helpline), Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ReasonRow(reason: Reason) {
    Column {
        Text(
            stringResource(
                when (reason.signal.evidence) {
                    Evidence.SENDER -> R.string.evidence_sender
                    Evidence.LINK -> R.string.evidence_link
                    Evidence.WORDING -> R.string.evidence_wording
                    Evidence.MODEL -> R.string.evidence_model
                },
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(explanation(reason.signal)), style = MaterialTheme.typography.bodyLarge)
        if (reason.match.isNotBlank()) {
            Text(
                stringResource(R.string.why_found, reason.match),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens the dialler with 1930 filled in. The user decides whether to call. */
private fun dialHelpline(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930")))
    } catch (_: ActivityNotFoundException) {
        // No phone app; the number is still visible on the button.
    }
}

@StringRes
internal fun explanation(signal: Signal): Int = when (signal) {
    Signal.PERSONAL_NUMBER_AS_ORGANISATION -> R.string.reason_personal_number
    Signal.FOREIGN_NUMBER -> R.string.reason_foreign_number
    Signal.KNOWN_SCAM_SENDER -> R.string.reason_known_sender
    Signal.APK_LINK -> R.string.reason_apk_link
    Signal.LOOKALIKE_LINK -> R.string.reason_lookalike_link
    Signal.HIDDEN_ADDRESS_LINK -> R.string.reason_hidden_link
    Signal.RISKY_LINK -> R.string.reason_risky_link
    Signal.SHORT_LINK -> R.string.reason_short_link
    Signal.CHAT_LINK -> R.string.reason_chat_link
    Signal.UNKNOWN_LINK -> R.string.reason_unknown_link
    Signal.ASKS_FOR_SECRET -> R.string.reason_secret
    Signal.REMOTE_APP -> R.string.reason_remote_app
    Signal.LEGAL_THREAT -> R.string.reason_legal
    Signal.PRIZE -> R.string.reason_prize
    Signal.ACCOUNT_THREAT -> R.string.reason_account
    Signal.UTILITY_THREAT -> R.string.reason_utility
    Signal.EASY_MONEY_JOB -> R.string.reason_job
    Signal.INVESTMENT -> R.string.reason_investment
    Signal.KYC_UPDATE -> R.string.reason_kyc
    Signal.PARCEL_PROBLEM -> R.string.reason_parcel
    Signal.REFUND -> R.string.reason_refund
    Signal.LOAN -> R.string.reason_loan
    Signal.URGENCY -> R.string.reason_urgency
    Signal.CALL_NUMBER -> R.string.reason_call
    Signal.AI_MODEL -> R.string.reason_model
}
