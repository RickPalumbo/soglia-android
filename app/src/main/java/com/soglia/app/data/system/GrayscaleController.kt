package com.soglia.app.data.system

import android.content.Context
import android.provider.Settings
import com.soglia.app.core.util.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional grayscale mode via WRITE_SECURE_SETTINGS (granted manually via ADB by advanced users).
 * Never mandatory and always wrapped safely in runCatching.
 */
@Singleton
class GrayscaleController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionChecker: PermissionChecker
) {
    fun setGrayscale(enabled: Boolean): Boolean {
        if (!permissionChecker.hasWriteSecureSettings()) return false
        return runCatching {
            val cr = context.contentResolver
            if (enabled) {
                Settings.Secure.putInt(cr, SETTING_DALTONIZER_ENABLED, 1)
                Settings.Secure.putInt(cr, SETTING_DALTONIZER, DALTONIZER_MONOCHROME)
            } else {
                Settings.Secure.putInt(cr, SETTING_DALTONIZER_ENABLED, 0)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val SETTING_DALTONIZER_ENABLED = "accessibility_display_daltonizer_enabled"
        private const val SETTING_DALTONIZER = "accessibility_display_daltonizer"
        private const val DALTONIZER_MONOCHROME = 0

        const val ADB_GRANT_COMMAND =
            "adb shell pm grant com.soglia.app android.permission.WRITE_SECURE_SETTINGS"
    }
}
