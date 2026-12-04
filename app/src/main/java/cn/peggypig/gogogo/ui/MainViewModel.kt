package cn.peggypig.gogogo.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.peggypig.gogogo.GogogoApplication
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.BinaryStatus
import cn.peggypig.gogogo.core.EngineStatus
import cn.peggypig.gogogo.core.LogEntry
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.CertKind
import cn.peggypig.gogogo.data.CertRepository
import cn.peggypig.gogogo.data.CertSnapshot
import cn.peggypig.gogogo.data.ExposeRule
import cn.peggypig.gogogo.data.ForwardRule
import cn.peggypig.gogogo.service.EngineService
import java.io.File
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GogogoApplication

    val config: StateFlow<AppConfig> = app.configRepository.config.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppConfig(),
    )

    val status: StateFlow<EngineStatus> = app.engineRuntime.status
    val logs: StateFlow<List<LogEntry>> = app.engineRuntime.logs

    private val _certSnapshot = MutableStateFlow(CertSnapshot())
    val certSnapshot: StateFlow<CertSnapshot> = _certSnapshot.asStateFlow()

    private val _diagnosticOutput = MutableStateFlow("")
    val diagnosticOutput: StateFlow<String> = _diagnosticOutput.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init {
        refreshCertificates()
    }

    fun saveConfig(config: AppConfig, announce: Boolean = true) {
        viewModelScope.launch {
            app.configRepository.save(config)
            if (announce) {
                _messages.tryEmit(app.getString(R.string.msg_config_saved))
            }
        }
    }

    fun saveForwards(forwards: List<ForwardRule>) {
        saveConfig(config.value.copy(forwards = forwards))
    }

    fun saveExposes(exposes: List<ExposeRule>) {
        saveConfig(config.value.copy(exposes = exposes))
    }

    fun saveAllowClients(clients: List<String>) {
        saveConfig(config.value.copy(allowClients = clients))
    }

    fun startEngine() {
        viewModelScope.launch {
            val current = config.value
            val error = app.engineRuntime.validate(current)
            if (error != null) {
                _messages.tryEmit(error)
                return@launch
            }
            app.configRepository.save(current)
            runCatching { EngineService.start(app) }
                .onFailure {
                    _messages.tryEmit(app.getString(R.string.msg_start_failed, it.message ?: ""))
                }
        }
    }

    fun stopEngine() {
        runCatching { EngineService.stop(app) }
            .onFailure {
                _messages.tryEmit(app.getString(R.string.msg_stop_failed, it.message ?: ""))
            }
    }

    fun refreshCertificates() {
        viewModelScope.launch {
            _certSnapshot.value = app.certRepository.snapshot()
        }
    }

    fun importCertificate(uri: Uri, kind: CertKind) {
        viewModelScope.launch {
            runCatching { app.certRepository.import(uri, kind) }
                .onSuccess {
                    _certSnapshot.value = it
                    _messages.tryEmit(app.getString(R.string.msg_cert_imported, app.getString(kind.titleRes)))
                }
                .onFailure {
                    _messages.tryEmit(app.getString(R.string.msg_cert_import_failed, it.message ?: ""))
                }
        }
    }

    fun deleteCertificate(kind: CertKind) {
        viewModelScope.launch {
            runCatching { app.certRepository.delete(kind) }
                .onSuccess {
                    _certSnapshot.value = it
                    _messages.tryEmit(app.getString(R.string.msg_cert_deleted, app.getString(kind.titleRes)))
                }
                .onFailure {
                    _messages.tryEmit(app.getString(R.string.msg_cert_delete_failed, it.message ?: ""))
                }
        }
    }

    fun clearLogs() {
        app.engineRuntime.clearLogs()
    }

    fun logFile(): File = app.engineRuntime.logFile()

    fun binaryStatus(): BinaryStatus = app.engineRuntime.binaryStatus()

    fun runVersionCheck() {
        viewModelScope.launch {
            _diagnosticOutput.value = app.engineRuntime.cliVersion()
        }
    }

    fun resolveRelay() {
        viewModelScope.launch {
            val host = config.value.relayHost.ifBlank {
                _diagnosticOutput.value = app.getString(R.string.diagnostics_relay_empty)
                return@launch
            }
            _diagnosticOutput.value = app.engineRuntime.resolveRelayForDiagnostics(host)
        }
    }

    fun certificatePath(kind: CertKind): String =
        CertRepository.certDir(app).resolve(kind.fileName).absolutePath
}
