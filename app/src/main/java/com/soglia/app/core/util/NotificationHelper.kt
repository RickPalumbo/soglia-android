package com.soglia.app.core.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.soglia.app.MainActivity
import com.soglia.app.R
import com.soglia.app.core.model.WellnessReminder
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val manager: NotificationManager?
        get() = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun createChannels() {
        val nm = manager ?: return
        val sessionChannel = NotificationChannel(
            CHANNEL_SESSION,
            context.getString(R.string.notif_channel_session_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_session_desc)
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
        }
        val wellnessChannel = NotificationChannel(
            CHANNEL_WELLNESS,
            context.getString(R.string.notif_channel_wellness_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_wellness_desc)
            setShowBadge(false)
        }
        nm.createNotificationChannels(listOf(sessionChannel, alertChannel, wellnessChannel))
    }

    fun showAccessibilityDisabledAlert() {
        val nm = manager ?: return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_tile_focus)
            .setContentTitle(context.getString(R.string.notif_accessibility_disabled_title))
            .setContentText(context.getString(R.string.notif_accessibility_disabled_body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_ACCESSIBILITY_DISABLED, notification) }
    }

    fun cancelAccessibilityDisabledAlert() {
        runCatching { manager?.cancel(NOTIF_ID_ACCESSIBILITY_DISABLED) }
    }

    fun showPomodoroPhaseNotification(isBreak: Boolean, minutes: Int) {
        val nm = manager ?: return
        val title = if (isBreak) {
            context.getString(R.string.notif_pomodoro_break_title)
        } else {
            context.getString(R.string.notif_pomodoro_work_title)
        }
        val body = if (isBreak) {
            context.getString(R.string.notif_pomodoro_break_body, minutes)
        } else {
            context.getString(R.string.notif_pomodoro_work_body, minutes)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_tile_focus)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppPendingIntent())
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_SESSION, notification) }
    }

    fun showSessionEndedNotification() {
        val nm = manager ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_tile_focus)
            .setContentTitle(context.getString(R.string.notif_session_ended_title))
            .setContentText(context.getString(R.string.notif_session_ended_body))
            .setContentIntent(openAppPendingIntent())
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_SESSION, notification) }
    }

    fun showWellnessReminderNotification(reminder: WellnessReminder) {
        val nm = manager ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_WELLNESS)
            .setSmallIcon(R.drawable.ic_tile_focus)
            .setContentTitle(reminder.title)
            .setContentText(reminder.message)
            .setContentIntent(openAppPendingIntent())
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIF_ID_WELLNESS_BASE + (reminder.id % 500).toInt(), notification) }
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_SESSION = "soglia_session"
        const val CHANNEL_ALERT = "soglia_alert"
        const val CHANNEL_WELLNESS = "soglia_wellness"
        private const val NOTIF_ID_SESSION = 1001
        private const val NOTIF_ID_ACCESSIBILITY_DISABLED = 1002
        private const val NOTIF_ID_WELLNESS_BASE = 3000
        private const val REQ_OPEN_APP = 2001
    }
}
