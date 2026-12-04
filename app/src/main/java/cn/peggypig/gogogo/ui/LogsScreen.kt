package cn.peggypig.gogogo.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.LogEntry
import java.io.File

private enum class LogFilter {
    ALL,
    INFO,
    WARN,
    ERROR,
    APP,
}

@Composable
fun LogsScreen(
    modifier: Modifier,
    logs: List<LogEntry>,
    logFile: File,
    onClear: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var filterName by rememberSaveable { mutableStateOf(LogFilter.ALL.name) }
    val filter = LogFilter.valueOf(filterName)
    val filtered = remember(logs, filter) {
        if (filter == LogFilter.ALL) logs else logs.filter { it.level == filter.name }
    }
    val listState = rememberLazyListState()
    val clearMessage = stringResource(R.string.logs_cleared)
    val copyMessage = stringResource(R.string.logs_copied)
    val shareEmptyMessage = stringResource(R.string.logs_share_empty)
    val shareTitle = stringResource(R.string.logs_share_title)

    LaunchedEffect(filtered.size, filter) {
        if (filtered.isNotEmpty()) {
            listState.animateScrollToItem(filtered.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, end = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.logs_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.logs_count, logs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = {
                    if (filtered.isEmpty()) {
                        onMessage(shareEmptyMessage)
                    } else {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText(
                                "gogogo logs",
                                filtered.joinToString("\n") { it.raw },
                            )
                        )
                        onMessage(copyMessage)
                    }
                }
            ) {
                Text(stringResource(R.string.logs_copy))
            }
            TextButton(
                onClick = {
                    if (!logFile.isFile || logFile.length() == 0L) {
                        onMessage(shareEmptyMessage)
                        return@TextButton
                    }
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            logFile,
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, shareTitle))
                    }.onFailure {
                        onMessage(it.message ?: shareEmptyMessage)
                    }
                }
            ) {
                Text(stringResource(R.string.logs_share))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filterName = option.name },
                    label = {
                        Text(
                            when (option) {
                                LogFilter.ALL -> stringResource(R.string.logs_filter_all)
                                LogFilter.INFO -> "INFO"
                                LogFilter.WARN -> "WARN"
                                LogFilter.ERROR -> "ERROR"
                                LogFilter.APP -> "APP"
                            }
                        )
                    },
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(top = 4.dp))

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.logs_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { "${it.timeMillis}-${it.raw.hashCode()}" }) { entry ->
                    LogRow(entry)
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = {
                    onClear()
                    onMessage(clearMessage)
                }
            ) {
                Text(stringResource(R.string.logs_clear))
            }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val levelColor = when (entry.level) {
        "ERROR" -> MaterialTheme.colorScheme.error
        "WARN" -> androidx.compose.ui.graphics.Color(0xFFB26A00)
        "APP" -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = MaterialTheme.shapes.small,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    text = formatClock(entry.timeMillis),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = entry.level,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = levelColor,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            if (entry.attrs.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = entry.attrs.entries.joinToString("  ") { "${it.key}=${it.value}" },
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
