package com.mobismish.app.ui

import android.content.ClipData
import android.telephony.SmsMessage
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mobismish.app.R
import com.mobismish.app.detect.Links
import com.mobismish.app.detect.OutgoingGuard
import com.mobismish.app.sms.Message
import com.mobismish.app.sms.MessageState
import com.mobismish.app.sms.Sim
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(onBack: () -> Unit, viewModel: ChatViewModel = viewModel()) {
    val context = LocalContext.current
    val threadId by viewModel.threadId.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val loaded by viewModel.messages.collectAsStateWithLifecycle()
    val sims by viewModel.sims.collectAsStateWithLifecycle()
    val selectedSim by viewModel.selectedSim.collectAsStateWithLifecycle()
    val isContact by viewModel.isContact.collectAsStateWithLifecycle()
    val scamSender by viewModel.scamSender.collectAsStateWithLifecycle()
    val messages = loaded.orEmpty()

    var draft by rememberSaveable { mutableStateOf(viewModel.initialText) }
    var chosen by remember { mutableStateOf<Message?>(null) }
    var explained by remember { mutableStateOf<Message?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var translating by remember { mutableStateOf<String?>(null) }
    /** A tapped link, and whether its message was flagged. */
    var openLink by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    /** A message held back by the send guard until the user decides. */
    var held by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val hasUnread = messages.any { it.incoming && !it.read }
    LifecycleResumeEffect(threadId, hasUnread) {
        val id = threadId
        if (id != null) viewModel.onVisible(id)
        onPauseOrDispose { if (id != null) viewModel.onHidden(id) }
    }

    // Follow new messages, unless the user has scrolled up to read older ones.
    val newest = messages.firstOrNull()
    LaunchedEffect(newest?.id) {
        if (newest != null && (!newest.incoming || listState.firstVisibleItemIndex <= 2)) {
            listState.scrollToItem(0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (name != viewModel.address) {
                            Text(
                                viewModel.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, stringResource(R.string.delete))
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                if (scamSender) ScamSenderBanner()
                if (viewModel.canReply) {
                    Composer(
                        text = draft,
                        onTextChange = { draft = it },
                        sims = sims,
                        selectedSim = selectedSim,
                        onNextSim = viewModel::nextSim,
                        onSend = {
                            if (OutgoingGuard.shouldWarn(draft, isContact, scamSender)) {
                                held = draft
                            } else {
                                viewModel.send(draft)
                                draft = ""
                            }
                        },
                    )
                } else {
                    Text(
                        stringResource(R.string.chat_no_reply),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                val older = messages.getOrNull(index + 1)
                Column {
                    if (older == null || dayOf(older.date) != dayOf(message.date)) {
                        Text(
                            dayText(context, message.date),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                        )
                    }
                    MessageBubble(
                        message,
                        onClick = {
                            if (message.state == MessageState.FAILED) viewModel.retry(message)
                        },
                        onLongClick = { chosen = message },
                        onWhy = { explained = message },
                        onLink = { openLink = it to message.warning.isNotEmpty() },
                    )
                }
            }
        }
    }

    chosen?.let { message ->
        MessageDialog(
            message,
            onDismiss = { chosen = null },
            onDelete = { viewModel.delete(message) },
            onTranslate = { translating = message.body },
            onLink = { openLink = it to message.warning.isNotEmpty() },
        )
    }
    openLink?.let { (link, flagged) -> LinkDialog(link, flagged, onDismiss = { openLink = null }) }
    translating?.let { TranslateDialog(it, onDismiss = { translating = null }) }
    explained?.let { message ->
        WhySheet(
            title = stringResource(R.string.suspicious_title),
            reasons = message.warning,
            checkMillis = message.checkMillis,
            onDismiss = { explained = null },
            onMarkSafe = { viewModel.markSafe(message) },
        )
    }
    held?.let { text ->
        SendGuardDialog(
            risk = OutgoingGuard.check(text),
            scamSender = scamSender,
            onDontSend = { held = null },
            onSendAnyway = {
                held = null
                viewModel.send(text)
                draft = ""
            },
        )
    }
    if (confirmDelete) {
        DeleteConversationDialog(
            name = name,
            onDismiss = { confirmDelete = false },
            onDelete = {
                viewModel.deleteConversation()
                onBack()
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onWhy: () -> Unit,
    onLink: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val failed = message.state == MessageState.FAILED
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = if (message.incoming) Alignment.Start else Alignment.End,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Surface(
            shape = shape,
            color = if (message.incoming) colors.surfaceVariant else colors.primary,
            contentColor = if (message.incoming) colors.onSurface else colors.onPrimary,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            // A tapped link first shows where it goes and whether it looks safe (LinkDialog).
            Text(
                highlighted(message.body, message.warning, onLink),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
        if (message.warning.isNotEmpty()) SuspiciousBox(onWhy)
        Text(
            when (message.state) {
                MessageState.SENDING -> stringResource(R.string.chat_sending)
                MessageState.FAILED -> stringResource(R.string.chat_failed)
                else -> timeText(context, message.date)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (failed) colors.error else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MessageDialog(
    message: Message,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onTranslate: () -> Unit,
    onLink: (String) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val links = remember(message.body) { Links.find(message.body) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                message.body,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column {
                // Also reachable with TalkBack, and easier to hit than a link inside the text.
                if (links.isNotEmpty()) {
                    Text(stringResource(R.string.links_in_message), style = MaterialTheme.typography.labelLarge)
                    links.forEach { link ->
                        TextButton(onClick = { onDismiss(); onLink(link) }) {
                            Text(link, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Text(stringResource(R.string.delete_message_body))
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onTranslate() }) {
                Text(stringResource(R.string.translate))
            }
            TextButton(onClick = {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("SMS", message.body)))
                    onDismiss()
                }
            }) { Text(stringResource(R.string.copy_text)) }
        },
        dismissButton = {
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            TextButton(onClick = { onDismiss(); onDelete() }) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        },
    )
}

@Composable
private fun Composer(
    text: String,
    onTextChange: (String) -> Unit,
    sims: List<Sim>,
    selectedSim: Int?,
    onNextSim: () -> Unit,
    onSend: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sims.find { it.subscriptionId == selectedSim }?.let { sim ->
                TextButton(
                    onClick = onNextSim,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) { Text(stringResource(R.string.sim_label, sim.slot)) }
            }
            TextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(stringResource(R.string.chat_hint)) },
                maxLines = 5,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f),
            )
            FilledIconButton(
                onClick = onSend,
                enabled = text.isNotBlank(),
                modifier = Modifier.padding(bottom = 4.dp),
            ) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.chat_send)) }
        }
        SmsCounter(text)
    }
}

/**
 * Indian-language text fits only 70 characters in one SMS instead of 160, so the user sees how
 * many SMS they will be charged for.
 */
@Composable
private fun SmsCounter(text: String) {
    if (text.isEmpty()) return
    val (parts, _, left) = remember(text) { SmsMessage.calculateLength(text, false) }
    if (parts > 1 || left <= 20) {
        Text(
            stringResource(R.string.chat_counter, left, parts),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 56.dp, top = 2.dp),
        )
    }
}
