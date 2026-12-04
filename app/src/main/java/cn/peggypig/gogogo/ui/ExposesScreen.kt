package cn.peggypig.gogogo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.EngineState
import cn.peggypig.gogogo.core.EngineStatus
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.EXPOSE_MODES
import cn.peggypig.gogogo.data.ExposeRule
import cn.peggypig.gogogo.data.isValidClientName
import cn.peggypig.gogogo.data.isValidExposeMode
import cn.peggypig.gogogo.data.isValidServiceName

@Composable
fun ExposesScreen(
    modifier: Modifier,
    config: AppConfig,
    status: EngineStatus,
    onSaveExposes: (List<ExposeRule>) -> Unit,
    onSaveAllowClients: (List<String>) -> Unit,
    onMessage: (String) -> Unit,
) {
    var editorVisible by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingRule by remember { mutableStateOf<ExposeRule?>(null) }
    var allowEditorVisible by remember { mutableStateOf(false) }
    val deletedMessage = stringResource(R.string.msg_expose_deleted)
    val allowSavedMessage = stringResource(R.string.msg_allow_clients_saved)

    val running = status.state != EngineState.STOPPED && status.state != EngineState.ERROR

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (running) {
            item {
                Text(
                    text = stringResource(R.string.exposes_running_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.exposes_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.exposes_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = {
                        editingIndex = null
                        editingRule = null
                        editorVisible = true
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.exposes_add))
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.allow_clients_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (config.allowClients.isEmpty()) {
                                stringResource(R.string.allow_clients_any)
                            } else {
                                config.allowClients.joinToString(", ")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { allowEditorVisible = true }) {
                        Text(stringResource(R.string.allow_clients_edit))
                    }
                }
            }
        }

        if (config.exposes.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.exposes_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.exposes_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        itemsIndexed(config.exposes, key = { _, rule -> rule.serviceName }) { index, rule ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.serviceName,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "→ ${rule.target}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "mode: ${rule.mode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = {
                            editingIndex = index
                            editingRule = rule
                            editorVisible = true
                        }
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.exposes_edit),
                        )
                    }
                    IconButton(
                        onClick = {
                            onSaveExposes(config.exposes.filterIndexed { i, _ -> i != index })
                            onMessage(deletedMessage)
                        }
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.exposes_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.exposes_target_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (editorVisible) {
        ExposeEditorDialog(
            initial = editingRule,
            editingIndex = editingIndex,
            exposes = config.exposes,
            onDismiss = { editorVisible = false },
            onSave = { rule ->
                val updated = config.exposes.toMutableList()
                val index = editingIndex
                if (index == null) {
                    updated.add(rule)
                } else {
                    updated[index] = rule
                }
                onSaveExposes(updated)
                editorVisible = false
            },
        )
    }

    if (allowEditorVisible) {
        AllowClientsDialog(
            initial = config.allowClients,
            onDismiss = { allowEditorVisible = false },
            onSave = { clients ->
                onSaveAllowClients(clients)
                allowEditorVisible = false
                onMessage(allowSavedMessage)
            },
        )
    }
}

@Composable
private fun ExposeEditorDialog(
    initial: ExposeRule?,
    editingIndex: Int?,
    exposes: List<ExposeRule>,
    onDismiss: () -> Unit,
    onSave: (ExposeRule) -> Unit,
) {
    var serviceName by remember(initial) {
        mutableStateOf(initial?.serviceName ?: "")
    }
    var host by remember(initial) {
        mutableStateOf(initial?.host ?: "127.0.0.1")
    }
    var portText by remember(initial) {
        mutableStateOf(initial?.port?.toString() ?: "")
    }
    var mode by remember(initial) {
        mutableStateOf(initial?.mode ?: "auto")
    }
    var error by remember(initial) { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) {
                        R.string.exposes_dialog_add_title
                    } else {
                        R.string.exposes_dialog_edit_title
                    }
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = serviceName,
                    onValueChange = {
                        serviceName = it.trim()
                        error = null
                    },
                    label = { Text(stringResource(R.string.exposes_service_name)) },
                    supportingText = { Text(stringResource(R.string.exposes_service_name_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = host,
                    onValueChange = {
                        host = it.trim()
                        error = null
                    },
                    label = { Text(stringResource(R.string.exposes_host)) },
                    supportingText = { Text(stringResource(R.string.exposes_host_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = {
                        portText = it.filter(Char::isDigit).take(5)
                        error = null
                    },
                    label = { Text(stringResource(R.string.exposes_port)) },
                    supportingText = { Text(stringResource(R.string.exposes_port_hint)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.exposes_mode),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EXPOSE_MODES.forEach { candidate ->
                            FilterChip(
                                selected = mode == candidate,
                                onClick = {
                                    mode = candidate
                                    error = null
                                },
                                label = { Text(candidate) },
                            )
                        }
                    }
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val port = portText.toIntOrNull()
                    val trimmedHost = host.trim()
                    error = when {
                        !isValidServiceName(serviceName) ->
                            context.getString(R.string.exposes_error_service)

                        exposes.withIndex().any { (index, rule) ->
                            index != editingIndex && rule.serviceName == serviceName
                        } -> context.getString(
                            R.string.exposes_error_service_in_use,
                            serviceName,
                        )

                        trimmedHost.isEmpty() ||
                            trimmedHost.any { it.isWhitespace() } ||
                            trimmedHost.contains('/') ||
                            trimmedHost.contains('\\') ->
                            context.getString(R.string.exposes_error_host)

                        port == null || port !in 1..65535 ->
                            context.getString(R.string.exposes_error_port)

                        !isValidExposeMode(mode) ->
                            context.getString(R.string.error_expose_mode_invalid, 1)

                        else -> null
                    }
                    if (error == null && port != null) {
                        onSave(
                            ExposeRule(
                                serviceName = serviceName,
                                host = trimmedHost,
                                port = port,
                                mode = mode,
                            )
                        )
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun AllowClientsDialog(
    initial: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial.joinToString(", ")) }
    var error by remember(initial) { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.allow_clients_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.allow_clients_title)) },
                    supportingText = { Text(stringResource(R.string.allow_clients_hint)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val names = text
                        .replace('，', ',')
                        .split(',', ' ', '\n', '\t')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    val seen = mutableSetOf<String>()
                    var message: String? = null
                    for (name in names) {
                        if (!isValidClientName(name)) {
                            message = context.getString(R.string.allow_clients_error, name)
                            break
                        }
                        if (!seen.add(name)) {
                            message = context.getString(R.string.allow_clients_duplicate, name)
                            break
                        }
                    }
                    if (message != null) {
                        error = message
                    } else {
                        onSave(names)
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
