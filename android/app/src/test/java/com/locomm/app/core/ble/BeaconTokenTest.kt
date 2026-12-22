package com.locomm.app.core.ble

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BeaconTokenTest {
    @Test
    fun `bytes survive a round trip including high bits`() {
        val bytes = byteArrayOf(0, 1, 127, -128, -1, 16, 15, 90)
        val token = checkNotNull(BeaconToken.fromBytes(bytes))

        assertEquals("00017f80ff100f5a", token.hex)
        assertArrayEquals(bytes, token.toBytes())
    }

    @Test
    fun `payload of another length is not a token`() {
        assertNull(BeaconToken.fromBytes(null))
        assertNull(BeaconToken.fromBytes(ByteArray(7)))
        assertNull(BeaconToken.fromBytes(ByteArray(9)))
    }
}
