package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectsManager
import com.example.audio.StartupSoundStyle
import com.example.data.model.ThemePreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val STARTUP_LAUNCH_DURATION_SECONDS = 4.0f

/**
 * C&A GAS Premium 3D Opening Logo Screen (~4.0s at 60 FPS):
 * 1. Professional deep Royal Blue & Emerald Green studio background.
 * 2. Smooth 3D reveal of the centered LPG cylinder emblem, blue & orange gas flames,
 *    Royal Blue & Green gradient ring accents, and metallic Gold & Silver C&A lettering.
 * 3. Subtle light & metallic shimmer glow effects (zero clutter, zero extra buttons/bars).
 * 4. Crisp exact "C&A GAS" branding lockup.
 * 5. Smooth dissolve transition directly into the existing Login Screen.
 */
@Composable
fun StartupSplashOverlay(
    themePreset: ThemePreset,
    soundEnabled: Boolean = false,
    startupSoundStyle: StartupSoundStyle = StartupSoundStyle.ROYAL_FANFARE,
    onPrepareNextScreen: () -> Unit = {},
    onSplashFinished: () -> Unit
) {
    val context = LocalContext.current
    val lightweightMode = remember(context) { isLightweightMotionMode(context) }
    var isExiting by remember { mutableStateOf(false) }

    val backdropGlowProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val emblemRevealProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val flameRevealProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val logoZoomProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val lightSweepProgress = remember { Animatable(if (lightweightMode) 0f else -0.35f) }
    val brandTextProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val exitAlpha = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_flame_pulse")
    val flamePulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_breath"
    )

    LaunchedEffect(lightweightMode) {
        withFrameNanos { }

        if (lightweightMode) {
            onPrepareNextScreen()
            delay(450)
            isExiting = true
            exitAlpha.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            onSplashFinished()
            return@LaunchedEffect
        }

        if (soundEnabled) {
            runCatching { SoundEffectsManager.playStartupChime(enabled = true, style = startupSoundStyle) }
        }

        // Stage 1: Premium Royal Blue & Green background glow (~0.85s)
        launch {
            backdropGlowProgress.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
        }

        // Compose Login Screen silently behind the opaque splash once initial frames settle
        launch {
            delay(900)
            onPrepareNextScreen()
        }

        // Stage 2: Smoothly reveal LPG cylinder crest + Royal Blue/Green accents + Blue/Orange flames + 3D C&A logo
        delay(260)
        launch {
            emblemRevealProgress.animateTo(1f, tween(durationMillis = 980, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180)
            flameRevealProgress.animateTo(1f, tween(durationMillis = 920, easing = FastOutSlowInEasing))
        }
        launch {
            delay(220)
            logoZoomProgress.animateTo(1f, tween(durationMillis = 1040, easing = FastOutSlowInEasing))
        }

        // Stage 3: Subtle light & metallic sheen effects
        delay(860)
        launch {
            lightSweepProgress.animateTo(1.35f, tween(durationMillis = 960, easing = FastOutSlowInEasing))
        }

        // Stage 4: Display exact "C&A GAS" branding
        delay(280)
        brandTextProgress.animateTo(1f, tween(durationMillis = 680, easing = FastOutSlowInEasing))

        // Hold cleanly so the full opening lasts ~4.0s including smooth dissolve
        delay(1220)

        // Stage 5: Smooth transition to the existing Login Screen
        if (!isExiting) {
            isExiting = true
            SoundEffectsManager.stopStartupSound()
            exitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
            )
            onSplashFinished()
        }
    }

    // Touch themePreset lightly so callers preserving ThemePreset signature remain consistent
    val accentTintBoost = remember(themePreset) {
        if (themePreset == ThemePreset.MIDNIGHT_DARK) 0.24f else 0.30f
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(Color(0xFF031230))
            .testTag("startup_splash_overlay")
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val crestSize: Dp = (minDim * 0.72f).coerceIn(236.dp, 356.dp)
        val letterSizeSp = (minDim.value * 0.21f).coerceIn(66f, 102f).sp
        val ampSizeSp = (minDim.value * 0.115f).coerceIn(36f, 54f).sp
        val brandNameSizeSp = (minDim.value * 0.068f).coerceIn(22f, 34f).sp

        val bgGlow = backdropGlowProgress.value.coerceIn(0f, 1f)
        val emblemT = emblemRevealProgress.value.coerceIn(0f, 1f)
        val flameT = flameRevealProgress.value.coerceIn(0f, 1f)
        val zoomT = logoZoomProgress.value.coerceIn(0f, 1f)
        val sweepT = lightSweepProgress.value
        val brandT = brandTextProgress.value.coerceIn(0f, 1f)

        // Stage 1: Professional Premium Royal Blue & Emerald Green Studio Background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF031230),
                            Color(0xFF082666),
                            Color(0xFF073A5C),
                            Color(0xFF042D35)
                        ),
                        start = Offset.Zero,
                        end = Offset(1200f, 2200f)
                    )
                )
        )

        // Atmospheric Royal Blue / Green studio halo & subtle light sweep across screen
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.44f)
            val maxR = size.minDimension * 0.68f

            if (bgGlow > 0.01f) {
                // Royal Blue atmospheric core glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF2563EB).copy(alpha = accentTintBoost * bgGlow),
                            Color(0xFF1D4ED8).copy(alpha = 0.16f * bgGlow),
                            Color.Transparent
                        ),
                        center = Offset(center.x - w * 0.05f, center.y - h * 0.03f),
                        radius = maxR * 1.15f
                    ),
                    radius = maxR * 1.15f,
                    center = Offset(center.x - w * 0.05f, center.y - h * 0.03f)
                )

                // Emerald Green balanced gradient accent glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF10B981).copy(alpha = 0.22f * bgGlow),
                            Color(0xFF059669).copy(alpha = 0.10f * bgGlow),
                            Color.Transparent
                        ),
                        center = Offset(center.x + w * 0.14f, center.y + h * 0.10f),
                        radius = maxR * 0.95f
                    ),
                    radius = maxR * 0.95f,
                    center = Offset(center.x + w * 0.14f, center.y + h * 0.10f)
                )
            }

            // Subtle ambient radial halo ring
            if (emblemT > 0.01f) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFF3B82F6).copy(alpha = 0.26f * emblemT),
                            Color(0xFF10B981).copy(alpha = 0.28f * emblemT),
                            Color(0xFFFBBF24).copy(alpha = 0.20f * emblemT),
                            Color(0xFF3B82F6).copy(alpha = 0.26f * emblemT)
                        ),
                        center = center
                    ),
                    radius = maxR * 0.62f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }

            // Stage 3: Subtle studio light beam sweep
            if (sweepT > -0.3f && sweepT < 1.3f) {
                val beamX = w * sweepT
                val beamHalf = w * 0.22f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF93C5FD).copy(alpha = 0.08f),
                            Color(0xFFFDE68A).copy(alpha = 0.16f),
                            Color(0xFF6EE7B7).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        start = Offset(beamX - beamHalf, h * 0.14f),
                        end = Offset(beamX + beamHalf, h * 0.78f)
                    )
                )
            }
        }

        // Centered Premium 3D Logo & Exact "C&A GAS" Branding (Zero extra clutter)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(crestSize)
                    .testTag("animated_logo_emblem")
                    .graphicsLayer {
                        val combinedT = ((emblemT * 0.45f) + (zoomT * 0.55f)).coerceIn(0f, 1f)
                        alpha = (emblemT * 1.35f).coerceIn(0f, 1f)
                        val scale = 0.58f + (0.42f * combinedT)
                        scaleX = scale
                        scaleY = scale
                        rotationY = -18f * (1f - zoomT)
                        rotationX = 10f * (1f - zoomT)
                        cameraDistance = 20f * density
                    }
            ) {
                // Vector 3D Crest: Royal Blue & Green Ring + Animated Blue/Orange Flames + 3D LPG Cylinder Emblem
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val r = size.minDimension * 0.46f

                    // Outer dark studio medallion base
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF0D2F73).copy(alpha = 0.88f * emblemT),
                                Color(0xFF061B47).copy(alpha = 0.94f * emblemT),
                                Color(0xFF020C24).copy(alpha = 0.98f * emblemT)
                            ),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )

                    // Royal Blue & Green beveled gradient accent ring
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF2563EB),
                                Color(0xFF38BDF8),
                                Color(0xFF10B981),
                                Color(0xFF059669),
                                Color(0xFF1D4ED8)
                            ),
                            start = Offset(cx - r, cy - r),
                            end = Offset(cx + r, cy + r)
                        ),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 5.dp.toPx())
                    )

                    // Inner metallic gold/silver hairline bevel
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFDE68A).copy(alpha = 0.72f * emblemT),
                                Color(0xFFE2E8F0).copy(alpha = 0.55f * emblemT),
                                Color(0xFFF59E0B).copy(alpha = 0.65f * emblemT)
                            ),
                            start = Offset(cx - r, cy + r),
                            end = Offset(cx + r, cy - r)
                        ),
                        radius = r * 0.91f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.4.dp.toPx())
                    )

                    // Elegant Blue & Orange Gas Flame Effects behind & above the LPG Cylinder
                    if (flameT > 0.01f) {
                        drawBlueAndOrangeFlames(
                            cx = cx,
                            cy = cy,
                            radius = r,
                            reveal = flameT,
                            pulse = flamePulse
                        )
                    }

                    // Centered 3D LPG Cylinder Emblem
                    if (emblemT > 0.01f) {
                        drawLpgCylinderEmblem(
                            cx = cx,
                            cy = cy,
                            radius = r,
                            alpha = emblemT
                        )
                    }

                    // Subtle diagonal light highlight across the crest
                    if (sweepT > -0.25f && sweepT < 1.25f) {
                        val sCenter = (cx - r) + (2f * r * sweepT.coerceIn(0f, 1f))
                        drawCircle(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.18f),
                                    Color(0xFFFDE68A).copy(alpha = 0.20f),
                                    Color.Transparent
                                ),
                                start = Offset(sCenter - r * 0.35f, cy - r),
                                end = Offset(sCenter + r * 0.35f, cy + r)
                            ),
                            radius = r * 0.98f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                // Large 3D Metallic Silver & Gold "C&A" Lettering overlayed cleanly over the crest
                val silverBrush = remember(sweepT) { metallicSilverBrush(shineOffset = sweepT) }
                val goldBrush = remember(sweepT) { metallicGoldBrush(shineOffset = sweepT) }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(top = crestSize * 0.06f)
                ) {
                    // 3D depth extrusion shadow
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.graphicsLayer {
                            translationX = 3.2.dp.toPx()
                            translationY = 4.2.dp.toPx()
                        }
                    ) {
                        Text(
                            text = "C",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.82f)
                            )
                        )
                        Text(
                            text = "&",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = ampSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.82f)
                            )
                        )
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.82f)
                            )
                        )
                    }

                    // Metallic Silver C, Silver-Gold &, Gold A foreground
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.testTag("splash_welcome_headline")
                    ) {
                        Text(
                            text = "C",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                brush = silverBrush
                            )
                        )
                        Text(
                            text = "&",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = ampSizeSp,
                                brush = silverBrush
                            )
                        )
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                brush = goldBrush
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Royal Blue -> Gold -> Emerald Green gradient accent divider
            Box(
                modifier = Modifier
                    .width((crestSize * 0.56f))
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .graphicsLayer {
                        alpha = brandT
                        scaleX = 0.35f + (0.65f * brandT)
                    }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF2563EB),
                                Color(0xFFFBBF24),
                                Color(0xFF10B981)
                            )
                        )
                    )
            )

            Spacer(Modifier.height(12.dp))

            // Exact Brand Name: C&A GAS
            Text(
                text = "C&A GAS",
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = brandNameSizeSp,
                    letterSpacing = 5.sp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF8FAFC),
                            Color(0xFFE2E8F0),
                            Color(0xFFFDE68A),
                            Color(0xFFF59E0B),
                            Color(0xFFF1F5F9)
                        )
                    )
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .testTag("splash_company_headline")
                    .graphicsLayer {
                        alpha = brandT
                        translationY = 12.dp.toPx() * (1f - brandT)
                    }
            )
        }
    }
}

