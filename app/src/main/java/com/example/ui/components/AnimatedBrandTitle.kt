package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.RoyalElectricBlue
import kotlin.math.PI
import kotlin.math.sin

/**
 * Animated 3D Metallic Silver "C&A GAS" Brand Title (Issues 7 & 11).
 *
 * Visual effects:
 * - Metallic silver 3D gradient lettering with specular chrome sweep
 * - Electric blue energy glow + metallic orange flame light trail underneath
 * - Subtle 3D Y-axis perspective micro-rotation (NEVER rotates screen orientation)
 * - Smooth horizontal drift/shimmer animation, lightweight & smooth on mobile
 * - Works cleanly across Admin, Owner, Staff, Guest Demo, and Login screens.
 */
@Composable
fun AnimatedCaGasBrandTitle(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 19.sp,
    compact: Boolean = false,
    onDarkSurface: Boolean = true,
    showSubtitleTrail: Boolean = !compact,
    testTagName: String = "animated_ca_gas_brand_title"
) {
    val infinite = rememberInfiniteTransition(label = "caGasBrandAnim")

    // Smooth metallic chrome specular sweep (0 -> 1)
    val shimmerPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chromeSweep"
    )

    // Subtle 3D depth tilt (-5.5deg .. +5.5deg) around Y-axis only
    val tiltY by infinite.animateFloat(
        initialValue = -5.5f,
        targetValue = 5.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "subtle3dRotationY"
    )

    // Subtle horizontal floating glide (-3dp .. +3dp)
    val glideX by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "horizontalGlide"
    )

    // Energy glow pulse
    val glowPulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "energyPulse"
    )

    val sweepOffset = -120f + shimmerPhase * 520f
    val metallicBrush = if (onDarkSurface) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFFCBD5E1),
                ArcticWhite,
                Color(0xFFE0F2FE),
                ArcticWhite,
                Color(0xFFFDE68A),
                PlatinumSilver
            ),
            start = Offset(sweepOffset, 0f),
            end = Offset(sweepOffset + 210f, 64f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF0B1F4B),
                RoyalElectricBlue,
                ElectricBlueBright,
                Color(0xFF0F2B6B),
                MetallicOrange
            ),
            start = Offset(sweepOffset, 0f),
            end = Offset(sweepOffset + 210f, 64f)
        )
    }

    Column(
        modifier = modifier.testTag(testTagName),
        horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = if (compact) Alignment.CenterStart else Alignment.Center,
            modifier = Modifier
                .graphicsLayer {
                    rotationY = tiltY
                    translationX = glideX
                    cameraDistance = 14f * density
                }
        ) {
            // Subtle Electric Blue + Metallic Orange 3D depth back-shadow layer
            Text(
                text = "C&A GAS",
                fontSize = fontSize,
                fontWeight = FontWeight.Black,
                letterSpacing = if (compact) 1.4.sp else 2.2.sp,
                color = if (onDarkSurface) {
                    ElectricBlueBright.copy(alpha = 0.42f * glowPulse)
                } else {
                    RoyalElectricBlue.copy(alpha = 0.22f)
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.offset(x = 1.2.dp, y = 1.4.dp)
            )

            // Primary 3D Metallic Silver gradient text with chrome specular sweep
            Text(
                text = "C&A GAS",
                style = TextStyle(
                    brush = metallicBrush,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Black,
                    letterSpacing = if (compact) 1.4.sp else 2.2.sp,
                    shadow = Shadow(
                        color = if (onDarkSurface) {
                            Color(0xFF07142E).copy(alpha = 0.85f)
                        } else {
                            ElectricBlueBright.copy(alpha = 0.28f)
                        },
                        offset = Offset(0f, 2.5f),
                        blurRadius = 6f
                    )
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }

        // Electric Blue + Metallic Orange Light Trail Underline
        Canvas(
            modifier = Modifier
                .then(
                    if (compact) Modifier.width(86.dp) else Modifier.width(138.dp)
                )
                .height(if (compact) 3.dp else 4.dp)
                .padding(top = 1.dp)
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val cy = h / 2f
            // Base electric-blue to metallic-orange gradient trail
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ElectricBlueGlow.copy(alpha = 0.9f * glowPulse),
                        ArcticWhite.copy(alpha = 0.95f),
                        MetallicOrangeBright.copy(alpha = 0.95f * glowPulse),
                        Color.Transparent
                    )
                ),
                start = Offset(0f, cy),
                end = Offset(w, cy),
                strokeWidth = size.height,
                cap = StrokeCap.Round
            )
            // Traveling luminous comet highlight
            val cometX = ((shimmerPhase * 1.25f) % 1f) * w
            val sparkAlpha = (0.65f + 0.35f * sin(shimmerPhase * 2f * PI).toFloat()).coerceIn(0.3f, 1f)
            drawCircle(
                color = MetallicOrangeBright.copy(alpha = sparkAlpha),
                radius = size.height * 0.95f,
                center = Offset(cometX, cy)
            )
            drawCircle(
                color = ArcticWhite.copy(alpha = sparkAlpha),
                radius = size.height * 0.45f,
                center = Offset(cometX, cy)
            )
        }

        if (showSubtitleTrail) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "C&A GAS",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                letterSpacing = 1.8.sp,
                fontWeight = FontWeight.Bold,
                color = if (onDarkSurface) Color(0xFFE2E8F0) else Color(0xFF334155),
                maxLines = 1
            )
        }
    }
}

/**
 * Compact Polished 3D Glass Header Icon Button (Issue 7A).
 * Reduces visual clutter in top action bars while keeping crisp visibility,
 * subtle metallic/glass depth, optional badge counter, and full accessibility.
 */
@Composable
fun CompactHeaderActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    tint: Color = ArcticWhite,
    accentColor: Color = ElectricBlueGlow,
    badgeCount: Int = 0,
    showAlertDot: Boolean = false,
    badgeColor: Color = Color(0xFFDC2626),
    pillSize: Dp = 36.dp,
    iconSize: Dp = 18.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(11.dp),
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(
                width = 0.9.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.42f),
                        accentColor.copy(alpha = 0.48f)
                    )
                )
            ),
            shadowElevation = 2.dp,
            modifier = Modifier
                .size(pillSize)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .padding(horizontal = if (badgeCount > 9) 3.5.dp else 4.5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 10.sp
                )
            }
        } else if (showAlertDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(MetallicOrangeBright)
            )
        }
    }
}
