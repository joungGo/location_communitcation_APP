package com.locomm.app.core.ble

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class SightingAggregatorTest {
    private val a = BeaconToken.random(Random(1))
    private val b = BeaconToken.random(Random(2))
    private val aggregator = SightingAggregator(rssiThreshold = -80, windowMillis = 30_000)

    @Test
    fun `keeps tokens at or above the threshold once each`() {
        aggregator.add(Sighting(a, rssi = -80, seenAt = 1_000))
        aggregator.add(Sighting(a, rssi = -60, seenAt = 2_000))
        aggregator.add(Sighting(b, rssi = -81, seenAt = 2_000))

        assertEquals(setOf(a), aggregator.tokensNear(now = 2_000))
    }

    @Test
    fun `drops a token not heard nearby within the window`() {
        aggregator.add(Sighting(a, rssi = -50, seenAt = 0))
        aggregator.add(Sighting(a, rssi = -95, seenAt = 20_000))

        assertEquals(setOf(a), aggregator.tokensNear(now = 30_000))
        assertEquals(emptySet<BeaconToken>(), aggregator.tokensNear(now = 30_001))
    }

    @Test
    fun `late delivery of an older sighting does not shorten the window`() {
        aggregator.add(Sighting(a, rssi = -50, seenAt = 10_000))
        aggregator.add(Sighting(a, rssi = -50, seenAt = 5_000))

        assertEquals(setOf(a), aggregator.tokensNear(now = 40_000))
    }

    @Test
    fun `ignores the unavailable signal value`() {
        aggregator.add(Sighting(a, rssi = 127, seenAt = 0))

        assertEquals(emptySet<BeaconToken>(), aggregator.tokensNear(now = 0))
    }
}
