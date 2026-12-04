package cn.peggypig.gogogo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.EngineState
import cn.peggypig.gogogo.core.EngineStatus
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.CertSnapshot
import cn.peggypig.gogogo.data.ExposeRule
import cn.peggypig.gogogo.data.ForwardRule

@Composable
fun HomeScreen(
    modifier: Modifier,
    config: AppConfig,
    status: EngineStatus,
    certSnapshot: CertSnapshot,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenForwards: () -> Unit,
    onOpenExposes: () -> Unit,
) {
    val configError = config.validate(LocalContext.current.resources)
    val running = status.state == EngineState.STARTING ||
        status.state == EngineState.LISTENING ||
        status.state == EngineState.CONNECTED ||
        status.state == EngineState.RECONNECTING ||
        status.state == EngineState.STOPPING

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StatusCard(
                config = config,
                status = status,
                running = running,
                onStart = onStart,
                onStop = onStop,
            )
        }

        item {
            ReadinessCard(
                config = config,
                configError = configError,
                certSnapshot = certSnapshot,
                onOpenSettings = onOpenSettings,
                onOpenForwards = onOpenForwards,
                onOpenExposes = onOpenExposes,
            )
        }

        if (config.forwards.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_forwards_title, config.forwards.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(config.forwards, key = { it.localPort }) { rule ->
                ForwardSummary(rule)
            }
        }

        if (config.exposes.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_exposes_title, config.exposes.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(config.exposes, key = { it.serviceName }) { rule ->
                ExposeSummary(rule)
            }
        }
    }
}

@Composable
private fun StatusCard(
    config: AppConfig,
    status: EngineStatus,
    running: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(engineStateColor(status.state), CircleShape),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = engineStateLabel(status.state),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                text = status.message,
                style = MaterialTheme.typography.bodyLarge,
                color = if (status.state == EngineState.ERROR) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            HorizontalDivider()

            InfoRow(
                label = stringResource(R.string.home_relay),
                value = if (config.relayHost.isBlank()) {
                    stringResource(R.string.value_not_set)
                } else {
                    "${config.relayHost}:${config.relayPort}"
                },
            )
            InfoRow(
                label = stringResource(R.string.home_server_name),
                value = config.serverName.ifBlank { config.relayHost }
                    .ifBlank { stringResource(R.string.value_not_set) },
            )
            InfoRow(
                label = stringResource(R.string.home_client_name),
                value = config.clientName.ifBlank { stringResource(R.string.value_not_set) },
            )
            status.resolvedIp?.let { ip ->
                InfoRow(stringResource(R.string.home_resolved_ip), ip)
            }
            status.pid?.let { pid ->
                InfoRow(stringResource(R.string.home_pid), pid.toString())
            }
            status.lastExitCode?.let { code ->
                InfoRow(stringResource(R.string.home_last_exit), code.toString())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (running) {
                    OutlinedButton(
                        onClick = onStop,
                        enabled = status.state != EngineState.STOPPING,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.home_stop))
                    }
                } else {
                    Button(
                        onClick = onStart,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.home_start))
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessCard(
    config: AppConfig,
    configError: String?,
    certSnapshot: CertSnapshot,
    onOpenSettings: () -> Unit,
    onOpenForwards: () -> Unit,
    onOpenExposes: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.home_checklist_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            CheckRow(
                ok = config.relayHost.isNotBlank() && config.clientName.isNotBlank(),
                text = stringResource(R.string.home_check_connection),
            )
            CheckRow(
                ok = certSnapshot.ready,
                text = if (certSnapshot.ready) {
                    stringResource(R.string.home_check_certificates_ok)
                } else {
                    stringResource(R.string.home_check_certificates_missing)
                },
            )
            CheckRow(
                ok = config.forwards.isNotEmpty() || config.exposes.isNotEmpty(),
                text = stringResource(
                    R.string.home_check_rules,
                    config.forwards.size,
                    config.exposes.size,
                ),
            )

            if (configError != null) {
                Text(
                    text = configError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.home_open_settings))
                    }
                    TextButton(onClick = onOpenForwards) {
                        Text(stringResource(R.string.home_open_forwards))
                    }
                    TextButton(onClick = onOpenExposes) {
                        Text(stringResource(R.string.home_open_exposes))
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            tint = if (ok) Color(0xFF0B7A4B) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ForwardSummary(rule: ForwardRule) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "127.0.0.1:${rule.localPort}",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "→ ${rule.targetClient}/${rule.targetService}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
private fun ExposeSummary(rule: ExposeRule) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = rule.serviceName,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "→ ${rule.target} · ${rule.mode}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
