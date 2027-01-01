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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import com.w4ndmr.app.data.db.FilterSource
import com.w4ndmr.app.ui.components.EmptyState
import com.w4ndmr.app.ui.components.W4ndmrDivider
import com.w4ndmr.app.ui.components.W4ndmrTopBar
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSourcesScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val sources by container.filterSources.observe()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf<Long?>(null) }
    var refreshingAll by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }

    fun reloadEngine() {
        scope.launch { runCatching { container.adBlocker.reload() } }
    }

    Scaffold(
        topBar = {
            W4ndmrTopBar(
                title = { Text("Filter lists") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (refreshingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .width(20.dp)
                                .height(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = {
                            refreshingAll = true
                            scope.launch {
                                val updated = runCatching { container.filterSources.refreshAll() }
                                    .getOrDefault(0)
                                container.adBlocker.reload()
                                refreshingAll = false
                                snackbar.showSnackbar("Updated $updated list(s)")
                            }
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Update all")
                        }
                    }
                    IconButton(onClick = { showAdd = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add source")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (sources.isEmpty()) {
            EmptyState(
                icon = Icons.Default.FilterList,
                title = "No filter lists yet",
                subtitle = "Add a list URL or update the defaults",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                item {
                    Text(
                        "${container.adBlocker.ruleCount} rules compiled from " +
                            "${sources.count { it.enabled }} enabled list(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                    W4ndmrDivider()
                }
                items(sources, key = { it.id }) { source ->
                    FilterSourceRow(
                        source = source,
                        busy = busy == source.id,
                        onToggle = { enabled ->
                            scope.launch {
                                container.filterSources.setEnabled(source.id, enabled)
                                container.adBlocker.reload()
                            }
                        },
                        onRefresh = {
                            busy = source.id
                            scope.launch {
                                val result = container.filterSources.refresh(source.id)
                                container.adBlocker.reload()
                                busy = null
                                snackbar.showSnackbar(
                                    result.fold(
                                        onSuccess = { "${source.title}: ${source.ruleCount} rules" },
                                        onFailure = { "${source.title}: ${it.message ?: "update failed"}" }
                                    )
                                )
                            }
                        },
                        onDelete = {
                            scope.launch {
                                container.filterSources.delete(source.id)
                                reloadEngine()
                            }
                        }
                    )
                    W4ndmrDivider()
                }
            }
        }
    }

    if (showAdd) {
        AddFilterSourceDialog(
            onDismiss = { showAdd = false },
            onAdd = { title, url ->
                showAdd = false
                scope.launch {
                    val result = container.filterSources.add(title, url)
                    container.adBlocker.reload()
                    snackbar.showSnackbar(
                        result.fold(
                            onSuccess = { "Added $title" },
                            onFailure = { it.message ?: "Could not add source" }
                        )
                    )
                }
            }
        )
    }
}

@Composable
private fun FilterSourceRow(
    source: FilterSource,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                source.title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detail = buildString {
                append(if (source.builtin) "Bundled" else source.url)
                append(" · ")
                append("${source.ruleCount} rules")
                if (source.updatedAt > 0) {
                    append(" · ")
                    append(DateFormat.getDateInstance(DateFormat.SHORT).format(Date(source.updatedAt)))
                }
            }
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            source.error?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .width(20.dp)
                    .height(20.dp),
                strokeWidth = 2.dp
            )
        } else if (!source.builtin) {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Update ${source.title}")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${source.title}")
            }
        }
        Switch(checked = source.enabled, onCheckedChange = onToggle)
    }
}

@Composable
private fun AddFilterSourceDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add filter list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(title, url) }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
