package com.soglia.app.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Packages that must NEVER be blocked under any circumstance:
 * emergency/dialer, SystemUI, active IME, default launcher, and Soglia itself.
 */
@Singleton
class SystemWhitelistProvider @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var cachedWhitelist: Set<String> = emptySet()

    @Volatile
    private var lastRefreshMs: Long = 0L

    fun getProtectedPackages(): Set<String> {
        val now = System.currentTimeMillis()
        if (cachedWhitelist.isNotEmpty() && now - lastRefreshMs < CACHE_TTL_MS) {
            return cachedWhitelist
        }
        val result = mutableSetOf<String>()
        result.add(context.packageName)
        result.addAll(STATIC_ESSENTIALS)

        runCatching {
            val pm = context.packageManager

            // Default home launcher(s)
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
                ?.let { result.add(it) }
            pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }

            // Dialer apps
            val dialIntent = Intent(Intent.ACTION_DIAL)
            pm.queryIntentActivities(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .forEach { result.add(it) }

            // Installed / active IMEs
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { result.add(it.packageName) }
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')
                ?.takeIf { it.isNotBlank() }
                ?.let { result.add(it) }
        }

        cachedWhitelist = result
        lastRefreshMs = now
        return result
    }

    fun isSystemProtected(packageName: String): Boolean {
        if (packageName.isBlank()) return true
        return packageName in getProtectedPackages()
    }

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L

        val STATIC_ESSENTIALS = setOf(
            "android",
            "com.android.systemui",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.android.incallui",
            "com.android.contacts",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )
    }
}
