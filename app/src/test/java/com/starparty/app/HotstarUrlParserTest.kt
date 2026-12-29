package com.starparty.app

import com.starparty.app.core.common.HotstarUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotstarUrlParserTest {

    @Test
    fun allowsOfficialHotstarHosts() {
        assertTrue(HotstarUrlParser.isAllowedHotstarHost("www.hotstar.com"))
        assertTrue(HotstarUrlParser.isAllowedHotstarHost("jiohotstar.com"))
        assertTrue(HotstarUrlParser.isAllowedHotstarHost("www.jiocinema.com"))
        assertTrue(HotstarUrlParser.isAllowedHotstarHost("www.disneyplus.com"))

        assertFalse(HotstarUrlParser.isAllowedHotstarHost("evil-hotstar.com"))
        assertFalse(HotstarUrlParser.isAllowedHotstarHost("example.org"))
    }

    @Test
    fun normalizesAndRejectsDisallowedUrls() {
        assertEquals(
            HotstarUrlParser.DEFAULT_HOTSTAR_HOME,
            HotstarUrlParser.normalizeUrl(""),
        )
        assertEquals(
            "https://www.hotstar.com/in/sports/cricket",
            HotstarUrlParser.normalizeUrl("www.hotstar.com/in/sports/cricket"),
        )
        assertEquals(
            HotstarUrlParser.DEFAULT_HOTSTAR_HOME,
            HotstarUrlParser.normalizeUrl("https://evil.example.com/phish"),
        )
        assertFalse(HotstarUrlParser.isValidHotstarUrl("https://evil.example.com/video"))
        assertTrue(HotstarUrlParser.isValidHotstarUrl("https://www.jiohotstar.com/in/movies"))
    }

    @Test
    fun formatsDurationAndEstimatesSyncPosition() {
        assertEquals("05:09", HotstarUrlParser.formatDuration(309))
        assertEquals("1:01:05", HotstarUrlParser.formatDuration(3665))
        assertEquals("00:00", HotstarUrlParser.formatDuration(-5))

        val base = 1_700_000_000_000L
        assertEquals(135, HotstarUrlParser.estimateSyncedPosition(120, base, true, base + 15_000L))
        assertEquals(120, HotstarUrlParser.estimateSyncedPosition(120, base, false, base + 15_000L))
    }

    @Test
    fun blocksMobileAppRedirectUrls() {
        assertTrue(HotstarUrlParser.isMobileAppRedirect("intent://www.hotstar.com/in#Intent;package=in.startv.hotstar;end"))
        assertTrue(HotstarUrlParser.isMobileAppRedirect("market://details?id=in.startv.hotstar"))
        assertTrue(HotstarUrlParser.isMobileAppRedirect("hotstar://open/home"))
        assertTrue(HotstarUrlParser.isMobileAppRedirect("https://play.google.com/store/apps/details?id=in.startv.hotstar"))
        assertTrue(HotstarUrlParser.isMobileAppRedirect("https://www.hotstar.com/in/download"))

        assertFalse(HotstarUrlParser.isMobileAppRedirect("https://www.hotstar.com/in/home"))
        assertFalse(HotstarUrlParser.isMobileAppRedirect("https://www.jiohotstar.com/in/movies"))
    }
}
