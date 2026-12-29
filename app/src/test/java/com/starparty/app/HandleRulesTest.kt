package com.starparty.app

import com.starparty.app.core.common.HandleRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class HandleRulesTest {

    @Test
    fun normalizeStripsAtAndLowercases() {
        assertEquals("rahul_cinema", HandleRules.normalize("  @Rahul_Cinema  "))
    }

    @Test
    fun validatesFormatCorrectly() {
        assertTrue(HandleRules.isValidFormat("priya_v"))
        assertTrue(HandleRules.isValidFormat("@movie123"))
        assertNull(HandleRules.validationError("arjun_09"))

        assertFalse(HandleRules.isValidFormat("ab"))
        assertNotNull(HandleRules.validationError("ab"))

        assertFalse(HandleRules.isValidFormat("bad handle!"))
        assertNotNull(HandleRules.validationError("bad handle!"))

        assertFalse(HandleRules.isValidFormat("a".repeat(21)))
        assertNotNull(HandleRules.validationError("a".repeat(21)))
    }

    @Test
    fun enforcesFifteenDayCooldown() {
        val t0 = 1_700_000_000_000L
        assertTrue(HandleRules.canChangeHandle(null, t0))
        assertEquals(0, HandleRules.remainingCooldownDays(null, t0))

        val day5 = t0 + TimeUnit.DAYS.toMillis(5)
        assertFalse(HandleRules.canChangeHandle(t0, day5))
        assertEquals(10, HandleRules.remainingCooldownDays(t0, day5))

        val day14Hours12 = t0 + TimeUnit.DAYS.toMillis(14) + TimeUnit.HOURS.toMillis(12)
        assertFalse(HandleRules.canChangeHandle(t0, day14Hours12))
        assertEquals(1, HandleRules.remainingCooldownDays(t0, day14Hours12))

        val day15 = t0 + TimeUnit.DAYS.toMillis(15)
        assertTrue(HandleRules.canChangeHandle(t0, day15))
        assertEquals(0, HandleRules.remainingCooldownDays(t0, day15))
    }
}
