package com.locomm.app.blelab

import com.locomm.app.core.ble.BeaconToken
import com.locomm.app.core.ble.Sighting
import com.locomm.app.core.ble.SightingReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class SignalLogTest {
    private val token = BeaconToken.random(Random(1))

    private fun SignalLog.heard(
        at: Long,
        rssi: Int = -70,
    ) = plus(Sighting(token, rssi, at))

    @Test
    fun `gap includes silence that is still going on`() {
        val log = SignalLog(startedAt = 0).heard(1_000).heard(6_000).heard(7_000)

        assertEquals(5_000, log.gapAt(8_000))
        assertEquals(13_000, log.gapAt(20_000))
    }

    @Test
    fun `report gap is measured from the start`() {
        val log = SignalLog(startedAt = 0).plus(SightingReport(emptySet(), 30_000)).plus(SightingReport(emptySet(), 95_000))

        assertEquals(2, log.reportCount)
        assertEquals(65_000, log.longestReportGapMillis)
    }

    @Test
    fun `distance sample only keeps signals heard while sampling`() {
        val log =
            SignalLog(startedAt = 0)
                .heard(1, rssi = -40)
                .startSample("10m")
                .heard(2, rssi = -80)
                .heard(3, rssi = -70)
                .heard(4, rssi = -90)
                .finishSample()
                .heard(5, rssi = -40)

        val sample = log.samples.single()
        assertEquals("10m", sample.label)
        assertEquals(-80, sample.percentile(50))
        assertEquals(-90, sample.percentile(10))
        assertNull(DistanceSample("1m", emptyList()).percentile(50))
    }
}
