package com.driezy.panelcalibrator

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class CommandResult(
    val exitCode: Int,
    val output: String,
    val timedOut: Boolean,
)

object RootShell {
    suspend fun run(command: String, timeoutMs: Long = 30_000): CommandResult = withContext(Dispatchers.IO) {
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()

        val completed = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!completed) {
            process.destroyForcibly()
        }

        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = if (completed) process.exitValue() else -1
        CommandResult(exitCode = exitCode, output = output, timedOut = !completed)
    }
}
