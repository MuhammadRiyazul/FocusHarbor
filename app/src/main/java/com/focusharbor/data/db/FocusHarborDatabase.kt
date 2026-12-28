package com.focusharbor.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.focusharbor.data.db.dao.AppPreferencesDao
import com.focusharbor.data.db.dao.NotificationSilenceRuleDao
import com.focusharbor.data.db.dao.BlockedAttemptLogDao
import com.focusharbor.data.db.dao.BlockedWebsiteDao
import com.focusharbor.data.db.dao.EmergencyAllowanceStateDao
import com.focusharbor.data.db.dao.PauseLogDao
import com.focusharbor.data.db.dao.PomodoroSessionDao
import com.focusharbor.data.db.dao.ScheduleDao
import com.focusharbor.data.db.dao.SoundAssetDao
import com.focusharbor.data.db.dao.SoundMixDao
import com.focusharbor.data.db.dao.StudyGoalDao
import com.focusharbor.data.db.dao.StudySessionDao
import com.focusharbor.data.db.dao.SubjectDao
import com.focusharbor.data.db.dao.TodoTaskDao
import com.focusharbor.data.db.dao.TrackedAppDao
import com.focusharbor.data.db.dao.WorryJournalEntryDao
import com.focusharbor.data.db.dao.WorryTimeScheduleDao
import com.focusharbor.data.db.entity.AppPreferencesEntity
import com.focusharbor.data.db.entity.BlockedAttemptLogEntity
import com.focusharbor.data.db.entity.BlockedWebsiteEntity
import com.focusharbor.data.db.entity.DeviceAudioPlaylistStateEntity
import com.focusharbor.data.db.entity.EmergencyAllowanceStateEntity
import com.focusharbor.data.db.entity.NotificationSilenceRuleEntity
import com.focusharbor.data.db.entity.PauseLogEntity
import com.focusharbor.data.db.entity.PomodoroSessionEntity
import com.focusharbor.data.db.entity.QuranOfflineAudioEntity
import com.focusharbor.data.db.entity.QuranProgressEntity
import com.focusharbor.data.db.entity.ReportAggregateDailyEntity
import com.focusharbor.data.db.entity.ScheduleEntity
import com.focusharbor.data.db.entity.SoundAssetEntity
import com.focusharbor.data.db.entity.SoundMixEntity
import com.focusharbor.data.db.entity.StudyGoalEntity
import com.focusharbor.data.db.entity.StudySessionEntity
import com.focusharbor.data.db.entity.SubjectEntity
import com.focusharbor.data.db.entity.TodoTaskEntity
import com.focusharbor.data.db.entity.TrackedAppEntity
import com.focusharbor.data.db.entity.WorryJournalEntryEntity
import com.focusharbor.data.db.entity.WorryTimeScheduleEntity

// Additional feature DAOs are added alongside each feature's repository per 06_Plan.md Task 1.2.
@Database(
    entities = [
        AppPreferencesEntity::class,
        TrackedAppEntity::class,
        BlockedWebsiteEntity::class,
        ScheduleEntity::class,
        PomodoroSessionEntity::class,
        SubjectEntity::class,
        StudySessionEntity::class,
        StudyGoalEntity::class,
        TodoTaskEntity::class,
        BlockedAttemptLogEntity::class,
        PauseLogEntity::class,
        EmergencyAllowanceStateEntity::class,
        SoundAssetEntity::class,
        SoundMixEntity::class,
        DeviceAudioPlaylistStateEntity::class,
        QuranProgressEntity::class,
        QuranOfflineAudioEntity::class,
        NotificationSilenceRuleEntity::class,
        WorryJournalEntryEntity::class,
        WorryTimeScheduleEntity::class,
        ReportAggregateDailyEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class FocusHarborDatabase : RoomDatabase() {
    abstract fun appPreferencesDao(): AppPreferencesDao
    abstract fun pauseLogDao(): PauseLogDao
    abstract fun pomodoroSessionDao(): PomodoroSessionDao
    abstract fun subjectDao(): SubjectDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun studyGoalDao(): StudyGoalDao
    abstract fun todoTaskDao(): TodoTaskDao
    abstract fun emergencyAllowanceStateDao(): EmergencyAllowanceStateDao
    abstract fun blockedAttemptLogDao(): BlockedAttemptLogDao
    abstract fun blockedWebsiteDao(): BlockedWebsiteDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun soundAssetDao(): SoundAssetDao
    abstract fun soundMixDao(): SoundMixDao
    abstract fun trackedAppDao(): TrackedAppDao
    abstract fun worryJournalEntryDao(): WorryJournalEntryDao
    abstract fun worryTimeScheduleDao(): WorryTimeScheduleDao
    abstract fun notificationSilenceRuleDao(): NotificationSilenceRuleDao

    companion object {
        const val DATABASE_NAME = "focus_harbor.db"

        // All schema changes must add explicit Migration objects here.
        // Never use fallbackToDestructiveMigration() (05_Schema.md §4, CLAUDE.md rule 7).
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_preferences ADD COLUMN pinUnlockFirstMethod TEXT NOT NULL DEFAULT 'pin'",
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE pause_logs ADD COLUMN startedElapsedRealtimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pause_logs ADD COLUMN endedElapsedRealtimeMs INTEGER")
                db.execSQL("ALTER TABLE pause_logs ADD COLUMN startedBootCount INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE pause_logs ADD COLUMN allowancePeriodStartAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE pause_logs ADD COLUMN targetPackageName TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pause_logs_startedAt ON pause_logs (startedAt)")

                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastMeteredWallTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastMeteredElapsedRealtimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastMeteredBootCount INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastMeteredRemainderMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastObservedWallTime INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastObservedElapsedRealtimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN lastObservedBootCount INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN resetTimeSnapshot TEXT NOT NULL DEFAULT '00:00'")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN resetZoneId TEXT NOT NULL DEFAULT 'UTC'")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN resetScheduleAnchorAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN resetScheduleAnchorElapsedRealtimeMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE emergency_allowance_state ADD COLUMN resetScheduleAnchorBootCount INTEGER NOT NULL DEFAULT -1")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_preferences ADD COLUMN homeBackgroundOption INTEGER NOT NULL DEFAULT 1",
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_preferences ADD COLUMN sessionBackgroundOption INTEGER NOT NULL DEFAULT 1",
                )
            }
        }

        // Safety Mode was removed; its JSON column is dropped. Requires SQLite 3.35+ (minSdk is 34).
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_preferences DROP COLUMN safetyModeJson")
            }
        }

        // Reflect Pause keeps its own settings, separate from Honesty Reminder.
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_preferences ADD COLUMN reflectPauseJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        // Notification Settings: master switch and Calm Space alert gate.
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_preferences ADD COLUMN notifMasterEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE app_preferences ADD COLUMN notifCalmAlertsEnabled INTEGER NOT NULL DEFAULT 1")
                // Safety net: no earlier migration creates this table, so make sure it exists.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS notification_silence_rules (" +
                        "packageName TEXT NOT NULL PRIMARY KEY, isSilenced INTEGER NOT NULL)",
                )
            }
        }

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
        )

        @Volatile
        private var instance: FocusHarborDatabase? = null

        fun getInstance(context: Context): FocusHarborDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusHarborDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
    }
}
