package com.example.ui.components

import android.graphics.BitmapFactory
import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundEffectsManager
import com.example.audio.StartupSoundStyle
import com.example.data.model.ThemePreset
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

const val STARTUP_LAUNCH_DURATION_SECONDS = 4.0f

private object OpeningBackdropBitmapCache {
    @Volatile
    var cached: ImageBitmap? = null
}

@Composable
private fun rememberOpeningBackdropBitmap(): ImageBitmap? {
    val existing = OpeningBackdropBitmapCache.cached
    if (existing != null) return existing
    val context = LocalContext.current
    val loaded by produceState<ImageBitmap?>(initialValue = OpeningBackdropBitmapCache.cached, context) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                OpeningBackdropBitmapCache.cached ?: runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeResource(
                        context.resources,
                        R.drawable.img_ca_gas_opening_backdrop,
                        opts
                    )?.asImageBitmap()?.also { OpeningBackdropBitmapCache.cached = it }
                }.getOrNull()
            }
        }
    }
    return loaded
}

/**
 * C&A GAS Approved Brand Opening Screen (~4.0s at 60 FPS):
 * 1. Full-screen deep blue gradient background.
 * 2. Slow glowing blue light bloom illuminating the Burj Khalifa skyline, modern industrial gas
 *    warehouse, and small Oxygen / Acetylene / Argon / Nitrogen cylinders.
 * 3. Smooth flowing Red & Blue light ribbons animating around the emblem.
 * 4. Large metallic Silver C and Gold A revealed with a 3D zoom animation.
 * 5. Realistic metallic shine sweeping across Silver C and Gold A.
 * 6. Small elegant "Gas" lettering revealed underneath.
 * 7. Smooth golden light sweep across the composition.
 * 8. Subtle cinematic flash (no excessive flashing).
 * 9. Smooth dissolve transition into the existing C&A GAS workspace.
 */
