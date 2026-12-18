package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.StarterCatalog
import com.example.data.local.toEntity
import com.example.domain.model.CustomScript
import com.example.domain.model.ExecutionLog
import com.example.domain.model.Macro
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MacroRepository(
  private val database: AppDatabase,
  private val context: Context? = null,
) {
  private val macroDao = database.macroDao()
  private val scriptDao = database.scriptDao()
  private val logDao = database.executionLogDao()
  private val seedMutex = Mutex()
  @Volatile private var seeded = false

  val macros: Flow<List<Macro>> =
    macroDao.observeAllMacros().map { list -> list.map { it.toDomain() } }

  val scripts: Flow<List<CustomScript>> =
    scriptDao.observeAllScripts().map { list -> list.map { it.toDomain() } }

  val executionLogs: Flow<List<ExecutionLog>> =
    logDao.observeRecentLogs().map { list -> list.map { it.toDomain() } }

  suspend fun ensureSeeded() {
    if (seeded) return
    seedMutex.withLock {
      if (seeded) return
      val prefs = context?.getSharedPreferences("pulsemacro_migrations", Context.MODE_PRIVATE)
      if (prefs != null && !prefs.getBoolean("removed_starter_macros_v1", false)) {
        macroDao.deleteMacrosByNames(StarterCatalog.starterMacroNames)
        prefs.edit().putBoolean("removed_starter_macros_v1", true).apply()
      }
      if (scriptDao.countScripts() == 0) {
        StarterCatalog.starterScripts().forEach { script -> scriptDao.upsertScript(script.toEntity()) }
      }
      seeded = true
    }
  }

  suspend fun getEnabledMacros(): List<Macro> {
    ensureSeeded()
    return macroDao.getEnabledMacros().map { it.toDomain() }
  }

  suspend fun getMacroById(id: Long): Macro? {
    ensureSeeded()
    return macroDao.getMacroById(id)?.toDomain()
  }

  suspend fun saveMacro(macro: Macro): Long =
    macroDao.upsertMacro(macro.copy(updatedAt = System.currentTimeMillis()).toEntity())

  suspend fun toggleMacro(id: Long, enabled: Boolean) =
    macroDao.setMacroEnabled(id, enabled, System.currentTimeMillis())

  suspend fun setAllMacrosEnabled(enabled: Boolean) =
    macroDao.setAllMacrosEnabled(enabled, System.currentTimeMillis())

  suspend fun setMacroFavorite(id: Long, favorite: Boolean) =
    macroDao.setMacroFavorite(id, favorite, System.currentTimeMillis())

  suspend fun deleteMacro(id: Long) = macroDao.deleteMacroById(id)

  suspend fun duplicateMacro(macro: Macro): Long {
    val copy =
      macro.copy(
        id = 0,
        name = "${macro.name} (Copy)",
        runCount = 0,
        lastRunAt = null,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis(),
      )
    return macroDao.upsertMacro(copy.toEntity())
  }

  suspend fun recordMacroRun(id: Long) = macroDao.incrementRunStats(id, System.currentTimeMillis())

  suspend fun getScriptById(id: Long): CustomScript? {
    ensureSeeded()
    return scriptDao.getScriptById(id)?.toDomain()
  }

  suspend fun saveScript(script: CustomScript): Long =
    scriptDao.upsertScript(script.copy(updatedAt = System.currentTimeMillis()).toEntity())

  suspend fun deleteScript(id: Long) = scriptDao.deleteScriptById(id)

  suspend fun logExecution(log: ExecutionLog): Long = logDao.insertLog(log.toEntity())

  suspend fun clearLogs() = logDao.clearLogs()
}
