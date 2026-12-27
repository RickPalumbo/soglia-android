package com.soglia.app.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.soglia.app.core.model.AppSettingsState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sogliaDataStore: DataStore<Preferences> by preferencesDataStore(name = "soglia_prefs")

@Singleton
class SogliaPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val settingsFlow: Flow<AppSettingsState> = context.sogliaDataStore.data.map { prefs ->
        AppSettingsState(
            onboardingComplete = prefs[KEY_ONBOARDING_COMPLETE] ?: false,
            distractingPackages = prefs[KEY_DISTRACTING_PACKAGES] ?: emptySet(),
            alwaysAllowedPackages = prefs[KEY_ALWAYS_ALLOWED_PACKAGES] ?: emptySet(),
            blockYoutubeShorts = prefs[KEY_BLOCK_YOUTUBE_SHORTS] ?: false,
            blockInstagramReels = prefs[KEY_BLOCK_INSTAGRAM_REELS] ?: false,
            blockBrowserDomains = prefs[KEY_BLOCK_BROWSER_DOMAINS] ?: false,
            blockedDomains = prefs[KEY_BLOCKED_DOMAINS] ?: AppSettingsState.DEFAULT_BLOCKED_DOMAINS,
            hardModeSettingsGuard = prefs[KEY_HARD_MODE_SETTINGS_GUARD] ?: true,
            enableDndByDefault = prefs[KEY_ENABLE_DND_BY_DEFAULT] ?: false,
            enableGrayscaleInFocus = prefs[KEY_ENABLE_GRAYSCALE] ?: false,
            dailyResetHour = prefs[KEY_DAILY_RESET_HOUR] ?: 0,
            currentStreakDays = prefs[KEY_STREAK_DAYS] ?: 0,
            lastStreakDateIso = prefs[KEY_LAST_STREAK_DATE] ?: "",
            defaultQuickMinutes = prefs[KEY_DEFAULT_QUICK_MINUTES] ?: 45,
            reclaimedMinutesToday = prefs[KEY_RECLAIMED_MINUTES_TODAY] ?: 0,
            reclaimedDateIso = prefs[KEY_RECLAIMED_DATE_ISO] ?: "",
            blockedAttemptsToday = prefs[KEY_BLOCKED_ATTEMPTS_TODAY] ?: 0
        )
    }

    suspend fun getSnapshot(): AppSettingsState = settingsFlow.first()

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.sogliaDataStore.edit { it[KEY_ONBOARDING_COMPLETE] = complete }
    }

    suspend fun setDistractingPackages(packages: Set<String>) {
        context.sogliaDataStore.edit { it[KEY_DISTRACTING_PACKAGES] = packages }
    }

    suspend fun setAlwaysAllowedPackages(packages: Set<String>) {
        context.sogliaDataStore.edit { it[KEY_ALWAYS_ALLOWED_PACKAGES] = packages }
    }

    suspend fun setBlockYoutubeShorts(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_BLOCK_YOUTUBE_SHORTS] = enabled }
    }

    suspend fun setBlockInstagramReels(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_BLOCK_INSTAGRAM_REELS] = enabled }
    }

    suspend fun setBlockBrowserDomains(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_BLOCK_BROWSER_DOMAINS] = enabled }
    }

    suspend fun setBlockedDomains(domains: Set<String>) {
        context.sogliaDataStore.edit { it[KEY_BLOCKED_DOMAINS] = domains }
    }

    suspend fun setHardModeSettingsGuard(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_HARD_MODE_SETTINGS_GUARD] = enabled }
    }

    suspend fun setEnableDndByDefault(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_ENABLE_DND_BY_DEFAULT] = enabled }
    }

    suspend fun setEnableGrayscaleInFocus(enabled: Boolean) {
        context.sogliaDataStore.edit { it[KEY_ENABLE_GRAYSCALE] = enabled }
    }

    suspend fun setDailyResetHour(hour: Int) {
        context.sogliaDataStore.edit { it[KEY_DAILY_RESET_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setDefaultQuickMinutes(minutes: Int) {
        context.sogliaDataStore.edit { it[KEY_DEFAULT_QUICK_MINUTES] = minutes.coerceIn(5, 360) }
    }

    suspend fun updateStreak(days: Int, lastDateIso: String) {
        context.sogliaDataStore.edit {
            it[KEY_STREAK_DAYS] = days.coerceAtLeast(0)
            it[KEY_LAST_STREAK_DATE] = lastDateIso
        }
    }

    suspend fun incrementReclaimedToday(dateIso: String, addMinutes: Int) {
        context.sogliaDataStore.edit { prefs ->
            val currentDate = prefs[KEY_RECLAIMED_DATE_ISO] ?: ""
            if (currentDate != dateIso) {
                prefs[KEY_RECLAIMED_DATE_ISO] = dateIso
                prefs[KEY_RECLAIMED_MINUTES_TODAY] = addMinutes.coerceAtLeast(0)
                prefs[KEY_BLOCKED_ATTEMPTS_TODAY] = 1
            } else {
                prefs[KEY_RECLAIMED_MINUTES_TODAY] = (prefs[KEY_RECLAIMED_MINUTES_TODAY] ?: 0) + addMinutes
                prefs[KEY_BLOCKED_ATTEMPTS_TODAY] = (prefs[KEY_BLOCKED_ATTEMPTS_TODAY] ?: 0) + 1
            }
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        private val KEY_DISTRACTING_PACKAGES = stringSetPreferencesKey("distracting_packages")
        private val KEY_ALWAYS_ALLOWED_PACKAGES = stringSetPreferencesKey("always_allowed_packages")
        private val KEY_BLOCK_YOUTUBE_SHORTS = booleanPreferencesKey("block_youtube_shorts")
        private val KEY_BLOCK_INSTAGRAM_REELS = booleanPreferencesKey("block_instagram_reels")
        private val KEY_BLOCK_BROWSER_DOMAINS = booleanPreferencesKey("block_browser_domains")
        private val KEY_BLOCKED_DOMAINS = stringSetPreferencesKey("blocked_domains")
        private val KEY_HARD_MODE_SETTINGS_GUARD = booleanPreferencesKey("hard_mode_settings_guard")
        private val KEY_ENABLE_DND_BY_DEFAULT = booleanPreferencesKey("enable_dnd_by_default")
        private val KEY_ENABLE_GRAYSCALE = booleanPreferencesKey("enable_grayscale_in_focus")
        private val KEY_DAILY_RESET_HOUR = intPreferencesKey("daily_reset_hour")
        private val KEY_STREAK_DAYS = intPreferencesKey("streak_days")
        private val KEY_LAST_STREAK_DATE = stringPreferencesKey("last_streak_date_iso")
        private val KEY_DEFAULT_QUICK_MINUTES = intPreferencesKey("default_quick_minutes")
        private val KEY_RECLAIMED_MINUTES_TODAY = intPreferencesKey("reclaimed_minutes_today")
        private val KEY_RECLAIMED_DATE_ISO = stringPreferencesKey("reclaimed_date_iso")
        private val KEY_BLOCKED_ATTEMPTS_TODAY = intPreferencesKey("blocked_attempts_today")
    }
}
