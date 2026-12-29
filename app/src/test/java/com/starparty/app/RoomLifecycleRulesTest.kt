package com.starparty.app

import com.starparty.app.core.common.RoomLifecycleRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomLifecycleRulesTest {

    private data class Member(val userId: String, val firstJoinedAtMs: Long)

    @Test
    fun autoClosesOnlyAfterFourFullMinutesEmpty() {
        val tEmpty = 1_700_000_000_000L
        assertNull(RoomLifecycleRules.autoCloseAtMs(null))
        assertNull(RoomLifecycleRules.remainingMsUntilClose(null, tEmpty))
        assertFalse(RoomLifecycleRules.shouldAutoClose(null, tEmpty))

        assertEquals(tEmpty + 240_000L, RoomLifecycleRules.autoCloseAtMs(tEmpty))

        assertEquals(240_000L, RoomLifecycleRules.remainingMsUntilClose(tEmpty, tEmpty))
        assertFalse(RoomLifecycleRules.shouldAutoClose(tEmpty, tEmpty))
        assertEquals("04:00", RoomLifecycleRules.formatCountdown(240_000L))

        val at3m59s = tEmpty + 239_000L
        assertEquals(1_000L, RoomLifecycleRules.remainingMsUntilClose(tEmpty, at3m59s))
        assertFalse(RoomLifecycleRules.shouldAutoClose(tEmpty, at3m59s))
        assertEquals("00:01", RoomLifecycleRules.formatCountdown(1_000L))

        val at4m = tEmpty + 240_000L
        assertEquals(0L, RoomLifecycleRules.remainingMsUntilClose(tEmpty, at4m))
        assertTrue(RoomLifecycleRules.shouldAutoClose(tEmpty, at4m))
        assertEquals("00:00", RoomLifecycleRules.formatCountdown(0L))

        val at5m = tEmpty + 300_000L
        assertTrue(RoomLifecycleRules.shouldAutoClose(tEmpty, at5m))
    }

    @Test
    fun transfersAndReclaimsHostUniformlyForAllUsers() {
        val a = Member("A", 1_000L) // original creator
        val b = Member("B", 2_000L)
        val c = Member("C", 3_000L)
        val d = Member("D", 4_000L)

        fun elect(active: List<Member>): String? =
            RoomLifecycleRules.electActiveHost(
                activeMembers = active,
                userIdOf = { it.userId },
                firstJoinedAtOf = { it.firstJoinedAtMs },
                originalHostId = "A",
            )?.userId

        // Creator present -> A is Host
        assertEquals("A", elect(listOf(a, b, c)))

        // Host A leaves -> B becomes Host
        assertEquals("B", elect(listOf(b, c)))

        // B leaves -> C becomes Host
        assertEquals("C", elect(listOf(c, d)))

        // B rejoins before A -> B regains Host over C and D (same rule for all users)
        assertEquals("B", elect(listOf(b, c, d)))

        // A rejoins -> A regains Host over everyone
        assertEquals("A", elect(listOf(a, b, c, d)))

        // Everyone leaves -> no active host (next joiner becomes host)
        assertNull(elect(emptyList()))

        // D joins next into empty room -> D becomes Host
        assertEquals("D", elect(listOf(d)))

        // C rejoins after D -> C regains Host ahead of D
        assertEquals("C", elect(listOf(c, d)))
    }
}
