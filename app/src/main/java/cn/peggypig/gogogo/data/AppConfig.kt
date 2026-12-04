package cn.peggypig.gogogo.data

import android.content.res.Resources
import cn.peggypig.gogogo.R
import kotlinx.serialization.Serializable

private val CLIENT_NAME = Regex("^[a-z0-9][a-z0-9-]{0,62}$")
private val SERVICE_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")

val EXPOSE_MODES = listOf("auto", "tcp", "http", "https")

fun isValidClientName(value: String): Boolean = CLIENT_NAME.matches(value)

fun isValidServiceName(value: String): Boolean = SERVICE_NAME.matches(value)

fun isValidExposeMode(value: String): Boolean = value in EXPOSE_MODES

@Serializable
data class ForwardRule(
    val localPort: Int,
    val targetClient: String,
    val targetService: String,
) {
    val listen: String
        get() = "127.0.0.1:$localPort"

    val target: String
        get() = "$targetClient/$targetService"

    val cliArgument: String
        get() = "$listen=$target"
}

@Serializable
data class ExposeRule(
    val serviceName: String,
    val host: String,
    val port: Int,
    val mode: String = "auto",
) {
    /** Host:port in a form accepted by --expose, with IPv6 brackets added. */
    val target: String
        get() {
            val bareHost = host.trim().removePrefix("[").removeSuffix("]")
            return if (bareHost.contains(':')) "[$bareHost]:$port" else "$bareHost:$port"
        }

    val cliArgument: String
        get() = "$serviceName=$target"

    /** --expose-mode only needs to be passed when overriding the auto default. */
    val modeArgument: String?
        get() = if (mode == "auto") null else "$serviceName=$mode"
}

@Serializable
data class AppConfig(
    val relayHost: String = "",
    val relayPort: Int = 7000,
    val serverName: String = "",
    val clientName: String = "",
    val directEnabled: Boolean = false,
    val forwards: List<ForwardRule> = emptyList(),
    val exposes: List<ExposeRule> = emptyList(),
    val allowClients: List<String> = emptyList(),
) {
    fun validate(resources: Resources): String? =
        validateConnection(resources) ?: validateRules(resources)

    fun validateRules(resources: Resources): String? {
        if (forwards.isEmpty() && exposes.isEmpty()) {
            return resources.getString(R.string.error_rules_required)
        }
        return validateForwards(resources) ?: validateExposes(resources)
    }

    fun validateConnection(resources: Resources): String? {
        if (relayHost.isBlank()) return resources.getString(R.string.error_relay_required)
        if (relayHost.any { it.isWhitespace() }) {
            return resources.getString(R.string.error_relay_whitespace)
        }
        if (relayHost.contains("://") || relayHost.contains('/')) {
            return resources.getString(R.string.error_relay_scheme)
        }
        if (relayHost.startsWith("[") || relayHost.endsWith("]")) {
            if (!relayHost.startsWith("[") || !relayHost.endsWith("]")) {
                return resources.getString(R.string.error_relay_ipv6_brackets)
            }
        }
        if (relayHost.count { it == ':' } == 1 && !relayHost.startsWith("[")) {
            return resources.getString(R.string.error_relay_port_in_host)
        }
        if (relayPort !in 1..65535) {
            return resources.getString(R.string.error_relay_port_range)
        }
        if (serverName.any { it.isWhitespace() } || serverName.contains('/')) {
            return resources.getString(R.string.error_server_name_invalid)
        }
        if (clientName.isBlank()) {
            return resources.getString(R.string.error_client_name_required)
        }
        if (!CLIENT_NAME.matches(clientName)) {
            return resources.getString(R.string.error_client_name_invalid)
        }
        return null
    }

    fun validateForwards(resources: Resources): String? {
        if (forwards.isEmpty()) return null

        val ports = mutableSetOf<Int>()
        forwards.forEachIndexed { index, rule ->
            val number = index + 1
            if (rule.localPort !in 1024..65535) {
                return resources.getString(R.string.error_forward_port_range, number)
            }
            if (!ports.add(rule.localPort)) {
                return resources.getString(R.string.error_forward_port_duplicate, number, rule.localPort)
            }
            if (!CLIENT_NAME.matches(rule.targetClient)) {
                return resources.getString(R.string.error_forward_target_client_invalid, number)
            }
            if (!SERVICE_NAME.matches(rule.targetService)) {
                return resources.getString(R.string.error_forward_target_service_invalid, number)
            }
        }
        return null
    }

    fun validateExposes(resources: Resources): String? {
        val serviceNames = mutableSetOf<String>()
        exposes.forEachIndexed { index, rule ->
            val number = index + 1
            if (!SERVICE_NAME.matches(rule.serviceName)) {
                return resources.getString(R.string.error_expose_service_invalid, number)
            }
            if (!serviceNames.add(rule.serviceName)) {
                return resources.getString(
                    R.string.error_expose_service_duplicate,
                    number,
                    rule.serviceName,
                )
            }
            val host = rule.host.trim()
            if (host.isEmpty() || host.any { it.isWhitespace() } || host.contains('/') || host.contains('\\')) {
                return resources.getString(R.string.error_expose_host_invalid, number)
            }
            if (rule.port !in 1..65535) {
                return resources.getString(R.string.error_expose_port_range, number)
            }
            if (!isValidExposeMode(rule.mode)) {
                return resources.getString(R.string.error_expose_mode_invalid, number)
            }
        }

        val clients = mutableSetOf<String>()
        allowClients.forEachIndexed { index, name ->
            if (!CLIENT_NAME.matches(name)) {
                return resources.getString(R.string.error_allow_client_invalid, index + 1)
            }
            if (!clients.add(name)) {
                return resources.getString(R.string.error_allow_client_duplicate, index + 1, name)
            }
        }
        return null
    }
}
