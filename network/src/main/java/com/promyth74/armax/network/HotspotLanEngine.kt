package com.promyth74.armax.network

import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.TeamColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure-Kotlin authoritative hit validator executed on the Hotspot Host TCP server.
 * Enforces 0.6s hit-stun invulnerability frames and TDM friendly-fire blocking.
 */
object AuthoritativeShotValidator {
    fun resolveTargetByBearingOrFallback(
        shooter: LanPlayerState,
        allPlayers: List<LanPlayerState>,
        shooterHeadingDeg: Float,
        teamMode: Boolean,
        explicitTargetId: String? = null,
    ): LanPlayerState? {
        val candidates = allPlayers.filter { p ->
            p.playerId != shooter.playerId &&
                !p.isEliminated &&
                !(teamMode && shooter.team != TeamColor.NONE && shooter.team == p.team)
        }
        if (candidates.isEmpty()) return null
        if (!explicitTargetId.isNullOrBlank()) {
            candidates.firstOrNull { it.playerId == explicitTargetId }?.let { return it }
        }
        // Prefer opponent closest to shooter's GPS bearing when both have GPS fix
        val sLat = shooter.lat
        val sLng = shooter.lng
        if (sLat != null && sLng != null) {
            val bestGps = candidates.mapNotNull { c ->
                val cLat = c.lat ?: return@mapNotNull null
                val cLng = c.lng ?: return@mapNotNull null
                val dLng = Math.toRadians(cLng - sLng)
                val y = kotlin.math.sin(dLng) * kotlin.math.cos(Math.toRadians(cLat))
                val x = kotlin.math.cos(Math.toRadians(sLat)) * kotlin.math.sin(Math.toRadians(cLat)) -
                    kotlin.math.sin(Math.toRadians(sLat)) * kotlin.math.cos(Math.toRadians(cLat)) * kotlin.math.cos(dLng)
                val brg = ((Math.toDegrees(kotlin.math.atan2(y, x)) + 360.0) % 360.0).toFloat()
                val diff = kotlin.math.abs(((brg - shooterHeadingDeg + 540f) % 360f) - 180f)
                if (diff <= 45f) c to diff else null
            }.minByOrNull { it.second }?.first
            if (bestGps != null) return bestGps
        }
        // Direct 1v1 or nearest indoor fallback
        return candidates.singleOrNull() ?: candidates.minByOrNull { c ->
            kotlin.math.abs(((c.headingDeg - shooterHeadingDeg + 540f) % 360f) - 180f)
        }
    }

    fun validateShot(
        shooter: LanPlayerState,
        target: LanPlayerState,
        rawDamage: Int,
        isHeadshot: Boolean,
        nowMs: Long,
        teamMode: Boolean,
        hitZone: String? = null,
        supportsDbno: Boolean = false,
    ): Pair<LanPlayerState, Boolean> {
        if (target.isEliminated || rawDamage <= 0) return target to false
        if (teamMode && shooter.team != TeamColor.NONE && shooter.team == target.team) {
            return target to false // Friendly-fire blocked server-side
        }
        if ((nowMs - target.lastHitTimestampMs) < ArmaxBrand.HIT_STUN_MS) {
            return target to false // 0.6s laser-tag hit-stun window
        }
        val mult = when {
            isHeadshot || hitZone.equals("HEADSHOT", ignoreCase = true) -> 2.2f
            hitZone.equals("LIMBS", ignoreCase = true) -> 0.75f
            else -> 1.0f
        }
        val finalDmg = (rawDamage * mult).toInt().coerceAtLeast(1)
        val shieldAbsorb = finalDmg.coerceAtMost(target.armor)
        val nextArmor = target.armor - shieldAbsorb
        val nextHp = (target.hp - (finalDmg - shieldAbsorb)).coerceAtLeast(0)
        val knocked = nextHp == 0 && supportsDbno && !target.isKnocked
        val eliminated = nextHp == 0 && !knocked
        return target.copy(
            hp = nextHp,
            armor = nextArmor,
            isKnocked = knocked,
            isEliminated = eliminated,
            lastHitTimestampMs = nowMs,
        ) to true
    }
}

/**
 * Offline Host-on-Hotspot Authoritative TCP Server (Port 7474) + UDP Broadcast Stream (Port 7475, 15-20 Hz).
 * Zero internet or cloud servers required.
 */