private fun DrawScope.drawBlueAndOrangeFlames(
    cx: Float,
    cy: Float,
    radius: Float,
    reveal: Float,
    pulse: Float
) {
    val sway = (sin(pulse * PI).toFloat() - 0.5f) * radius * 0.03f
    val heightScale = reveal * (0.95f + 0.08f * pulse)
    val baseY = cy - radius * 0.08f

    // Warm radiant ambient orange-blue flame glow behind cylinder top
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF97316).copy(alpha = 0.30f * reveal),
                Color(0xFF3B82F6).copy(alpha = 0.22f * reveal),
                Color.Transparent
            ),
            center = Offset(cx, cy - radius * 0.36f),
            radius = radius * 0.72f
        ),
        radius = radius * 0.72f,
        center = Offset(cx, cy - radius * 0.36f)
    )

    // Left Elegant Orange Flame Wing
    val orangeLeft = Path().apply {
        moveTo(cx - radius * 0.14f, baseY + radius * 0.22f)
        cubicTo(
            cx - radius * 0.62f, baseY - radius * 0.02f,
            cx - radius * 0.52f + sway, baseY - radius * 0.48f * heightScale,
            cx - radius * 0.16f + sway * 0.5f, baseY - radius * 0.68f * heightScale
        )
        cubicTo(
            cx - radius * 0.26f, baseY - radius * 0.35f * heightScale,
            cx - radius * 0.12f, baseY - radius * 0.18f,
            cx - radius * 0.02f, baseY + radius * 0.10f
        )
        close()
    }
    drawPath(
        path = orangeLeft,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFDE047).copy(alpha = 0.92f * reveal),
                Color(0xFFF97316).copy(alpha = 0.88f * reveal),
                Color(0xFFEA580C).copy(alpha = 0.45f * reveal)
            ),
            startY = baseY - radius * 0.70f,
            endY = baseY + radius * 0.24f
        )
    )

    // Right Elegant Orange Flame Accent
    val orangeRight = Path().apply {
        moveTo(cx + radius * 0.14f, baseY + radius * 0.20f)
        cubicTo(
            cx + radius * 0.58f, baseY - radius * 0.04f,
            cx + radius * 0.46f - sway, baseY - radius * 0.44f * heightScale,
            cx + radius * 0.18f - sway * 0.5f, baseY - radius * 0.62f * heightScale
        )
        cubicTo(
            cx + radius * 0.24f, baseY - radius * 0.32f * heightScale,
            cx + radius * 0.10f, baseY - radius * 0.16f,
            cx + radius * 0.02f, baseY + radius * 0.10f
        )
        close()
    }
    drawPath(
        path = orangeRight,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFBBF24).copy(alpha = 0.88f * reveal),
                Color(0xFFF97316).copy(alpha = 0.82f * reveal),
                Color(0xFFC2410C).copy(alpha = 0.40f * reveal)
            ),
            startY = baseY - radius * 0.64f,
            endY = baseY + radius * 0.22f
        )
    )

    // Central Crown Electric Blue Clean-Gas Flame
    val blueCrown = Path().apply {
        moveTo(cx - radius * 0.22f, baseY + radius * 0.05f)
        cubicTo(
            cx - radius * 0.36f, baseY - radius * 0.30f * heightScale,
            cx - radius * 0.14f + sway, baseY - radius * 0.60f * heightScale,
            cx + sway * 0.4f, baseY - radius * 0.76f * heightScale
        )
        cubicTo(
            cx + radius * 0.14f - sway, baseY - radius * 0.58f * heightScale,
            cx + radius * 0.36f, baseY - radius * 0.28f * heightScale,
            cx + radius * 0.22f, baseY + radius * 0.05f
        )
        close()
    }
    drawPath(
        path = blueCrown,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFE0F2FE).copy(alpha = 0.94f * reveal),
                Color(0xFF38BDF8).copy(alpha = 0.88f * reveal),
                Color(0xFF1D4ED8).copy(alpha = 0.56f * reveal)
            ),
            startY = baseY - radius * 0.78f,
            endY = baseY + radius * 0.08f
        )
    )
}

