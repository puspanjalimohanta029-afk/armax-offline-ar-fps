package com.promyth74.armax.network

import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Offline LAN protocol & QR room pairing codec.
 * Discovery follows adroitandroid/Near pattern (UDP broadcast beacon + TCP reliable lobby/events).
 */
@Serializable
data class LanRoomQrPayload(
    val hostIp: String,
    val tcpPort: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
    val discoveryPort: Int = ArmaxBrand.DEFAULT_LAN_DISCOVERY_PORT,
    val roomCode: String,
    val mode: GameMode = GameMode.LAN_TDM,
    val protocolVersion: Int = 1,
)

@Serializable
data class DiscoveryBeacon(
    val roomCode: String,
    val hostCallsign: String,
    val mode: GameMode,
    val currentPlayers: Int,
    val maxPlayers: Int,
    val tcpPort: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
    val timestampMs: Long,
)

@Serializable
enum class QuickChatCode(val text: String) {
    ENEMY_SPOTTED("Enemy spotted!"),
    NEED_MEDKIT("Need medkit!"),
    RELOADING("Reloading!"),
    PUSH_NOW("Push now!"),
    STAY_IN_ZONE("Stay in safe zone!"),
    REVIVE_ME("Revive me!"),
}

object QrPairingCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(payload: LanRoomQrPayload): String = json.encodeToString(payload)

    fun decode(raw: String): LanRoomQrPayload? = runCatching {
        json.decodeFromString<LanRoomQrPayload>(raw)
    }.getOrNull()
}
