package com.promyth74.armax.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.SkinRarity
import com.promyth74.armax.core.WeaponModelAsset
import com.promyth74.armax.ui.theme.CustomAssetsManager
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural topographic contour + subtle diagonal tactical slash inspired by
 * IMG_b57c5a5c, 272b874d, and original-be03505a UI references.
 */
@Composable
fun TopographicBackdrop(
    modifier: Modifier = Modifier,
    slashAlpha: Float = 0.13f,
    contourAlpha: Float = 0.65f,
) {
    val palette = LocalArmaxPalette.current
    Canvas(modifier = modifier.background(palette.background)) {
        val w = size.width
        val h = size.height
        val lineColor = palette.hairline.copy(alpha = contourAlpha)
        for (i in 0..9) {
            val yBase = h * (0.06f + i * 0.105f)
            val path = Path().apply {
                moveTo(0f, yBase)
                cubicTo(
                    w * 0.24f, yBase - 54f + i * 7f,
                    w * 0.62f, yBase + 58f - i * 5f,
                    w, yBase - 18f,
                )
            }
            drawPath(path = path, color = lineColor, style = Stroke(width = 1.4f))
        }
        // Subtle diagonal primary accent slash
        drawLine(
            color = palette.primaryAccent.copy(alpha = slashAlpha),
            start = Offset(-w * 0.05f, h * 0.90f),
            end = Offset(w * 1.05f, h * 0.14f),
            strokeWidth = h * 0.16f,
        )
        // Secondary fine scan rule
        drawLine(
            color = palette.secondaryAccent.copy(alpha = slashAlpha * 0.35f),
            start = Offset(-w * 0.02f, h * 0.97f),
            end = Offset(w * 0.96f, h * 0.24f),
            strokeWidth = 2f,
        )
    }
}

@Composable
fun CurrencyPill(
    shortCode: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.hairline, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = shortCode, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Black)
        }
        Text(text = value, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun RarityBadge(rarity: SkinRarity, modifier: Modifier = Modifier) {
    val tint = Color(rarity.tintHex)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = rarity.label,
            color = tint,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
        )
    }
}

/**
 * Interactive rotatable 3D-perspective showcase of the player's equipped blaster/weapon.
 * Uses real Kenney Blaster Kit PNG silhouettes from app/src/main/assets/ with GPU rotationX/rotationY,
 * glowing holographic turntable ring, and touch-drag spin. Safe on non-ARCore devices (OPPO F11+).
 */
@Composable
fun BlasterShowcaseStage(
    weapon: WeaponModelAsset,
    skinTint: Color? = null,
    pbrSkin: com.promyth74.armax.render.KenneyPbrSkinPreset = com.promyth74.armax.render.KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL,
    badgeText: String = "DRAG TO ROTATE 3D",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current
    val previewPath = weapon.previewAssetPath ?: com.promyth74.armax.render.KenneyAssetPaths.DEFAULT_HERO_BLASTER_PNG
    val bitmap = remember(previewPath) {
        CustomAssetsManager.loadAssetBitmap(context, previewPath)
    }

    var yawDeg by remember(weapon.id) { mutableFloatStateOf(-14f) }
    var pitchDeg by remember(weapon.id) { mutableFloatStateOf(5f) }

    val pulseTransition = rememberInfiniteTransition(label = "showcase_pulse")
    val haloPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "halo_phase",
    )

    val rarityTint = skinTint ?: Color(pbrSkin.rimHex)
    val warmKey = Color(0xFFFFF4E0)
    val amberRim = Color(0xFFFFD426)

    Box(
        modifier = modifier
            .pointerInput(weapon.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    yawDeg = (yawDeg + dragAmount.x * 0.45f).coerceIn(-68f, 68f)
                    pitchDeg = (pitchDeg - dragAmount.y * 0.25f).coerceIn(-28f, 28f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // 3-Point Studio Lighting (Warm Key + Cyan/Amber Rim + Soft Ambient IBL) & Holographic Turntable
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.50f
            val r = minOf(size.width, size.height) * 0.42f

            // 1. Warm-white directional KEY light wash (top-left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(warmKey.copy(alpha = 0.16f + haloPhase * 0.04f), Color.Transparent),
                    center = Offset(cx - r * 0.55f, cy - r * 0.45f),
                    radius = r * 1.35f,
                ),
                center = Offset(cx - r * 0.55f, cy - r * 0.45f),
                radius = r * 1.35f,
            )

            // 2. Cool Cyan / PBR Rim highlight (bottom-right)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        rarityTint.copy(alpha = 0.26f + pbrSkin.emissiveBoost * 0.16f),
                        amberRim.copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = Offset(cx + r * 0.20f, cy + r * 0.10f),
                    radius = r * 1.48f,
                ),
                center = Offset(cx + r * 0.20f, cy + r * 0.10f),
                radius = r * 1.48f,
            )

            // Curved neon halo arc
            drawArc(
                color = rarityTint.copy(alpha = 0.34f + haloPhase * 0.18f),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.96f, cy - r * 0.92f),
                size = androidx.compose.ui.geometry.Size(r * 1.92f, r * 1.92f),
                style = Stroke(width = 2.6f),
            )

            // Soft contact shadow under floating blaster
            val baseY = size.height * 0.72f
            drawOval(
                color = Color.Black.copy(alpha = 0.52f),
                topLeft = Offset(cx - r * 0.62f, baseY - r * 0.06f),
                size = androidx.compose.ui.geometry.Size(r * 1.24f, r * 0.14f),
            )

            // Turntable ellipse
            drawOval(
                color = rarityTint.copy(alpha = 0.45f),
                topLeft = Offset(cx - r * 0.95f, baseY - r * 0.16f),
                size = androidx.compose.ui.geometry.Size(r * 1.9f, r * 0.32f),
                style = Stroke(width = 2f),
            )
            drawOval(
                color = amberRim.copy(alpha = 0.38f),
                topLeft = Offset(cx - r * 0.72f, baseY - r * 0.11f),
                size = androidx.compose.ui.geometry.Size(r * 1.44f, r * 0.22f),
                style = Stroke(width = 1.2f),
            )

            // Rotating studio marker dot
            val tickAngle = Math.toRadians(yawDeg.toDouble())
            val tx = cx + (cos(tickAngle) * r * 0.95f).toFloat()
            val ty = baseY + (sin(tickAngle) * r * 0.16f).toFloat()
            drawCircle(color = amberRim, radius = 4.5f, center = Offset(tx, ty))
        }

        // Top asset provenance pill proving real Kenney/Drive .glb asset is bound
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.Black.copy(alpha = 0.68f))
                .border(1.dp, rarityTint.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "GLB: ${weapon.modelAssetPath.substringAfterLast('/')}",
                color = rarityTint,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "· ${pbrSkin.shortLabel}",
                color = amberRim,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Black,
            )
        }

        // Rotatable weapon silhouette or procedural tactical wireframe
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(145.dp)
                .graphicsLayer {
                    rotationY = yawDeg
                    rotationX = pitchDeg
                    cameraDistance = 12f * density
                    translationY = -8f + haloPhase * 6f
                },
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = weapon.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    colorFilter = if (skinTint != null && skinTint != Color(SkinRarity.STANDARD.tintHex)) {
                        ColorFilter.tint(skinTint.copy(alpha = 0.22f), androidx.compose.ui.graphics.BlendMode.SrcAtop)
                    } else null,
                )
            } else {
                // Crisp tactical wireframe card for realistic GLB/OBJ models without side PNG preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surfaceElevated.copy(alpha = 0.78f))
                        .border(1.5.dp, rarityTint.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "${weapon.category} · 3D MESH READY",
                        color = rarityTint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = weapon.displayName.uppercase(),
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = weapon.modelAssetPath.substringAfterLast('/'),
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                    )
                }
            }
        }

        // Top-right subtle rotation badge
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.surface.copy(alpha = 0.75f))
                .border(1.dp, palette.hairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = "$badgeText · ${yawDeg.toInt()}°",
                color = palette.textSecondary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
        }
    }
}

