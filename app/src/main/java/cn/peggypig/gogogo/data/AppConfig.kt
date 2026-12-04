package cn.peggypig.gogogo.data

import android.content.res.Resources
import cn.peggypig.gogogo.R
import kotlinx.serialization.Serializable

private val CLIENT_NAME = Regex("^[a-z0-9][a-z0-9-]{0,62}$")
private val SERVICE_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")

fun isValidClientName(value: String): Boolean = CLIENT_NAME.matches(value)

fun isValidServiceName(value: String): Boolean = SERVICE_NAME.matches(value)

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
data class AppConfig(
    val relayHost: String = "",
    val relayPort: Int = 7000,
    val serverName: String = "",
    val clientName: String = "",
    val directEnabled: Boolean = false,
    val forwards: List<ForwardRule> = emptyList(),
) {
    fun validate(resources: Resources): String? =
        validateConnection(resources) ?: validateForwards(resources)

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
        if (forwards.isEmpty()) return resources.getString(R.string.error_forwards_required)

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
}
