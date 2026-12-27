package com.soglia.app.data.local.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockRuleDao {
    @Query("SELECT * FROM block_rules ORDER BY createdAtEpochMs DESC, id DESC")
    fun observeAll(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules WHERE enabled = 1")
    suspend fun getEnabledOnce(): List<BlockRuleEntity>

    @Query("SELECT * FROM block_rules")
    suspend fun getAllOnce(): List<BlockRuleEntity>

    @Query("SELECT * FROM block_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BlockRuleEntity?

    @Upsert
    suspend fun upsert(entity: BlockRuleEntity): Long

    @Delete
    suspend fun delete(entity: BlockRuleEntity)

    @Query("UPDATE block_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

@Dao
interface ActiveSessionDao {
    @Query("SELECT * FROM active_sessions WHERE isActive = 1 ORDER BY endEpochMs DESC")
    fun observeActive(): Flow<List<ActiveSessionEntity>>

    @Query("SELECT * FROM active_sessions WHERE isActive = 1 ORDER BY endEpochMs DESC")
    suspend fun getActiveOnce(): List<ActiveSessionEntity>

    @Query("SELECT * FROM active_sessions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ActiveSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ActiveSessionEntity): Long

    @Upsert
    suspend fun upsert(entity: ActiveSessionEntity): Long

    @Query("UPDATE active_sessions SET isActive = 0, endedEarly = :endedEarly WHERE id = :id")
    suspend fun markEnded(id: Long, endedEarly: Boolean)

    @Query("SELECT COALESCE(SUM(durationMs), 0) FROM active_sessions WHERE startEpochMs >= :sinceEpochMs")
    suspend fun sumPlannedDurationSince(sinceEpochMs: Long): Long
}

@Dao
interface BrainDumpDao {
    @Query("SELECT * FROM brain_dump_notes ORDER BY isResolved ASC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<BrainDumpEntity>>

    @Query("SELECT COUNT(*) FROM brain_dump_notes WHERE isResolved = 0")
    fun observeUnresolvedCount(): Flow<Int>

    @Insert
    suspend fun insert(entity: BrainDumpEntity): Long

    @Query("UPDATE brain_dump_notes SET isResolved = :resolved WHERE id = :id")
    suspend fun setResolved(id: Long, resolved: Boolean)

    @Query("DELETE FROM brain_dump_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface DailyFocusLogDao {
    @Query("SELECT * FROM daily_focus_logs ORDER BY dateIso DESC LIMIT 7")
    fun observeLastSevenDays(): Flow<List<DailyFocusLogEntity>>

    @Query("SELECT * FROM daily_focus_logs WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getByDate(dateIso: String): DailyFocusLogEntity?

    @Query("SELECT * FROM daily_focus_logs WHERE dateIso IN (:dates)")
    suspend fun getForDates(dates: List<String>): List<DailyFocusLogEntity>

    @Upsert
    suspend fun upsert(entity: DailyFocusLogEntity)
}

@Dao
interface AppOpenEventDao {
    @Insert
    suspend fun insert(entity: AppOpenEventEntity)

    @Query("SELECT COUNT(*) FROM app_open_events WHERE packageName = :packageName AND dayBucketKey = :dayBucketKey AND wasBlocked = 0")
    suspend fun countAllowedOpensForDay(packageName: String, dayBucketKey: String): Int

    @Query("SELECT packageName, COUNT(*) as cnt FROM app_open_events WHERE dayBucketKey = :dayBucketKey GROUP BY packageName")
    suspend fun countOpensByPackage(dayBucketKey: String): List<PackageOpenCount>

    @Query("SELECT COUNT(*) FROM app_open_events WHERE dayBucketKey = :dayBucketKey AND wasBlocked = 1")
    suspend fun countBlockedForDay(dayBucketKey: String): Int

    @Query("DELETE FROM app_open_events WHERE timestampEpochMs < :olderThanEpochMs")
    suspend fun deleteOlderThan(olderThanEpochMs: Long)
}

data class PackageOpenCount(
    val packageName: String,
    val cnt: Int
)

@Dao
interface TempUnlockDao {
    @Query("SELECT * FROM temp_unlocks")
    suspend fun getAllOnce(): List<TempUnlockEntity>

    @Upsert
    suspend fun upsert(entity: TempUnlockEntity)

    @Query("DELETE FROM temp_unlocks WHERE packageName = :packageName")
    suspend fun delete(packageName: String)

    @Query("DELETE FROM temp_unlocks WHERE expiresAtEpochMs <= :nowEpochMs")
    suspend fun deleteExpired(nowEpochMs: Long)
}

@Dao
interface WellnessReminderDao {
    @Query("SELECT * FROM wellness_reminders ORDER BY id ASC")
    fun observeAll(): Flow<List<WellnessReminderEntity>>

    @Query("SELECT * FROM wellness_reminders ORDER BY id ASC")
    suspend fun getAllOnce(): List<WellnessReminderEntity>

    @Query("SELECT * FROM wellness_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WellnessReminderEntity?

    @Query("SELECT COUNT(*) FROM wellness_reminders")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(entity: WellnessReminderEntity): Long

    @Insert
    suspend fun insertAll(entities: List<WellnessReminderEntity>)

    @Query("DELETE FROM wellness_reminders WHERE id = :id")
    suspend fun deleteById(id: Long)
}
