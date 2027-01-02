package com.w4ndmr.app.ui.downloads

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.w4ndmr.app.data.db.DownloadState
import com.w4ndmr.app.data.db.DownloadTask
import com.w4ndmr.app.data.db.ScheduledDownload
import com.w4ndmr.app.ui.components.EmptyState
import com.w4ndmr.app.ui.components.W4ndmrDivider
import com.w4ndmr.app.ui.theme.W4ndmrAmber
import com.w4ndmr.app.ui.theme.W4ndmrGreen
import com.w4ndmr.app.ui.theme.W4ndmrTeal
import com.w4ndmr.app.ui.theme.W4ndmrRed
import com.w4ndmr.app.ui.theme.W4ndmrYellow
import com.w4ndmr.app.util.formatBytes
import com.w4ndmr.app.util.formatDate
import com.w4ndmr.app.util.formatEta
import com.w4ndmr.app.util.formatSpeed

@Composable
fun DownloadsScreen(
    vm: DownloadsViewModel,
    onBack: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val scheduled by vm.scheduled.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var detailTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var deleteTarget by remember { mutableStateOf<DownloadTask?>(null) }
    var batchDeleteDialog by remember { mutableStateOf(false) }
    var clearCompletedDialog by remember { mutableStateOf(false) }
    var addDownloadDialog by remember { mutableStateOf(false) }

    val filtered = vm.filtered(tasks).filter { task ->
        query.isBlank() ||
            task.fileName.contains(query, ignoreCase = true) ||
            task.url.contains(query, ignoreCase = true)
    }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    val downloading = tasks.count {
        it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING || it.state == DownloadState.PAUSED
    }
    val finished = tasks.count { it.state == DownloadState.COMPLETED }
    val errors = tasks.count { it.state == DownloadState.FAILED || it.state == DownloadState.CANCELED }

    Scaffold(
        topBar = {
            if (vm.selected.isNotEmpty()) {
                SelectionTopBar(
                    vm = vm,
                    tasks = tasks,
                    onSelectAll = { vm.selectAll(filtered) },
                    onDelete = { batchDeleteDialog = true }
                )
            } else {
                DownloadsTopBar(
                    vm = vm,
                    onBack = onBack,
                    searchOpen = searchOpen,
                    query = query,
                    onQueryChange = { query = it },
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    },
                    onSelectAll = { vm.selectAll(filtered) },
                    onOpenFiles = onOpenFiles,
                    onOpenBrowser = onOpenBrowser,
                    onNewDownload = { addDownloadDialog = true },
                    hasCompleted = finished > 0,
                    onClearCompleted = { clearCompletedDialog = true }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            DownloadsFilterTabs(
                selected = vm.filter.ordinal,
                counts = listOf(tasks.size, downloading, finished, errors),
                onSelect = { index -> vm.changeFilter(DownloadFilter.entries[index]) }
            )
            ActiveDownloadsCard(tasks = tasks, vm = vm)
            ScheduledDownloadsCard(scheduled = scheduled, onCancel = vm::cancelScheduled)
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Default.Download,
                        title = if (query.isNotBlank()) "No matching downloads"
                        else when (vm.filter) {
                            DownloadFilter.ALL -> "No downloads yet"
                            DownloadFilter.ONGOING -> "No active downloads"
                            DownloadFilter.FINISHED -> "No finished downloads"
                            DownloadFilter.FAILED -> "No failed downloads"
                        },
                        subtitle = if (query.isNotBlank()) "Try a different file name or URL."
                        else "Downloads started from the browser will appear here.",
                        action = {
                            if (query.isNotBlank()) {
                                OutlinedButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Clear search")
                                }
                            } else {
                                Button(onClick = onOpenBrowser) {
                                    Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open browser")
                                }
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(filtered, key = { task -> task.id }) { task ->
                        DownloadRow(
                            task = task,
                            vm = vm,
                            selected = task.id in vm.selected,
                            onOpenDetail = { detailTarget = task },
                            onDeleteRequest = { deleteTarget = it }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Remove download?") },
            text = { Text("Delete \"${target.fileName}\" from the device or only remove it from the list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.remove(target, true)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete file") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.remove(target, false)
                    deleteTarget = null
                }) { Text("Remove only") }
            }
        )
    }

    if (batchDeleteDialog) {
        AlertDialog(
            onDismissRequest = { batchDeleteDialog = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null) },
            title = { Text("Delete ${vm.selected.size} items?") },
            text = { Text("Delete the selected downloads and their files?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.batchDelete(tasks, true)
                        batchDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete files") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.batchDelete(tasks, false)
                    batchDeleteDialog = false
                }) { Text("Remove only") }
            }
        )
    }

    if (clearCompletedDialog) {
        AlertDialog(
            onDismissRequest = { clearCompletedDialog = false },
            title = { Text("Clear completed downloads?") },
            text = { Text("Completed downloads will be removed from this list. Their files stay on your device.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearCompleted(tasks)
                    clearCompletedDialog = false
                }) { Text("Clear list") }
            },
            dismissButton = {
                TextButton(onClick = { clearCompletedDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (addDownloadDialog) {
        AddDownloadDialog(
            onDismiss = { addDownloadDialog = false },
            onAdd = { url, fileName, userAgent, headers, startAt, repeatDaily ->
                if (startAt == null) {
                    vm.enqueue(url, fileName, userAgent, headers)
                } else {
                    vm.schedule(url, fileName, userAgent, headers, startAt, repeatDaily)
                }
                addDownloadDialog = false
            }
        )
    }
    detailTarget?.let { target ->
        val liveTask = tasks.firstOrNull { it.id == target.id } ?: target
        DownloadDetailSheet(
            task = liveTask,
            vm = vm,
            onDismiss = { detailTarget = null },
            onDeleteRequest = {
                detailTarget = null
                deleteTarget = liveTask
            }
        )
    }
}

@Composable
private fun SelectionTopBar(
    vm: DownloadsViewModel,
    tasks: List<DownloadTask>,
    onSelectAll: () -> Unit,
    onDelete: () -> Unit
) {
    val selectedTasks = tasks.filter { it.id in vm.selected }
    val canPause = selectedTasks.any { it.state == DownloadState.RUNNING }
    val canResume = selectedTasks.any {
        it.state == DownloadState.PAUSED ||
            it.state == DownloadState.FAILED ||
            it.state == DownloadState.CANCELED
    }
    val iconTint = MaterialTheme.colorScheme.onPrimary

    Surface(color = MaterialTheme.colorScheme.primary) {
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.clearSelection() }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear selection", tint = iconTint)
                }
                Text(
                    "${vm.selected.size} selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = iconTint,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSelectAll) {
                    Icon(Icons.Default.SelectAll, contentDescription = "Select all", tint = iconTint)
                }
                IconButton(onClick = { vm.batchPause(tasks) }, enabled = canPause) {
                    Icon(
                        Icons.Default.Pause,
                        contentDescription = "Pause selected",
                        tint = if (canPause) iconTint else iconTint.copy(alpha = 0.38f)
                    )
                }
                IconButton(onClick = { vm.batchResume(tasks) }, enabled = canResume) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Resume selected",
                        tint = if (canResume) iconTint else iconTint.copy(alpha = 0.38f)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = iconTint)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
        }
    }
}

