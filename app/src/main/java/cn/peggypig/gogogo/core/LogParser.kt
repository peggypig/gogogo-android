package cn.peggypig.gogogo.core

import org.json.JSONObject

object LogParser {
    private val coreKeys = setOf("time", "level", "msg", "source")

    fun parse(line: String): LogEntry {
        val now = System.currentTimeMillis()
        val trimmed = line.trimEnd()
        if (trimmed.startsWith("{")) {
            runCatching {
                val objectValue = JSONObject(trimmed)
                val message = objectValue.optString("msg")
                if (message.isNotEmpty()) {
                    val attrs = buildMap {
                        val keys = objectValue.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            if (key !in coreKeys) {
                                put(key, objectValue.optString(key))
                            }
                        }
                    }
                    return LogEntry(
                        timeMillis = now,
                        level = objectValue.optString("level", "INFO").uppercase(),
                        message = message,
                        raw = trimmed,
                        attrs = attrs,
                    )
                }
            }
        }

        val level = when {
            trimmed.contains("level=ERROR") -> "ERROR"
            trimmed.contains("level=WARN") -> "WARN"
            else -> "INFO"
        }
        return LogEntry(now, level, trimmed, trimmed)
    }
}