class HotspotLanServer(
    private val hostCallsign: String,
    private val mode: GameMode,
    private val roomSid: String = ArmaxBrand.DEFAULT_ROOM_SID,
    private val tcpPort: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
    private val udpPort: Int = ArmaxBrand.DEFAULT_LAN_UDP_PORT,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var acceptJob: Job? = null
    private var udpBroadcastJob: Job? = null

    private val clientWriters = ConcurrentHashMap<String, BufferedWriter>()
    private val clientAddresses = ConcurrentHashMap<String, InetAddress>()
    private val playerStates = ConcurrentHashMap<String, LanPlayerState>()
    private val stationCooldownEndsMs = ConcurrentHashMap<String, Long>()

    private val _playersFlow = MutableStateFlow<List<LanPlayerState>>(emptyList())
    val playersFlow: StateFlow<List<LanPlayerState>> = _playersFlow.asStateFlow()

    private val _eventsFlow = MutableSharedFlow<TcpLanPacket>(extraBufferCapacity = 32)
    val eventsFlow: SharedFlow<TcpLanPacket> = _eventsFlow.asSharedFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    fun start(localTeam: TeamColor = TeamColor.RED) {
        if (_running.value) return
        playerStates["HOST"] = LanPlayerState(
            playerId = "HOST",
            callsign = hostCallsign,
            team = localTeam,
            ready = true,
        )
        publishPlayers()

        acceptJob = scope.launch {
            runCatching {
                val ss = ServerSocket(tcpPort).apply { reuseAddress = true }
                serverSocket = ss
                _running.value = true
                while (isActive && !ss.isClosed) {
                    val socket = ss.accept()
                    launch { handleClientSocket(socket) }
                }
            }.onFailure {
                _running.value = false
            }
        }

        udpBroadcastJob = scope.launch {
            runCatching {
                val ds = DatagramSocket().apply { broadcast = true }
                udpSocket = ds
                while (isActive && !ds.isClosed) {
                    val host = playerStates["HOST"]
                    if (host != null) {
                        val packet = UdpTelemetryPacket(
                            senderId = "HOST",
                            headingDeg = host.headingDeg,
                            lat = host.lat,
                            lng = host.lng,
                            hp = host.hp,
                            armor = host.armor,
                            isFiring = host.isFiring,
                            team = host.team,
                            timestampMs = System.currentTimeMillis(),
                        )
                        val bytes = QrPairingCodec.encodeUdp(packet)
                        runCatching {
                            val bcast = DatagramPacket(bytes, bytes.size, InetAddress.getByName("255.255.255.255"), udpPort)
                            ds.send(bcast)
                        }
                        clientAddresses.values.forEach { addr ->
                            runCatching { ds.send(DatagramPacket(bytes, bytes.size, addr, udpPort)) }
                        }
                    }
                    delay(60L) // ~16.6 Hz (15-20 Hz target)
                }
            }
        }
    }

    private suspend fun handleClientSocket(socket: Socket) {
        var clientId = socket.remoteSocketAddress.toString()
        runCatching {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
            clientAddresses[clientId] = socket.inetAddress

            while (!socket.isClosed) {
                val line = reader.readLine() ?: break
                val pkt = QrPairingCodec.decodeTcp(line) ?: continue
                when (pkt.type) {
                    TcpMessageType.JOIN_REQUEST -> {
                        clientId = pkt.senderId
                        clientWriters[clientId] = writer
                        clientAddresses[clientId] = socket.inetAddress
                        val assignedTeam = if (playerStates.size % 2 == 0) TeamColor.RED else TeamColor.BLUE
                        playerStates[clientId] = LanPlayerState(
                            playerId = clientId,
                            callsign = pkt.callsign.ifBlank { "OP_${clientId.takeLast(3)}" },
                            team = assignedTeam,
                        )
                        publishPlayers()
                        sendTo(writer, TcpLanPacket(TcpMessageType.JOIN_ACK, "HOST", roomSid = roomSid, mode = mode, team = assignedTeam, players = playerStates.values.toList()))
                        broadcastLobbySnapshot()
                    }
                    TcpMessageType.READY_TOGGLE -> {
                        playerStates[pkt.senderId]?.let { cur ->
                            playerStates[pkt.senderId] = cur.copy(ready = pkt.ready)
                            publishPlayers()
                            broadcastLobbySnapshot()
                        }
                    }
                    TcpMessageType.TEAM_ASSIGN -> {
                        playerStates[pkt.senderId]?.let { cur ->
                            playerStates[pkt.senderId] = cur.copy(team = pkt.team)
                            publishPlayers()
                            broadcastLobbySnapshot()
                        }
                    }
                    TcpMessageType.SHOT_CLAIM,
                    TcpMessageType.HIT_CLAIM,
                    -> {
                        val shooter = playerStates[pkt.senderId]
                        if (shooter != null) {
                            val isTeamMode = mode == GameMode.LAN_TDM
                            val allowsDbno = shooter.squadMode != com.promyth74.armax.core.SquadSizeMode.SOLO &&
                                (mode == GameMode.LAN_TDM || mode == GameMode.BATTLE_ROYALE)
                            val target = AuthoritativeShotValidator.resolveTargetByBearingOrFallback(
                                shooter = shooter,
                                allPlayers = playerStates.values.toList(),
                                shooterHeadingDeg = pkt.headingDeg,
                                teamMode = isTeamMode,
                                explicitTargetId = pkt.targetId,
                            )
                            if (target != null) {
                                val (updated, accepted) = AuthoritativeShotValidator.validateShot(
                                    shooter = shooter,
                                    target = target,
                                    rawDamage = pkt.damage,
                                    isHeadshot = pkt.isHeadshot,
                                    nowMs = System.currentTimeMillis(),
                                    teamMode = isTeamMode,
                                    hitZone = pkt.hitZone,
                                    supportsDbno = allowsDbno,
                                )
                                if (accepted) {
                                    playerStates[target.playerId] = updated
                                    publishPlayers()
                                    val nowMs = System.currentTimeMillis()
                                    val atkBearing = (pkt.headingDeg + 180f) % 360f
                                    // Broadcast HIT_CONFIRMED to shooter & all peers
                                    broadcast(
                                        TcpLanPacket(
                                            type = TcpMessageType.HIT_CONFIRMED,
                                            senderId = shooter.playerId,
                                            callsign = shooter.callsign,
                                            targetId = target.playerId,
                                            weaponId = pkt.weaponId,
                                            hitZone = pkt.hitZone,
                                            damage = pkt.damage,
                                            isHeadshot = pkt.isHeadshot,
                                            timestampMs = nowMs,
                                        ),
                                    )
                                    // Broadcast DAMAGE_TAKEN with attacker bearing for directional red edge flash
                                    broadcast(
                                        TcpLanPacket(
                                            type = TcpMessageType.DAMAGE_TAKEN,
                                            senderId = shooter.playerId,
                                            callsign = shooter.callsign,
                                            targetId = target.playerId,
                                            damage = pkt.damage,
                                            attackerBearingDeg = atkBearing,
                                            timestampMs = nowMs,
                                        ),
                                    )
                                    if (updated.isEliminated || updated.isKnocked) {
                                        broadcast(
                                            TcpLanPacket(
                                                type = TcpMessageType.KILL_FEED,
                                                senderId = shooter.playerId,
                                                callsign = shooter.callsign,
                                                targetId = target.playerId,
                                                damage = pkt.damage,
                                                isHeadshot = pkt.isHeadshot,
                                                message = if (updated.isKnocked) "${shooter.callsign} knocked ${target.callsign}" else "${shooter.callsign} eliminated ${target.callsign}",
                                                timestampMs = nowMs,
                                            ),
                                        )
                                        if (updated.isEliminated) {
                                            broadcast(
                                                TcpLanPacket(
                                                    type = TcpMessageType.TAG_CARD_TRIGGER,
                                                    senderId = shooter.playerId,
                                                    callsign = shooter.callsign,
                                                    targetId = target.playerId,
                                                    weaponId = pkt.weaponId,
                                                    isHeadshot = pkt.isHeadshot,
                                                    timestampMs = nowMs,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    TcpMessageType.QR_STATION_SCAN -> {
                        val stId = pkt.stationId ?: "ST-01"
                        val now = System.currentTimeMillis()
                        val cdEnd = stationCooldownEndsMs[stId] ?: 0L
                        if (now >= cdEnd) {
                            val cdSec = pkt.stationCooldownSec.coerceIn(10, 300)
                            stationCooldownEndsMs[stId] = now + cdSec * 1000L
                            _eventsFlow.tryEmit(pkt)
                            broadcast(pkt)
                        }
                    }
                    TcpMessageType.QUICK_CHAT,
                    TcpMessageType.TAG_CARD_TRIGGER,
                    TcpMessageType.HEAL_REVIVE_RECALL,
                    TcpMessageType.ZONE_UPDATE,
                    TcpMessageType.AIRDROP_SPAWN,
                    TcpMessageType.MATCH_START,
                    -> {
                        _eventsFlow.tryEmit(pkt)
                        broadcast(pkt)
                    }
                    TcpMessageType.LEAVE -> break
                    else -> _eventsFlow.tryEmit(pkt)
                }
            }
        }
        clientWriters.remove(clientId)
        clientAddresses.remove(clientId)
        playerStates.remove(clientId)
        publishPlayers()
        broadcastLobbySnapshot()
        runCatching { socket.close() }
    }

    fun broadcastQuickChat(code: QuickChatCode, headingDeg: Float = 0f) {
        val pkt = TcpLanPacket(
            type = TcpMessageType.QUICK_CHAT,
            senderId = "HOST",
            callsign = hostCallsign,
            quickChat = code,
            headingDeg = headingDeg,
            timestampMs = System.currentTimeMillis(),
        )
        _eventsFlow.tryEmit(pkt)
        scope.launch { broadcast(pkt) }
    }

    fun broadcastMatchStart() {
        val pkt = TcpLanPacket(
            type = TcpMessageType.MATCH_START,
            senderId = "HOST",
            roomSid = roomSid,
            mode = mode,
            players = playerStates.values.toList(),
            timestampMs = System.currentTimeMillis(),
        )
        _eventsFlow.tryEmit(pkt)
        scope.launch { broadcast(pkt) }
    }

    private fun broadcastLobbySnapshot() {
        val snap = TcpLanPacket(
            type = TcpMessageType.LOBBY_SNAPSHOT,
            senderId = "HOST",
            roomSid = roomSid,
            mode = mode,
            players = playerStates.values.toList(),
            timestampMs = System.currentTimeMillis(),
        )
        scope.launch { broadcast(snap) }
    }

    private fun broadcast(packet: TcpLanPacket) {
        clientWriters.values.forEach { sendTo(it, packet) }
    }

    private fun sendTo(writer: BufferedWriter, packet: TcpLanPacket) {
        runCatching {
            synchronized(writer) {
                writer.write(QrPairingCodec.encodeTcp(packet))
                writer.newLine()
                writer.flush()
            }
        }
    }

    private fun publishPlayers() {
        _playersFlow.value = playerStates.values.toList()
    }

    fun stop() {
        _running.value = false
        acceptJob?.cancel()
        udpBroadcastJob?.cancel()
        runCatching { serverSocket?.close() }
        runCatching { udpSocket?.close() }
        clientWriters.clear()
        clientAddresses.clear()
    }

    companion object {
        fun getLocalHotspotIp(): String = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { addr ->
                    !addr.isLoopbackAddress && addr is Inet4Address
                }?.hostAddress
        }.getOrNull() ?: "192.168.43.1"
    }
}

/**
 * Offline Hotspot LAN Client connecting to Host TCP Port 7474 and listening to UDP Port 7475.
 */
class HotspotLanClient(
    private val playerId: String,
    private val callsign: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var udpSocket: DatagramSocket? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _eventsFlow = MutableSharedFlow<TcpLanPacket>(extraBufferCapacity = 32)
    val eventsFlow: SharedFlow<TcpLanPacket> = _eventsFlow.asSharedFlow()

    private val _telemetryFlow = MutableSharedFlow<UdpTelemetryPacket>(extraBufferCapacity = 32)
    val telemetryFlow: SharedFlow<UdpTelemetryPacket> = _telemetryFlow.asSharedFlow()

    fun connect(hostIp: String, tcpPort: Int = ArmaxBrand.DEFAULT_LAN_TCP_PORT, udpPort: Int = ArmaxBrand.DEFAULT_LAN_UDP_PORT) {
        scope.launch {
            runCatching {
                val s = Socket(hostIp, tcpPort)
                socket = s
                val w = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
                writer = w
                _connected.value = true

                send(
                    TcpLanPacket(
                        type = TcpMessageType.JOIN_REQUEST,
                        senderId = playerId,
                        callsign = callsign,
                        timestampMs = System.currentTimeMillis(),
                    ),
                )

                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                while (isActive && !s.isClosed) {
                    val line = reader.readLine() ?: break
                    QrPairingCodec.decodeTcp(line)?.let { _eventsFlow.tryEmit(it) }
                }
            }.onFailure {
                _connected.value = false
            }
        }

        scope.launch {
            runCatching {
                val ds = DatagramSocket(udpPort).apply { reuseAddress = true }
                udpSocket = ds
                val buf = ByteArray(2048)
                while (isActive && !ds.isClosed) {
                    val dp = DatagramPacket(buf, buf.size)
                    ds.receive(dp)
                    QrPairingCodec.decodeUdp(dp.data, dp.length)?.let { _telemetryFlow.tryEmit(it) }
                }
            }
        }
    }

    fun send(packet: TcpLanPacket) {
        scope.launch {
            runCatching {
                val w = writer ?: return@launch
                synchronized(w) {
                    w.write(QrPairingCodec.encodeTcp(packet))
                    w.newLine()
                    w.flush()
                }
            }
        }
    }

    fun sendQuickChat(code: QuickChatCode, headingDeg: Float = 0f) {
        send(
            TcpLanPacket(
                type = TcpMessageType.QUICK_CHAT,
                senderId = playerId,
                callsign = callsign,
                quickChat = code,
                headingDeg = headingDeg,
                timestampMs = System.currentTimeMillis(),
            ),
        )
    }

    fun disconnect() {
        _connected.value = false
        runCatching { socket?.close() }
        runCatching { udpSocket?.close() }
        writer = null
    }
}