@Composable
private fun DownloadsTopBar(
    vm: DownloadsViewModel,
    onBack: () -> Unit,
    searchOpen: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onSelectAll: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenBrowser: () -> Unit,
    onNewDownload: () -> Unit,
    hasCompleted: Boolean,
    onClearCompleted: () -> Unit
) {
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    val iconTint = MaterialTheme.colorScheme.onPrimary

    Surface(color = MaterialTheme.colorScheme.primary) {
        Column(Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = iconTint)
                }
                Text(
                    "Downloads",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = iconTint,
                    modifier = Modifier.padding(start = 2.dp)
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleSearch, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = iconTint)
                }
                Box {
                    IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.Sort, contentDescription = "Sort", tint = iconTint)
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        DownloadSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                leadingIcon = {
                                    if (vm.sort == option) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    vm.sort = option
                                    sortMenu = false
                                }
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { moreMenu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More", tint = iconTint)
                    }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("New download") },
                            leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                onNewDownload()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Select all") },
                            leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                            onClick = {
                                onSelectAll()
                                moreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Clear completed") },
                            leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                            enabled = hasCompleted,
                            onClick = {
                                onClearCompleted()
                                moreMenu = false
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Open browser") },
                            leadingIcon = { Icon(Icons.Default.Language, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                onOpenBrowser()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Open files") },
                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null) },
                            onClick = {
                                moreMenu = false
                                onOpenFiles()
                            }
                        )
                    }
                }
            }
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    placeholder = { Text("Search downloads") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surface,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        cursorColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
    }
}

