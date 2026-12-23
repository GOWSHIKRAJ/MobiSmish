package com.mobismish.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mobismish.app.R
import com.mobismish.app.detect.Level
import com.mobismish.app.detect.TextCheck
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The text is kept in memory only. It is never stored, logged or sent anywhere. */
class CheckViewModel(application: Application) : AndroidViewModel(application) {
    data class State(
        val text: String = "",
        val checking: Boolean = false,
        val result: TextCheck? = null,
        /** How long the check took on this phone. */
        val millis: Long = 0,
    )

    private val detector = application.mobiSmish.detector
    private val current = MutableStateFlow(State())
    private var sharedTextUsed = false
    private var job: Job? = null

    val state: StateFlow<State> = current

    /** Checks text from another app straight away, but only once, not again after a rotation. */
    fun useShared(text: String) {
        if (sharedTextUsed) return
        sharedTextUsed = true
        if (text.isBlank()) return
        edit(text)
        check()
    }

    /** An old result must never be shown next to a changed text. */
    fun edit(text: String) {
        job?.cancel()
        current.value = State(text.take(MAX_LENGTH))
    }

    fun check() {
        val text = current.value.text
        if (text.isBlank() || current.value.checking) return
        current.value = State(text, checking = true)
        job = viewModelScope.launch {
            val started = System.nanoTime()
            val result = withContext(Dispatchers.IO) { detector.checkText(text) }
            val millis = (System.nanoTime() - started) / 1_000_000
            current.update { it.copy(checking = false, result = result, millis = millis) }
        }
    }

    private companion object {
        const val MAX_LENGTH = 5_000
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckScreen(sharedText: String, onBack: () -> Unit, viewModel: CheckViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    var translating by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.useShared(sharedText) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.check_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.text,
                onValueChange = viewModel::edit,
                label = { Text(stringResource(R.string.check_hint)) },
                supportingText = { Text(stringResource(R.string.check_private)) },
                minLines = 4,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { focus.clearFocus(); viewModel.check() },
                    enabled = state.text.isNotBlank() && !state.checking,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.check_button)) }
                TextButton(
                    onClick = { viewModel.edit("") },
                    enabled = state.text.isNotEmpty(),
                ) { Text(stringResource(R.string.check_clear)) }
                TextButton(
                    onClick = { translating = true },
                    enabled = state.text.isNotBlank(),
                ) { Text(stringResource(R.string.translate)) }
            }
            if (state.checking) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                    Text(stringResource(R.string.check_running))
                }
            }
            state.result?.let { CheckResult(it, state.text, state.millis) }
        }
    }
    if (translating) TranslateDialog(state.text, onDismiss = { translating = false })
}

@Composable
private fun CheckResult(result: TextCheck, text: String, millis: Long) {
    val level = result.verdict.level
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (level) {
        Level.SCAM -> colors.errorContainer to colors.onErrorContainer
        Level.SUSPICIOUS -> warningContainer to warningContent
        Level.SAFE -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                if (level == Level.SAFE) Icons.Default.Info else Icons.Default.Warning,
                contentDescription = null,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(
                        when (level) {
                            Level.SCAM -> R.string.check_scam
                            Level.SUSPICIOUS -> R.string.suspicious_title
                            Level.SAFE -> R.string.check_safe
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    stringResource(
                        when (level) {
                            Level.SCAM -> R.string.check_scam_advice
                            Level.SUSPICIOUS -> R.string.suspicious_advice
                            Level.SAFE -> R.string.check_safe_advice
                        },
                    ),
                )
            }
        }
    }
    CheckSpeed(millis.coerceAtLeast(1))
    if (!result.modelUsed) {
        Text(stringResource(R.string.check_rules_only), style = MaterialTheme.typography.bodyMedium)
    }
    if (level != Level.SAFE) {
        var link by remember { mutableStateOf<String?>(null) }
        link?.let { LinkDialog(it, fromFlaggedMessage = true, onDismiss = { link = null }) }
        val marked = highlighted(text, result.verdict.reasons, onLink = { link = it })
        if (marked.spanStyles.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    marked,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        Text(stringResource(R.string.why_flagged), style = MaterialTheme.typography.titleMedium)
        Reasons(result.verdict.reasons)
        HelplineButton()
    }
}
