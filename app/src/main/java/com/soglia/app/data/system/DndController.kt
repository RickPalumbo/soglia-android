package com.soglia.app.data.system

import android.app.NotificationManager
import android.content.Context
import com.soglia.app.core.util.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional Do Not Disturb controller respecting the user's system priority exceptions
 * (favorite/repeated callers, alarms).
 */
@Singleton
class DndController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker
) {
    private var previousFilter: Int? = null

    fun enableFocusDnd() {
        if (!permissionChecker.isDndPolicyGranted()) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            if (previousFilter == null) {
                previousFilter = nm.currentInterruptionFilter
            }
            if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            }
        }
    }

    fun restorePreviousDnd() {
        if (!permissionChecker.isDndPolicyGranted()) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            val restoreTo = previousFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
            nm.setInterruptionFilter(restoreTo)
            previousFilter = null
        }
    }
}