@Composable
private fun DownloadsFilterTabs(
    selected: Int,
    counts: List<Int>,
    onSelect: (Int) -> Unit
) {
    val labels = listOf("All", "Active", "Done", "Failed")
    Surface(color = MaterialTheme.colorScheme.primary) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(labels.size) { index ->
                val isSelected = selected == index
                val count = counts.getOrElse(index) { 0 }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) W4ndmrYellow
                            else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f)
                        )
                        .clickable { onSelect(index) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        labels[index],
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onTertiary
                        else MaterialTheme.colorScheme.onPrimary
                    )
                    if (count > 0) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onTertiary
                                else MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadsCard(tasks: List<DownloadTask>, vm: DownloadsViewModel) {
    val running = tasks.count { it.state == DownloadState.RUNNING }
    val queued = tasks.count { it.state == DownloadState.QUEUED }
    val paused = tasks.count { it.state == DownloadState.PAUSED }
    val active = running + queued + paused
    if (active == 0) return

    val speed = tasks.filter { it.state == DownloadState.RUNNING }.sumOf { it.speedBps }
    val remaining = tasks.filter { it.state == DownloadState.RUNNING && it.totalBytes > 0 }
        .sumOf { (it.totalBytes - it.downloadedBytes).coerceAtLeast(0) }
    val eta = if (speed > 0 && remaining > 0) formatEta(remaining / speed) else ""
    val detail = buildList {
        if (speed > 0) add(formatSpeed(speed))
        if (eta.isNotEmpty()) add(eta)
        if (queued > 0) add("$queued queued")
        if (paused > 0) add("$paused paused")
    }.joinToString(" · ").ifBlank { "Starting" }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        running > 0 -> "$running downloading"
                        paused > 0 -> "$paused paused"
                        else -> "$queued queued"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (running > 0 || queued > 0) {
                TextButton(onClick = { vm.pauseAll(tasks) }) { Text("Pause") }
            } else if (paused > 0) {
                TextButton(onClick = { vm.resumeAll(tasks) }) { Text("Resume") }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    task: DownloadTask,
    vm: DownloadsViewModel,
    selected: Boolean,
    onOpenDetail: () -> Unit,
    onDeleteRequest: (DownloadTask) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    fun closeMenuThen(action: () -> Unit) {
        menu = false
        action()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.surface
            )
            .combinedClickable(
                onClick = {
                    if (vm.selected.isNotEmpty()) vm.toggleSelection(task.id) else onOpenDetail()
                },
                onLongClick = { vm.toggleSelection(task.id) }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(categoryColor(task.category), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconFor(task.category),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    task.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(task)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        progressLine(task),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    val detail = rightDetail(task)
                    if (detail.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(38.dp)) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "More actions",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuItem("Details", Icons.Default.Info) { closeMenuThen(onOpenDetail) }
                    when (task.state) {
                        DownloadState.RUNNING, DownloadState.QUEUED -> {
                            MenuItem("Pause", Icons.Default.Pause) { closeMenuThen { vm.pause(task) } }
                            MenuItem("Cancel", Icons.Default.Close) { closeMenuThen { vm.cancel(task) } }
                            MenuItem("Delete", Icons.Default.Delete) { closeMenuThen { onDeleteRequest(task) } }
                        }
                        DownloadState.PAUSED -> {
                            MenuItem("Resume", Icons.Default.PlayArrow) { closeMenuThen { vm.resume(task) } }
                            MenuItem("Cancel", Icons.Default.Close) { closeMenuThen { vm.cancel(task) } }
                            MenuItem("Delete", Icons.Default.Delete) { closeMenuThen { onDeleteRequest(task) } }
                        }
                        DownloadState.FAILED, DownloadState.CANCELED -> {
                            MenuItem("Retry", Icons.Default.Refresh) { closeMenuThen { vm.retry(task) } }
                            MenuItem("Delete", Icons.Default.Delete) { closeMenuThen { onDeleteRequest(task) } }
                        }
                        DownloadState.COMPLETED -> {
                            MenuItem("Open", Icons.Default.OpenInNew) { closeMenuThen { vm.open(task) } }
                            MenuItem("Share", Icons.Default.Share) { closeMenuThen { vm.share(task) } }
                            MenuItem("Download again", Icons.Default.Refresh) { closeMenuThen { vm.redownload(task) } }
                            MenuItem("Delete", Icons.Default.Delete) { closeMenuThen { onDeleteRequest(task) } }
                        }
                    }
                }
            }
        }
        if (task.state == DownloadState.RUNNING || task.state == DownloadState.PAUSED ||
            task.state == DownloadState.QUEUED
        ) {
            if (task.totalBytes > 0) {
                LinearProgressIndicator(
                    progress = { task.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
        W4ndmrDivider()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadDetailSheet(
    task: DownloadTask,
    vm: DownloadsViewModel,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var requestHeaders by remember(task.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var requestLoaded by remember(task.id) { mutableStateOf(false) }
    var editingRequest by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(task.id, task.headersJson) {
        requestHeaders = runCatching { vm.headersFor(task) }.getOrDefault(emptyMap())
        requestLoaded = true
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        task.fileName,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${task.category.replaceFirstChar { it.uppercase() }} • ${task.streamType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close details")
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip(task)
                Spacer(Modifier.width(8.dp))
                Text(
                    progressLine(task),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            if (task.totalBytes > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { task.progressFraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }

            DetailSection("Overview") {
                DetailRow("Size", if (task.totalBytes > 0) formatBytes(task.totalBytes) else "Unknown")
                DetailRow("Downloaded", formatBytes(task.downloadedBytes))
                if (task.speedBps > 0) DetailRow("Speed", formatSpeed(task.speedBps))
                if (task.state == DownloadState.RUNNING && task.speedBps > 0 && task.totalBytes > task.downloadedBytes) {
                    DetailRow("Remaining", formatEta((task.totalBytes - task.downloadedBytes) / task.speedBps))
                }
                DetailRow("Segments", task.segmentCount.toString())
                DetailRow("Resumable", if (task.supportsRanges || task.streamType != "FILE") "Yes" else "No")
                if (task.retryCount > 0) DetailRow("Retries", task.retryCount.toString())
            }

            DetailSection("Source") {
                DetailRow("URL", task.url, maxLines = 3)
                if (!task.referer.isNullOrBlank()) DetailRow("Referer", task.referer, maxLines = 2)
            }

            DetailSection("Request") {
                DetailRow(
                    "User-Agent",
                    task.userAgent?.takeIf { it.isNotBlank() } ?: "App default",
                    maxLines = 3
                )
                DetailRow(
                    "Headers",
                    when {
                        !requestLoaded -> "Loading…"
                        requestHeaders.isEmpty() -> "None"
                        else -> "${requestHeaders.size} configured"
                    }
                )
                requestHeaders.forEach { (name, value) ->
                    DetailRow(name, value, maxLines = 2)
                }
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { editingRequest = true }, enabled = requestLoaded) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit headers and user agent")
                }
            }

            DetailSection("Storage") {
                DetailRow("Location", task.filePath ?: task.dirPath ?: "Not saved yet", maxLines = 3)
                DetailRow("MIME type", task.mimeType ?: "Unknown")
            }

            DetailSection("Checksums") {
                DetailRow("MD5", task.hashMd5 ?: "Not calculated", maxLines = 2)
                DetailRow("SHA-256", task.hashSha256 ?: "Not calculated", maxLines = 3)
                if (task.state == DownloadState.COMPLETED &&
                    (task.hashMd5 == null || task.hashSha256 == null)
                ) {
                    TextButton(onClick = { vm.computeHashes(task) }) {
                        Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Calculate checksums")
                    }
                }
            }

            DetailSection("Timeline") {
                DetailRow("Created", formatDate(task.createdAt))
                DetailRow("Updated", formatDate(task.updatedAt))
                task.completedAt?.let { DetailRow("Completed", formatDate(it)) }
            }

            if (!task.error.isNullOrBlank()) {
                DetailSection("Error") {
                    Text(
                        task.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            DetailActions(
                task = task,
                vm = vm,
                onDismiss = onDismiss,
                onDeleteRequest = onDeleteRequest
            )
        }
    }
    if (editingRequest) {
        RequestEditorDialog(
            initialUserAgent = task.userAgent,
            initialHeaders = requestHeaders,
            onDismiss = { editingRequest = false },
            onSave = { userAgent, headers ->
                vm.updateRequest(task, userAgent, headers)
                editingRequest = false
            }
        )
    }
}

@Composable
private fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(16.dp))
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(4.dp))
    W4ndmrDivider()
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), content = content)
}

@Composable
private fun DetailRow(label: String, value: String, maxLines: Int = 2) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(92.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailActions(
    task: DownloadTask,
    vm: DownloadsViewModel,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    when (task.state) {
        DownloadState.RUNNING, DownloadState.QUEUED -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailAction("Pause", Icons.Default.Pause, { vm.pause(task) }, Modifier.weight(1f))
                DetailAction("Cancel", Icons.Default.Close, { vm.cancel(task) }, Modifier.weight(1f), primary = false)
            }
            Spacer(Modifier.height(8.dp))
            DetailAction("Delete download", Icons.Default.Delete, onDeleteRequest, Modifier.fillMaxWidth(), primary = false, destructive = true)
        }
        DownloadState.PAUSED -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailAction("Resume", Icons.Default.PlayArrow, { vm.resume(task) }, Modifier.weight(1f))
                DetailAction("Cancel", Icons.Default.Close, { vm.cancel(task) }, Modifier.weight(1f), primary = false)
            }
            Spacer(Modifier.height(8.dp))
            DetailAction("Delete download", Icons.Default.Delete, onDeleteRequest, Modifier.fillMaxWidth(), primary = false, destructive = true)
        }
        DownloadState.FAILED, DownloadState.CANCELED -> {
            DetailAction("Retry download", Icons.Default.Refresh, { vm.retry(task) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DetailAction("Delete download", Icons.Default.Delete, onDeleteRequest, Modifier.fillMaxWidth(), primary = false, destructive = true)
        }
        DownloadState.COMPLETED -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailAction("Open", Icons.Default.OpenInNew, { onDismiss(); vm.open(task) }, Modifier.weight(1f))
                DetailAction("Share", Icons.Default.Share, { onDismiss(); vm.share(task) }, Modifier.weight(1f), primary = false)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailAction("Download again", Icons.Default.Refresh, { onDismiss(); vm.redownload(task) }, Modifier.weight(1f), primary = false)
                DetailAction("Delete", Icons.Default.Delete, onDeleteRequest, Modifier.weight(1f), primary = false, destructive = true)
            }
        }
    }
}

@Composable
private fun DetailAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    destructive: Boolean = false
) {
    if (primary) {
        Button(onClick = onClick, modifier = modifier) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            colors = if (destructive) {
                ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            } else {
                ButtonDefaults.outlinedButtonColors()
            }
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun StatusChip(task: DownloadTask) {
    val color = statusColor(task)
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            stateLabel(task),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = onClick
    )
}

private fun progressLine(task: DownloadTask): String = when (task.state) {
    DownloadState.RUNNING, DownloadState.PAUSED -> {
        if (task.totalBytes > 0) {
            "${(task.progressFraction * 100).toInt()}% • ${formatBytes(task.totalBytes)}"
        } else {
            "${formatBytes(task.downloadedBytes)} downloaded"
        }
    }
    DownloadState.QUEUED -> "Waiting to start"
    DownloadState.COMPLETED -> "100% • ${formatBytes(if (task.totalBytes > 0) task.totalBytes else task.downloadedBytes)}"
    DownloadState.FAILED -> task.error ?: "Download failed"
    DownloadState.CANCELED -> "Canceled"
    else -> task.state.lowercase()
}

private fun rightDetail(task: DownloadTask): String = when (task.state) {
    DownloadState.RUNNING -> {
        val eta = if (task.speedBps > 0 && task.totalBytes > task.downloadedBytes) {
            formatEta((task.totalBytes - task.downloadedBytes) / task.speedBps)
        } else {
            ""
        }
        eta.ifEmpty { formatSpeed(task.speedBps) }
    }
    DownloadState.PAUSED -> formatEta((task.updatedAt - task.createdAt) / 1000)
    DownloadState.COMPLETED -> {
        val elapsed = ((task.completedAt ?: task.updatedAt) - task.createdAt) / 1000
        formatEta(elapsed).ifEmpty { formatDate(task.completedAt ?: task.updatedAt).substringAfter(" ") }
    }
    else -> ""
}

private fun stateLabel(task: DownloadTask): String = when (task.state) {
    DownloadState.RUNNING -> "Downloading"
    DownloadState.QUEUED -> "Queued"
    DownloadState.PAUSED -> "Paused"
    DownloadState.COMPLETED -> "Completed"
    DownloadState.FAILED -> "Error"
    DownloadState.CANCELED -> "Canceled"
    else -> task.state
}

@Composable
private fun statusColor(task: DownloadTask): Color = when (task.state) {
    DownloadState.COMPLETED -> MaterialTheme.colorScheme.onSurfaceVariant
    DownloadState.RUNNING -> MaterialTheme.colorScheme.primary
    DownloadState.PAUSED -> MaterialTheme.colorScheme.tertiary
    DownloadState.FAILED -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun categoryColor(category: String): Color = when (category) {
    "videos" -> W4ndmrRed
    "music" -> W4ndmrTeal
    "images" -> W4ndmrAmber
    "documents" -> Color(0xFF3D7FC4)
    "apks" -> W4ndmrGreen
    "archives" -> Color(0xFFB26A00)
    else -> Color(0xFF6E6A75)
}

private fun iconFor(category: String): ImageVector = when (category) {
    "videos" -> Icons.Default.Movie
    "music" -> Icons.Default.MusicNote
    "images" -> Icons.Default.Image
    "documents" -> Icons.Default.Description
    "apks" -> Icons.Default.Apps
    "archives" -> Icons.Default.Folder
    else -> Icons.Default.InsertDriveFile
}

@Composable
private fun ScheduledDownloadsCard(
    scheduled: List<ScheduledDownload>,
    onCancel: (Long) -> Unit
) {
    if (scheduled.isEmpty()) return
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Scheduled (${scheduled.size})",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
            }
            scheduled.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.fileName ?: item.url.substringAfterLast('/').ifEmpty { item.url },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            buildString {
                                append(formatDate(item.startAt))
                                if (item.repeatDaily) append(" · daily")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onCancel(item.id) }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancel scheduled download",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
