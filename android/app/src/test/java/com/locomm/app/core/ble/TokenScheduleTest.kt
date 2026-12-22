package com.locomm.app.core.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class TokenScheduleTest {
    private val schedule = TokenSchedule.random(now = 1_000, random = Random(1), slotCount = 2, slotMillis = 100)

    @Test
    fun `token changes exactly when the next slot starts`() {
        val first = schedule.tokenAt(1_000)

        assertEquals(first, schedule.tokenAt(1_099))
        assertNotEquals(first, schedule.tokenAt(1_100))
    }

    @Test
    fun `nothing to advertise before the start or after the end`() {
        assertNull(schedule.tokenAt(999))
        assertEquals(1_200, schedule.endsAt)
        assertNull(schedule.tokenAt(1_200))
    }

    @Test
    fun `next rotation is null in the last slot`() {
        assertEquals(1_100L, schedule.nextRotationAfter(1_000))
        assertNull(schedule.nextRotationAfter(1_100))
    }

    @Test
    fun `default schedule covers two hours with eight tokens`() {
        assertEquals(2 * 60 * 60 * 1000L, TokenSchedule.random(0, Random(1)).endsAt)
    }
}
