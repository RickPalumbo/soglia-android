package com.soglia.app.data.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.soglia.app.blocker.SessionBoundaryReceiver
import com.soglia.app.blocker.WellnessReminderReceiver
import com.soglia.app.core.model.ActiveSession
import com.soglia.app.core.time.ClockProvider
import com.soglia.app.domain.engine.RuleEvaluator
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules session completion and Pomodoro phase boundaries with exact alarms
 * when permitted, falling back gracefully to setAndAllowWhileIdle otherwise.
 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clockProvider: ClockProvider
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun scheduleSessionExpiry(session: ActiveSession) {
        val triggerAt = RuleEvaluator.effectiveSessionEndEpochMs(
            session = session,
            nowEpochMs = clockProvider.nowEpochMs(),
            nowElapsedMs = clockProvider.elapsedRealtimeMs()
        )
        val intent = Intent(context, SessionBoundaryReceiver::class.java).apply {
            action = ACTION_SESSION_EXPIRED
            putExtra(EXTRA_SESSION_ID, session.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_SESSION_BASE + (session.id % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleSafe(triggerAt, pi)

        if (session.isPomodoro) {
            scheduleNextPomodoroPhase(session)
        }
    }

    fun scheduleNextPomodoroPhase(session: ActiveSession) {
        val nowEpoch = clockProvider.nowEpochMs()
        val nowElapsed = clockProvider.elapsedRealtimeMs()
        val phase = RuleEvaluator.computePomodoroPhase(session, nowEpoch, nowElapsed) ?: return
        val sessionEnd = RuleEvaluator.effectiveSessionEndEpochMs(session, nowEpoch, nowElapsed)
        val nextTransition = nowEpoch + phase.remainingMs
        if (nextTransition >= sessionEnd) return

        val intent = Intent(context, SessionBoundaryReceiver::class.java).apply {
            action = ACTION_POMODORO_PHASE
            putExtra(EXTRA_SESSION_ID, session.id)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_POMODORO_BASE + (session.id % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleSafe(nextTransition, pi)
    }

    fun cancelSessionAlarms(sessionId: Long) {
        val am = alarmManager ?: return
        val expiryIntent = Intent(context, SessionBoundaryReceiver::class.java).apply {
            action = ACTION_SESSION_EXPIRED
        }
        val pomoIntent = Intent(context, SessionBoundaryReceiver::class.java).apply {
            action = ACTION_POMODORO_PHASE
        }
        val expiryPi = PendingIntent.getBroadcast(
            context,
            REQ_SESSION_BASE + (sessionId % 1000).toInt(),
            expiryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pomoPi = PendingIntent.getBroadcast(
            context,
            REQ_POMODORO_BASE + (sessionId % 1000).toInt(),
            pomoIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(expiryPi)
        am.cancel(pomoPi)
    }

    fun scheduleWellnessReminder(reminderId: Long, triggerAtEpochMs: Long) {
        val intent = Intent(context, WellnessReminderReceiver::class.java).apply {
            action = ACTION_WELLNESS_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_WELLNESS_BASE + (reminderId % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleSafe(triggerAtEpochMs, pi)
    }

    fun cancelWellnessReminder(reminderId: Long) {
        val am = alarmManager ?: return
        val intent = Intent(context, WellnessReminderReceiver::class.java).apply {
            action = ACTION_WELLNESS_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_WELLNESS_BASE + (reminderId % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun scheduleSafe(triggerAtEpochMs: Long, pendingIntent: PendingIntent) {
        val am = alarmManager ?: return
        val safeTrigger = triggerAtEpochMs.coerceAtLeast(clockProvider.nowEpochMs() + 1_000L)
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pendingIntent)
            }
        }
    }

    companion object {
        const val ACTION_SESSION_EXPIRED = "com.soglia.app.ACTION_SESSION_EXPIRED"
        const val ACTION_POMODORO_PHASE = "com.soglia.app.ACTION_POMODORO_PHASE"
        const val ACTION_WELLNESS_REMINDER = "com.soglia.app.ACTION_WELLNESS_REMINDER"
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        private const val REQ_SESSION_BASE = 4000
        private const val REQ_POMODORO_BASE = 5000
        private const val REQ_WELLNESS_BASE = 6000
    }
}