private fun DrawScope.drawLpgCylinderEmblem(
    cx: Float,
    cy: Float,
    radius: Float,
    alpha: Float
) {
    val cylW = radius * 0.50f
    val cylH = radius * 0.72f
    val topY = cy - cylH * 0.56f
    val bodyTop = topY + cylH * 0.22f
    val bodyBottom = topY + cylH * 0.88f
    val left = cx - cylW * 0.5f

    // Brass valve stem & handwheel
    val valveW = cylW * 0.20f
    val valveH = cylH * 0.08f
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFB45309), Color(0xFFFDE68A), Color(0xFF92400E))
        ),
        topLeft = Offset(cx - valveW * 0.5f, topY + cylH * 0.05f),
        size = Size(valveW, valveH),
        cornerRadius = CornerRadius(2.dp.toPx()),
        alpha = alpha
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFFB45309))
        ),
        topLeft = Offset(cx - cylW * 0.16f, topY),
        size = Size(cylW * 0.32f, cylH * 0.055f),
        cornerRadius = CornerRadius(3.dp.toPx()),
        alpha = alpha
    )

    // Protective steel collar / handle shroud
    val collarPath = Path().apply {
        moveTo(cx - cylW * 0.34f, bodyTop + cylH * 0.04f)
        lineTo(cx - cylW * 0.29f, topY + cylH * 0.09f)
        lineTo(cx + cylW * 0.29f, topY + cylH * 0.09f)
        lineTo(cx + cylW * 0.34f, bodyTop + cylH * 0.04f)
    }
    drawPath(
        path = collarPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF94A3B8).copy(alpha = 0.90f * alpha),
                Color(0xFFF8FAFC).copy(alpha = 0.95f * alpha),
                Color(0xFF475569).copy(alpha = 0.90f * alpha)
            )
        ),
        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 3D Cylindrical LPG Tank Body (Royal Blue -> Luminous Blue Specular -> Emerald Green Base Accent)
    val tankBody = Path().apply {
        moveTo(left, bodyTop + cylH * 0.12f)
        cubicTo(
            left, bodyTop,
            cx - cylW * 0.22f, bodyTop - cylH * 0.04f,
            cx, bodyTop - cylH * 0.04f
        )
        cubicTo(
            cx + cylW * 0.22f, bodyTop - cylH * 0.04f,
            left + cylW, bodyTop,
            left + cylW, bodyTop + cylH * 0.12f
        )
        lineTo(left + cylW, bodyBottom - cylH * 0.08f)
        cubicTo(
            left + cylW, bodyBottom,
            cx + cylW * 0.28f, bodyBottom + cylH * 0.04f,
            cx, bodyBottom + cylH * 0.04f
        )
        cubicTo(
            cx - cylW * 0.28f, bodyBottom + cylH * 0.04f,
            left, bodyBottom,
            left, bodyBottom - cylH * 0.08f
        )
        close()
    }

    drawPath(
        path = tankBody,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF0A2458).copy(alpha = 0.95f * alpha),
                Color(0xFF1D4ED8).copy(alpha = 0.95f * alpha),
                Color(0xFF60A5FA).copy(alpha = 0.92f * alpha),
                Color(0xFF0E7490).copy(alpha = 0.94f * alpha),
                Color(0xFF065F46).copy(alpha = 0.95f * alpha)
            ),
            startX = left,
            endX = left + cylW
        )
    )

    // Crisp metallic shoulder/weld band in Emerald Green & Royal Blue rim
    drawPath(
        path = tankBody,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF93C5FD).copy(alpha = 0.85f * alpha),
                Color(0xFF34D399).copy(alpha = 0.65f * alpha)
            )
        ),
        style = Stroke(width = 1.6.dp.toPx())
    )

    // Specular cylinder highlight streak
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.34f * alpha),
                Color.White.copy(alpha = 0.08f * alpha)
            )
        ),
        topLeft = Offset(cx - cylW * 0.22f, bodyTop + cylH * 0.08f),
        size = Size(cylW * 0.13f, cylH * 0.48f),
        cornerRadius = CornerRadius(6.dp.toPx())
    )

    // Bottom base foot ring
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF0F172A).copy(alpha = alpha),
                Color(0xFF10B981).copy(alpha = 0.82f * alpha),
                Color(0xFF0F172A).copy(alpha = alpha)
            )
        ),
        topLeft = Offset(cx - cylW * 0.36f, bodyBottom + cylH * 0.01f),
        size = Size(cylW * 0.72f, cylH * 0.07f),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
}

