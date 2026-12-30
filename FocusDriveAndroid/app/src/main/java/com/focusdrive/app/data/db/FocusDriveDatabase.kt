package com.focusdrive.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SessionEntity::class,
        EventEntity::class,
        AuditLogEntity::class,
        TaskEntity::class,
        RoutineEntity::class,
        FocusLogEntity::class,
        ConsentEntity::class,
        WorkingMemorySummaryEntity::class
    ],
    version = FocusDriveDatabase.DB_VERSION,
    exportSchema = false
)
abstract class FocusDriveDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun eventDao(): EventDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun taskDao(): TaskDao
    abstract fun routineDao(): RoutineDao
    abstract fun focusLogDao(): FocusLogDao
    abstract fun consentDao(): ConsentDao
    abstract fun workingMemoryDao(): WorkingMemoryDao

    companion object {
        const val DB_VERSION = 2

        /**
         * Non-destructive migration from v1 to v2.
         * Never drops tables or deletes existing user data; uses CREATE TABLE IF NOT EXISTS / ALTER TABLE only.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `events` (
                        `row_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `session_id` TEXT NOT NULL,
                        `t_ns` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `id` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `rt_ms` REAL,
                        `value` REAL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_log` (
                        `row_id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ts` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `detail` TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                val addCols = listOf(
                    "ALTER TABLE `sessions` ADD COLUMN `participant_id` TEXT",
                    "ALTER TABLE `sessions` ADD COLUMN `consent_confirmed` INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE `sessions` ADD COLUMN `study_arm` TEXT NOT NULL DEFAULT 'practice'",
                    "ALTER TABLE `sessions` ADD COLUMN `visit` TEXT NOT NULL DEFAULT 'practice'",
                    "ALTER TABLE `sessions` ADD COLUMN `protocol_version` TEXT NOT NULL DEFAULT 'FD-PROTO-0.1-DRAFT'",
                    "ALTER TABLE `sessions` ADD COLUMN `game_version` TEXT NOT NULL DEFAULT '2.0.0'",
                    "ALTER TABLE `sessions` ADD COLUMN `seed` INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE `sessions` ADD COLUMN `difficulty_mode` TEXT NOT NULL DEFAULT 'adaptive'",
                    "ALTER TABLE `sessions` ADD COLUMN `device_model` TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE `sessions` ADD COLUMN `android_api_level` INTEGER NOT NULL DEFAULT 0",
                    "ALTER TABLE `sessions` ADD COLUMN `start_time_utc` TEXT NOT NULL DEFAULT ''",
                    "ALTER TABLE `sessions` ADD COLUMN `display_refresh_rate` REAL NOT NULL DEFAULT 60.0"
                )
                for (sql in addCols) {
                    runCatching { db.execSQL(sql) }
                }
            }
        }

        @Volatile
        private var INSTANCE: FocusDriveDatabase? = null

        fun getInstance(context: Context): FocusDriveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusDriveDatabase::class.java,
                    "focusdrive_room.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
