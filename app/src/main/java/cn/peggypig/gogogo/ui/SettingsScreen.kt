package cn.peggypig.gogogo.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.peggypig.gogogo.BuildConfig
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.BinaryStatus
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.CertInfo
import cn.peggypig.gogogo.data.CertKind
import cn.peggypig.gogogo.data.CertSnapshot
import cn.peggypig.gogogo.data.KeyInfo

@Composable
fun SettingsScreen(
    modifier: Modifier,
    config: AppConfig,
    certSnapshot: CertSnapshot,
    binaryStatus: BinaryStatus,
    diagnosticOutput: String,
    onSave: (AppConfig) -> Unit,
    onImportCertificate: (Uri, CertKind) -> Unit,
    onDeleteCertificate: (CertKind) -> Unit,
    onRunVersion: () -> Unit,
    onResolveRelay: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var relayHost by remember(config) { mutableStateOf(config.relayHost) }
    var relayPort by remember(config) { mutableStateOf(config.relayPort.toString()) }
    var serverName by remember(config) { mutableStateOf(config.serverName) }
    var clientName by remember(config) { mutableStateOf(config.clientName) }
    var directEnabled by remember(config) { mutableStateOf(config.directEnabled) }
    var formError by remember(config) { mutableStateOf<String?>(null) }

    var pendingKind by remember { mutableStateOf<CertKind?>(null) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val kind = pendingKind
        pendingKind = null
        if (uri != null && kind != null) {
            onImportCertificate(uri, kind)
        }
    }
    val launchImport: (CertKind) -> Unit = { kind ->
        pendingKind = kind
        importLauncher.launch(arrayOf("*/*"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionTitle(
                title = stringResource(R.string.settings_connection_title),
                subtitle = stringResource(R.string.settings_connection_subtitle),
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = relayHost,
                        onValueChange = {
                            relayHost = it.trim()
                            formError = null
                        },
                        label = { Text(stringResource(R.string.settings_relay_host)) },
                        supportingText = { Text(stringResource(R.string.settings_relay_host_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = relayPort,
                        onValueChange = {
                            relayPort = it.filter(Char::isDigit).take(5)
                            formError = null
                        },
                        label = { Text(stringResource(R.string.settings_relay_port)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = serverName,
                        onValueChange = {
                            serverName = it.trim()
                            formError = null
                        },
                        label = { Text(stringResource(R.string.settings_server_name)) },
                        supportingText = { Text(stringResource(R.string.settings_server_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = clientName,
                        onValueChange = {
                            clientName = it.trim().lowercase()
                            formError = null
                        },
                        label = { Text(stringResource(R.string.settings_client_name)) },
                        supportingText = { Text(stringResource(R.string.settings_client_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_direct_title),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = stringResource(R.string.settings_direct_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = directEnabled,
                            onCheckedChange = { directEnabled = it },
                        )
                    }

                    if (formError != null) {
                        Text(
                            text = formError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }

                    Button(
                        onClick = {
                            val port = relayPort.toIntOrNull()
                            val candidate = config.copy(
                                relayHost = relayHost.trim(),
                                relayPort = port ?: 0,
                                serverName = serverName.trim(),
                                clientName = clientName.trim(),
                                directEnabled = directEnabled,
                            )
                            val error = when {
                                port == null -> context.getString(R.string.settings_error_port_numeric)
                                else -> candidate.validateConnection(context.resources)
                            }
                            if (error != null) {
                                formError = error
                            } else {
                                onSave(candidate)
                                formError = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.settings_save_connection))
                    }

                    Text(
                        text = stringResource(R.string.settings_restart_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = stringResource(R.string.settings_certificates_title),
                subtitle = stringResource(R.string.settings_certificates_subtitle),
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    CertificateRow(
                        title = stringResource(R.string.cert_client_cert),
                        info = certSnapshot.clientCert,
                        error = certSnapshot.clientCertError,
                        hasFile = certSnapshot.clientCert != null || certSnapshot.clientCertError != null,
                        onImport = { launchImport(CertKind.CLIENT_CERT) },
                        onDelete = { onDeleteCertificate(CertKind.CLIENT_CERT) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    CertificateRow(
                        title = stringResource(R.string.cert_client_key),
                        keyInfo = certSnapshot.clientKey,
                        error = certSnapshot.clientKeyError,
                        hasFile = certSnapshot.clientKey != null || certSnapshot.clientKeyError != null,
                        onImport = { launchImport(CertKind.CLIENT_KEY) },
                        onDelete = { onDeleteCertificate(CertKind.CLIENT_KEY) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    CertificateRow(
                        title = stringResource(R.string.cert_ca),
                        info = certSnapshot.ca,
                        error = certSnapshot.caError,
                        hasFile = certSnapshot.ca != null || certSnapshot.caError != null,
                        onImport = { launchImport(CertKind.CA) },
                        onDelete = { onDeleteCertificate(CertKind.CA) },
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = stringResource(R.string.settings_diagnostics_title),
                subtitle = stringResource(R.string.settings_diagnostics_subtitle),
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiagnosticLine(
                        label = stringResource(R.string.diagnostics_binary),
                        value = binaryStatus.path,
                    )
                    DiagnosticLine(
                        label = stringResource(R.string.diagnostics_exists),
                        value = if (binaryStatus.exists) {
                            stringResource(R.string.value_yes)
                        } else {
                            stringResource(R.string.value_no)
                        },
                    )
                    DiagnosticLine(
                        label = stringResource(R.string.diagnostics_executable),
                        value = if (binaryStatus.executable) {
                            stringResource(R.string.value_yes)
                        } else {
                            stringResource(R.string.value_no)
                        },
                    )
                    DiagnosticLine(
                        label = stringResource(R.string.diagnostics_app_version),
                        value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onRunVersion) {
                            Text(stringResource(R.string.diagnostics_run_version))
                        }
                        OutlinedButton(onClick = onResolveRelay) {
                            Text(stringResource(R.string.diagnostics_resolve_relay))
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            runCatching { context.startActivity(intent) }
                                .onFailure {
                                    onMessage(it.message ?: "")
                                }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.diagnostics_battery_settings))
                    }

                    if (diagnosticOutput.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = diagnosticOutput,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.settings_about_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CertificateRow(
    title: String,
    info: CertInfo? = null,
    keyInfo: KeyInfo? = null,
    error: String?,
    hasFile: Boolean,
    onImport: () -> Unit,
    onDelete: () -> Unit,
) {
    val expired = info?.isExpired() == true
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onImport) {
                Text(stringResource(R.string.cert_import))
            }
            if (hasFile) {
                TextButton(onClick = onDelete) {
                    Text(
                        text = stringResource(R.string.cert_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        when {
            error != null -> Text(
                text = stringResource(R.string.cert_error, error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )

            info != null -> {
                Text(
                    text = info.cn?.let { "CN=$it" } ?: info.subject,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = if (expired) {
                        stringResource(R.string.cert_expired, formatDate(info.notAfter))
                    } else {
                        stringResource(R.string.cert_valid_until, formatDate(info.notAfter))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (expired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.cert_fingerprint, shortFingerprint(info.fingerprint)),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            keyInfo != null -> {
                Text(
                    text = stringResource(R.string.cert_key_format, keyInfo.format),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.cert_fingerprint,
                        shortFingerprint(keyInfo.fingerprint),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> Text(
                text = stringResource(R.string.cert_not_imported),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f),
        )
    }
}
