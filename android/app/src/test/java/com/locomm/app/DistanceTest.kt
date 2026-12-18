package com.locomm.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTest {
    @Test
    fun samePointIsZero() {
        assertEquals(0.0, distanceMeters(37.5665, 126.978, 37.5665, 126.978), 0.001)
    }

    @Test
    fun seoulCityHallToGangnamStationIsAbout9Km() {
        val d = distanceMeters(37.5665, 126.978, 37.4979, 127.0276)
        assertEquals(8_800.0, d, 300.0)
    }
}
