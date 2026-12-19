package com.mobismish.app.ui

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mobismish.app.R
import com.mobismish.app.mobiSmish
import com.mobismish.app.sms.Conversation
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InboxViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.mobiSmish

    /** Null until the first load finishes. */
    val conversations: StateFlow<List<Conversation>?> = app.repository.conversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val quarantineCount: StateFlow<Int> = app.quarantine.unseenCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun delete(conversation: Conversation) {
        app.appScope.launch {
            app.repository.deleteThread(conversation.threadId)
            app.notifier.cancel(conversation.threadId)
        }
    }
}

@Composable
fun InboxScreen(
    onOpen: (Conversation) -> Unit,
    onNewMessage: () -> Unit,
    onQuarantine: () -> Unit,
    onCheck: () -> Unit,
    onSettings: () -> Unit,
    viewModel: InboxViewModel = viewModel(),
) {
    val all by viewModel.conversations.collectAsStateWithLifecycle()
    val quarantineCount by viewModel.quarantineCount.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Conversation?>(null) }

    val shown = remember(all, search) {
        val text = search.trim()
        all?.filter {
            text.isEmpty() || it.name.contains(text, ignoreCase = true) ||
                it.address.contains(text, ignoreCase = true) ||
                it.snippet.contains(text, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            ) {
                SearchField(search, onChange = { search = it }, Modifier.weight(1f))
                QuarantineButton(quarantineCount, onQuarantine)
                MoreMenu(onCheck, onSettings)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewMessage,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_message)) },
            )
        },
    ) { padding ->
        when {
            shown == null -> Centered(padding) { CircularProgressIndicator() }

            shown.isEmpty() -> Centered(padding) {
                Text(
                    stringResource(
                        if (search.isBlank()) R.string.inbox_empty else R.string.inbox_no_results,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    // Leaves room to scroll the last row out from under the button.
                    bottom = padding.calculateBottomPadding() + 88.dp,
                ),
            ) {
                items(shown, key = { it.threadId }) { conversation ->
                    ConversationRow(
                        conversation,
                        onClick = { onOpen(conversation) },
                        onLongClick = { toDelete = conversation },
                    )
                }
            }
        }
    }

    toDelete?.let { conversation ->
        DeleteConversationDialog(
            name = conversation.name,
            onDismiss = { toDelete = null },
            onDelete = { viewModel.delete(conversation) },
        )
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.inbox_search)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

@Composable
private fun QuarantineButton(newCount: Int, onClick: () -> Unit) {
    // The badge sits outside the button, so the button's round shape does not cut it off.
    BadgedBox(
        badge = { if (newCount > 0) Badge(Modifier.offset(x = (-10).dp, y = 10.dp)) { Text("$newCount") } },
    ) {
        IconButton(onClick) {
            Icon(
                painterResource(R.drawable.ic_quarantine),
                contentDescription = stringResource(R.string.quarantine_title),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MoreMenu(onCheck: () -> Unit, onSettings: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.check_title)) },
                onClick = { open = false; onCheck() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.settings_title)) },
                onClick = { open = false; onSettings() },
            )
        }
    }
}

@Composable
private fun Centered(padding: PaddingValues, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(padding),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val context = LocalContext.current
    val unread = conversation.unreadCount > 0
    val weight = if (unread) FontWeight.Bold else FontWeight.Normal
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.delete),
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(conversation.name)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    conversation.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = weight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    inboxDateText(context, conversation.date),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = weight,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (conversation.suspicious) SuspiciousLabel()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (conversation.lastIsOutgoing) {
                        stringResource(R.string.inbox_you, conversation.snippet)
                    } else {
                        conversation.snippet
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = weight,
                    color = if (unread) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (unread) {
                    val label = stringResource(R.string.inbox_unread)
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .semantics { contentDescription = label },
                    )
                }
            }
        }
    }
}
