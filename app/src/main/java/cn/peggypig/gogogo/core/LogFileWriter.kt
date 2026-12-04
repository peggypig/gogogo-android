package cn.peggypig.gogogo.core

import java.io.File

class LogFileWriter(directory: File) {
    private val directory = directory.also { it.mkdirs() }
    private val lock = Any()
    private val maxBytes = 1024 * 1024

    val file: File = File(directory, "engine.log")

    fun append(line: String) {
        synchronized(lock) {
            runCatching {
                if (file.length() >= maxBytes) {
                    val backup = File(directory, "engine.log.1")
                    if (backup.exists()) backup.delete()
                    file.renameTo(backup)
                }
                file.appendText(line + "\n")
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            directory.listFiles()?.forEach { it.delete() }
        }
    }
}
