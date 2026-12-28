package com.soglia.app.data.repository

import com.soglia.app.core.model.AppUsageSummary
import com.soglia.app.core.model.DailyUsagePoint
import com.soglia.app.core.model.FocusScoreBreakdown
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.InstalledAppsProvider
import com.soglia.app.core.util.SystemWhitelistProvider
import com.soglia.app.data.local.db.AppOpenEventDao
import com.soglia.app.data.local.db.DailyFocusLogDao
import com.soglia.app.data.local.db.DailyFocusLogEntity
import com.soglia.app.data.system.UsageStatsDataSource
import com.soglia.app.domain.engine.FocusScoreCalculator
import com.soglia.app.domain.engine.RuleEvaluator
import java.time.Instant
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class AnalyticsSnapshot(
    val focusScore: FocusScoreBreakdown,
    val totalScreenTimeMinutes: Int,
    val focusedMinutesToday: Int,
    val distractingMinutesToday: Int,
    val reclaimedMinutesToday: Int,
    val blockedAttemptsToday: Int,
    val streakDays: Int,
    val topApps: List<AppUsageSummary>,
    val weeklyTrend: List<DailyUsagePoint>
)

@Singleton
class AnalyticsRepository @Inject constructor(
    private val usageStatsDataSource: UsageStatsDataSource,
    private val installedAppsProvider: InstalledAppsProvider,
    private val systemWhitelistProvider: SystemWhitelistProvider,
    private val appOpenEventDao: AppOpenEventDao,
    private val dailyFocusLogDao: DailyFocusLogDao,
    private val focusRepository: FocusRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun getTodayUsageMinutesMapCached(): Map<String, Int> {
        val settings = focusRepository.currentSettings()
        return usageStatsDataSource.getTodayUsageMinutes(settings.dailyResetHour)
    }

    suspend fun loadAnalyticsSnapshot(forceRefresh: Boolean = false): AnalyticsSnapshot {
        val settings = focusRepository.currentSettings()
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val dayBucket = RuleEvaluator.currentDayBucketKey(nowEpoch, zone, settings.dailyResetHour)

        val todayUsageMap = usageStatsDataSource.getTodayUsageMinutes(settings.dailyResetHour, forceRefresh)
        val openCounts = appOpenEventDao.countOpensByPackage(dayBucket).associate { it.packageName to it.cnt }
        val distractingPackages = settings.distractingPackages

        val totalScreenMinutes = todayUsageMap.values.sum()
        val distractingMinutes = todayUsageMap
            .filterKeys { it in distractingPackages }
            .values.sum()
        val focusedMinutes = focusRepository.getTodayFocusedMinutes()
        val reclaimedToday = if (settings.reclaimedDateIso == dayBucket) settings.reclaimedMinutesToday else 0
        val blockedAttempts = appOpenEventDao.countBlockedForDay(dayBucket)

        val scoreBreakdown = FocusScoreCalculator.calculate(
            focusedMinutes = focusedMinutes,
            distractingMinutes = distractingMinutes,
            streakDays = settings.currentStreakDays
        )

        // Persist today's snapshot locally for the 7-day trend
        dailyFocusLogDao.upsert(
            DailyFocusLogEntity(
                dateIso = dayBucket,
                focusedMinutes = focusedMinutes,
                distractingMinutes = distractingMinutes,
                blockedAttemptsCount = blockedAttempts,
                reclaimedMinutes = reclaimedToday,
                focusScore = scoreBreakdown.score
            )
        )

        val systemProtected = systemWhitelistProvider.getProtectedPackages()
        val topApps = todayUsageMap.entries
            .filter { (pkg, _) -> pkg !in systemProtected }
            .sortedByDescending { it.value }
            .take(15)
            .map { (pkg, mins) ->
                AppUsageSummary(
                    packageName = pkg,
                    appName = installedAppsProvider.getAppLabel(pkg),
                    usageMinutes = mins,
                    openCount = openCounts[pkg] ?: 0,
                    isDistracting = pkg in distractingPackages
                )
            }

        // Build 7-day series
        val todayDate = Instant.ofEpochMilli(nowEpoch).atZone(zone).toLocalDate()
        val dates = (6L downTo 0L).map { todayDate.minusDays(it) }
        val persistedLogs = dailyFocusLogDao.getForDates(dates.map { it.toString() }).associateBy { it.dateIso }

        val trend = dates.map { date ->
            val iso = date.toString()
            val log = persistedLogs[iso]
            val dayLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ITALIAN)
                .take(3)
                .replaceFirstChar { it.uppercaseChar() }
            if (log != null) {
                DailyUsagePoint(
                    dateIso = iso,
                    dayLabel = dayLabel,
                    focusedMinutes = log.focusedMinutes,
                    distractingMinutes = log.distractingMinutes,
                    reclaimedMinutes = log.reclaimedMinutes,
                    focusScore = log.focusScore
                )
            } else {
                val usageForDay = usageStatsDataSource.getUsageMinutesForDate(date, settings.dailyResetHour)
                val distForDay = usageForDay.filterKeys { it in distractingPackages }.values.sum()
                DailyUsagePoint(
                    dateIso = iso,
                    dayLabel = dayLabel,
                    focusedMinutes = 0,
                    distractingMinutes = distForDay,
                    reclaimedMinutes = 0,
                    focusScore = FocusScoreCalculator.calculate(0, distForDay, 0).score
                )
            }
        }

        return AnalyticsSnapshot(
            focusScore = scoreBreakdown,
            totalScreenTimeMinutes = totalScreenMinutes,
            focusedMinutesToday = focusedMinutes,
            distractingMinutesToday = distractingMinutes,
            reclaimedMinutesToday = reclaimedToday,
            blockedAttemptsToday = blockedAttempts,
            streakDays = settings.currentStreakDays,
            topApps = topApps,
            weeklyTrend = trend
        )
    }

    suspend fun getQuickFocusScore(): FocusScoreBreakdown {
        val settings = focusRepository.currentSettings()
        val usageMap = usageStatsDataSource.getTodayUsageMinutes(settings.dailyResetHour)
        val distractingMinutes = usageMap.filterKeys { it in settings.distractingPackages }.values.sum()
        val focusedMinutes = focusRepository.getTodayFocusedMinutes()
        return FocusScoreCalculator.calculate(focusedMinutes, distractingMinutes, settings.currentStreakDays)
    }
}
