package com.soglia.app.data.system

import android.app.usage.UsageStatsManager
import android.content.Context
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lazy UsageStatsManager reader with a 60-second in-memory cache.
 * NEVER polled in a loop — invoked only when checking TIME_LIMIT rules or opening Analytics.
 */
@Singleton
class UsageStatsDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker,
    private val clockProvider: ClockProvider
) {
    @Volatile
    private var cachedTodayMap: Map<String, Int> = emptyMap()

    @Volatile
    private var cachedAtMs: Long = 0L

    @Volatile
    private var cachedResetHour: Int = -1

    suspend fun getTodayUsageMinutes(resetHour: Int, forceRefresh: Boolean = false): Map<String, Int> =
        withContext(Dispatchers.IO) {
            if (!permissionChecker.isUsageStatsGranted()) return@withContext emptyMap()
            val now = clockProvider.nowEpochMs()
            if (!forceRefresh && cachedResetHour == resetHour && (now - cachedAtMs) < CACHE_TTL_MS) {
                return@withContext cachedTodayMap
            }
            val zone = clockProvider.zoneId()
            val nowZoned = Instant.ofEpochMilli(now).atZone(zone)
            val safeHour = resetHour.coerceIn(0, 23)
            val startDate = if (nowZoned.hour < safeHour) nowZoned.toLocalDate().minusDays(1) else nowZoned.toLocalDate()
            val startMs = ZonedDateTime.of(startDate, LocalTime.of(safeHour, 0), zone).toInstant().toEpochMilli()

            val map = queryRangeMinutes(startMs, now)
            cachedTodayMap = map
            cachedAtMs = now
            cachedResetHour = resetHour
            map
        }

    suspend fun getUsageMinutesForDate(date: LocalDate, resetHour: Int): Map<String, Int> =
        withContext(Dispatchers.IO) {
            if (!permissionChecker.isUsageStatsGranted()) return@withContext emptyMap()
            val zone = clockProvider.zoneId()
            val safeHour = resetHour.coerceIn(0, 23)
            val startMs = ZonedDateTime.of(date, LocalTime.of(safeHour, 0), zone).toInstant().toEpochMilli()
            val endMs = ZonedDateTime.of(date.plusDays(1), LocalTime.of(safeHour, 0), zone).toInstant().toEpochMilli()
                .coerceAtMost(clockProvider.nowEpochMs())
            if (endMs <= startMs) return@withContext emptyMap()
            queryRangeMinutes(startMs, endMs)
        }

    private fun queryRangeMinutes(startMs: Long, endMs: Long): Map<String, Int> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()
        return runCatching {
            val aggregated = usm.queryAndAggregateUsageStats(startMs, endMs) ?: emptyMap()
            aggregated.mapValues { (_, stats) ->
                (stats.totalTimeInForeground / 60_000L).toInt()
            }.filterValues { it > 0 }
        }.getOrDefault(emptyMap())
    }

    companion object {
        private const val CACHE_TTL_MS = 60_000L
    }
}
