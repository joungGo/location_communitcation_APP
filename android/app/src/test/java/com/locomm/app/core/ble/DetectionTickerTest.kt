package com.locomm.app.core.ble

import com.locomm.app.core.ble.DetectionAction.FINISH
import com.locomm.app.core.ble.DetectionAction.REPORT
import com.locomm.app.core.ble.DetectionAction.RESTART_SCAN
import com.locomm.app.core.ble.DetectionAction.ROTATE_TOKEN
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class DetectionTickerTest {
    private val schedule = TokenSchedule.random(now = 0, random = Random(1), slotCount = 2, slotMillis = 1_000)
    private val ticker =
        DetectionTicker(startedAt = 0, schedule = schedule, reportEveryMillis = 300, restartScanEveryMillis = 700)

    @Test
    fun `does nothing before the first action is due`() {
        assertEquals(300, ticker.nextAt)
        assertEquals(emptySet<DetectionAction>(), ticker.due(299))
        assertEquals(setOf(REPORT), ticker.due(300))
        assertEquals(600, ticker.nextAt)
    }

    @Test
    fun `runs overdue work once after a long sleep`() {
        assertEquals(setOf(ROTATE_TOKEN, RESTART_SCAN, REPORT), ticker.due(1_500))
        assertEquals(emptySet<DetectionAction>(), ticker.due(1_501))
        assertEquals(1_800, ticker.nextAt)
    }

    @Test
    fun `only finishes once time is up`() {
        assertEquals(setOf(FINISH), ticker.due(2_000))
    }
}
