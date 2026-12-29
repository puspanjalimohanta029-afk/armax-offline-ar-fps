package com.promyth74.armax.ui.screens

import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promyth74.armax.core.ArmaxAudioCatalog
import com.promyth74.armax.core.ArmaxBrand
import com.promyth74.armax.core.CustomLoadingConfig
import com.promyth74.armax.ui.components.TopographicBackdrop
import com.promyth74.armax.ui.theme.CustomAssetsManager
import com.promyth74.armax.ui.theme.LocalArmaxPalette
import kotlinx.coroutines.delay
import java.io.File

private val DEFAULT_TACTICAL_TIPS = listOf(
    "TIP: Keep your surroundings clear — stay inside the host safe zone during outdoor LAN matches.",
    "TIP: Every confirmed hit triggers 0.6s hit-stun shield frames for fair close-quarters laser tag.",
    "TIP: Swap scopes (1x / 2x / 4x / 6x / 8x) inside Build Blaster for native CameraX optical zoom.",
    "TIP: Zero internet required — host a hotspot and let squadmates join via instant QR scan.",
    "TIP: Customize loading art, music, tips, colors, and .ttf/.otf fonts inside Settings → Custom Assets.",
    "TIP: OPPO F11 Smooth preset optimizes CameraX analysis resolution for 4 GB RAM devices.",
)

/**
 * Animated strict-landscape tactical splash screen displaying "ARMAX" and "Created by promyth 74".
 */
@Composable
fun ArmaxSplashScreen(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalArmaxPalette.current
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.84f) }
    val bracketSpread = remember { Animatable(0.25f) }

    val scanAnim = rememberInfiniteTransition(label = "splash_scan")
    val scanPos by scanAnim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "scan_pos",
    )

    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        bracketSpread.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        delay(1100L)
        onComplete()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onComplete),
        contentAlignment = Alignment.Center,
    ) {
        TopographicBackdrop(modifier = Modifier.fillMaxSize(), slashAlpha = 0.22f)

        // Vertical scanline sweep
        Canvas(modifier = Modifier.fillMaxSize()) {
            val y = size.height * scanPos
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, palette.primaryAccent.copy(alpha = 0.55f), Color.Transparent),
                ),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 3f,
            )
        }

        Column(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha = logoAlpha.value
                }
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width((52 * bracketSpread.value).dp)
                        .height(2.dp)
                        .background(palette.primaryAccent),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "TACTICAL AR FPS · OFFLINE LAN",
                    color = palette.secondaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.6.sp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .width((52 * bracketSpread.value).dp)
                        .height(2.dp)
                        .background(palette.primaryAccent),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "ARMAX",
                color = palette.textPrimary,
                fontSize = 68.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 12.sp,
            )

            Box(
                modifier = Modifier
                    .width((240 * bracketSpread.value).dp)
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.primaryAccent, palette.secondaryAccent, palette.primaryAccent),
                        ),
                    ),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = ArmaxBrand.SUBTITLE.uppercase(),
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
            )
        }

        Text(
            text = "TAP TO SKIP",
            color = palette.textSecondary.copy(alpha = 0.5f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
        )
    }
}

/**
 * Customizable strict-landscape loading screen supporting user-uploaded background image,
 * custom loading music (stored in filesDir/custom_ui/), and custom tip text.
 */
@Composable
fun ArmaxLoadingScreen(
    loadingConfig: CustomLoadingConfig,
    musicVolume: Float,
    onLoaded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalArmaxPalette.current

    val customBgBitmap = remember(loadingConfig.customBgImagePath) {
        CustomAssetsManager.loadLocalBitmap(loadingConfig.customBgImagePath)
    }

    val tips = remember(loadingConfig.customTipText) {
        val custom = loadingConfig.customTipText.trim()
        if (custom.isNotEmpty()) listOf(custom) + DEFAULT_TACTICAL_TIPS else DEFAULT_TACTICAL_TIPS
    }

    var progress by remember { mutableFloatStateOf(0f) }
    var tipIndex by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("INITIALIZING OFFLINE ENGINE...") }

    // Play custom loading BGM if uploaded, else fallback to bundled lobby chill loop
    DisposableEffect(loadingConfig.customMusicPath, musicVolume) {
        val player = MediaPlayer()
        val started = runCatching {
            val customPath = loadingConfig.customMusicPath
            if (!customPath.isNullOrBlank() && File(customPath).isFile) {
                player.setDataSource(customPath)
            } else {
                val afd = context.assets.openFd(ArmaxAudioCatalog.BGM_LOBBY)
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            }
            val vol = musicVolume.coerceIn(0f, 1f)
            player.isLooping = true
            player.setVolume(vol, vol)
            player.prepare()
            player.start()
            true
        }.getOrDefault(false)

        onDispose {
            runCatching {
                if (started && player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    LaunchedEffect(Unit) {
        val steps = listOf(
            0.18f to "INDEXING KENNEY BLASTER KIT & 3D MESHES...",
            0.40f to "LOADING 121 CATEGORIZED AUDIO ASSETS...",
            0.64f to "MOUNTING OFFLINE ROOM ECONOMY & 50-TIER PASS...",
            0.84f to "CALIBRATING SENSORS & OPTIONAL ARCORE CHECK...",
            1.00f to "READY FOR DEPLOYMENT",
        )
        for ((target, label) in steps) {
            statusText = label
            while (progress < target) {
                progress = (progress + 0.03f).coerceAtMost(target)
                delay(42L)
            }
            delay(180L)
            tipIndex = (tipIndex + 1) % tips.size
        }
        delay(280L)
        onLoaded()
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (customBgBitmap != null) {
            Image(
                bitmap = customBgBitmap.asImageBitmap(),
                contentDescription = "Custom loading backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.35f),
                                palette.background.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )
        } else {
            TopographicBackdrop(modifier = Modifier.fillMaxSize(), slashAlpha = 0.16f)
        }

        // Top Brand Strip
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.primaryAccent)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(text = "ARMAX", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp, letterSpacing = 2.sp)
            }
            Text(
                text = ArmaxBrand.CREDITS,
                color = palette.textPrimary.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // Bottom Tactical Progress & Tips Panel
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface.copy(alpha = 0.86f))
                .border(1.dp, palette.hairline, RoundedCornerShape(6.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusText,
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    color = palette.secondaryAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = palette.primaryAccent,
                trackColor = palette.hairline,
            )
            Spacer(modifier = Modifier.height(9.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tips[tipIndex],
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Start,
                )
                Text(
                    text = "CONTINUE ›",
                    color = palette.secondaryAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .alpha(if (progress >= 0.3f) 1f else 0.4f)
                        .clickable(onClick = onLoaded)
                        .padding(start = 16.dp),
                )
            }
        }
    }
}