private fun metallicSilverBrush(shineOffset: Float): Brush {
    val baseStops = arrayOf(
        0.00f to Color(0xFF94A3B8),
        0.24f to Color(0xFFF8FAFC),
        0.50f to Color(0xFFCBD5E1),
        0.74f to Color(0xFFE2E8F0),
        1.00f to Color(0xFF64748B)
    )
    if (shineOffset <= -0.25f || shineOffset >= 1.25f) {
        return Brush.linearGradient(
            colorStops = baseStops,
            start = Offset(0f, 0f),
            end = Offset(180f, 220f)
        )
    }
    val s = shineOffset.coerceIn(0f, 1f)
    val c1 = (s - 0.16f).coerceIn(0f, 1f)
    val c2 = (s + 0.16f).coerceIn(0f, 1f)
    return Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF94A3B8),
            c1 to Color(0xFFCBD5E1),
            s to Color(0xFFFFFFFF),
            c2 to Color(0xFFE2E8F0),
            1.00f to Color(0xFF64748B)
        ),
        start = Offset(0f, 0f),
        end = Offset(220f, 240f)
    )
}

private fun metallicGoldBrush(shineOffset: Float): Brush {
    val baseStops = arrayOf(
        0.00f to Color(0xFFB45309),
        0.22f to Color(0xFFFDE68A),
        0.48f to Color(0xFFF59E0B),
        0.74f to Color(0xFFFCD34D),
        1.00f to Color(0xFF92400E)
    )
    if (shineOffset <= -0.25f || shineOffset >= 1.25f) {
        return Brush.linearGradient(
            colorStops = baseStops,
            start = Offset(0f, 0f),
            end = Offset(180f, 220f)
        )
    }
    val s = shineOffset.coerceIn(0f, 1f)
    val c1 = (s - 0.16f).coerceIn(0f, 1f)
    val c2 = (s + 0.16f).coerceIn(0f, 1f)
    return Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFFB45309),
            c1 to Color(0xFFF59E0B),
            s to Color(0xFFFFFBEB),
            c2 to Color(0xFFFDE68A),
            1.00f to Color(0xFF92400E)
        ),
        start = Offset(0f, 0f),
        end = Offset(220f, 240f)
    )
}
