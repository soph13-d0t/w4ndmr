package com.w4ndmr.app.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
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
import com.w4ndmr.app.data.db.UserScript
import com.w4ndmr.app.ui.components.EmptyState
import com.w4ndmr.app.ui.components.W4ndmrDivider
import com.w4ndmr.app.ui.components.W4ndmrTopBar
import kotlinx.coroutines.launch
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScriptsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val scripts by container.userScripts.observe()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            W4ndmrTopBar(
                title = { Text("User scripts") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add script")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (scripts.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Code,
                title = "No user scripts",
                subtitle = "Paste a Tampermonkey or Greasemonkey script to run it on matching pages.",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                items(scripts, key = { it.id }) { script ->
                    UserScriptRow(
                        script = script,
                        onToggle = { enabled ->
                            scope.launch { container.userScripts.setEnabled(script.id, enabled) }
                        },
                        onDelete = {
                            scope.launch {
                                container.userScripts.delete(script.id)
                                snackbar.showSnackbar("Removed ${script.name}")
                            }
                        }
                    )
                    W4ndmrDivider()
                }
            }
        }
    }

    if (showAdd) {
        AddUserScriptDialog(
            onDismiss = { showAdd = false },
            onAdd = { source ->
                showAdd = false
                scope.launch {
                    snackbar.showSnackbar(
                        container.userScripts.add(source).fold(
                            onSuccess = { "Script installed" },
                            onFailure = { it.message ?: "Could not install script" }
                        )
                    )
                }
            }
        )
    }
}

@Composable
private fun UserScriptRow(
    script: UserScript,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                script.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val matches = decodeMatches(script.matches)
            Text(
                if (script.version.isBlank()) matches.joinToString(", ")
                else "v${script.version} · ${matches.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete ${script.name}")
        }
        Switch(checked = script.enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun AddUserScriptDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var source by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add user script") },
        text = {
            Column(
                Modifier
                    .height(320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Script source") },
                    placeholder = { Text("// ==UserScript==\n// @name ...\n// ==/UserScript==") },
                    minLines = 10,
                    maxLines = 20,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(source) }, enabled = source.isNotBlank()) { Text("Install") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun decodeMatches(json: String): List<String> = runCatching {
    val array = JSONArray(json)
    (0 until array.length()).map { array.optString(it) }
}.getOrDefault(emptyList())
