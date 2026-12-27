package com.soglia.app.domain.engine

import java.util.Locale

/**
 * Pure Kotlin matching logic for optional, isolated modular filters:
 * - YouTube Shorts
 * - Instagram Reels
 * - Browser domain blocking
 * - Hard Mode Settings Guard (defensive keyword matching)
 */
object ModularContentFilter {

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val INSTAGRAM_PACKAGE = "com.instagram.android"

    val SUPPORTED_BROWSERS = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.brave.browser",
        "org.mozilla.firefox",
        "org.mozilla.fenix",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.sec.android.app.sbrowser",
        "com.duckduckgo.mobile.android"
    )

    val BROWSER_URL_BAR_IDS = mapOf(
        "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
        "com.chrome.beta" to listOf("com.chrome.beta:id/url_bar"),
        "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
        "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/url_bar_title"),
        "org.mozilla.fenix" to listOf("org.mozilla.fenix:id/mozac_browser_toolbar_url_view", "org.mozilla.fenix:id/url_bar_title"),
        "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
        "com.opera.browser" to listOf("com.opera.browser:id/url_field"),
        "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
        "com.duckduckgo.mobile.android" to listOf("com.duckduckgo.mobile.android:id/omnibarTextInput")
    )

    val SETTINGS_PACKAGES = setOf(
        "com.android.settings",
        "com.samsung.android.settings",
        "com.miui.securitycenter",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller"
    )

    private val YOUTUBE_SHORTS_VIEW_ID_TOKENS = listOf(
        "reel_player_page_container",
        "reel_recycler",
        "reel_watch_fragment_root",
        "shorts_player"
    )

    private val INSTAGRAM_REELS_VIEW_ID_TOKENS = listOf(
        "clips_viewer_view_pager",
        "clips_media_component",
        "reel_viewer_root"
    )

    private val SETTINGS_GUARD_DATE_TIME_KEYWORDS = listOf(
        "data e ora", "date & time", "date and time", "imposta data", "set date", "set time", "fuso orario", "time zone"
    )

    private val SETTINGS_GUARD_ACCESSIBILITY_KEYWORDS = listOf(
        "accessibilità", "accessibility"
    )

    private val SETTINGS_GUARD_APP_INFO_KEYWORDS = listOf(
        "info app", "app info", "disinstalla", "uninstall", "termina", "force stop", "amministratore dispositivo", "device admin"
    )

    fun isYoutubeShortsIndicator(viewId: String?, contentDesc: String?): Boolean {
        val idLower = viewId?.lowercase(Locale.ROOT).orEmpty()
        if (YOUTUBE_SHORTS_VIEW_ID_TOKENS.any { it in idLower }) return true
        val desc = contentDesc?.lowercase(Locale.ROOT).orEmpty()
        return desc == "shorts"
    }

    fun isInstagramReelsIndicator(viewId: String?, contentDesc: String?): Boolean {
        val idLower = viewId?.lowercase(Locale.ROOT).orEmpty()
        if (INSTAGRAM_REELS_VIEW_ID_TOKENS.any { it in idLower }) return true
        val desc = contentDesc?.lowercase(Locale.ROOT).orEmpty()
        return desc.contains("reel") && (desc.contains("video") || desc.contains("tab"))
    }

    fun normalizeDomain(rawInput: String): String {
        val trimmed = rawInput.trim().lowercase(Locale.ROOT)
        if (trimmed.isBlank()) return ""
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("m.")
        val host = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        return host.trimEnd('.')
    }

    fun findBlockedDomain(rawUrlText: String, blockedDomains: Set<String>): String? {
        val normalizedUrl = normalizeDomain(rawUrlText)
        if (normalizedUrl.isBlank() || '.' !in normalizedUrl) return null
        return blockedDomains
            .map { normalizeDomain(it) }
            .filter { it.isNotBlank() }
            .firstOrNull { domain ->
                normalizedUrl == domain || normalizedUrl.endsWith(".$domain")
            }
    }

    fun isProtectedSettingsScreen(
        visibleTexts: List<String>,
        ownAppName: String = "soglia"
    ): Boolean {
        if (visibleTexts.isEmpty()) return false
        val joined = visibleTexts.joinToString(" ").lowercase(Locale.ROOT)
        val mentionsOwnApp = ownAppName.lowercase(Locale.ROOT) in joined

        if (SETTINGS_GUARD_DATE_TIME_KEYWORDS.any { it in joined }) return true
        if (mentionsOwnApp && SETTINGS_GUARD_APP_INFO_KEYWORDS.any { it in joined }) return true
        if (mentionsOwnApp && SETTINGS_GUARD_ACCESSIBILITY_KEYWORDS.any { it in joined }) return true
        return false
    }
}
