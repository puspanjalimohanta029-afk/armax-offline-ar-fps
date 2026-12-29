package com.promyth74.armax.network

import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.TeamColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LanProtocolTest {

    @Test
    fun compactQrJsonMatchesRequestedSchema() {
        val encoded = QrPairingCodec.encodeCompact(
            ip = "192.168.43.1",
            port = 7474,
            sid = "ARMAX-74",
            mode = GameMode.LAN_TDM,
        )
        assertTrue(encoded.contains("\"ip\":\"192.168.43.1\""))
        assertTrue(encoded.contains("\"port\":7474"))
        assertTrue(encoded.contains("\"sid\":\"ARMAX-74\""))

        val decoded = QrPairingCodec.decodeAny(encoded)
        assertNotNull(decoded)
        assertEquals("192.168.43.1", decoded?.hostIp)
        assertEquals(7474, decoded?.tcpPort)
        assertEquals("ARMAX-74", decoded?.roomCode)
        assertEquals(GameMode.LAN_TDM, decoded?.mode)
    }

    @Test
    fun authoritativeShotValidatorEnforcesFriendlyFireAndHitStun() {
        val shooter = LanPlayerState("p1", "ALPHA", team = TeamColor.RED)
        val teammate = LanPlayerState("p2", "BRAVO", team = TeamColor.RED)
        val enemy = LanPlayerState("p3", "CHARLIE", team = TeamColor.BLUE, hp = 100, armor = 20)

        val (_, ffAccepted) = AuthoritativeShotValidator.validateShot(shooter, teammate, 30, false, 2000L, teamMode = true)
        assertFalse(ffAccepted)

        val (afterHit, hitAccepted) = AuthoritativeShotValidator.validateShot(shooter, enemy, 30, false, 2000L, teamMode = true)
        assertTrue(hitAccepted)
        assertEquals(0, afterHit.armor)
        assertEquals(90, afterHit.hp)

        val (_, stunBlocked) = AuthoritativeShotValidator.validateShot(shooter, afterHit, 30, false, 2300L, teamMode = true)
        assertFalse(stunBlocked)
    }

    @Test
    fun quickChatContainsAllSixTacticalCallouts() {
        assertEquals(6, QuickChatCode.entries.size)
        val labels = QuickChatCode.entries.map { it.text }.toSet()
        assertTrue(labels.contains("Enemy Ahead!"))
        assertTrue(labels.contains("Need Medkit!"))
        assertTrue(labels.contains("Revive Me!"))
        assertTrue(labels.contains("Cover Me!"))
        assertTrue(labels.contains("Drop Incoming!"))
        assertTrue(labels.contains("Regroup!"))
    }

    @Test
    fun qrStationPayloadRoundTripsAllTypes() {
        QrStationType.entries.forEach { st ->
            val raw = QrPairingCodec.encodeStationQr(st, "BR-${st.shortLabel}", st.defaultCooldownSec)
            val parsed = QrPairingCodec.decodeStationQr(raw)
            assertNotNull(parsed)
            assertEquals("ARMAX_STATION", parsed?.type)
            assertEquals(st.name, parsed?.station)
            assertEquals(st.defaultCooldownSec, parsed?.cd)
        }
    }
}
