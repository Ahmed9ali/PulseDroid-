package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.DeadObjectException
import android.os.IBinder
import com.example.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus(val label: String) {
  NOT_INSTALLED("Not Installed"),
  NOT_RUNNING("Not Running"),
  PERMISSION_NEEDED("Permission Needed"),
  READY("Running & Authorized"),
}

enum class ClearDataBackend(val label: String, val summary: String) {
  SHIZUKU("Shizuku", "Runs pm clear directly via Shizuku UserService"),
  ACCESSIBILITY_FALLBACK(
    "Accessibility Fallback",
    "Opens App Info → Storage → Clear data using UI automation",
  ),
  UNAVAILABLE(
    "Unavailable",
    "Enable Shizuku or PulseDroid Accessibility Service to clear app data",
  ),
}

data class ShizukuCommandResult(
  val succeeded: Boolean,
  val exitCode: Int = -1,
  val output: String = "",
  val error: String = "",
)

/**
 * Safe bridge around the Shizuku API (dev.rikka.shizuku:api) using a bound Shizuku UserService.
 * Uses argument-array execution and strict package-name validation — no reflection and no shell
 * string interpolation.
 */
object ShizukuBridge {
  const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
  const val PERMISSION_REQUEST_CODE = 7401
  private const val BIND_TIMEOUT_MS = 5_000L

  private val VALID_PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
  private val bindMutex = Mutex()

  @Volatile private var appContext: Context? = null
  @Volatile private var shellService: IShizukuShellService? = null
  @Volatile private var serviceDeferred: CompletableDeferred<IShizukuShellService?>? = null
  @Volatile private var boundArgs: Shizuku.UserServiceArgs? = null

  private val serviceConnection =
    object : ServiceConnection {
      override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        val stub = if (service != null && service.pingBinder()) {
          IShizukuShellService.Stub.asInterface(service)
        } else {
          null
        }
        shellService = stub
        serviceDeferred?.complete(stub)
      }

      override fun onServiceDisconnected(name: ComponentName?) {
        shellService = null
        serviceDeferred?.complete(null)
        serviceDeferred = null
      }
    }

  fun init(context: Context) {
    appContext = context.applicationContext
  }

  fun isValidPackageName(packageName: String): Boolean =
    VALID_PACKAGE_REGEX.matches(packageName.trim())

  fun isInstalled(context: Context): Boolean {
    init(context)
    return runCatching {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
      }
      .getOrDefault(false)
  }

  fun getStatus(context: Context): ShizukuStatus {
    init(context)
    val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    if (!binderAlive) {
      return if (isInstalled(context)) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
    }
    val granted =
      runCatching {
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)
    return if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_NEEDED
  }

  fun isReady(): Boolean {
    return runCatching {
        Shizuku.pingBinder() &&
          Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
      }
      .getOrDefault(false)
  }

  fun activeClearBackend(context: Context): ClearDataBackend {
    init(context)
    if (getStatus(context) == ShizukuStatus.READY) return ClearDataBackend.SHIZUKU
    if (PulseAccessibilityService.isEnabledInSettings(context)) {
      return ClearDataBackend.ACCESSIBILITY_FALLBACK
    }
    return ClearDataBackend.UNAVAILABLE
  }

  fun requestPermission(onResult: ((Boolean) -> Unit)? = null): Boolean {
    return runCatching {
        if (!Shizuku.pingBinder()) return false
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
          onResult?.invoke(true)
          return true
        }
        if (onResult != null) {
          val listener =
            object : Shizuku.OnRequestPermissionResultListener {
              override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode == PERMISSION_REQUEST_CODE) {
                  runCatching { Shizuku.removeRequestPermissionResultListener(this) }
                  onResult(grantResult == PackageManager.PERMISSION_GRANTED)
                }
              }
            }
          Shizuku.addRequestPermissionResultListener(listener)
        }
        Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        true
      }
      .getOrDefault(false)
  }

  suspend fun clearAppData(packageName: String): ShizukuCommandResult {
    val cleanPkg = packageName.trim()
    if (!isValidPackageName(cleanPkg)) {
      return ShizukuCommandResult(
        succeeded = false,
        error = "Invalid package name '$cleanPkg'",
      )
    }
    return runArgs(arrayOf("pm", "clear", cleanPkg))
  }

  suspend fun setAirplaneMode(enabled: Boolean): ShizukuCommandResult {
    val arg = if (enabled) "enable" else "disable"
    return runArgs(arrayOf("cmd", "connectivity", "airplane-mode", arg))
  }

  private suspend fun getOrBindUserService(): IShizukuShellService? =
    bindMutex.withLock {
      val current = shellService
      if (current != null && runCatching { current.asBinder().pingBinder() }.getOrDefault(false)) {
        return@withLock current
      }
      val ctx = appContext ?: return@withLock null
      val deferred = CompletableDeferred<IShizukuShellService?>()
      serviceDeferred = deferred
      val args =
        Shizuku.UserServiceArgs(ComponentName(ctx, ShizukuShellUserService::class.java))
          .daemon(false)
          .processNameSuffix("shizuku_shell")
          .debuggable(BuildConfig.DEBUG)
          .version(BuildConfig.VERSION_CODE)
      boundArgs = args

      val started =
        runCatching {
            Shizuku.bindUserService(args, serviceConnection)
            true
          }
          .getOrDefault(false)
      if (!started) {
        serviceDeferred = null
        return@withLock null
      }
      val connected = withTimeoutOrNull(BIND_TIMEOUT_MS) { deferred.await() }
      if (connected == null) {
        serviceDeferred = null
        runCatching { Shizuku.unbindUserService(args, serviceConnection, true) }
      }
      connected
    }

  fun unbindUserService() {
    val args = boundArgs ?: return
    shellService = null
    serviceDeferred = null
    runCatching { Shizuku.unbindUserService(args, serviceConnection, true) }
    boundArgs = null
  }

  suspend fun runArgs(
    command: Array<String>,
    timeoutMs: Long = 10_000L,
  ): ShizukuCommandResult =
    withContext(Dispatchers.IO) {
      if (!isReady()) {
        return@withContext ShizukuCommandResult(
          succeeded = false,
          error = "Shizuku is not running or permission is not granted",
        )
      }
      if (command.isEmpty()) {
        return@withContext ShizukuCommandResult(
          succeeded = false,
          error = "Empty command",
        )
      }
      val service =
        getOrBindUserService()
          ?: return@withContext ShizukuCommandResult(
            succeeded = false,
            error = "Could not bind Shizuku UserService",
          )

      val result =
        withTimeoutOrNull(timeoutMs + 2_000L) {
          runCatching {
              val raw = service.execArgs(command, timeoutMs)
              val code = raw.getOrNull(0)?.toIntOrNull() ?: -1
              val stdout = raw.getOrNull(1).orEmpty()
              val stderr = raw.getOrNull(2).orEmpty()
              ShizukuCommandResult(
                succeeded = code == 0,
                exitCode = code,
                output = stdout,
                error = stderr,
              )
            }
            .getOrElse { err ->
              if (err is DeadObjectException) {
                shellService = null
              }
              ShizukuCommandResult(
                succeeded = false,
                exitCode = -1,
                error = err.message ?: "Shizuku UserService command failed",
              )
            }
        }
      result
        ?: ShizukuCommandResult(
          succeeded = false,
          exitCode = -1,
          error = "Shizuku command timed out after ${timeoutMs / 1000}s",
        )
    }
}
