package com.soglia.app.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModularContentFilterTest {

    @Test
    fun normalizeAndMatchBrowserDomainsSafely() {
        val blocked = setOf("instagram.com", "reddit.com", "www.x.com")
        assertEquals("instagram.com", ModularContentFilter.findBlockedDomain("https://www.instagram.com/reels/abc", blocked))
        assertEquals("reddit.com", ModularContentFilter.findBlockedDomain("m.reddit.com/r/android", blocked))
        assertEquals("x.com", ModularContentFilter.findBlockedDomain("x.com/home", blocked))
        assertNull(ModularContentFilter.findBlockedDomain("wikipedia.org/wiki/Focus", blocked))
        assertNull(ModularContentFilter.findBlockedDomain("not-a-domain-search-query", blocked))
    }

    @Test
    fun shortsAndReelsIndicatorsMatchExpectedIds() {
        assertTrue(ModularContentFilter.isYoutubeShortsIndicator("com.google.android.youtube:id/reel_player_page_container", null))
        assertTrue(ModularContentFilter.isYoutubeShortsIndicator(null, "Shorts"))
        assertFalse(ModularContentFilter.isYoutubeShortsIndicator("com.google.android.youtube:id/watch_player", "Video"))

        assertTrue(ModularContentFilter.isInstagramReelsIndicator("com.instagram.android:id/clips_viewer_view_pager", null))
        assertFalse(ModularContentFilter.isInstagramReelsIndicator("com.instagram.android:id/direct_inbox", "Messages"))
    }

    @Test
    fun hardModeSettingsGuardProtectsCriticalPagesOnly() {
        assertTrue(ModularContentFilter.isProtectedSettingsScreen(listOf("Info app", "Soglia", "Disinstalla")))
        assertTrue(ModularContentFilter.isProtectedSettingsScreen(listOf("Accessibilità", "Soglia — Protezione Focus")))
        assertTrue(ModularContentFilter.isProtectedSettingsScreen(listOf("Data e ora", "Imposta data")))
        assertFalse(ModularContentFilter.isProtectedSettingsScreen(listOf("Wi-Fi", "Bluetooth", "Luminosità")))
    }
}