@Composable
fun StartupSplashOverlay(
    themePreset: ThemePreset,
    soundEnabled: Boolean = false,
    startupSoundStyle: StartupSoundStyle = StartupSoundStyle.ROYAL_FANFARE,
    onSplashFinished: () -> Unit
) {
    val context = LocalContext.current
    val lightweightMode = remember(context) { isLightweightMotionMode(context) }
    val scope = rememberCoroutineScope()
    var isExiting by remember { mutableStateOf(false) }
    var isMuted by remember(soundEnabled) { mutableStateOf(!soundEnabled) }

    val blueGlowProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val ribbonProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val caZoomProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val metallicShineProgress = remember { Animatable(if (lightweightMode) 0f else -0.35f) }
    val gasTextProgress = remember { Animatable(if (lightweightMode) 1f else 0f) }
    val goldenSweepProgress = remember { Animatable(if (lightweightMode) 0f else -0.35f) }
    val cinematicFlashProgress = remember { Animatable(0f) }
    val launchProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val backdropBitmap = rememberOpeningBackdropBitmap()

    fun triggerSmoothExit(immediate: Boolean = false) {
        if (isExiting) return
        isExiting = true
        SoundEffectsManager.stopStartupSound()
        if (immediate) {
            onSplashFinished()
            return
        }
        scope.launch {
            exitAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = if (lightweightMode) 120 else 350,
                    easing = FastOutSlowInEasing
                )
            )
            onSplashFinished()
        }
    }

    LaunchedEffect(lightweightMode) {
        withFrameNanos { }

        if (lightweightMode) {
            launchProgress.animateTo(1f, tween(durationMillis = 600, easing = LinearEasing))
            triggerSmoothExit()
            return@LaunchedEffect
        }

        if (!isMuted) {
            runCatching { SoundEffectsManager.playStartupChime(enabled = true, style = startupSoundStyle) }
        }

        // Master ~3.65s choreography + 0.35s fade exit = ~4.0s total
        launch {
            launchProgress.animateTo(1f, tween(durationMillis = 3650, easing = LinearEasing))
        }

        // Step 1-2: Deep blue gradient -> glowing blue light reveals Burj Khalifa & gas warehouse
        launch {
            blueGlowProgress.animateTo(1f, tween(durationMillis = 950, easing = FastOutSlowInEasing))
        }

        // Step 3: Smooth flowing Red and Blue light ribbons around the logo
        delay(320)
        launch {
            ribbonProgress.animateTo(1f, tween(durationMillis = 1280, easing = FastOutSlowInEasing))
        }

        // Step 4: Reveal large metallic Silver C and Gold A with 3D zoom animation
        delay(480)
        launch {
            caZoomProgress.animateTo(1f, tween(durationMillis = 1000, easing = FastOutSlowInEasing))
        }

        // Step 5: Realistic metallic shine across Silver C and Gold A
        delay(820)
        launch {
            metallicShineProgress.animateTo(1.35f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
        }

        // Step 6: Reveal small "Gas" lettering underneath
        delay(320)
        launch {
            gasTextProgress.animateTo(1f, tween(durationMillis = 560, easing = FastOutSlowInEasing))
        }

        // Step 7: Smooth golden light sweep
        delay(460)
        launch {
            goldenSweepProgress.animateTo(1.35f, tween(durationMillis = 780, easing = FastOutSlowInEasing))
        }

        // Step 8: Subtle cinematic flash (no excessive flashing)
        delay(680)
        cinematicFlashProgress.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))

        delay(120)
        // Step 9: Smooth transition into C&A GAS workspace
        triggerSmoothExit()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(Color(0xFF031A44))
            .testTag("startup_splash_overlay")
    ) {
        val minDim = minOf(maxWidth, maxHeight)
        val emblemBoxSize: Dp = (minDim * 0.66f).coerceIn(220.dp, 340.dp)
        val letterSizeSp = (minDim.value * 0.21f).coerceIn(66f, 104f).sp
        val ampSizeSp = (minDim.value * 0.11f).coerceIn(36f, 54f).sp
        val gasTextSizeSp = (minDim.value * 0.068f).coerceIn(22f, 34f).sp

        val blueGlow = blueGlowProgress.value
        val backdropAlpha = (blueGlow * 0.96f).coerceIn(0f, 1f)

        // Step 1: Full-screen deep blue gradient background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF031A44),
                            Color(0xFF052B6E),
                            Color(0xFF03183D)
                        )
                    )
                )
        )

        // Burj Khalifa skyline, modern industrial gas warehouse & small industrial gas cylinders
        if (backdropBitmap != null && backdropAlpha > 0.01f) {
            Image(
                bitmap = backdropBitmap,
                contentDescription = "C&A Gas Dubai Warehouse and Industrial Cylinders",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = backdropAlpha
                        scaleX = 1.04f - (0.04f * blueGlow)
                        scaleY = 1.04f - (0.04f * blueGlow)
                    }
            )
        }

        // Steps 2, 3, 7, 8: Glowing blue backlight, flowing Red & Blue ribbons, golden sweep & subtle flash
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val logoCenter = Offset(w * 0.5f, h * 0.39f)
            val heroRadius = size.minDimension * 0.44f

            // Step 2: Glowing blue atmospheric light from the background
            if (blueGlow > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3B82F6).copy(alpha = 0.44f * blueGlow),
                            Color(0xFF1D4ED8).copy(alpha = 0.24f * blueGlow),
                            Color(0xFF0B3B8C).copy(alpha = 0.10f * blueGlow),
                            Color.Transparent
                        ),
                        center = logoCenter,
                        radius = heroRadius * 1.45f
                    ),
                    radius = heroRadius * 1.45f,
                    center = logoCenter
                )
            }

            // Step 3: Smooth flowing Red and Blue light ribbons around the logo
            val ribbonT = ribbonProgress.value.coerceIn(0f, 1f)
            if (ribbonT > 0.01f) {
                val rW = emblemBoxSize.toPx() * 0.54f
                val rH = emblemBoxSize.toPx() * 0.38f

                val redFullPath = Path().apply {
                    moveTo(logoCenter.x - rW * 1.06f, logoCenter.y + rH * 0.65f)
                    cubicTo(
                        logoCenter.x - rW * 1.24f, logoCenter.y - rH * 0.62f,
                        logoCenter.x - rW * 0.12f, logoCenter.y - rH * 1.18f,
                        logoCenter.x + rW * 0.88f, logoCenter.y - rH * 0.72f
                    )
                    cubicTo(
                        logoCenter.x + rW * 1.30f, logoCenter.y - rH * 0.48f,
                        logoCenter.x + rW * 1.10f, logoCenter.y + rH * 0.58f,
                        logoCenter.x - rW * 0.35f, logoCenter.y + rH * 0.96f
                    )
                }

                val blueFullPath = Path().apply {
                    moveTo(logoCenter.x + rW * 1.06f, logoCenter.y - rH * 0.52f)
                    cubicTo(
                        logoCenter.x + rW * 1.22f, logoCenter.y + rH * 0.76f,
                        logoCenter.x + rW * 0.08f, logoCenter.y + rH * 1.24f,
                        logoCenter.x - rW * 0.90f, logoCenter.y + rH * 0.68f
                    )
                    cubicTo(
                        logoCenter.x - rW * 1.28f, logoCenter.y + rH * 0.42f,
                        logoCenter.x - rW * 1.02f, logoCenter.y - rH * 0.68f,
                        logoCenter.x + rW * 0.42f, logoCenter.y - rH * 0.98f
                    )
                }

                val redSegment = extractPathSegment(redFullPath, ribbonT)
                val blueSegment = extractPathSegment(blueFullPath, ribbonT)

                drawPath(
                    path = redSegment,
                    color = Color(0xFFEF4444).copy(alpha = 0.28f * ribbonT),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = blueSegment,
                    color = Color(0xFF3B82F6).copy(alpha = 0.30f * ribbonT),
                    style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                drawPath(
                    path = redSegment,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF991B1B), Color(0xFFDC2626), Color(0xFFFCA5A5), Color(0xFFB91C1C)),
                        start = Offset(logoCenter.x - rW, logoCenter.y - rH),
                        end = Offset(logoCenter.x + rW, logoCenter.y + rH)
                    ),
                    style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = blueSegment,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF93C5FD), Color(0xFF1D4ED8)),
                        start = Offset(logoCenter.x + rW, logoCenter.y - rH),
                        end = Offset(logoCenter.x - rW, logoCenter.y + rH)
                    ),
                    style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                drawPath(
                    path = redSegment,
                    color = Color(0xFFFECACA).copy(alpha = 0.65f * ribbonT),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = blueSegment,
                    color = Color(0xFFDBEAFE).copy(alpha = 0.70f * ribbonT),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Step 7: Smooth golden light sweep
            val goldSweep = goldenSweepProgress.value
            if (goldSweep > -0.3f && goldSweep < 1.3f) {
                val sweepCenterX = w * goldSweep
                val bandHalfW = w * 0.24f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFF59E0B).copy(alpha = 0.14f),
                            Color(0xFFFDE68A).copy(alpha = 0.24f),
                            Color(0xFFF59E0B).copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(sweepCenterX - bandHalfW, h * 0.15f),
                        end = Offset(sweepCenterX + bandHalfW, h * 0.72f)
                    )
                )
            }

            // Step 8: Subtle cinematic flash (brief, tasteful, zero harsh strobing)
            val flashT = cinematicFlashProgress.value
            if (flashT > 0.01f && flashT < 0.99f) {
                val flashAlpha = (sin(flashT * PI).toFloat() * 0.26f).coerceIn(0f, 0.26f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFFBEB).copy(alpha = flashAlpha),
                            Color(0xFFFCD34D).copy(alpha = flashAlpha * 0.55f),
                            Color(0xFF60A5FA).copy(alpha = flashAlpha * 0.25f),
                            Color.Transparent
                        ),
                        center = logoCenter,
                        radius = size.maxDimension * 0.62f
                    ),
                    radius = size.maxDimension * 0.62f,
                    center = logoCenter
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0A2458).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f))
                ) {
                    IconButton(
                        onClick = {
                            isMuted = !isMuted
                            if (isMuted) {
                                SoundEffectsManager.stopStartupSound()
                            } else {
                                runCatching {
                                    SoundEffectsManager.playStartupChime(
                                        enabled = true,
                                        style = startupSoundStyle
                                    )
                                }
                            }
                        },
                        modifier = Modifier.testTag("splash_sound_mute_toggle")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute opening sound" else "Mute opening sound",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = { triggerSmoothExit(immediate = true) },
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(listOf(Color(0xFF93C5FD), Color(0xFFFBBF24)))
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF0A2458).copy(alpha = 0.78f),
                        contentColor = ArcticWhite
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.testTag("splash_skip_button")
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Skip Animation",
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Centerpiece: Large Metallic Silver C & Gold A (3D Zoom + Metallic Shine) + Small "Gas" Underneath
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(bottom = minDim * 0.14f)
            ) {
                val zoomT = caZoomProgress.value.coerceIn(0f, 1f)
                val shineT = metallicShineProgress.value
                val gasT = gasTextProgress.value.coerceIn(0f, 1f)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = emblemBoxSize, height = emblemBoxSize * 0.68f)
                        .testTag("animated_logo_emblem")
                        .graphicsLayer {
                            alpha = (zoomT * 1.4f).coerceIn(0f, 1f)
                            val scale = 0.34f + (0.66f * zoomT)
                            scaleX = scale
                            scaleY = scale
                            rotationY = -20f * (1f - zoomT)
                            rotationX = 12f * (1f - zoomT)
                            cameraDistance = 18f * density
                        }
                ) {
                    // 3D depth shadow extrusion behind C&A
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
                                color = Color(0xFF010A1E).copy(alpha = 0.72f)
                            )
                        )
                        Text(
                            text = "&",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = ampSizeSp,
                                color = Color(0xFF010A1E).copy(alpha = 0.72f)
                            )
                        )
                        Text(
                            text = "A",
                            style = TextStyle(
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = letterSizeSp,
                                color = Color(0xFF010A1E).copy(alpha = 0.72f)
                            )
                        )
                    }

                    val silverBrush = remember(shineT) { metallicSilverBrush(shineOffset = shineT) }
                    val goldBrush = remember(shineT) { metallicGoldBrush(shineOffset = shineT) }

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

                // Step 6: Small elegant "Gas" lettering revealed underneath
                Text(
                    text = "Gas",
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = gasTextSizeSp,
                        letterSpacing = 6.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFF8FAFC),
                                Color(0xFFE2E8F0),
                                Color(0xFFFDE68A),
                                Color(0xFFF1F5F9)
                            )
                        )
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .testTag("splash_company_headline")
                        .graphicsLayer {
                            alpha = gasT
                            translationY = 14.dp.toPx() * (1f - gasT)
                        }
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "WELCOME TO C&A GAS  •  ${themePreset.title}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFDBEAFE).copy(alpha = 0.90f),
                    letterSpacing = 1.2.sp,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .width(200.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(launchProgress.value.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFDC2626),
                                        Color(0xFF3B82F6),
                                        Color(0xFFE2E8F0),
                                        Color(0xFFFBBF24)
                                    )
                                )
                            )
                    )
                }

                SplashCountdownLabel(
                    progressProvider = { launchProgress.value },
                    labelColor = Color(0xFFBFDBFE).copy(alpha = 0.85f)
                )
            }
        }
    }
}

