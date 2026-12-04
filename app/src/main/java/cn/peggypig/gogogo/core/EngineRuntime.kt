package cn.peggypig.gogogo.core

import android.content.Context
import android.os.SystemClock
import android.system.Os
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.CertKind
import cn.peggypig.gogogo.data.CertRepository
import cn.peggypig.gogogo.data.ConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class EngineRuntime(
    context: Context,
    private val configRepository: ConfigRepository,
    private val certRepository: CertRepository,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val logWriter = LogFileWriter(File(appContext.filesDir, "logs"))

    private val _status = MutableStateFlow(
        EngineStatus(message = appContext.getString(R.string.engine_stopped)),
    )
    val status: StateFlow<EngineStatus> = _status.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private var process: Process? = null
    private var readerJob: Job? = null
    private var monitorJob: Job? = null

    @Volatile
    private var stopRequested = false

    @Volatile
    private var runId = 0

    private var lastConfig: AppConfig? = null
    private var consecutiveFailures = 0

    fun binaryFile(): File = CliCommand.binary(appContext)

    fun logFile(): File = logWriter.file

    fun clearLogs() {
        logWriter.clear()
        _logs.value = emptyList()
    }

    fun setError(message: String) {
        _status.update {
            it.copy(
                state = EngineState.ERROR,
                message = message,
                pid = null,
            )
        }
    }

    suspend fun validate(config: AppConfig): String? = withContext(Dispatchers.IO) {
        config.validate(appContext.resources) ?: validateCertificates(config)
    }

    suspend fun start(config: AppConfig) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                consecutiveFailures = 0
                stopRequested = false
                startLocked(config)
            }
        }
    }

    suspend fun stop() {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                stopLocked()
            }
        }
    }

    suspend fun restart(config: AppConfig? = null) {
        val target = config ?: lastConfig ?: configRepository.current()
        stop()
        start(target)
    }

    suspend fun cliVersion(): String = withContext(Dispatchers.IO) {
        val binary = binaryFile()
        if (!binary.isFile) {
            return@withContext appContext.getString(
                R.string.diagnostics_binary_missing,
                binary.absolutePath,
            )
        }
        if (!binary.canExecute()) {
            return@withContext appContext.getString(
                R.string.diagnostics_binary_not_executable,
                binary.absolutePath,
            )
        }

        runCatching {
            val versionProcess = ProcessBuilder(binary.absolutePath, "version")
                .redirectErrorStream(true)
                .start()
            val output = versionProcess.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = versionProcess.waitFor()
            buildString {
                if (output.isNotEmpty()) {
                    append(output)
                    append('\n')
                }
                append("exit=")
                append(exitCode)
            }
        }.getOrElse {
            appContext.getString(R.string.diagnostics_run_failed, it.message ?: "")
        }
    }

    suspend fun resolveRelayForDiagnostics(host: String): String = withContext(Dispatchers.IO) {
        runCatching {
            InetAddress.getAllByName(CliCommand.normalizeHost(host)).joinToString("\n") { address ->
                val family = when (address) {
                    is Inet4Address -> "IPv4"
                    is Inet6Address -> "IPv6"
                    else -> "IP"
                }
                "${address.hostAddress} ($family)"
            }
        }.getOrElse { appContext.getString(R.string.diagnostics_resolve_failed, it.message ?: "") }
    }

    fun binaryStatus(): BinaryStatus {
        val file = binaryFile()
        return BinaryStatus(
            path = file.absolutePath,
            exists = file.isFile,
            executable = file.canExecute(),
        )
    }

    private suspend fun startLocked(config: AppConfig) {
        if (process?.isAlive == true) return

        val validationError = config.validate(appContext.resources) ?: validateCertificates(config)
        if (validationError != null) {
            setError(validationError)
            return
        }

        stopRequested = false
        runId += 1
        val myRun = runId
        lastConfig = config
        _status.value = EngineStatus(
            state = EngineState.STARTING,
            message = appContext.getString(R.string.engine_resolving),
            relayAddress = "${config.relayHost}:${config.relayPort}",
            startedAt = System.currentTimeMillis(),
        )
        appendSystem("starting ${binaryFile().absolutePath}")

        val address = runCatching { resolve(config.relayHost) }
            .getOrElse {
                setError(appContext.getString(R.string.engine_resolve_failed, it.message ?: ""))
                return
            }

        _status.update {
            it.copy(
                resolvedIp = address.hostAddress,
                message = appContext.getString(R.string.engine_starting_cli),
            )
        }

        val command = CliCommand.build(appContext, config, address)
        val builder = ProcessBuilder(command)
            .directory(appContext.filesDir)
            .redirectErrorStream(true)
        builder.environment()["HOME"] = appContext.filesDir.absolutePath
        builder.environment()["TMPDIR"] = appContext.cacheDir.absolutePath

        val started = runCatching { builder.start() }
            .getOrElse {
                setError(appContext.getString(R.string.engine_exec_failed, it.message ?: ""))
                return
            }

        process = started
        val startedAt = SystemClock.elapsedRealtime()
        _status.update {
            it.copy(
                state = EngineState.STARTING,
                message = appContext.getString(R.string.engine_cli_started),
                pid = processId(started),
                lastExitCode = null,
            )
        }

        val reader = scope.launch {
            runCatching {
                started.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> handleLine(line) }
                }
            }
        }
        readerJob = reader

        monitorJob = scope.launch {
            val exitCode = runCatching { started.waitFor() }.getOrElse { -1 }
            reader.join()
            if (runId != myRun) return@launch

            process = null
            val lifetime = SystemClock.elapsedRealtime() - startedAt

            if (stopRequested) {
                _status.update {
                    it.copy(
                        state = EngineState.STOPPED,
                        message = appContext.getString(R.string.engine_stopped),
                        pid = null,
                    )
                }
                return@launch
            }

            if (lifetime > 30_000) {
                consecutiveFailures = 0
            }
            consecutiveFailures += 1
            appendSystem("CLI exited with code $exitCode")
            _status.update {
                it.copy(
                    state = EngineState.RECONNECTING,
                    message = appContext.getString(R.string.engine_exited_restarting, exitCode),
                    pid = null,
                    lastExitCode = exitCode,
                    connectedAt = null,
                )
            }

            if (consecutiveFailures <= 3) {
                val restartDelay = (1_000L shl (consecutiveFailures - 1)).coerceAtMost(30_000L)
                appendSystem("restarting in ${restartDelay}ms")
                _status.update {
                    it.copy(
                        message = appContext.getString(
                            R.string.engine_exited_countdown,
                            exitCode,
                            restartDelay / 1000,
                        )
                    )
                }
                delay(restartDelay)
                if (runId == myRun && !stopRequested) {
                    lastConfig?.let { startLocked(it) }
                }
            } else {
                setError(appContext.getString(R.string.engine_restart_given_up))
            }
        }
    }

    private fun stopLocked() {
        stopRequested = true
        runId += 1
        val running = process
        if (running == null) {
            _status.update {
                it.copy(
                    state = EngineState.STOPPED,
                    message = appContext.getString(R.string.engine_stopped),
                    pid = null,
                )
            }
            return
        }

        _status.update {
            it.copy(
                state = EngineState.STOPPING,
                message = appContext.getString(R.string.engine_stopping),
            )
        }
        running.destroy()
        if (!running.waitFor(5, TimeUnit.SECONDS)) {
            running.destroyForcibly()
            running.waitFor(2, TimeUnit.SECONDS)
        }
        readerJob?.cancel()
        process = null
        _status.update {
            it.copy(
                state = EngineState.STOPPED,
                message = appContext.getString(R.string.engine_stopped),
                pid = null,
                lastExitCode = runCatching { running.exitValue() }.getOrNull(),
            )
        }
    }

    private fun validateCertificates(config: AppConfig): String? {
        certRepository.ensureDir()
        val snapshot = certRepository.snapshotBlocking()

        if (snapshot.missing.isNotEmpty()) {
            val names = snapshot.missing.joinToString(appContext.getString(R.string.list_separator)) {
                appContext.getString(it.titleRes)
            }
            return appContext.getString(R.string.engine_error_missing_certs, names)
        }
        val readError = snapshot.clientCertError ?: snapshot.clientKeyError ?: snapshot.caError
        if (readError != null) {
            return appContext.getString(R.string.engine_error_cert_read, readError)
        }

        val clientCert = snapshot.clientCert
            ?: return appContext.getString(R.string.engine_error_client_cert_unavailable)
        if (clientCert.isCa) {
            return appContext.getString(R.string.engine_error_client_cert_is_ca)
        }
        if (clientCert.cn != config.clientName) {
            val cn = clientCert.cn ?: appContext.getString(R.string.engine_error_cn_missing)
            return appContext.getString(R.string.engine_error_client_name_cn, cn)
        }
        if (clientCert.isExpired()) {
            return appContext.getString(R.string.engine_error_client_cert_expired)
        }

        val ca = snapshot.ca ?: return appContext.getString(R.string.engine_error_ca_unavailable)
        if (!ca.isCa) return appContext.getString(R.string.engine_error_ca_not_ca)
        if (ca.isExpired()) {
            return appContext.getString(R.string.engine_error_ca_expired)
        }

        if (snapshot.clientKey == null) {
            return appContext.getString(R.string.engine_error_key_unavailable)
        }

        runCatching {
            Os.chmod(certRepository.fileFor(CertKind.CLIENT_KEY).absolutePath, 384)
        }
        return null
    }

    private fun processId(process: Process): Long? = runCatching {
        process.javaClass.getMethod("pid").invoke(process) as? Long
    }.getOrNull()

    private fun resolve(host: String): InetAddress {
        val addresses = InetAddress.getAllByName(CliCommand.normalizeHost(host))
        if (addresses.isEmpty()) {
            throw IllegalArgumentException(appContext.getString(R.string.engine_error_no_address))
        }
        return addresses.firstOrNull { it is Inet4Address } ?: addresses.first()
    }

    private fun handleLine(line: String) {
        if (line.isBlank()) return
        val entry = LogParser.parse(line)
        logWriter.append(line)
        _logs.update { current ->
            (current + entry).takeLast(MAX_LOG_LINES)
        }

        when (entry.message) {
            "forward listening" -> {
                _status.update { current ->
                    if (current.state == EngineState.STARTING || current.state == EngineState.LISTENING) {
                        current.copy(
                            state = EngineState.LISTENING,
                            message = appContext.getString(R.string.engine_listening_connecting),
                        )
                    } else {
                        current
                    }
                }
            }

            "connected to relay" -> {
                consecutiveFailures = 0
                _status.update {
                    it.copy(
                        state = EngineState.CONNECTED,
                        message = appContext.getString(R.string.engine_connected),
                        connectedAt = System.currentTimeMillis(),
                    )
                }
            }

            "relay connection failed" -> {
                val error = entry.attrs["error"]?.takeIf { it.isNotBlank() }
                _status.update {
                    it.copy(
                        state = EngineState.RECONNECTING,
                        message = error ?: appContext.getString(R.string.engine_relay_failed),
                        connectedAt = null,
                    )
                }
            }

            "relay connection lost" -> {
                _status.update {
                    it.copy(
                        state = EngineState.RECONNECTING,
                        message = appContext.getString(R.string.engine_relay_lost),
                        connectedAt = null,
                    )
                }
            }
        }
    }

    private fun appendSystem(message: String) {
        val entry = LogEntry(
            timeMillis = System.currentTimeMillis(),
            level = "APP",
            message = message,
            raw = "[app] $message",
        )
        logWriter.append("[app] $message")
        _logs.update { current ->
            (current + entry).takeLast(MAX_LOG_LINES)
        }
    }

    companion object {
        private const val MAX_LOG_LINES = 2_000
    }
}
