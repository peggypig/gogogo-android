package cn.peggypig.gogogo.core

import android.content.Context
import cn.peggypig.gogogo.data.AppConfig
import cn.peggypig.gogogo.data.CertRepository
import java.io.File
import java.net.Inet6Address
import java.net.InetAddress

object CliCommand {
    fun binary(context: Context): File =
        File(context.applicationInfo.nativeLibraryDir, "libgogogo.so")

    fun normalizeHost(host: String): String =
        host.trim().removePrefix("[").removeSuffix("]")

    fun formatServer(address: InetAddress, port: Int): String {
        val host = address.hostAddress ?: address.hostName
        return if (address is Inet6Address) "[$host]:$port" else "$host:$port"
    }

    fun build(context: Context, config: AppConfig, address: InetAddress): List<String> {
        val binary = binary(context)
        val certDir = CertRepository.certDir(context)
        val serverName = config.serverName.ifBlank { normalizeHost(config.relayHost) }

        return buildList {
            add(binary.absolutePath)
            add("client")
            add("--server")
            add(formatServer(address, config.relayPort))
            add("--server-name")
            add(serverName)
            add("--name")
            add(config.clientName)
            add("--cert")
            add(File(certDir, "client.crt").absolutePath)
            add("--key")
            add(File(certDir, "client.key").absolutePath)
            add("--ca")
            add(File(certDir, "ca.crt").absolutePath)
            add("--direct")
            add(if (config.directEnabled) "auto" else "off")
            add("--connect-timeout")
            add("10s")
            add("--log-level")
            add("info")
            add("--log-format")
            add("json")
            config.forwards.forEach { rule ->
                add("--forward")
                add(rule.cliArgument)
            }
            config.exposes.forEach { rule ->
                add("--expose")
                add(rule.cliArgument)
                rule.modeArgument?.let { modeArgument ->
                    add("--expose-mode")
                    add(modeArgument)
                }
            }
            if (config.exposes.isNotEmpty()) {
                config.allowClients.forEach { client ->
                    add("--allow-client")
                    add(client)
                }
            }
        }
    }
}
