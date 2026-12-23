package com.mobismish.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mobismish.app.R
import com.mobismish.app.data.Quarantine
import com.mobismish.app.data.QuarantinedMessage
import com.mobismish.app.detect.Verdict
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class QuarantineViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.mobiSmish
    private val quarantine = app.quarantine

    /** Null until loaded. */
    val messages: StateFlow<List<QuarantinedMessage>?> = quarantine.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val keepDays = quarantine.keepDays
    val restored = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)

    fun markSeen() {
        app.appScope.launch {
            quarantine.markAllSeen()
            app.notifier.cancelQuarantined()
        }
    }

    fun restore(message: QuarantinedMessage) {
        app.appScope.launch { restored.emit(quarantine.restore(message)) }
    }

    fun delete(message: QuarantinedMessage) {
        app.appScope.launch { quarantine.delete(message) }
    }

    fun setKeepDays(days: Int) {
        app.appScope.launch { quarantine.setKeepDays(days) }
    }
}

private enum class Action { WHY, RESTORE, DELETE, TRANSLATE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuarantineScreen(onBack: () -> Unit, viewModel: QuarantineViewModel = viewModel()) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val keepDays by viewModel.keepDays.collectAsStateWithLifecycle()
    var chosen by remember { mutableStateOf<Pair<QuarantinedMessage, Action>?>(null) }
    var choosingDays by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LifecycleResumeEffect(messages?.size) {
        viewModel.markSeen()
        onPauseOrDispose { }
    }
    val restoreDone = stringResource(R.string.restore_done)
    val restoreFailed = stringResource(R.string.restore_failed)
    LaunchedEffect(restoreDone, restoreFailed) {
        viewModel.restored.collect { snackbar.showSnackbar(if (it) restoreDone else restoreFailed) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.quarantine_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.quarantine_intro, keepDays),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { choosingDays = true }) {
                        Text(stringResource(R.string.change))
                    }
                }
            }
            if (messages?.isEmpty() == true) {
                item {
                    Text(
                        stringResource(R.string.quarantine_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(messages.orEmpty(), key = { it.id }) { message ->
                QuarantineCard(message, keepDays) { chosen = message to it }
            }
        }
    }

    chosen?.let { (message, action) ->
        val close = { chosen = null }
        when (action) {
            Action.WHY -> WhySheet(
                title = stringResource(R.string.scam_title),
                reasons = remember(message) { Verdict.decode(message.reasons) },
                checkMillis = message.checkMillis,
                onDismiss = close,
            )

            Action.RESTORE -> ConfirmDialog(
                title = R.string.restore_title, text = R.string.restore_body,
                confirm = R.string.restore, onDismiss = close,
            ) { viewModel.restore(message) }

            Action.TRANSLATE -> TranslateDialog(message.body, onDismiss = close)

            Action.DELETE -> ConfirmDialog(
                title = R.string.quarantine_delete_title, text = R.string.delete_message_body,
                confirm = R.string.delete, onDismiss = close,
            ) { viewModel.delete(message) }
        }
    }
    if (choosingDays) {
        KeepDaysDialog(
            current = keepDays,
            onDismiss = { choosingDays = false },
            onChosen = viewModel::setKeepDays,
        )
    }
}

@Composable
private fun QuarantineCard(
    message: QuarantinedMessage,
    keepDays: Int,
    onAction: (Action) -> Unit,
) {
    val context = LocalContext.current
    val expires = message.receivedAt + TimeUnit.DAYS.toMillis(keepDays.toLong())
    val daysLeft = TimeUnit.MILLISECONDS.toDays(expires - System.currentTimeMillis())
        .toInt().coerceAtLeast(0) + 1
    Card(
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    message.address,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    inboxDateText(context, message.receivedAt),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val reasons = remember(message) { Verdict.decode(message.reasons) }
            var link by remember { mutableStateOf<String?>(null) }
            link?.let { LinkDialog(it, fromFlaggedMessage = true, onDismiss = { link = null }) }
            Text(
                highlighted(message.body, reasons, onLink = { link = it }),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            Text(
                pluralStringResource(R.plurals.quarantine_days_left, daysLeft, daysLeft),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = { onAction(Action.WHY) },
            modifier = Modifier.padding(horizontal = 4.dp),
        ) { Text(stringResource(R.string.why_flagged)) }
        // Wraps onto a second line with very large text instead of breaking words.
        FlowRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .padding(bottom = 4.dp),
        ) {
            TextButton(onClick = { onAction(Action.RESTORE) }) {
                Text(stringResource(R.string.restore))
            }
            TextButton(onClick = { onAction(Action.TRANSLATE) }) {
                Text(stringResource(R.string.translate))
            }
            TextButton(onClick = { onAction(Action.DELETE) }) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: Int,
    text: Int,
    confirm: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(text)) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) { Text(stringResource(confirm)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun KeepDaysDialog(current: Int, onDismiss: () -> Unit, onChosen: (Int) -> Unit) = ChoiceDialog(
    title = stringResource(R.string.keep_days_title),
    options = listOf(Quarantine.DEFAULT_DAYS, Quarantine.SHORT_DAYS)
        .map { it to pluralStringResource(R.plurals.days, it, it) },
    current = current,
    note = stringResource(R.string.keep_days_body),
    onDismiss = onDismiss,
    onChosen = onChosen,
)
