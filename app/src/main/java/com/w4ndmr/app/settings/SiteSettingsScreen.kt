package com.w4ndmr.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.AppContainer
import com.w4ndmr.app.browser.SiteSettingsPolicy
import com.w4ndmr.app.data.db.SiteSetting
import com.w4ndmr.app.ui.components.EmptyState
import com.w4ndmr.app.ui.components.W4ndmrDivider
import com.w4ndmr.app.ui.components.W4ndmrTopBar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteSettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val rules by container.siteSettings.settings.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var message by remember { mutableStateOf<String?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            message = null
        }
    }

    Scaffold(
        topBar = {
            W4ndmrTopBar(
                title = { Text("Site settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add site")
                    }
                    IconButton(
                        onClick = { confirmClear = true },
                        enabled = rules.isNotEmpty()
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear all")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (rules.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Tune,
                title = "No site settings",
                subtitle = "Overrides added from the browser menu or here apply to that site only.",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(rules, key = { it.host }) { rule ->
                    SiteRuleRow(
                        rule = rule,
                        onDelete = {
                            scope.launch {
                                container.siteSettings.delete(rule.host)
                                message = "${rule.host} uses browser defaults again"
                            }
                        }
                    )
                    W4ndmrDivider(Modifier.padding(start = 16.dp))
                }
            }
        }
    }

    if (showAdd) {
        AddSiteDialog(
            onDismiss = { showAdd = false },
            onConfirm = { setting ->
                scope.launch {
                    container.siteSettings.upsert(setting)
                    message = "Settings saved for ${setting.host}"
                }
                showAdd = false
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear site settings?") },
            text = { Text("All ${rules.size} per-site overrides will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        container.siteSettings.clear()
                        message = "Site settings cleared"
                    }
                    confirmClear = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SiteRuleRow(rule: SiteSetting, onDelete: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(rule.host, style = MaterialTheme.typography.bodyLarge)
            Text(
                describe(rule),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete ${rule.host}")
        }
    }
}

private fun describe(rule: SiteSetting): String {
    val parts = buildList {
        rule.javaScript?.let { add("JavaScript ${state(it)}") }
        rule.images?.let { add("images ${state(it)}") }
        rule.desktopMode?.let { add(if (it) "desktop site" else "mobile site") }
        rule.adBlock?.let { add("ads ${if (it) "blocked" else "allowed"}") }
    }
    return if (parts.isEmpty()) "Browser defaults" else parts.joinToString(" · ")
}

private fun state(enabled: Boolean): String = if (enabled) "on" else "off"

@Composable
private fun AddSiteDialog(
    onDismiss: () -> Unit,
    onConfirm: (SiteSetting) -> Unit
) {
    var host by remember { mutableStateOf("") }
    var javaScript by remember { mutableStateOf(true) }
    var images by remember { mutableStateOf(true) }
    var desktopMode by remember { mutableStateOf(false) }
    var adBlock by remember { mutableStateOf(true) }
    val normalized = SiteSettingsPolicy.normalizeHost(host)
    val valid = normalized != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add site") },
        text = {
            Column {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    singleLine = true,
                    label = { Text("Host") },
                    placeholder = { Text("example.com") },
                    isError = host.isNotBlank() && !valid,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow("JavaScript", javaScript) { javaScript = it }
                ToggleRow("Load images", images) { images = it }
                ToggleRow("Desktop site", desktopMode) { desktopMode = it }
                ToggleRow("Block ads", adBlock) { adBlock = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    normalized?.let {
                        onConfirm(
                            SiteSetting(
                                host = it,
                                javaScript = javaScript,
                                images = images,
                                desktopMode = desktopMode,
                                adBlock = adBlock
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
