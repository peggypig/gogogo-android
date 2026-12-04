package cn.peggypig.gogogo.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.EngineState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun engineStateLabel(state: EngineState): String = when (state) {
    EngineState.STOPPED -> stringResource(R.string.state_stopped)
    EngineState.STARTING -> stringResource(R.string.state_starting)
    EngineState.LISTENING -> stringResource(R.string.state_listening)
    EngineState.CONNECTED -> stringResource(R.string.state_connected)
    EngineState.RECONNECTING -> stringResource(R.string.state_reconnecting)
    EngineState.STOPPING -> stringResource(R.string.state_stopping)
    EngineState.ERROR -> stringResource(R.string.state_error)
}

fun engineStateColor(state: EngineState): Color = when (state) {
    EngineState.STOPPED -> Color(0xFF6B7772)
    EngineState.STARTING,
    EngineState.LISTENING,
    EngineState.RECONNECTING,
    EngineState.STOPPING,
    -> Color(0xFFB26A00)

    EngineState.CONNECTED -> Color(0xFF0B7A4B)
    EngineState.ERROR -> Color(0xFFBA1A1A)
}

private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())
    .withZone(ZoneId.systemDefault())

fun formatClock(timeMillis: Long): String = clockFormatter.format(Instant.ofEpochMilli(timeMillis))

fun formatDate(timeMillis: Long): String = dateFormatter.format(Instant.ofEpochMilli(timeMillis))

fun shortFingerprint(fingerprint: String): String =
    if (fingerprint.length <= 23) fingerprint else fingerprint.take(23) + "…"
