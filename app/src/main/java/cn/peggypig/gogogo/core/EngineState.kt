package cn.peggypig.gogogo.core

enum class EngineState {
    STOPPED,
    STARTING,
    LISTENING,
    CONNECTED,
    RECONNECTING,
    STOPPING,
    ERROR,
}

data class EngineStatus(
    val state: EngineState = EngineState.STOPPED,
    val message: String = "",
    val relayAddress: String? = null,
    val resolvedIp: String? = null,
    val pid: Long? = null,
    val lastExitCode: Int? = null,
    val startedAt: Long? = null,
    val connectedAt: Long? = null,
) {
    val isRunning: Boolean
        get() = state == EngineState.STARTING ||
            state == EngineState.LISTENING ||
            state == EngineState.CONNECTED ||
            state == EngineState.RECONNECTING ||
            state == EngineState.STOPPING
}

data class LogEntry(
    val timeMillis: Long,
    val level: String,
    val message: String,
    val raw: String,
    val attrs: Map<String, String> = emptyMap(),
)

data class BinaryStatus(
    val path: String,
    val exists: Boolean,
    val executable: Boolean,
)