private fun extractPathSegment(fullPath: Path, fraction: Float): Path {
    val androidSrc = fullPath.asAndroidPath()
    val measure = PathMeasure(androidSrc, false)
    val len = measure.length
    val dst = android.graphics.Path()
    if (len > 0f && fraction > 0f) {
        measure.getSegment(0f, len * fraction.coerceIn(0f, 1f), dst, true)
    }
    return dst.asComposePath()
}

private fun metallicSilverBrush(shineOffset: Float): Brush {
    val baseStops = arrayOf(
        0.00f to Color(0xFF94A3B8),
        0.22f to Color(0xFFF8FAFC),
        0.48f to Color(0xFFCBD5E1),
        0.72f to Color(0xFFE2E8F0),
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

@Composable
private fun SplashCountdownLabel(progressProvider: () -> Float, labelColor: Color) {
    val tenthsRemaining by remember {
        derivedStateOf {
            (((1f - progressProvider()) * STARTUP_LAUNCH_DURATION_SECONDS) * 10f)
                .toInt()
                .coerceAtLeast(0)
        }
    }
    Text(
        text = String.format(Locale.US, "Entering C&A GAS... %.1fs", tenthsRemaining / 10f),
        style = MaterialTheme.typography.labelSmall,
        fontFamily = JetBrainsMono,
        color = labelColor,
        modifier = Modifier.testTag("splash_countdown_label")
    )
}
