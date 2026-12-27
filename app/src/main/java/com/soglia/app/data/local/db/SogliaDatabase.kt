package com.soglia.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        BlockRuleEntity::class,
        ActiveSessionEntity::class,
        BrainDumpEntity::class,
        DailyFocusLogEntity::class,
        AppOpenEventEntity::class,
        TempUnlockEntity::class,
        WellnessReminderEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(SogliaTypeConverters::class)
abstract class SogliaDatabase : RoomDatabase() {
    abstract fun blockRuleDao(): BlockRuleDao
    abstract fun activeSessionDao(): ActiveSessionDao
    abstract fun brainDumpDao(): BrainDumpDao
    abstract fun dailyFocusLogDao(): DailyFocusLogDao
    abstract fun appOpenEventDao(): AppOpenEventDao
    abstract fun tempUnlockDao(): TempUnlockDao
    abstract fun wellnessReminderDao(): WellnessReminderDao
}
