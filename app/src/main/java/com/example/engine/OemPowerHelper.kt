package com.example.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Wake-lock helper for unattended scheduled runs and manufacturer-specific autostart/background
 * activity settings intents (Xiaomi, Oppo/Realme/OnePlus, Vivo, Huawei/Honor, Samsung).
 */
object OemPowerHelper {

  /** Acquires a temporary CPU + screen wake lock for [block] and guarantees release in finally. */
  suspend fun <T> withTemporaryWakeLock(
    context: Context,
    timeoutMs: Long = 20_000L,
    block: suspend () -> T,
  ): T {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    @Suppress("DEPRECATION")
    val wakeLock =
      runCatching {
        pm?.newWakeLock(
          PowerManager.PARTIAL_WAKE_LOCK or
            PowerManager.ACQUIRE_CAUSES_WAKEUP or
            PowerManager.ON_AFTER_RELEASE,
          "PulseDroid:ScheduledRunWake",
        )
      }.getOrNull()
    runCatching { wakeLock?.acquire(timeoutMs.coerceIn(5_000L, 120_000L)) }
    return try {
      block()
    } finally {
      runCatching {
        if (wakeLock?.isHeld == true) wakeLock.release()
      }
    }
  }

  fun manufacturerLabel(): String =
    Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercase() }.ifBlank { "Android" }

  fun manufacturerGuidanceHint(): String {
    val m = Build.MANUFACTURER.orEmpty().lowercase()
    return when {
      "xiaomi" in m || "redmi" in m || "poco" in m ->
        "Enable Autostart and set Battery Saver to 'No restrictions' in MIUI/HyperOS settings."
      "oppo" in m || "realme" in m || "oneplus" in m ->
        "Allow Auto-launch and Background activity in App management / Battery settings."
      "vivo" in m || "iqoo" in m ->
        "Enable Autostart and High background power consumption in iManager."
      "huawei" in m || "honor" in m ->
        "Switch App launch to Manual and keep Auto-launch & Run in background enabled."
      "samsung" in m ->
        "Set Battery usage to 'Unrestricted' and exclude PulseDroid from Sleeping apps."
      else ->
        "Set Battery usage to 'Unrestricted' so scheduled runs and triggers aren't killed in the background."
    }
  }

  /** Opens the best available manufacturer autostart / background power screen, falling back to App Info. */
  fun openAutostartOrBatterySettings(context: Context): Boolean {
    val candidates =
      listOf(
        // Xiaomi / Redmi / Poco
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        // Oppo / Realme
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        // OnePlus
        ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
        // Vivo
        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        // Huawei / Honor
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        // Samsung Device Care / Sleeping apps
        ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
      )
    val pm = context.packageManager
    for (comp in candidates) {
      val intent = Intent().setComponent(comp).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      val resolved =
        runCatching {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
          } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, 0)
          }
        }.getOrNull()
      if (resolved != null) {
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
      }
    }
    return runCatching {
      val fallback =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
          data = Uri.parse("package:${context.packageName}")
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(fallback)
      true
    }.getOrDefault(false)
  }
}
