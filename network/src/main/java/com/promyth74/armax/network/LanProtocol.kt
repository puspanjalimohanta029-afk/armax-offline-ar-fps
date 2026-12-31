package com.promyth74.armax.network

import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.SquadSizeMode
import com.promyth74.armax.core.TeamColor
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Offline LAN protocol & QR room pairing codec.
 * - Authoritative TCP Server: Port 7474
 * - Low-Latency UDP Stream (15-20 Hz): Port 7475
 * - Optional UDP PTT Squad Voice Radio: Port 7476
 * Reference: journeyapps/zxing-android-embedded & adroitandroid/Near.
 */
@Serializable
data class LanRoomQrPayload(
    val hostIp: String,
    val tcpPort: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
    val discoveryPort: Int = ArmaxBrand.DEFAULT_LAN_UDP_PORT,
    val roomCode: String = ArmaxBrand.DEFAULT_ROOM_SID,
    val mode: GameMode = GameMode.LAN_TDM,
    val protocolVersion: Int = 1,
)

/**
 * Exact compact QR schema encoded in scannable offline hotspot QR codes:
 * {"ip":"192.168.43.1","port":7474,"sid":"ARMAX-74","mode":"LAN_TDM"}
 */
@Serializable
data class CompactQrPayload(
    val ip: String,
    val port: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
    val sid: String = ArmaxBrand.DEFAULT_ROOM_SID,
    val mode: String = GameMode.LAN_TDM.name,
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

/**
 * BGMI-style radial Quick-Chat tactical wheel callouts synced over LAN.
 */
@Serializable
enum class QuickChatCode(val text: String, val shortLabel: String) {
    ENEMY_AHEAD("Enemy Ahead!", "ENEMY"),
    NEED_MEDKIT("Need Medkit!", "MEDKIT"),
    REVIVE_ME("Revive Me!", "REVIVE"),
    COVER_ME("Cover Me!", "COVER"),
    DROP_INCOMING("Drop Incoming!", "DROP"),
    REGROUP("Regroup!", "REGROUP"),
}

@Serializable
data class LanPlayerState(
    val playerId: String,
    val callsign: String,
    val team: TeamColor = TeamColor.RED,
    val squadMode: SquadSizeMode = SquadSizeMode.SQUAD,
    val ready: Boolean = false,
    val hp: Int = 100,
    val armor: Int = 50,
    val isKnocked: Boolean = false,
    val isEliminated: Boolean = false,
    val lastHitTimestampMs: Long = -10_000L,
    val lat: Double? = null,
    val lng: Double? = null,
    val headingDeg: Float = 0f,
    val isFiring: Boolean = false,
)

@Serializable
data class CoopEntitySnapshot(
    val id: String,
    val entityType: String, // "DRONE" | "ZOMBIE" | "AIRDROP" | "RECALL_TOWER"
    val lat: Double? = null,
    val lng: Double? = null,
    val azimuthDeg: Float = 0f,
    val distanceMeters: Float = 12f,
    val hp: Int = 100,
)

/**
 * Authoritative TCP envelope (Port 7474) — newline-delimited JSON messages.
 */
@Serializable
enum class TcpMessageType {
    JOIN_REQUEST,
    JOIN_ACK,
    LEAVE,
    TEAM_ASSIGN,
    READY_TOGGLE,
    MATCH_START,
    LOBBY_SNAPSHOT,
    SHOT_CLAIM,
    HIT_CLAIM,
    HIT_VALIDATED,
    HIT_CONFIRMED,
    DAMAGE_TAKEN,
    KILL_FEED,
    TAG_CARD_TRIGGER,
    HEAL_REVIVE_RECALL,
    ZONE_UPDATE,
    AIRDROP_SPAWN,
    QUICK_CHAT,
    QR_STATION_SCAN,
}

/**
 * Optional printable physical QR tactical stations (BR bonus; PvP stays 100% markerless).
 */
@Serializable
enum class QrStationType(val label: String, val shortLabel: String, val defaultCooldownSec: Int, val colorHex: Long) {
    MEDKIT_CRATE("Medkit Crate", "MEDKIT", 45, 0xFF2CE59B),
    AMMO_AIRDROP("Ammo / Airdrop Box", "AIRDROP", 60, 0xFFFFD426),
    RECALL_TOWER("Recall Tower", "RECALL", 90, 0xFF4FC3F7),
}

@Serializable
data class QrStationPayload(
    val type: String = "ARMAX_STATION",
    val station: String,
    val id: String = "ST-01",
    val cd: Int = 60,
)

@Serializable
data class TcpLanPacket(
    val type: TcpMessageType,
    val senderId: String,
    val callsign: String = "",
    val roomSid: String = ArmaxBrand.DEFAULT_ROOM_SID,
    val mode: GameMode = GameMode.LAN_TDM,
    val team: TeamColor = TeamColor.RED,
    val ready: Boolean = false,
    val targetId: String? = null,
    val weaponId: String? = null,
    val hitZone: String? = null, // "HEADSHOT" | "TORSO" | "LIMBS"
    val shoulderEstimatedDistMeters: Float = 0f,
    val attackerBearingDeg: Float = 0f,
    val damage: Int = 0,
    val isHeadshot: Boolean = false,
    val quickChat: QuickChatCode? = null,
    val stationType: QrStationType? = null,
    val stationId: String? = null,
    val stationCooldownSec: Int = 0,
    val headingDeg: Float = 0f,
    val lat: Double? = null,
    val lng: Double? = null,
    val zoneRadiusMeters: Float = 40f,
    val message: String = "",
    val players: List<LanPlayerState> = emptyList(),
    val timestampMs: Long = 0L,
)

/**
 * Low-latency UDP Datagram Stream packet (Port 7475, 15-20 Hz).
 */
@Serializable
data class UdpTelemetryPacket(
    val senderId: String,
    val headingDeg: Float,
    val lat: Double? = null,
    val lng: Double? = null,
    val hp: Int = 100,
    val armor: Int = 50,
    val isFiring: Boolean = false,
    val isKnocked: Boolean = false,
    val team: TeamColor = TeamColor.RED,
    val entities: List<CoopEntitySnapshot> = emptyList(),
    val timestampMs: Long = 0L,
)

object QrPairingCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(payload: LanRoomQrPayload): String = json.encodeToString(payload)

    fun decode(raw: String): LanRoomQrPayload? = runCatching {
        json.decodeFromString<LanRoomQrPayload>(raw)
    }.getOrNull()

    fun encodeCompact(ip: String, port: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT, sid: String = ArmaxBrand.DEFAULT_ROOM_SID, mode: GameMode): String =
        json.encodeToString(CompactQrPayload(ip = ip, port = port, sid = sid, mode = mode.name))

    fun encodeStationQr(stationType: QrStationType, stationId: String = "ST-01", cooldownSec: Int = stationType.defaultCooldownSec): String =
        json.encodeToString(
            QrStationPayload(
                type = "ARMAX_STATION",
                station = stationType.name,
                id = stationId.ifBlank { "ST-01" },
                cd = cooldownSec.coerceIn(10, 300),
            ),
        )

    fun decodeStationQr(raw: String): QrStationPayload? = runCatching {
        val parsed = json.decodeFromString<QrStationPayload>(raw)
        if (parsed.type != "ARMAX_STATION") return null
        runCatching { QrStationType.valueOf(parsed.station) }.getOrNull() ?: return null
        parsed
    }.getOrNull()

    /**
     * Decodes either the compact QR schema {"ip","port","sid","mode"} or full LanRoomQrPayload.
     */
    fun decodeAny(raw: String): LanRoomQrPayload? {
        runCatching {
            val compact = json.decodeFromString<CompactQrPayload>(raw)
            val parsedMode = runCatching { GameMode.valueOf(compact.mode) }.getOrDefault(GameMode.LAN_TDM)
            return LanRoomQrPayload(
                hostIp = compact.ip,
                tcpPort = compact.port,
                discoveryPort = ArmaxBrand.DEFAULT_LAN_UDP_PORT,
                roomCode = compact.sid,
                mode = parsedMode,
            )
        }
        return decode(raw)
    }

    fun encodeTcp(packet: TcpLanPacket): String = json.encodeToString(packet)

    fun decodeTcp(raw: String): TcpLanPacket? = runCatching {
        json.decodeFromString<TcpLanPacket>(raw)
    }.getOrNull()

    fun encodeUdp(packet: UdpTelemetryPacket): ByteArray = json.encodeToString(packet).toByteArray(Charsets.UTF_8)

    fun decodeUdp(bytes: ByteArray, length: Int): UdpTelemetryPacket? = runCatching {
        json.decodeFromString<UdpTelemetryPacket>(String(bytes, 0, length, Charsets.UTF_8))
    }.getOrNull()
}
