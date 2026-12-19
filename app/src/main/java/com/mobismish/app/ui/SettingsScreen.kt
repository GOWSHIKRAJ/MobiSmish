package com.mobismish.app.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mobismish.app.AppLanguage
import com.mobismish.app.R
import com.mobismish.app.mobiSmish
import kotlinx.coroutines.launch

private enum class Choice { LANGUAGE, KEEP_DAYS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val app = context.mobiSmish
    val keepDays by app.quarantine.keepDays.collectAsStateWithLifecycle()
    val language = remember { AppLanguage.current(context) }
    var choosing by remember { mutableStateOf<Choice?>(null) }
    val phoneLanguage = stringResource(R.string.language_phone)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            SettingRow(
                stringResource(R.string.language_title),
                AppLanguage.names[language] ?: phoneLanguage,
            ) { choosing = Choice.LANGUAGE }
            SettingRow(
                stringResource(R.string.keep_days_title),
                pluralStringResource(R.plurals.days, keepDays, keepDays),
            ) { choosing = Choice.KEEP_DAYS }

            Section(stringResource(R.string.help_title), stringResource(R.string.help_body)) {
                HelplineButton()
            }
            Section(stringResource(R.string.limits_title), stringResource(R.string.limits_body))
            Section(stringResource(R.string.privacy_title), stringResource(R.string.privacy_body))
            val version = remember {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
            }
            Section(
                stringResource(R.string.about_title, version),
                stringResource(R.string.about_credits),
            )
        }
    }

    when (choosing) {
        Choice.LANGUAGE -> ChoiceDialog(
            title = stringResource(R.string.language_title),
            options = listOf(AppLanguage.PHONE to phoneLanguage) + AppLanguage.names.toList(),
            current = language,
            onDismiss = { choosing = null },
            onChosen = { code -> activity?.let { AppLanguage.set(it, code) } },
        )

        Choice.KEEP_DAYS -> KeepDaysDialog(
            current = keepDays,
            onDismiss = { choosing = null },
            onChosen = { days -> app.appScope.launch { app.quarantine.setKeepDays(days) } },
        )

        null -> Unit
    }
}

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun Section(title: String, body: String, extra: @Composable () -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        extra()
    }
}
