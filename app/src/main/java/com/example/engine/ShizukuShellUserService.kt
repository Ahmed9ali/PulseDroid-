package com.example.engine

import android.content.Context
import androidx.annotation.Keep
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Shizuku UserService running in a privileged process.
 * Executes argument-array commands via ProcessBuilder (no shell interpolation)
 * and drains stdout and stderr concurrently to avoid pipe buffer deadlocks.
 */
@Keep
class ShizukuShellUserService : IShizukuShellService.Stub {

  @Keep constructor() : super()

  @Keep
  @Suppress("UNUSED_PARAMETER")
  constructor(context: Context) : super()

  override fun destroy() {
    exitProcess(0)
  }

  override fun execArgs(command: Array<String>?, timeoutMs: Long): Array<String> {
    if (command.isNullOrEmpty()) {
      return arrayOf("-1", "", "Empty command")
    }
    val safeTimeout = timeoutMs.coerceIn(1_000L, 60_000L)
    val result = executeCommandConcurrently(command, safeTimeout)
    return arrayOf(result.exitCode.toString(), result.output, result.error)
  }

  companion object {
    private const val STREAM_JOIN_GRACE_MS = 1_000L

    private fun readStreamSafely(stream: InputStream): String {
      return runCatching {
          val buffer = ByteArray(4096)
          val out = ByteArrayOutputStream()
          while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            out.write(buffer, 0, read)
          }
          out.toString(StandardCharsets.UTF_8.name()).trim()
        }
        .getOrDefault("")
    }

    /**
     * Runs [command] with argument-array execution while draining stdout and stderr on
     * separate threads concurrently so large outputs can never deadlock the child process.
     */
    fun executeCommandConcurrently(
      command: Array<String>,
      timeoutMs: Long = 10_000L,
    ): ShizukuCommandResult {
      if (command.isEmpty()) {
        return ShizukuCommandResult(
          succeeded = false,
          exitCode = -1,
          error = "Empty command",
        )
      }
      return runCatching {
          val process = ProcessBuilder(*command).redirectErrorStream(false).start()
          var stdout = ""
          var stderr = ""

          val stdoutThread =
            Thread(
                { stdout = process.inputStream.use { readStreamSafely(it) } },
                "shizuku-stdout-drain",
              )
              .apply {
                isDaemon = true
                start()
              }
          val stderrThread =
            Thread(
                { stderr = process.errorStream.use { readStreamSafely(it) } },
                "shizuku-stderr-drain",
              )
              .apply {
                isDaemon = true
                start()
              }

          val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
          if (!finished) {
            process.destroyForcibly()
            stdoutThread.join(STREAM_JOIN_GRACE_MS)
            stderrThread.join(STREAM_JOIN_GRACE_MS)
            return@runCatching ShizukuCommandResult(
              succeeded = false,
              exitCode = -1,
              output = stdout,
              error =
                stderr.ifBlank {
                  "Shizuku command timed out after ${timeoutMs / 1000}s"
                },
            )
          }

          stdoutThread.join(STREAM_JOIN_GRACE_MS)
          stderrThread.join(STREAM_JOIN_GRACE_MS)
          val code = process.exitValue()
          ShizukuCommandResult(
            succeeded = code == 0,
            exitCode = code,
            output = stdout,
            error = stderr,
          )
        }
        .getOrElse { err ->
          ShizukuCommandResult(
            succeeded = false,
            exitCode = -1,
            error = err.message ?: "Command execution failed",
          )
        }
    }
  }
}
