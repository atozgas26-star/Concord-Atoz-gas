package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
import kotlin.math.sin

const val STARTUP_LAUNCH_DURATION_SECONDS = 3.2f

/**
 * C&A GAS Simple, Modern Opening Logo Screen (~3.2s):
 * - Existing agreed C&A GAS 3D logo design (LPG cylinder emblem, flames, silver/gold C&A).
 * - Smooth Zoom-In animation with subtle radial light glow around the logo.
 * - Clean "C&A GAS" title below the logo.
 * - Sleek smooth loading animation bar.
 * - Smooth fade transition directly into the existing Login Screen.
 *
 * Performance note:
 * - Animated states are read ONLY inside graphicsLayer / Canvas draw lambdas (never in composition),
 *   preventing per-frame full-tree recompositions during WindowManager SurfaceSyncGroup sync.
 * - Static medallion & LPG cylinder paths/brushes are cached via drawWithCache and flame paths are
 *   reused via rewind() so initial and subsequent frames stay well under 16ms.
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

    val logoZoom = remember { Animatable(if (lightweightMode) 1f else 0.70f) }
    val logoAlpha = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val brandAlpha = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val loadingProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val exitAlpha = remember { Animatable(1f) }

    // Keep as State<Float> (no `by` delegation in composition scope) so reading .value inside
    // Canvas/graphicsLayer never recomposes StartupSplashOverlay on animation ticks.
    val glowPulseState: State<Float>
    val shimmerSlideState: State<Float>
    if (lightweightMode) {
        glowPulseState = remember { mutableFloatStateOf(0.5f) }
        shimmerSlideState = remember { mutableFloatStateOf(0.5f) }
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "splash_subtle_glow")
        glowPulseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow_breath"
        )
        shimmerSlideState = infiniteTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "loading_shimmer"
        )
    }

    LaunchedEffect(lightweightMode) {
        withFrameNanos { }
        withFrameNanos { }

        if (lightweightMode) {
            // Let the initial splash frame commit cleanly to SurfaceSyncGroup before mounting behind it
            delay(220)
            onPrepareNextScreen()
            delay(280)
            isExiting = true
            exitAlpha.animateTo(0f, tween(durationMillis = 160, easing = FastOutSlowInEasing))
            onSplashFinished()
            return@LaunchedEffect
        }

        if (soundEnabled) {
            runCatching { SoundEffectsManager.playStartupChime(enabled = true, style = startupSoundStyle) }
        }

        // Prepare Login Screen silently behind the splash after initial frames & sync settle cleanly
        launch {
            delay(1100)
            onPrepareNextScreen()
        }

        // Smooth Zoom-In + fade reveal of the agreed 3D logo
        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 750, easing = FastOutSlowInEasing))
        }
        launch {
            logoZoom.animateTo(1f, tween(durationMillis = 1050, easing = FastOutSlowInEasing))
        }

        // Reveal "C&A GAS" label & sleek loading animation smoothly
        launch {
            delay(420)
            brandAlpha.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        }
        launch {
            delay(500)
            loadingProgress.animateTo(1f, tween(durationMillis = 2150, easing = FastOutSlowInEasing))
        }

        // Hold cleanly for ~2.75s then smoothly fade into Login Screen (~3.2s total)
        delay(2750)

        if (!isExiting) {
            isExiting = true
            SoundEffectsManager.stopStartupSound()
            exitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
            onSplashFinished()
        }
    }

    val glowStrength = remember(themePreset) {
        if (themePreset == ThemePreset.MIDNIGHT_DARK) 0.24f else 0.30f
    }
    val bgGradientBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF041432),
                Color(0xFF082661),
                Color(0xFF052B44)
            )
        )
    }
    val silverBrush = remember { metallicSilverBrush() }
    val goldBrush = remember { metallicGoldBrush() }
    val brandTextBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFF8FAFC),
                Color(0xFFE2E8F0),
                Color(0xFFFDE68A),
                Color(0xFFF59E0B),
                Color(0xFFF1F5F9)
            )
        )
    }
    val flamePaths = remember { SplashFlamePaths() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(Color(0xFF041432))
            .testTag("startup_splash_overlay")
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val crestSize: Dp = (minDim * 0.66f).coerceIn(220.dp, 320.dp)
        val letterSizeSp = (minDim.value * 0.195f).coerceIn(60f, 92f).sp
        val ampSizeSp = (minDim.value * 0.105f).coerceIn(32f, 48f).sp
        val brandNameSizeSp = (minDim.value * 0.068f).coerceIn(22f, 32f).sp
        val loadingWidth: Dp = (crestSize * 0.68f).coerceIn(156.dp, 224.dp)

        // Clean modern deep Royal Blue -> Emerald gradient background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradientBrush)
        )

        // Subtle radial light glow around the centered logo (cached shader brush, zero per-frame allocations)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    if (size.width <= 0f || size.height <= 0f) {
                        return@drawWithCache onDrawBehind { }
                    }
                    val center = Offset(size.width * 0.5f, size.height * 0.45f)
                    val baseGlowRadius = (size.minDimension * 0.50f).coerceAtLeast(1f)
                    val bgHaloBrush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3B82F6).copy(alpha = glowStrength),
                            Color(0xFF10B981).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = baseGlowRadius
                    )
                    onDrawBehind {
                        val lAlpha = logoAlpha.value.coerceIn(0f, 1f)
                        if (lAlpha <= 0.001f) return@onDrawBehind
                        val glowPulse = glowPulseState.value
                        val pulseAlpha = (lAlpha * (0.85f + 0.15f * glowPulse)).coerceIn(0f, 1f)
                        drawCircle(
                            brush = bgHaloBrush,
                            radius = baseGlowRadius,
                            center = center,
                            alpha = pulseAlpha
                        )
                    }
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Agreed C&A GAS 3D Logo with smooth Zoom-In animation and subtle glow halo
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(crestSize)
                    .testTag("animated_logo_emblem")
                    .graphicsLayer {
                        val lAlpha = logoAlpha.value.coerceIn(0f, 1f)
                        val lScale = logoZoom.value
                        alpha = lAlpha
                        scaleX = lScale
                        scaleY = lScale
                    }
            ) {
                // Static medallion base, metallic ring, bevel, and LPG cylinder cached once per size,
                // while animated rim halo + flames draw cleanly with reused Path instances.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            if (w <= 0f || h <= 0f) {
                                return@drawWithCache onDrawBehind { }
                            }
                            val cx = w * 0.5f
                            val cy = h * 0.5f
                            val r = (size.minDimension * 0.45f).coerceAtLeast(1f)

                            val medallionBaseBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0D2F73),
                                    Color(0xFF061B47),
                                    Color(0xFF020C24)
                                ),
                                center = Offset(cx, cy),
                                radius = r
                            )
                            val outerRingBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF2563EB),
                                    Color(0xFF38BDF8),
                                    Color(0xFF10B981),
                                    Color(0xFF059669),
                                    Color(0xFF1D4ED8)
                                ),
                                start = Offset(cx - r, cy - r),
                                end = Offset(cx + r, cy + r)
                            )
                            val outerRingStroke = Stroke(width = 4.5.dp.toPx())
                            val innerBevelBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFDE68A).copy(alpha = 0.72f),
                                    Color(0xFFE2E8F0).copy(alpha = 0.55f),
                                    Color(0xFFF59E0B).copy(alpha = 0.65f)
                                ),
                                start = Offset(cx - r, cy + r),
                                end = Offset(cx + r, cy - r)
                            )
                            val innerBevelStroke = Stroke(width = 1.4.dp.toPx())

                            // Cached LPG cylinder geometry & static brushes
                            val cylW = r * 0.50f
                            val cylH = r * 0.72f
                            val topY = cy - cylH * 0.56f
                            val bodyTop = topY + cylH * 0.22f
                            val bodyBottom = topY + cylH * 0.88f
                            val left = cx - cylW * 0.5f
                            val valveW = cylW * 0.20f
                            val valveH = cylH * 0.08f

                            val valveBrush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFFB45309), Color(0xFFFDE68A), Color(0xFF92400E))
                            )
                            val valveCapBrush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFFD97706), Color(0xFFFFFBEB), Color(0xFFB45309))
                            )
                            val collarPath = Path().apply {
                                moveTo(cx - cylW * 0.34f, bodyTop + cylH * 0.04f)
                                lineTo(cx - cylW * 0.29f, topY + cylH * 0.09f)
                                lineTo(cx + cylW * 0.29f, topY + cylH * 0.09f)
                                lineTo(cx + cylW * 0.34f, bodyTop + cylH * 0.04f)
                            }
                            val collarBrush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF94A3B8).copy(alpha = 0.90f),
                                    Color(0xFFF8FAFC).copy(alpha = 0.95f),
                                    Color(0xFF475569).copy(alpha = 0.90f)
                                )
                            )
                            val collarStroke = Stroke(
                                width = 3.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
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
                            val tankFillBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF0A2458).copy(alpha = 0.95f),
                                    Color(0xFF1D4ED8).copy(alpha = 0.95f),
                                    Color(0xFF60A5FA).copy(alpha = 0.92f),
                                    Color(0xFF0E7490).copy(alpha = 0.94f),
                                    Color(0xFF065F46).copy(alpha = 0.95f)
                                ),
                                startX = left,
                                endX = left + cylW
                            )
                            val tankStrokeBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF93C5FD).copy(alpha = 0.85f),
                                    Color(0xFF34D399).copy(alpha = 0.65f)
                                )
                            )
                            val tankStroke = Stroke(width = 1.6.dp.toPx())
                            val specularBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.White.copy(alpha = 0.08f)
                                )
                            )
                            val footBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF0F172A),
                                    Color(0xFF10B981).copy(alpha = 0.82f),
                                    Color(0xFF0F172A)
                                )
                            )
                            val valveCorner = CornerRadius(2.dp.toPx())
                            val capCorner = CornerRadius(3.dp.toPx())
                            val specCorner = CornerRadius(6.dp.toPx())
                            val footCorner = CornerRadius(4.dp.toPx())

                            val rimHaloBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF60A5FA).copy(alpha = 0.28f),
                                    Color(0xFF34D399).copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy),
                                radius = (r * 1.18f).coerceAtLeast(1f)
                            )
                            val flameBaseY = cy - r * 0.08f
                            val flameGlowRadius = (r * 0.68f).coerceAtLeast(1f)
                            val flameGlowBrush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFF97316).copy(alpha = 0.24f),
                                    Color(0xFF3B82F6).copy(alpha = 0.18f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy - r * 0.36f),
                                radius = flameGlowRadius
                            )
                            val orangeLeftBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFDE047).copy(alpha = 0.90f),
                                    Color(0xFFF97316).copy(alpha = 0.85f),
                                    Color(0xFFEA580C).copy(alpha = 0.42f)
                                ),
                                startY = flameBaseY - r * 0.68f,
                                endY = flameBaseY + r * 0.24f
                            )
                            val orangeRightBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFBBF24).copy(alpha = 0.86f),
                                    Color(0xFFF97316).copy(alpha = 0.80f),
                                    Color(0xFFC2410C).copy(alpha = 0.38f)
                                ),
                                startY = flameBaseY - r * 0.62f,
                                endY = flameBaseY + r * 0.22f
                            )
                            val blueCrownBrush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFE0F2FE).copy(alpha = 0.92f),
                                    Color(0xFF38BDF8).copy(alpha = 0.86f),
                                    Color(0xFF1D4ED8).copy(alpha = 0.54f)
                                ),
                                startY = flameBaseY - r * 0.76f,
                                endY = flameBaseY + r * 0.08f
                            )

                            onDrawBehind {
                                val lAlpha = logoAlpha.value.coerceIn(0f, 1f)
                                if (lAlpha <= 0.001f) return@onDrawBehind
                                val glowPulse = glowPulseState.value

                                // Soft rim halo around the logo crest (cached shader, alpha-modulated)
                                drawCircle(
                                    brush = rimHaloBrush,
                                    radius = r * 1.18f,
                                    center = Offset(cx, cy),
                                    alpha = ((0.72f + 0.28f * glowPulse) * lAlpha).coerceIn(0f, 1f)
                                )

                                // Medallion base + rings
                                drawCircle(brush = medallionBaseBrush, radius = r, center = Offset(cx, cy))
                                drawCircle(brush = outerRingBrush, radius = r, center = Offset(cx, cy), style = outerRingStroke)
                                drawCircle(brush = innerBevelBrush, radius = r * 0.91f, center = Offset(cx, cy), style = innerBevelStroke)

                                // Animated blue & orange flames (reuses pre-allocated Paths & cached Brushes)
                                drawBlueAndOrangeFlames(
                                    cx = cx,
                                    cy = cy,
                                    radius = r,
                                    reveal = lAlpha,
                                    pulse = glowPulse,
                                    paths = flamePaths,
                                    flameGlowBrush = flameGlowBrush,
                                    orangeLeftBrush = orangeLeftBrush,
                                    orangeRightBrush = orangeRightBrush,
                                    blueCrownBrush = blueCrownBrush
                                )

                                // Cached LPG cylinder emblem (inherits parent graphicsLayer alpha smoothly)
                                drawRoundRect(
                                    brush = valveBrush,
                                    topLeft = Offset(cx - valveW * 0.5f, topY + cylH * 0.05f),
                                    size = Size(valveW, valveH),
                                    cornerRadius = valveCorner
                                )
                                drawRoundRect(
                                    brush = valveCapBrush,
                                    topLeft = Offset(cx - cylW * 0.16f, topY),
                                    size = Size(cylW * 0.32f, cylH * 0.055f),
                                    cornerRadius = capCorner
                                )
                                drawPath(path = collarPath, brush = collarBrush, style = collarStroke)
                                drawPath(path = tankBody, brush = tankFillBrush)
                                drawPath(path = tankBody, brush = tankStrokeBrush, style = tankStroke)
                                drawRoundRect(
                                    brush = specularBrush,
                                    topLeft = Offset(cx - cylW * 0.22f, bodyTop + cylH * 0.08f),
                                    size = Size(cylW * 0.13f, cylH * 0.48f),
                                    cornerRadius = specCorner
                                )
                                drawRoundRect(
                                    brush = footBrush,
                                    topLeft = Offset(cx - cylW * 0.36f, bodyBottom + cylH * 0.01f),
                                    size = Size(cylW * 0.72f, cylH * 0.07f),
                                    cornerRadius = footCorner
                                )
                            }
                        }
                )

                // Metallic Silver & Gold "C&A" 3D lettering
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(top = crestSize * 0.06f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.graphicsLayer {
                            translationX = 3.dp.toPx()
                            translationY = 4.dp.toPx()
                        }
                    ) {
                        Text(
                            text = "C",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.80f)
                            )
                        )
                        Text(
                            text = "&",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = ampSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.80f)
                            )
                        )
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                color = Color(0xFF010817).copy(alpha = 0.80f)
                            )
                        )
                    }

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

            Spacer(Modifier.height(22.dp))

            // Brand Name below the logo: C&A GAS
            Text(
                text = "C&A GAS",
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = brandNameSizeSp,
                    letterSpacing = 5.sp,
                    brush = brandTextBrush
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .testTag("splash_company_headline")
                    .graphicsLayer {
                        val bAlpha = brandAlpha.value.coerceIn(0f, 1f)
                        alpha = bAlpha
                        translationY = 10.dp.toPx() * (1f - bAlpha)
                    }
            )

            Spacer(Modifier.height(22.dp))

            // Clean, smooth loading animation bar
            Box(
                modifier = Modifier
                    .width(loadingWidth)
                    .height(4.dp)
                    .clip(CircleShape)
                    .graphicsLayer { alpha = brandAlpha.value.coerceIn(0f, 1f) }
                    .background(Color.White.copy(alpha = 0.16f))
                    .testTag("splash_loading_indicator")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            if (size.width <= 0f || size.height <= 0f) {
                                return@drawWithCache onDrawBehind { }
                            }
                            val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                            val barBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF3B82F6),
                                    Color(0xFFFBBF24),
                                    Color(0xFF10B981)
                                ),
                                startX = 0f,
                                endX = size.width.coerceAtLeast(1f)
                            )
                            val highlightWidth = (size.width * 0.22f).coerceAtLeast(8f)
                            onDrawBehind {
                                if (brandAlpha.value <= 0.001f) return@onDrawBehind
                                val progress = loadingProgress.value.coerceIn(0f, 1f)
                                val fillW = (size.width * progress.coerceAtLeast(0.18f)).coerceAtMost(size.width)
                                if (fillW > 0f) {
                                    drawRoundRect(
                                        brush = barBrush,
                                        size = Size(fillW, size.height),
                                        cornerRadius = corner
                                    )
                                    val shimmerX = (size.width * shimmerSlideState.value) - (highlightWidth * 0.5f)
                                    val clippedLeft = shimmerX.coerceIn(0f, fillW)
                                    val clippedRight = (shimmerX + highlightWidth).coerceIn(0f, fillW)
                                    val clippedW = clippedRight - clippedLeft
                                    if (clippedW > 1f) {
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = 0.42f),
                                            topLeft = Offset(clippedLeft, 0f),
                                            size = Size(clippedW, size.height),
                                            cornerRadius = corner
                                        )
                                    }
                                }
                            }
                        }
                )
            }
        }
    }
}

private class SplashFlamePaths {
    val orangeLeft = Path()
    val orangeRight = Path()
    val blueCrown = Path()
}

private fun DrawScope.drawBlueAndOrangeFlames(
    cx: Float,
    cy: Float,
    radius: Float,
    reveal: Float,
    pulse: Float,
    paths: SplashFlamePaths,
    flameGlowBrush: Brush,
    orangeLeftBrush: Brush,
    orangeRightBrush: Brush,
    blueCrownBrush: Brush
) {
    if (radius <= 0f || reveal <= 0.001f) return
    val sway = (sin(pulse * PI).toFloat() - 0.5f) * radius * 0.024f
    val heightScale = reveal * (0.96f + 0.05f * pulse)
    val baseY = cy - radius * 0.08f
    val flameGlowRadius = (radius * 0.68f).coerceAtLeast(1f)
    val clampedReveal = reveal.coerceIn(0f, 1f)

    drawCircle(
        brush = flameGlowBrush,
        radius = flameGlowRadius,
        center = Offset(cx, cy - radius * 0.36f),
        alpha = clampedReveal
    )

    val orangeLeft = paths.orangeLeft.apply {
        rewind()
        moveTo(cx - radius * 0.14f, baseY + radius * 0.22f)
        cubicTo(
            cx - radius * 0.60f, baseY - radius * 0.02f,
            cx - radius * 0.50f + sway, baseY - radius * 0.46f * heightScale,
            cx - radius * 0.16f + sway * 0.5f, baseY - radius * 0.66f * heightScale
        )
        cubicTo(
            cx - radius * 0.26f, baseY - radius * 0.34f * heightScale,
            cx - radius * 0.12f, baseY - radius * 0.18f,
            cx - radius * 0.02f, baseY + radius * 0.10f
        )
        close()
    }
    drawPath(
        path = orangeLeft,
        brush = orangeLeftBrush,
        alpha = clampedReveal
    )

    val orangeRight = paths.orangeRight.apply {
        rewind()
        moveTo(cx + radius * 0.14f, baseY + radius * 0.20f)
        cubicTo(
            cx + radius * 0.56f, baseY - radius * 0.04f,
            cx + radius * 0.44f - sway, baseY - radius * 0.42f * heightScale,
            cx + radius * 0.18f - sway * 0.5f, baseY - radius * 0.60f * heightScale
        )
        cubicTo(
            cx + radius * 0.24f, baseY - radius * 0.30f * heightScale,
            cx + radius * 0.10f, baseY - radius * 0.16f,
            cx + radius * 0.02f, baseY + radius * 0.10f
        )
        close()
    }
    drawPath(
        path = orangeRight,
        brush = orangeRightBrush,
        alpha = clampedReveal
    )

    val blueCrown = paths.blueCrown.apply {
        rewind()
        moveTo(cx - radius * 0.22f, baseY + radius * 0.05f)
        cubicTo(
            cx - radius * 0.35f, baseY - radius * 0.28f * heightScale,
            cx - radius * 0.14f + sway, baseY - radius * 0.58f * heightScale,
            cx + sway * 0.4f, baseY - radius * 0.74f * heightScale
        )
        cubicTo(
            cx + radius * 0.14f - sway, baseY - radius * 0.56f * heightScale,
            cx + radius * 0.35f, baseY - radius * 0.26f * heightScale,
            cx + radius * 0.22f, baseY + radius * 0.05f
        )
        close()
    }
    drawPath(
        path = blueCrown,
        brush = blueCrownBrush,
        alpha = clampedReveal
    )
}

private fun metallicSilverBrush(): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.00f to Color(0xFF94A3B8),
        0.24f to Color(0xFFF8FAFC),
        0.50f to Color(0xFFCBD5E1),
        0.74f to Color(0xFFE2E8F0),
        1.00f to Color(0xFF64748B)
    ),
    start = Offset(0f, 0f),
    end = Offset(180f, 220f)
)

private fun metallicGoldBrush(): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0.00f to Color(0xFFB45309),
        0.22f to Color(0xFFFDE68A),
        0.48f to Color(0xFFF59E0B),
        0.74f to Color(0xFFFCD34D),
        1.00f to Color(0xFF92400E)
    ),
    start = Offset(0f, 0f),
    end = Offset(180f, 220f)
)
