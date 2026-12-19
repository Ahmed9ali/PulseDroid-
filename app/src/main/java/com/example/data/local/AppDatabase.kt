package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [MacroEntity::class, ScriptEntity::class, ExecutionLogEntity::class],
  version = 3,
  exportSchema = false,
)
@TypeConverters(MacroTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
  abstract fun macroDao(): MacroDao

  abstract fun scriptDao(): ScriptDao

  abstract fun executionLogDao(): ExecutionLogDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE macros ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE macros ADD COLUMN localVariables TEXT NOT NULL DEFAULT '[]'")
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE macros ADD COLUMN dataSourceType TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE macros ADD COLUMN dataSourceId TEXT NOT NULL DEFAULT ''")
        }
      }

    fun getInstance(context: Context): AppDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "pulsemacro.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
  }
}
