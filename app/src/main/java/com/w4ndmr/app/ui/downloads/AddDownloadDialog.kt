package com.w4ndmr.app.ui.downloads

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.w4ndmr.app.data.net.HeaderPolicy

@Composable
fun AddDownloadDialog(
    onDismiss: () -> Unit,
    onAdd: (url: String, fileName: String?, userAgent: String?, headers: Map<String, String>) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var userAgent by remember { mutableStateOf("") }
    var headersText by remember { mutableStateOf("") }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New download") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("URL") },
                    placeholder = { Text("https://example.com/file.zip") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("File name (optional)") },
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("User-Agent (optional)") },
                    placeholder = { Text("App default") },
                    minLines = 2,
                    maxLines = 3
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = headersText,
                    onValueChange = { headersText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Request headers (optional)") },
                    placeholder = { Text("X-Api-Key: value\nAccept-Language: en-US") },
                    minLines = 4,
                    maxLines = 7,
                    supportingText = {
                        Text(
                            "One per line: Name: value. Cookie, Range, and Authorization are managed by the app.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                if (errors.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        errors.joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmedUrl = url.trim()
                if (trimmedUrl.isEmpty()) {
                    errors = listOf("Enter a download URL")
                    return@TextButton
                }
                val parsed = HeaderPolicy.parse(headersText)
                if (parsed.errors.isNotEmpty()) {
                    errors = parsed.errors
                    return@TextButton
                }
                onAdd(
                    trimmedUrl,
                    fileName.trim().takeIf { it.isNotEmpty() },
                    userAgent.trim().takeIf { it.isNotEmpty() },
                    parsed.headers
                )
            }) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
