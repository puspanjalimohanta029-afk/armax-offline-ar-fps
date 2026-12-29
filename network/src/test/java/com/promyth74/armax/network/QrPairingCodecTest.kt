package com.promyth74.armax.network

import com.promyth74.armax.core.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QrPairingCodecTest {
    @Test
    fun roundTripsLanRoomPayload() {
        val payload = LanRoomQrPayload(
            hostIp = "192.168.43.1",
            roomCode = "ARMX74",
            mode = GameMode.BATTLE_ROYALE,
        )
        val encoded = QrPairingCodec.encode(payload)
        val decoded = QrPairingCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(payload, decoded)
    }

    @Test
    fun returnsNullOnCorruptQrString() {
        assertNull(QrPairingCodec.decode("not-valid-json"))
    }
}
