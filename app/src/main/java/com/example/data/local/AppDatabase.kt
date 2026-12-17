package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities = [MacroEntity::class, ScriptEntity::class, ExecutionLogEntity::class],
  version = 1,
  exportSchema = false,
)
@TypeConverters(MacroTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun macroDao(): MacroDao

  abstract fun scriptDao(): ScriptDao

  abstract fun executionLogDao(): ExecutionLogDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "pulsemacro.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
  }
}
