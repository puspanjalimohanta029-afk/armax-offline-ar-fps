package com.promyth74.armax.ui.screens

import android.graphics.Bitmap
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.GameMode
import com.promyth74.armax.core.TeamColor
import com.promyth74.armax.network.HotspotLanClient
import com.promyth74.armax.network.HotspotLanServer
import com.promyth74.armax.network.QrPairingCodec
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import com.promyth74.armax.vision.ArmaxCameraController

/**
 * Complete Offline Hotspot LAN Host & Join Dialog (strict landscape):
 * - HOST tab: Authoritative TCP 7474 / UDP 7475 server + ZXing QR {"ip","port":7474,"sid":"ARMAX-74","mode"} + live roster
 * - JOIN tab: CameraX + ZXing landscape QR scanner (1-second join) + Manual IP fallback
 */
@Composable
fun QrLanHostJoinDialog(
    mode: GameMode,
    callsign: String,
    myTeam: TeamColor,
    onMatchReady: (isHost: Boolean, hostIp: String) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val palette = LocalArmaxPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val localIp = remember { HotspotLanServer.getLocalHotspotIp() }

    var activeTab by remember { mutableStateOf("HOST") }
    var manualIp by remember { mutableStateOf(localIp) }
    var scanStatus by remember { mutableStateOf("Point camera at Host QR code...") }

    val server = remember { HotspotLanServer(callsign, mode, ArmaxBrand.DEFAULT_ROOM_SID) }
    val hostPlayers by server.playersFlow.collectAsState()
    val hostRunning by server.running.collectAsState()

    val qrJson = remember(localIp, mode) {
        QrPairingCodec.encodeCompact(
            ip = localIp,
            port = ArmaxBrand.DEFAULT_LAN_TCP_PORT,
            sid = ArmaxBrand.DEFAULT_ROOM_SID,
            mode = mode,
        )
    }
    val qrBitmap = remember(qrJson) { generateCompactQrBitmap(qrJson, 280) }

    val zxingReader = remember { MultiFormatReader() }
    val qrCamera = remember(context) { ArmaxCameraController(context) }
    val client = remember { HotspotLanClient("CL_${System.currentTimeMillis() % 9999}", callsign) }

    DisposableEffect(Unit) {
        onDispose {
            qrCamera.release()
            server.stop()
        }
    }

    Dialog(onDismissRequest = {
        qrCamera.release()
        server.stop()
        onDismiss()
    }) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.5.dp, palette.secondaryAccent, RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Tab Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("HOST" to "HOST MATCH (HOTSPOT)", "JOIN" to "JOIN VIA QR / IP").forEach { (key, label) ->
                        val sel = activeTab == key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (sel) palette.primaryAccent else palette.background)
                                .border(1.dp, if (sel) palette.primaryAccent else palette.hairline, RoundedCornerShape(4.dp))
                                .clickable { activeTab = key }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = label,
                                color = if (sel) Color.White else palette.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                Text(
                    text = "TCP 7474 · UDP 7475",
                    color = palette.tokenGreen,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                )
            }

            if (activeTab == "HOST") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Hotspot QR Code",
                            modifier = Modifier
                                .size(148.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White)
                                .padding(5.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = "HOTSPOT IP: $localIp", color = palette.secondaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Text(text = "SID: ${ArmaxBrand.DEFAULT_ROOM_SID}  ·  MODE: ${mode.label}", color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (hostRunning) "● HOST SERVER ACTIVE (${hostPlayers.size} connected)" else "Tap START HOST to open TCP 7474 & UDP 7475.",
                            color = if (hostRunning) palette.tokenGreen else palette.textSecondary,
                            fontSize = 9.sp,
                        )

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.background.copy(alpha = 0.7f))
                                .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            items(hostPlayers) { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(text = "${p.callsign} (${p.team.label})", color = Color(p.team.colorHex), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Text(text = if (p.ready) "READY" else "WAIT", color = if (p.ready) palette.tokenGreen else palette.textSecondary, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!hostRunning) {
                                TacticalButton(
                                    text = "START HOST",
                                    accentColor = palette.tokenGreen,
                                    onClick = {
                                        server.start(myTeam)
                                        onNotify("Hosting LAN on $localIp:7474")
                                    },
                                )
                            } else {
                                TacticalButton(
                                    text = "DEPLOY SQUAD",
                                    accentColor = palette.primaryAccent,
                                    contentColor = Color.White,
                                    onClick = {
                                        server.broadcastMatchStart()
                                        onMatchReady(true, localIp)
                                    },
                                )
                            }
                            TacticalButton(text = "CLOSE", filled = false, onClick = {
                                server.stop()
                                onDismiss()
                            })
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Live CameraX + ZXing QR Scanner
                    Box(
                        modifier = Modifier
                            .width(196.dp)
                            .height(142.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(2.dp, palette.tokenGreen, RoundedCornerShape(6.dp)),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    qrCamera.bind(
                                        lifecycleOwner = lifecycleOwner,
                                        previewView = this,
                                        onFrame = { imageProxy ->
                                            val decoded = decodeQrFromYuv(imageProxy, zxingReader)
                                            imageProxy.close()
                                            if (decoded != null) {
                                                val parsed = QrPairingCodec.decodeAny(decoded)
                                                if (parsed != null) {
                                                    androidx.core.content.ContextCompat.getMainExecutor(context).execute {
                                                        scanStatus = "Matched ${parsed.hostIp}:${parsed.tcpPort}"
                                                        client.connect(parsed.hostIp, parsed.tcpPort)
                                                        onNotify("Joined ${parsed.roomCode} at ${parsed.hostIp}!")
                                                        onMatchReady(false, parsed.hostIp)
                                                    }
                                                }
                                            }
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = scanStatus, color = palette.tokenGreen, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Manual IP Fallback
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(text = "MANUAL HOST IP FALLBACK", color = palette.secondaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            singleLine = true,
                            label = { Text("Host Hotspot IP", fontSize = 9.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.secondaryAccent,
                                unfocusedBorderColor = palette.hairline,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary,
                            ),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalButton(
                                text = "CONNECT TCP 7474",
                                accentColor = palette.secondaryAccent,
                                onClick = {
                                    val ip = manualIp.trim()
                                    if (ip.isNotEmpty()) {
                                        client.connect(ip, ArmaxBrand.DEFAULT_LAN_TCP_PORT)
                                        onNotify("Connecting to $ip:7474...")
                                        onMatchReady(false, ip)
                                    }
                                },
                            )
                            TacticalButton(text = "CLOSE", filled = false, onClick = onDismiss)
                        }
                    }
                }
            }
        }
    }
}

private fun decodeQrFromYuv(image: androidx.camera.core.ImageProxy, reader: MultiFormatReader): String? {
    return runCatching {
        val yBuf = image.planes[0].buffer.duplicate().apply { rewind() }
        val data = ByteArray(yBuf.remaining()).also { yBuf.get(it) }
        val source = PlanarYUVLuminanceSource(data, image.width, image.height, 0, 0, image.width, image.height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decode(bitmap).text
    }.getOrNull().also {
        runCatching { reader.reset() }
    }
}

private fun generateCompactQrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
    val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
            bmp.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
    bmp
}.getOrNull()
