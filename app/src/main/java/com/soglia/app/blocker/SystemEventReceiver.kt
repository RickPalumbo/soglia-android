package com.soglia.app.blocker

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.soglia.app.core.util.NotificationHelper
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.FocusRepository
import com.soglia.app.data.repository.WellnessRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Re-aligns active sessions, Pomodoro alarms, DND/Grayscale state, and Accessibility health
 * after reboot, app upgrade, wall-clock change, timezone change, or exact-alarm permission change.
 */
@AndroidEntryPoint
class SystemEventReceiver : BroadcastReceiver() {

    @Inject lateinit var focusRepository: FocusRepository
    @Inject lateinit var wellnessRepository: WellnessRepository
    @Inject lateinit var permissionChecker: PermissionChecker
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val supported = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (!supported) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                focusRepository.reconcileActiveSessions()
                wellnessRepository.reconcileAllAlarms()
                val hasActive = focusRepository.getActiveSessionsSnapshot().isNotEmpty()
                if (hasActive && !permissionChecker.isAccessibilityServiceEnabled()) {
                    notificationHelper.showAccessibilityDisabledAlert()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
