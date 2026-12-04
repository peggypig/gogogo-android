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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import cn.peggypig.gogogo.data.ForwardRule
import cn.peggypig.gogogo.data.isValidClientName
import cn.peggypig.gogogo.data.isValidServiceName

@Composable
fun ForwardsScreen(
    modifier: Modifier,
    config: AppConfig,
    status: EngineStatus,
    onSave: (List<ForwardRule>) -> Unit,
    onMessage: (String) -> Unit,
) {
    var editorVisible by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingRule by remember { mutableStateOf<ForwardRule?>(null) }
    val deletedMessage = stringResource(R.string.msg_forward_deleted)

    val running = status.state != EngineState.STOPPED && status.state != EngineState.ERROR

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (running) {
            item {
                Text(
                    text = stringResource(R.string.forwards_running_notice),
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
                        text = stringResource(R.string.forwards_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.forwards_subtitle),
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
                    Text(stringResource(R.string.forwards_add))
                }
            }
        }

        if (config.forwards.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.forwards_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.forwards_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        itemsIndexed(config.forwards, key = { _, rule -> rule.localPort }) { index, rule ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "127.0.0.1:${rule.localPort}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "→ ${rule.targetClient}/${rule.targetService}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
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
                            contentDescription = stringResource(R.string.forwards_edit),
                        )
                    }
                    IconButton(
                        onClick = {
                            onSave(config.forwards.filterIndexed { i, _ -> i != index })
                            onMessage(deletedMessage)
                        }
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.forwards_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        item {
            AssistChip(
                onClick = { },
                label = { Text(stringResource(R.string.forwards_target_hint)) },
            )
        }
    }

    if (editorVisible) {
        ForwardEditorDialog(
            initial = editingRule,
            editingIndex = editingIndex,
            forwards = config.forwards,
            onDismiss = { editorVisible = false },
            onSave = { rule ->
                val updated = config.forwards.toMutableList()
                val index = editingIndex
                if (index == null) {
                    updated.add(rule)
                } else {
                    updated[index] = rule
                }
                onSave(updated)
                editorVisible = false
            },
        )
    }
}

@Composable
private fun ForwardEditorDialog(
    initial: ForwardRule?,
    editingIndex: Int?,
    forwards: List<ForwardRule>,
    onDismiss: () -> Unit,
    onSave: (ForwardRule) -> Unit,
) {
    var localPort by remember(initial) {
        mutableStateOf(initial?.localPort?.toString() ?: "")
    }
    var targetClient by remember(initial) {
        mutableStateOf(initial?.targetClient ?: "")
    }
    var targetService by remember(initial) {
        mutableStateOf(initial?.targetService ?: "")
    }
    var error by remember(initial) { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.forwards_dialog_add_title else R.string.forwards_dialog_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = localPort,
                    onValueChange = {
                        localPort = it.filter(Char::isDigit).take(5)
                        error = null
                    },
                    label = { Text(stringResource(R.string.forwards_local_port)) },
                    supportingText = { Text(stringResource(R.string.forwards_local_port_hint)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetClient,
                    onValueChange = {
                        targetClient = it.trim().lowercase()
                        error = null
                    },
                    label = { Text(stringResource(R.string.forwards_target_client)) },
                    supportingText = { Text(stringResource(R.string.forwards_target_client_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetService,
                    onValueChange = {
                        targetService = it.trim()
                        error = null
                    },
                    label = { Text(stringResource(R.string.forwards_target_service)) },
                    supportingText = { Text(stringResource(R.string.forwards_target_service_hint)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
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
                    val port = localPort.toIntOrNull()
                    error = when {
                        port == null || port !in 1024..65535 ->
                            context.getString(R.string.forwards_error_port_range)

                        forwards.anyIndexed { index, rule ->
                            index != editingIndex && rule.localPort == port
                        } -> context.getString(R.string.forwards_error_port_in_use, port)

                        !isValidClientName(targetClient) ->
                            context.getString(R.string.forwards_error_target_client)

                        !isValidServiceName(targetService) ->
                            context.getString(R.string.forwards_error_target_service)

                        else -> null
                    }
                    if (error == null && port != null) {
                        onSave(
                            ForwardRule(
                                localPort = port,
                                targetClient = targetClient,
                                targetService = targetService,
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

private inline fun <T> List<T>.anyIndexed(predicate: (index: Int, value: T) -> Boolean): Boolean {
    for (index in indices) {
        if (predicate(index, this[index])) return true
    }
    return false
}
