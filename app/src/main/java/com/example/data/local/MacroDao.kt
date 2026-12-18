package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MacroDao {
  @Query("SELECT * FROM macros ORDER BY updatedAt DESC")
  fun observeAllMacros(): Flow<List<MacroEntity>>

  @Query("SELECT * FROM macros WHERE isEnabled = 1")
  suspend fun getEnabledMacros(): List<MacroEntity>

  @Query("SELECT * FROM macros WHERE id = :id")
  suspend fun getMacroById(id: Long): MacroEntity?

  @Query("SELECT COUNT(*) FROM macros")
  suspend fun countMacros(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMacro(macro: MacroEntity): Long

  @Query("UPDATE macros SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
  suspend fun setMacroEnabled(id: Long, enabled: Boolean, updatedAt: Long)

  @Query("UPDATE macros SET isEnabled = :enabled, updatedAt = :updatedAt")
  suspend fun setAllMacrosEnabled(enabled: Boolean, updatedAt: Long)

  @Query("UPDATE macros SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
  suspend fun setMacroFavorite(id: Long, favorite: Boolean, updatedAt: Long)

  @Query("UPDATE macros SET runCount = runCount + 1, lastRunAt = :timestamp WHERE id = :id")
  suspend fun incrementRunStats(id: Long, timestamp: Long)

  @Query("DELETE FROM macros WHERE id = :id")
  suspend fun deleteMacroById(id: Long)

  @Query("DELETE FROM macros WHERE name IN (:names)")
  suspend fun deleteMacrosByNames(names: List<String>)
}

@Dao
interface ScriptDao {
  @Query("SELECT * FROM scripts ORDER BY updatedAt DESC")
  fun observeAllScripts(): Flow<List<ScriptEntity>>

  @Query("SELECT * FROM scripts WHERE id = :id")
  suspend fun getScriptById(id: Long): ScriptEntity?

  @Query("SELECT COUNT(*) FROM scripts")
  suspend fun countScripts(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertScript(script: ScriptEntity): Long

  @Query("DELETE FROM scripts WHERE id = :id")
  suspend fun deleteScriptById(id: Long)
}

@Dao
interface ExecutionLogDao {
  @Query("SELECT * FROM execution_logs ORDER BY timestamp DESC LIMIT 200")
  fun observeRecentLogs(): Flow<List<ExecutionLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLog(log: ExecutionLogEntity): Long

  @Query("DELETE FROM execution_logs")
  suspend fun clearLogs()
}
