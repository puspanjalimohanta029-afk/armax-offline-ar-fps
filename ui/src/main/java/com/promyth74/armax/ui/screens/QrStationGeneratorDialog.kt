package com.promyth74.armax.ui.screens

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Environment
import android.provider.MediaStore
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.network.QrPairingCodec
import com.promyth74.armax.network.QrStationType
import com.promyth74.armax.ui.components.SettingsSliderRow
import com.promyth74.armax.ui.components.TacticalButton
import com.promyth74.armax.ui.theme.LocalArmaxPalette

/**
 * Optional Printable / Scannable Tactical QR Station Generator (Battle Royale Bonus).
 * Player-vs-player body detection stays 100% markerless; these QR cards are strictly for
 * optional physical props: Medkit Crate, Ammo/Airdrop Box, and Recall Tower.
 */
@Composable
fun QrStationGeneratorDialog(
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current

    var selectedType by remember { mutableStateOf(QrStationType.MEDKIT_CRATE) }
    var stationId by remember { mutableStateOf("ST-01") }
    var cooldownSec by remember { mutableIntStateOf(selectedType.defaultCooldownSec) }

    val qrPayload = remember(selectedType, stationId, cooldownSec) {
        QrPairingCodec.encodeStationQr(selectedType, stationId.trim(), cooldownSec)
    }
    val cardBitmap = remember(qrPayload, selectedType, stationId, cooldownSec) {
        renderPrintableStationCard(
            payload = qrPayload,
            stationType = selectedType,
            stationId = stationId.trim().ifBlank { "ST-01" },
            cooldownSec = cooldownSec,
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Row(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(palette.surface)
                .border(1.5.dp, Color(selectedType.colorHex), RoundedCornerShape(8.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Printable QR Card Preview
            if (cardBitmap != null) {
                Image(
                    bitmap = cardBitmap.asImageBitmap(),
                    contentDescription = "Printable Tactical QR Station",
                    modifier = Modifier
                        .size(168.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, palette.hairline, RoundedCornerShape(6.dp)),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "TACTICAL QR STATION GENERATOR",
                    color = Color(selectedType.colorHex),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = "Optional backyard/indoor prop QR cards. PvP hit detection stays 100% markerless.",
                    color = palette.textSecondary,
                    fontSize = 8.5.sp,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    QrStationType.entries.forEach { type ->
                        val active = type == selectedType
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) Color(type.colorHex) else palette.background)
                                .border(1.dp, Color(type.colorHex).copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .clickable {
                                    selectedType = type
                                    cooldownSec = type.defaultCooldownSec
                                }
                                .padding(vertical = 5.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = type.shortLabel,
                                color = if (active) Color(0xFF111318) else palette.textPrimary,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = stationId,
                    onValueChange = { stationId = it.take(12).uppercase() },
                    singleLine = true,
                    label = { Text("Station ID (e.g. BR-01)", fontSize = 9.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(selectedType.colorHex),
                        unfocusedBorderColor = palette.hairline,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                    ),
                )

                SettingsSliderRow(
                    label = "LAN Cooldown",
                    value = cooldownSec.toFloat(),
                    valueRange = 15f..180f,
                    valueLabel = "${cooldownSec}s",
                    onValueChange = { cooldownSec = it.toInt() },
                )

                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TacticalButton(
                        text = "SAVE PNG TO GALLERY",
                        accentColor = Color(selectedType.colorHex),
                        contentColor = Color(0xFF111318),
                        onClick = {
                            val bmp = cardBitmap
                            if (bmp != null) {
                                val saved = saveStationPngToGallery(
                                    context = context,
                                    bitmap = bmp,
                                    fileName = "Armax_${selectedType.shortLabel}_${stationId.trim().ifBlank { "ST01" }}.png",
                                )
                                onNotify(if (saved) "Saved printable QR to Pictures/ArmaxQR!" else "Failed to save QR image.")
                            }
                        },
                    )
                    TacticalButton(text = "CLOSE", filled = false, onClick = onDismiss)
                }
            }
        }
    }
}

private fun renderPrintableStationCard(
    payload: String,
    stationType: QrStationType,
    stationId: String,
    cooldownSec: Int,
): Bitmap? = runCatching {
    val size = 512
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(android.graphics.Color.WHITE)

    val accent = (stationType.colorHex or 0xFF000000L).toInt()
    val bannerPaint = Paint().apply { color = accent }
    canvas.drawRect(0f, 0f, size.toFloat(), 66f, bannerPaint)

    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(17, 19, 24)
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(stationType.label.uppercase(), size / 2f, 43f, titlePaint)

    val qrSize = 360
    val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, qrSize, qrSize)
    val offsetX = (size - qrSize) / 2
    val offsetY = 78
    val blackPaint = Paint().apply { color = android.graphics.Color.BLACK }
    for (x in 0 until qrSize) {
        for (y in 0 until qrSize) {
            if (matrix.get(x, y)) {
                canvas.drawPoint((offsetX + x).toFloat(), (offsetY + y).toFloat(), blackPaint)
            }
        }
    }

    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(40, 44, 52)
        textSize = 18f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("ID: $stationId  ·  CD: ${cooldownSec}s", size / 2f, 468f, footerPaint)

    val creditPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.GRAY
        textSize = 14f
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText(ArmaxBrand.CREDITS, size / 2f, 494f, creditPaint)
    bmp
}.getOrNull()

private fun saveStationPngToGallery(context: Context, bitmap: Bitmap, fileName: String): Boolean = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ArmaxQR")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    context.contentResolver.openOutputStream(uri)?.use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    } ?: return false
    true
}.getOrDefault(false)
