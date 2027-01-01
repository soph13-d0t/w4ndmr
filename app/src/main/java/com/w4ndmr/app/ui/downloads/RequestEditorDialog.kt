package com.w4ndmr.app.ui.downloads

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.w4ndmr.app.data.net.HeaderPolicy

@Composable
fun RequestEditorDialog(
    initialUserAgent: String?,
    initialHeaders: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (String?, Map<String, String>) -> Unit
) {
    var userAgent by remember(initialUserAgent) { mutableStateOf(initialUserAgent.orEmpty()) }
    var headersText by remember(initialHeaders) { mutableStateOf(HeaderPolicy.format(initialHeaders)) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Request settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("User-Agent") },
                    placeholder = { Text("Leave blank for the app default") },
                    minLines = 2,
                    maxLines = 4,
                    supportingText = {
                        Text(
                            "Sent with every request for this download.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = headersText,
                    onValueChange = { headersText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Request headers") },
                    placeholder = { Text("X-Api-Key: value\nAccept-Language: en-US") },
                    minLines = 5,
                    maxLines = 8,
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
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = HeaderPolicy.parse(headersText)
                if (parsed.errors.isEmpty()) {
                    onSave(userAgent.trim().takeIf { it.isNotEmpty() }, parsed.headers)
                } else {
                    errors = parsed.errors
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
