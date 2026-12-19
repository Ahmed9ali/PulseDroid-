package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.data.preferences.GlobalVariableItem
import com.example.domain.model.CustomScript
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroConstraint
import com.example.domain.model.MacroTrigger
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object MacroJson {
  val instance = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
}

class MacroTypeConverters {
  @TypeConverter
  fun fromTriggerList(list: List<MacroTrigger>): String =
    MacroJson.instance.encodeToString(list)

  @TypeConverter
  fun toTriggerList(raw: String): List<MacroTrigger> =
    runCatching { MacroJson.instance.decodeFromString<List<MacroTrigger>>(raw) }
      .getOrDefault(emptyList())

  @TypeConverter
  fun fromActionList(list: List<MacroAction>): String =
    MacroJson.instance.encodeToString(list)

  @TypeConverter
  fun toActionList(raw: String): List<MacroAction> =
    runCatching { MacroJson.instance.decodeFromString<List<MacroAction>>(raw) }
      .getOrDefault(emptyList())

  @TypeConverter
  fun fromConstraintList(list: List<MacroConstraint>): String =
    MacroJson.instance.encodeToString(list)

  @TypeConverter
  fun toConstraintList(raw: String): List<MacroConstraint> =
    runCatching { MacroJson.instance.decodeFromString<List<MacroConstraint>>(raw) }
      .getOrDefault(emptyList())

  @TypeConverter
  fun fromLocalVariableList(list: List<GlobalVariableItem>): String =
    MacroJson.instance.encodeToString(list)

  @TypeConverter
  fun toLocalVariableList(raw: String): List<GlobalVariableItem> =
    runCatching { MacroJson.instance.decodeFromString<List<GlobalVariableItem>>(raw) }
      .getOrDefault(emptyList())

  @TypeConverter
  fun fromCategory(category: MacroCategory): String = category.name

  @TypeConverter
  fun toCategory(raw: String): MacroCategory =
    runCatching { MacroCategory.valueOf(raw) }.getOrDefault(MacroCategory.SYSTEM)

  @TypeConverter
  fun fromStatus(status: ExecutionStatus): String = status.name

  @TypeConverter
  fun toStatus(raw: String): ExecutionStatus =
    runCatching { ExecutionStatus.valueOf(raw) }.getOrDefault(ExecutionStatus.SUCCESS)
}

@Entity(tableName = "macros")
data class MacroEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val description: String,
  val category: MacroCategory,
  val isEnabled: Boolean,
  val isFavorite: Boolean = false,
  val triggers: List<MacroTrigger>,
  val actions: List<MacroAction>,
  val constraints: List<MacroConstraint>,
  val localVariables: List<GlobalVariableItem> = emptyList(),
  val dataSourceType: String = "",
  val dataSourceId: String = "",
  val runCount: Int,
  val lastRunAt: Long?,
  val createdAt: Long,
  val updatedAt: Long,
) {
  fun toDomain(): Macro =
    Macro(
      id = id,
      name = name,
      description = description,
      category = category,
      isEnabled = isEnabled,
      isFavorite = isFavorite,
      triggers = triggers,
      actions = actions,
      constraints = constraints,
      localVariables = localVariables,
      dataSourceType = dataSourceType,
      dataSourceId = dataSourceId,
      runCount = runCount,
      lastRunAt = lastRunAt,
      createdAt = createdAt,
      updatedAt = updatedAt,
    )
}

fun Macro.toEntity(): MacroEntity =
  MacroEntity(
    id = id,
    name = name,
    description = description,
    category = category,
    isEnabled = isEnabled,
    isFavorite = isFavorite,
    triggers = triggers,
    actions = actions,
    constraints = constraints,
    localVariables = localVariables,
    dataSourceType = dataSourceType,
    dataSourceId = dataSourceId,
    runCount = runCount,
    lastRunAt = lastRunAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
  )

@Entity(tableName = "scripts")
data class ScriptEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val description: String,
  val code: String,
  val runCount: Int,
  val lastRunAt: Long?,
  val lastStatus: String,
  val lastOutput: String,
  val updatedAt: Long,
) {
  fun toDomain(): CustomScript =
    CustomScript(
      id = id,
      name = name,
      description = description,
      code = code,
      runCount = runCount,
      lastRunAt = lastRunAt,
      lastStatus = lastStatus,
      lastOutput = lastOutput,
      updatedAt = updatedAt,
    )
}

fun CustomScript.toEntity(): ScriptEntity =
  ScriptEntity(
    id = id,
    name = name,
    description = description,
    code = code,
    runCount = runCount,
    lastRunAt = lastRunAt,
    lastStatus = lastStatus,
    lastOutput = lastOutput,
    updatedAt = updatedAt,
  )

@Entity(tableName = "execution_logs")
data class ExecutionLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val macroId: Long?,
  val macroName: String,
  val triggerSummary: String,
  val status: ExecutionStatus,
  val durationMs: Long,
  val details: String,
  val timestamp: Long,
) {
  fun toDomain(): ExecutionLog =
    ExecutionLog(
      id = id,
      macroId = macroId,
      macroName = macroName,
      triggerSummary = triggerSummary,
      status = status,
      durationMs = durationMs,
      details = details,
      timestamp = timestamp,
    )
}

fun ExecutionLog.toEntity(): ExecutionLogEntity =
  ExecutionLogEntity(
    id = id,
    macroId = macroId,
    macroName = macroName,
    triggerSummary = triggerSummary,
    status = status,
    durationMs = durationMs,
    details = details,
    timestamp = timestamp,
  )