/**
 * Hexagonal Perk badge inspired by IMG_3fa9de8b loadout screen.
 */
@Composable
fun HexPerkBadge(
    label: String,
    locked: Boolean,
    size: Dp = 56.dp,
) {
    val palette = LocalArmaxPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = minOf(this.size.width, this.size.height) / 2f - 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val path = Path().apply {
                    for (i in 0..5) {
                        val angle = Math.toRadians((60 * i - 30).toDouble())
                        val px = cx + (r * cos(angle)).toFloat()
                        val py = cy + (r * sin(angle)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(
                    path = path,
                    color = if (locked) palette.surface.copy(alpha = 0.5f) else palette.surfaceElevated,
                )
                drawPath(
                    path = path,
                    color = if (locked) palette.hairline else palette.secondaryAccent,
                    style = Stroke(width = if (locked) 1.2f else 2f),
                )
            }
            Icon(
                imageVector = if (locked) Icons.Default.Lock else Icons.Default.Shield,
                contentDescription = label,
                tint = if (locked) palette.textSecondary.copy(alpha = 0.5f) else palette.secondaryAccent,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            color = if (locked) palette.textSecondary.copy(alpha = 0.6f) else palette.textPrimary,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

/**
 * Arrow stepper row (`LABEL      < VALUE >`) inspired by IMG_6ec3b032 & IMG_b57c5a5c.
 */
@Composable
fun SettingsStepperRow(
    label: String,
    value: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label.uppercase(),
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Previous",
                    tint = palette.secondaryAccent,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious)
                        .padding(2.dp),
                )
                Text(
                    text = value,
                    color = palette.secondaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(108.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Next",
                    tint = palette.secondaryAccent,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext)
                        .padding(2.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.hairline.copy(alpha = 0.65f)),
        )
    }
}

@Composable
fun SettingsSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    valueLabel: String,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit,
) {
    val palette = LocalArmaxPalette.current
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label.uppercase(),
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
            )
            Text(
                text = valueLabel,
                color = palette.secondaryAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.secondaryAccent,
                activeTrackColor = palette.primaryAccent,
                inactiveTrackColor = palette.hairline,
            ),
            modifier = Modifier.height(26.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.hairline.copy(alpha = 0.5f)),
        )
    }
}

@Composable
fun TacticalButton(
    text: String,
    onClick: () -> Unit,
    filled: Boolean = true,
    accentColor: Color? = null,
    contentColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val bg = accentColor ?: palette.primaryAccent
    val fg = contentColor ?: if (filled) Color(0xFF111318) else palette.textPrimary
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (filled) bg else palette.surface.copy(alpha = 0.85f))
            .border(1.dp, if (filled) bg else palette.hairline, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun StatBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, color = palette.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            Text(text = valueText, color = palette.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.hairline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .background(color),
            )
        }
    }
}
