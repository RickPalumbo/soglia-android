package com.soglia.app.core.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import com.soglia.app.core.model.AppGroupPreset
import com.soglia.app.core.model.InstalledAppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstalledAppsProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val systemWhitelistProvider: SystemWhitelistProvider
) {
    private val appNameCache = mutableMapOf<String, String>()

    suspend fun getLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val systemProtected = systemWhitelistProvider.getProtectedPackages()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = runCatching {
            pm.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())

        resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg in systemProtected) return@mapNotNull null
                val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
                appNameCache[pkg] = label
                InstalledAppInfo(
                    packageName = pkg,
                    appName = label,
                    suggestedGroup = classifyPackage(pkg, label)
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(compareBy({ it.suggestedGroup == AppGroupPreset.CUSTOM }, { it.appName.lowercase() }))
    }

    fun getAppLabel(packageName: String): String {
        appNameCache[packageName]?.let { return it }
        return runCatching {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString().also { appNameCache[packageName] = it }
        }.getOrDefault(packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() })
    }

    fun getAppIcon(packageName: String): Drawable? = runCatching {
        context.packageManager.getApplicationIcon(packageName)
    }.getOrNull()

    fun getPackagesForPreset(apps: List<InstalledAppInfo>, preset: AppGroupPreset): Set<String> {
        return apps.filter { it.suggestedGroup == preset }.map { it.packageName }.toSet()
    }

    companion object {
        private val SOCIAL_HINTS = listOf(
            "instagram", "tiktok", "musically", "zhiliaoapp", "facebook", "katana",
            "twitter", "reddit", "snapchat", "pinterest", "threads", "barcelona",
            "linkedin", "tumblr", "bereal"
        )
        private val VIDEO_HINTS = listOf(
            "youtube", "netflix", "twitch", "primevideo", "disney", "hbo", "crunchyroll",
            "dailymotion", "vimeo", "plex", "raiplay"
        )
        private val MESSAGING_HINTS = listOf(
            "whatsapp", "telegram", "discord", "messenger", "orca", "signal", "viber", "slack"
        )
        private val GAME_HINTS = listOf(
            "supercell", "clash", "brawl", "roblox", "minecraft", "pubg", "fortnite",
            "candycrush", "king.", "mojang", "activision", "niantic", "pokemon", "game",
            "ea.", "ubisoft", "riotgames", "genshin"
        )

        val DEFAULT_ALWAYS_ALLOWED_HINTS = listOf(
            "maps", "calendar", "calculator", "clock", "alarm", "authenticator", "authy",
            "bitwarden", "1password", "keepass", "notes", "obsidian", "notion", "pdf",
            "adobe.reader", "bank", "intesasanpaolo", "unicredit", "revolut", "paypal", "satispay"
        )

        fun classifyPackage(packageName: String, label: String): AppGroupPreset {
            val haystack = "${packageName.lowercase()} ${label.lowercase()}"
            return when {
                SOCIAL_HINTS.any { it in haystack } -> AppGroupPreset.SOCIAL
                VIDEO_HINTS.any { it in haystack } -> AppGroupPreset.VIDEO
                MESSAGING_HINTS.any { it in haystack } -> AppGroupPreset.MESSAGING
                GAME_HINTS.any { it in haystack } -> AppGroupPreset.GAMES
                else -> AppGroupPreset.CUSTOM
            }
        }
    }
}
