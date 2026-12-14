package com.toolbox.allinone.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [NoteEntity::class, AlarmEntity::class, AlarmHistoryEntity::class, StepRecordEntity::class, CityEntity::class, com.toolbox.allinone.infrared.RemoteControllerEntity::class, com.toolbox.allinone.infrared.RemoteKeyEntity::class, com.toolbox.allinone.infrared.IrMacroEntity::class, com.toolbox.allinone.infrared.IrHistoryEntity::class, ConversionTaskEntity::class, LifeToolRecordEntity::class, PreviewUsageEntity::class, BatchTaskEntity::class, NotificationRecordEntity::class],
    version = 8,
    // 导出 schema 到 app/schemas（build.gradle.kts 配置 room.schemaLocation），
    // 使 MigrationTestHelper 可对 1→8 各版本迁移做回归测试。
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun alarmDao(): AlarmDao
    abstract fun stepDao(): StepDao
    abstract fun cityDao(): CityDao
    abstract fun remoteControllerDao(): com.toolbox.allinone.infrared.RemoteControllerDao
    abstract fun remoteKeyDao(): com.toolbox.allinone.infrared.RemoteKeyDao
    abstract fun irMacroDao(): com.toolbox.allinone.infrared.IrMacroDao
    abstract fun irHistoryDao(): com.toolbox.allinone.infrared.IrHistoryDao
    abstract fun conversionTaskDao(): ConversionTaskDao
    abstract fun lifeToolRecordDao(): LifeToolRecordDao
    abstract fun previewUsageDao(): PreviewUsageDao
    abstract fun batchTaskDao(): BatchTaskDao
    abstract fun notificationRecordDao(): NotificationRecordDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS remote_controllers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, deviceType TEXT NOT NULL, brand TEXT NOT NULL, carrierFrequency INTEGER NOT NULL, isCustom INTEGER NOT NULL, favorite INTEGER NOT NULL, groupName TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS remote_keys (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, controllerId INTEGER NOT NULL, keyName TEXT NOT NULL, iconRes TEXT NOT NULL, rawIrData TEXT NOT NULL, carrierFrequency INTEGER NOT NULL, repeatEnable INTEGER NOT NULL, repeatDelay INTEGER NOT NULL, sortOrder INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS ir_macros (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, macroName TEXT NOT NULL, keySequence TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS ir_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, controllerId INTEGER, keyName TEXT NOT NULL, carrierFrequency INTEGER NOT NULL, pulseCount INTEGER NOT NULL, sentAt INTEGER NOT NULL, success INTEGER NOT NULL, error TEXT)")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS conversion_tasks (id TEXT NOT NULL PRIMARY KEY, sourceUri TEXT NOT NULL, sourceName TEXT NOT NULL, sourceExtension TEXT NOT NULL, targetExtension TEXT NOT NULL, outputUri TEXT NOT NULL, status TEXT NOT NULL, progress INTEGER NOT NULL, outputPath TEXT NOT NULL, message TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS life_tool_records (id TEXT NOT NULL PRIMARY KEY, toolId TEXT NOT NULL, title TEXT NOT NULL, payload TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, reminderAt INTEGER, favorite INTEGER NOT NULL, lockedUntil INTEGER)")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS preview_usage (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, uri TEXT NOT NULL, fileName TEXT NOT NULL, usageType TEXT NOT NULL, durationMs INTEGER NOT NULL, startedAt INTEGER NOT NULL, endedAt INTEGER NOT NULL, completed INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_preview_usage_startedAt ON preview_usage(startedAt)")
            }
        }
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS batch_tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, sourceUrisJson TEXT NOT NULL, sourceNamesJson TEXT NOT NULL, operationsJson TEXT NOT NULL, outputTreeUri TEXT NOT NULL, status TEXT NOT NULL, progress INTEGER NOT NULL, currentIndex INTEGER NOT NULL, totalCount INTEGER NOT NULL, message TEXT NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, isTemplate INTEGER NOT NULL, templateName TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_batch_tasks_createdAt ON batch_tasks(createdAt)")
            }
        }
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS notification_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, message TEXT NOT NULL, feature TEXT NOT NULL, route TEXT NOT NULL, createdAt INTEGER NOT NULL, read INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_createdAt ON notification_records(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notification_records_read ON notification_records(read)")
            }
        }
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notes ADD COLUMN isMarkdown INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "qingfeng_toolbox.db"
            ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build().also { INSTANCE = it }
        }
    }
}
