package com.soglia.app.data.repository

import com.soglia.app.core.model.WellnessReminder
import com.soglia.app.core.model.WellnessReminderIcon
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.core.util.NotificationHelper
import com.soglia.app.data.local.db.WellnessReminderDao
import com.soglia.app.data.local.db.WellnessReminderEntity
import com.soglia.app.data.system.AlarmScheduler
import com.soglia.app.domain.engine.RuleEvaluator
import com.soglia.app.domain.engine.WellnessReminderCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WellnessRepository @Inject constructor(
    private val reminderDao: WellnessReminderDao,
    private val focusRepository: FocusRepository,
    private val alarmScheduler: AlarmScheduler,
    private val notificationHelper: NotificationHelper,
    private val clockProvider: ClockProvider
) {
    val remindersFlow: Flow<List<WellnessReminder>> = reminderDao.observeAll().map { entities ->
        val todayIso = LocalDate.now(clockProvider.zoneId()).toString()
        entities.map { entity ->
            val domain = entity.toDomain()
            if (domain.lastCompletedDateIso != todayIso) {
                domain.copy(completedTodayCount = 0)
            } else {
                domain
            }
        }
    }

    suspend fun ensureDefaultsSeeded() {
        if (reminderDao.count() > 0) return
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val defaults = listOf(
            WellnessReminder(
                title = "Bevi un bicchiere d'acqua",
                message = "Fai un sorso adesso: la concentrazione ringrazia.",
                icon = WellnessReminderIcon.WATER,
                intervalMinutes = 45,
                enabled = true,
                onlyDuringFocus = false,
                quietStartHour = 22,
                quietEndHour = 8
            ),
            WellnessReminder(
                title = "Riposa gli occhi (20-20-20)",
                message = "Guarda un punto lontano a 6 metri per 20 secondi.",
                icon = WellnessReminderIcon.EYES,
                intervalMinutes = 20,
                enabled = false,
                onlyDuringFocus = true,
                quietStartHour = 22,
                quietEndHour = 8
            ),
            WellnessReminder(
                title = "Postura e spalle",
                message = "Raddrizza la schiena e rilassa le spalle lontano dalle orecchie.",
                icon = WellnessReminderIcon.POSTURE,
                intervalMinutes = 60,
                enabled = false,
                onlyDuringFocus = true,
                quietStartHour = 22,
                quietEndHour = 8
            ),
            WellnessReminder(
                title = "3 respiri lenti",
                message = "Inspira per 4 secondi, espira lentamente per 6.",
                icon = WellnessReminderIcon.BREATHE,
                intervalMinutes = 30,
                enabled = false,
                onlyDuringFocus = true,
                quietStartHour = 22,
                quietEndHour = 8
            )
        )
        val entities = defaults.map { draft ->
            val next = if (draft.enabled) {
                WellnessReminderCalculator.computeNextTriggerEpochMs(draft, nowEpoch, zone)
            } else {
                0L
            }
            WellnessReminderEntity.fromDomain(draft.copy(nextTriggerEpochMs = next))
        }
        reminderDao.insertAll(entities)
        reconcileAllAlarms()
    }

    suspend fun toggleEnabled(id: Long, enabled: Boolean) {
        val current = reminderDao.getById(id)?.toDomain() ?: return
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val nextTrigger = if (enabled) {
            WellnessReminderCalculator.computeNextTriggerEpochMs(current.copy(enabled = true), nowEpoch, zone)
        } else {
            0L
        }
        reminderDao.upsert(
            WellnessReminderEntity.fromDomain(current.copy(enabled = enabled, nextTriggerEpochMs = nextTrigger))
        )
        if (enabled) {
            alarmScheduler.scheduleWellnessReminder(id, nextTrigger)
        } else {
            alarmScheduler.cancelWellnessReminder(id)
        }
    }

    suspend fun saveReminder(reminder: WellnessReminder): Long {
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val nextTrigger = if (reminder.enabled) {
            WellnessReminderCalculator.computeNextTriggerEpochMs(reminder, nowEpoch, zone)
        } else {
            0L
        }
        val savedId = reminderDao.upsert(
            WellnessReminderEntity.fromDomain(reminder.copy(nextTriggerEpochMs = nextTrigger))
        )
        val finalId = if (reminder.id != 0L) reminder.id else savedId
        if (reminder.enabled) {
            alarmScheduler.scheduleWellnessReminder(finalId, nextTrigger)
        } else {
            alarmScheduler.cancelWellnessReminder(finalId)
        }
        return finalId
    }

    suspend fun deleteReminder(id: Long) {
        alarmScheduler.cancelWellnessReminder(id)
        reminderDao.deleteById(id)
    }

    suspend fun markCompletedToday(id: Long) {
        val current = reminderDao.getById(id)?.toDomain() ?: return
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val todayIso = LocalDate.now(zone).toString()
        val newCount = if (current.lastCompletedDateIso == todayIso) current.completedTodayCount + 1 else 1
        val nextTrigger = if (current.enabled) {
            WellnessReminderCalculator.computeNextTriggerEpochMs(current, nowEpoch, zone)
        } else {
            0L
        }
        reminderDao.upsert(
            WellnessReminderEntity.fromDomain(
                current.copy(
                    completedTodayCount = newCount,
                    lastCompletedDateIso = todayIso,
                    nextTriggerEpochMs = nextTrigger
                )
            )
        )
        if (current.enabled) {
            alarmScheduler.scheduleWellnessReminder(id, nextTrigger)
        }
    }

    suspend fun handleReminderTriggered(id: Long) {
        val reminder = reminderDao.getById(id)?.toDomain() ?: return
        if (!reminder.enabled) return

        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val zone = clockProvider.zoneId()

        val unifiedActive = RuleEvaluator.computeUnifiedActiveBlock(
            nowEpochMs = nowEpoch,
            nowElapsedMs = nowElapsed,
            zoneId = zone,
            activeSessions = focusRepository.getActiveSessionsSnapshot(),
            rules = focusRepository.getEnabledRulesSnapshot()
        )
        val isAnyBlockActive = unifiedActive != null

        if (WellnessReminderCalculator.shouldDeliverNow(reminder, isAnyBlockActive, nowEpoch, zone)) {
            notificationHelper.showWellnessReminderNotification(reminder)
        }

        val nextTrigger = WellnessReminderCalculator.computeNextTriggerEpochMs(reminder, nowEpoch, zone)
        reminderDao.upsert(
            WellnessReminderEntity.fromDomain(reminder.copy(nextTriggerEpochMs = nextTrigger))
        )
        alarmScheduler.scheduleWellnessReminder(id, nextTrigger)
    }

    suspend fun reconcileAllAlarms() {
        val nowEpoch = clockProvider.nowEpochMs()
        val zone = clockProvider.zoneId()
        val all = reminderDao.getAllOnce().map { it.toDomain() }
        for (reminder in all) {
            if (!reminder.enabled) {
                alarmScheduler.cancelWellnessReminder(reminder.id)
                continue
            }
            val next = if (reminder.nextTriggerEpochMs > nowEpoch + 5_000L) {
                reminder.nextTriggerEpochMs
            } else {
                WellnessReminderCalculator.computeNextTriggerEpochMs(reminder, nowEpoch, zone).also { computed ->
                    reminderDao.upsert(
                        WellnessReminderEntity.fromDomain(reminder.copy(nextTriggerEpochMs = computed))
                    )
                }
            }
            alarmScheduler.scheduleWellnessReminder(reminder.id, next)
        }
    }
}
