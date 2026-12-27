package com.soglia.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.time.SystemClockProvider
import com.soglia.app.data.local.db.ActiveSessionDao
import com.soglia.app.data.local.db.AppOpenEventDao
import com.soglia.app.data.local.db.BlockRuleDao
import com.soglia.app.data.local.db.BrainDumpDao
import com.soglia.app.data.local.db.DailyFocusLogDao
import com.soglia.app.data.local.db.SogliaDatabase
import com.soglia.app.data.local.db.TempUnlockDao
import com.soglia.app.data.local.db.WellnessReminderDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideClockProvider(): ClockProvider = SystemClockProvider()

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `wellness_reminders` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `message` TEXT NOT NULL,
                    `icon` TEXT NOT NULL,
                    `intervalMinutes` INTEGER NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `onlyDuringFocus` INTEGER NOT NULL,
                    `quietStartHour` INTEGER NOT NULL,
                    `quietEndHour` INTEGER NOT NULL,
                    `completedTodayCount` INTEGER NOT NULL,
                    `lastCompletedDateIso` TEXT NOT NULL,
                    `nextTriggerEpochMs` INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SogliaDatabase =
        Room.databaseBuilder(
            context,
            SogliaDatabase::class.java,
            "soglia_local.db"
        )
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideBlockRuleDao(db: SogliaDatabase): BlockRuleDao = db.blockRuleDao()

    @Provides
    fun provideActiveSessionDao(db: SogliaDatabase): ActiveSessionDao = db.activeSessionDao()

    @Provides
    fun provideBrainDumpDao(db: SogliaDatabase): BrainDumpDao = db.brainDumpDao()

    @Provides
    fun provideDailyFocusLogDao(db: SogliaDatabase): DailyFocusLogDao = db.dailyFocusLogDao()

    @Provides
    fun provideAppOpenEventDao(db: SogliaDatabase): AppOpenEventDao = db.appOpenEventDao()

    @Provides
    fun provideTempUnlockDao(db: SogliaDatabase): TempUnlockDao = db.tempUnlockDao()

    @Provides
    fun provideWellnessReminderDao(db: SogliaDatabase): WellnessReminderDao = db.wellnessReminderDao()
}
