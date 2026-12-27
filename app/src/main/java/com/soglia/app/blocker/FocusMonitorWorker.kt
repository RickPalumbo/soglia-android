package com.soglia.app.blocker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.soglia.app.core.util.NotificationHelper
import com.soglia.app.core.util.PermissionChecker
import com.soglia.app.data.repository.AnalyticsRepository
import com.soglia.app.data.repository.FocusRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Low-frequency periodic maintenance (every 30 minutes):
 * - Reconciles expired sessions
 * - Warns discretely if AccessibilityService is turned off during an active session
 * - Refreshes daily local analytics snapshot and prunes events older than 30 days
 */
@HiltWorker
class FocusMonitorWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val focusRepository: FocusRepository,
    private val analyticsRepository: AnalyticsRepository,
    private val permissionChecker: PermissionChecker,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            focusRepository.reconcileActiveSessions()
            val activeSessions = focusRepository.getActiveSessionsSnapshot()
            if (activeSessions.isNotEmpty() && !permissionChecker.isAccessibilityServiceEnabled()) {
                notificationHelper.showAccessibilityDisabledAlert()
            }
            if (permissionChecker.isUsageStatsGranted()) {
                analyticsRepository.loadAnalyticsSnapshot(forceRefresh = false)
            }
            focusRepository.cleanupOldEvents()
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        const val WORK_NAME = "soglia_focus_monitor"
    }
}
