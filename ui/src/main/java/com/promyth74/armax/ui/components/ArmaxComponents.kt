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
 * Full-bleed interactive 3D showcase of the player's equipped weapon/blaster using
 * Google Filament + gltfio (ArmaxFpsWeaponView in showcaseMode = true).
 * Zero 2D gun sprite fallbacks — EVERY weapon loads its actual .glb 3D mesh
 * with touch-drag orbit, 3-point studio lighting, and real 3D child attachments.
 */
@Composable
fun BlasterShowcaseStage(
    weapon: WeaponModelAsset,
    skinTint: Color? = null,
    pbrSkin: com.promyth74.armax.render.KenneyPbrSkinPreset = com.promyth74.armax.render.KenneyPbrSkinPreset.KENNEY_CLEAN_TACTICAL,
    attachments: List<com.promyth74.armax.render.ChildAttachmentSpec> = emptyList(),
    badgeText: String = "DRAG TO ROTATE 3D",
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    var yawDeg by remember(weapon.id) { mutableFloatStateOf(-26f) }
    var pitchDeg by remember(weapon.id) { mutableFloatStateOf(10f) }
    var autoSpin by remember(weapon.id) { androidx.compose.runtime.mutableStateOf(true) }

    val pulseTransition = rememberInfiniteTransition(label = "showcase_pulse")
    val haloPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse),
        label = "halo_phase",
    )

    val rarityTint = skinTint ?: Color(pbrSkin.rimHex)
    val amberRim = Color(0xFFFFD426)

    Box(
        modifier = modifier
            .pointerInput(weapon.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    autoSpin = false
                    yawDeg = (yawDeg + dragAmount.x * 0.55f) % 360f
                    pitchDeg = (pitchDeg - dragAmount.y * 0.30f).coerceIn(-35f, 38f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Subtle 3-point studio rim halo behind the real 3D Filament TextureView
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.52f
            val r = minOf(size.width, size.height) * 0.44f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        rarityTint.copy(alpha = 0.24f + pbrSkin.emissiveBoost * 0.14f),
                        amberRim.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.45f,
                ),
                center = Offset(cx, cy),
                radius = r * 1.45f,
            )

            val baseY = size.height * 0.78f
            drawOval(
                color = rarityTint.copy(alpha = 0.42f + haloPhase * 0.15f),
                topLeft = Offset(cx - r * 0.88f, baseY - r * 0.13f),
                size = androidx.compose.ui.geometry.Size(r * 1.76f, r * 0.26f),
                style = Stroke(width = 2f),
            )
            drawOval(
                color = amberRim.copy(alpha = 0.32f),
                topLeft = Offset(cx - r * 0.64f, baseY - r * 0.09f),
                size = androidx.compose.ui.geometry.Size(r * 1.28f, r * 0.18f),
                style = Stroke(width = 1.2f),
            )
        }

        // REAL 3D Filament + gltfio Weapon Mesh (TextureView, translucent, centered, unclipped, zero silent failures)
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        var showcaseView by remember { androidx.compose.runtime.mutableStateOf<com.promyth74.armax.render.ArmaxFpsWeaponView?>(null) }
        var loadError by remember(weapon.modelAssetPath) { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var loadStatus by remember(weapon.modelAssetPath) { androidx.compose.runtime.mutableStateOf<com.promyth74.armax.render.AssetLoadStatus?>(null) }

        androidx.compose.runtime.DisposableEffect(lifecycleOwner, showcaseView) {
            val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> showcaseView?.pause()
                    androidx.lifecycle.Lifecycle.Event.ON_RESUME -> showcaseView?.resume()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
        androidx.compose.runtime.DisposableEffect(Unit) {
            onDispose {
                showcaseView?.release()
                showcaseView = null
            }
        }
        val tintHexLong = skinTint?.let {
            val a = (it.alpha * 255).toInt() and 0xFF
            val r = (it.red * 255).toInt() and 0xFF
            val g = (it.green * 255).toInt() and 0xFF
            val b = (it.blue * 255).toInt() and 0xFF
            ((a.toLong() shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong())
        }
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                com.promyth74.armax.render.ArmaxFpsWeaponView(ctx, showcaseMode = true).also { view ->
                    showcaseView = view
                    view.onError = { err -> view.post { loadError = err } }
                    view.onLoadStatus = { st -> view.post { loadStatus = st } }
                    view.setWeaponModel(
                        modelAssetPath = weapon.modelAssetPath,
                        category = weapon.category,
                        skinPreset = pbrSkin,
                        skinTintOverride = tintHexLong,
                        attachments = attachments,
                    )
                }
            },
            update = { view ->
                view.setWeaponModel(
                    modelAssetPath = weapon.modelAssetPath,
                    category = weapon.category,
                    skinPreset = pbrSkin,
                    skinTintOverride = tintHexLong,
                    attachments = attachments,
                )
                view.showcaseAutoSpin = autoSpin
                if (!autoSpin) {
                    view.showcaseYawDeg = yawDeg
                    view.showcasePitchDeg = pitchDeg
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp, bottom = 10.dp),
        )

        // Loud diagnostic pill ONLY if Filament or GLB loading fails (zero silent failures)
        loadError?.let { err ->
            Text(
                text = "3D ERROR: $err",
                color = Color.White,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp, vertical = 22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xD9B71C1C))
                    .border(1.dp, Color(0xFFFF8A80), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Minimal top edge provenance pill (never overlaps the centered 3D weapon)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .border(1.dp, rarityTint.copy(alpha = 0.50f), RoundedCornerShape(3.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val resolvedFile = loadStatus?.resolvedPath?.substringAfterLast('/')
                ?: weapon.modelAssetPath.substringAfterLast('/')
            val entTag = loadStatus?.let { " · ${it.entityCount}E" } ?: ""
            Text(
                text = "3D GLB: $resolvedFile$entTag",
                color = if (loadStatus?.usedFallbackCube == true) Color(0xFFFF8A80) else rarityTint,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "· ${pbrSkin.shortLabel}",
                color = amberRim,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black,
            )
        }

        // Minimal bottom drag hint
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.surface.copy(alpha = 0.72f))
                .border(1.dp, palette.hairline, RoundedCornerShape(3.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = if (autoSpin) badgeText else "$badgeText · ${yawDeg.toInt()}°",
                color = palette.textSecondary,
                fontSize = 7.5.sp,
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
