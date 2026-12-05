package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CompanyStockRow
import com.example.data.model.ProductCategory
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.IceBlueBg
import com.example.ui.theme.IceBlueBorder
import com.example.ui.theme.IceBlueTint
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.MetallicOrangeSoft
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumWhiteBg
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBluePrimary
import com.example.ui.theme.SkyBlueBright
import com.example.ui.theme.SkyBlueSecondary
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.StatusAvailableGreen
import com.example.ui.theme.StatusAvailableGreenSoft
import com.example.ui.theme.StatusFastMovingPurple
import com.example.ui.theme.StatusFastMovingPurpleSoft
import com.example.ui.theme.StatusLowOrange
import com.example.ui.theme.StatusLowOrangeSoft
import com.example.ui.theme.StatusNormalBlue
import com.example.ui.theme.StatusNormalBlueSoft
import com.example.ui.theme.StatusOutRed
import com.example.ui.theme.StatusOutRedSoft
import com.example.ui.theme.TextSecondaryDark
import java.text.NumberFormat
import java.util.Locale

/**
 * C&A GAS 5-Level Color-Coded Stock Status System:
 * - Green: Available
 * - Blue: Normal
 * - Orange: Low Stock
 * - Red: Out of Stock
 * - Purple: Fast Moving
 */
enum class CylinderStockStatus(
    val label: String,
    val shortLabel: String,
    val color: Color,
    val softContainer: Color,
    val icon: ImageVector,
    val shouldPulse: Boolean
) {
    AVAILABLE(
        label = "Available",
        shortLabel = "Available",
        color = StatusAvailableGreen,
        softContainer = StatusAvailableGreenSoft,
        icon = Icons.Default.CheckCircle,
        shouldPulse = false
    ),
    NORMAL(
        label = "Normal",
        shortLabel = "Normal",
        color = StatusNormalBlue,
        softContainer = StatusNormalBlueSoft,
        icon = Icons.Default.Info,
        shouldPulse = false
    ),
    LOW_STOCK(
        label = "Low Stock",
        shortLabel = "Low Stock",
        color = StatusLowOrange,
        softContainer = StatusLowOrangeSoft,
        icon = Icons.Default.WarningAmber,
        shouldPulse = true
    ),
    OUT_OF_STOCK(
        label = "Out of Stock",
        shortLabel = "Out of Stock",
        color = StatusOutRed,
        softContainer = StatusOutRedSoft,
        icon = Icons.Default.ErrorOutline,
        shouldPulse = true
    ),
    FAST_MOVING(
        label = "Fast Moving",
        shortLabel = "Fast Moving",
        color = StatusFastMovingPurple,
        softContainer = StatusFastMovingPurpleSoft,
        icon = Icons.Default.Bolt,
        shouldPulse = true
    )
}

/**
 * Deterministic classifier for C&A GAS cylinder stock status.
 */
fun classifyCylinderStockStatus(
    fullQuantity: Int,
    lowThreshold: Int = 5,
    recentSalesOrMovement: Int = 0
): CylinderStockStatus {
    val safeThreshold = lowThreshold.coerceAtLeast(1)
    return when {
        fullQuantity <= 0 -> CylinderStockStatus.OUT_OF_STOCK
        fullQuantity <= safeThreshold -> CylinderStockStatus.LOW_STOCK
        recentSalesOrMovement >= 8 -> CylinderStockStatus.FAST_MOVING
        fullQuantity >= safeThreshold * 4 -> CylinderStockStatus.AVAILABLE
        else -> CylinderStockStatus.NORMAL
    }
}

/**
 * Animated stock status pill with live pulsing dot for Low Stock, Out of Stock, and Fast Moving items.
 */
@Composable
fun AnimatedStockStatusBadge(
    status: CylinderStockStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val animatedTint by animateColorAsState(
        targetValue = status.color,
        animationSpec = tween(durationMillis = 280),
        label = "stock_status_tint"
    )
    val animatedBg by animateColorAsState(
        targetValue = if (isDark) status.color.copy(alpha = 0.22f) else status.softContainer,
        animationSpec = tween(durationMillis = 280),
        label = "stock_status_bg"
    )

    val pulseScale = if (status.shouldPulse) {
        val infiniteTransition = rememberInfiniteTransition(label = "stock_pulse_${status.name}")
        val scale by infiniteTransition.animateFloat(
            initialValue = 0.84f,
            targetValue = 1.22f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_pulse"
        )
        scale
    } else {
        1f
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = animatedBg,
        border = BorderStroke(1.dp, animatedTint.copy(alpha = if (isDark) 0.55f else 0.35f)),
        modifier = modifier.testTag("stock_status_badge_${status.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 3.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 6.dp else 7.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(CircleShape)
                    .background(animatedTint)
            )
            Text(
                text = if (compact) status.shortLabel else status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else animatedTint,
                maxLines = 1
            )
        }
    }
}

/**
 * Bright Platinum White & Ice Blue canvas backdrop for C&A GAS Premium Blue screens.
 */
@Composable
fun PremiumBlueBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val gradient = if (isDark) {
        Brush.verticalGradient(listOf(ObsidianMidnight, ObsidianDeep, Color(0xFF0A1D42)))
    } else {
        Brush.verticalGradient(listOf(PlatinumWhiteBg, IceBlueBg, IceBlueTint.copy(alpha = 0.72f), PlatinumWhiteBg))
    }
    Box(
        modifier = modifier.background(gradient),
        content = content
    )
}

/**
 * Lightweight 3D White Card with subtle Ice-Blue border, top specular sheen, and optional tap scale.
 */
@Composable
fun Premium3DBlueCard(
    modifier: Modifier = Modifier,
    accentColor: Color = RoyalBluePrimary,
    shape: Shape = RoundedCornerShape(20.dp),
    showTopAccentStripe: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val bgColor = if (isDark) ObsidianSurface else PureWhite
    val borderBrush = if (isDark) {
        Brush.linearGradient(
            listOf(
                accentColor.copy(alpha = 0.55f),
                ObsidianBorder,
                SkyBlueSecondary.copy(alpha = 0.35f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                PureWhite,
                accentColor.copy(alpha = 0.28f),
                IceBlueBorder,
                MetallicOrange.copy(alpha = 0.14f)
            )
        )
    }

    val cardModifier = if (onClick != null) modifier.luxuryTapScale() else modifier
    val cardBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (!isDark) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    PureWhite,
                                    IceBlueBg.copy(alpha = 0.38f),
                                    accentColor.copy(alpha = 0.03f)
                                )
                            )
                        )
                    }
                }
        ) {
            if (showTopAccentStripe) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accentColor, SkyBlueSecondary, MetallicOrangeBright)
                            )
                        )
                )
            }
            content()
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = bgColor,
            shadowElevation = if (isDark) 6.dp else 5.dp,
            tonalElevation = if (isDark) 2.dp else 1.dp,
            border = BorderStroke(1.2.dp, borderBrush),
            content = cardBody
        )
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = bgColor,
            shadowElevation = if (isDark) 5.dp else 4.dp,
            tonalElevation = if (isDark) 2.dp else 1.dp,
            border = BorderStroke(1.2.dp, borderBrush),
            content = cardBody
        )
    }
}

/**
 * Premium Dashboard Executive Summary KPI Card (used across all 10 Dashboard Summary Cards).
 */
@Composable
fun PremiumDashboardKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    statusBadge: CylinderStockStatus? = null,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    Premium3DBlueCard(
        modifier = modifier,
        accentColor = accentColor,
        shape = RoundedCornerShape(18.dp),
        showTopAccentStripe = true,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    accentColor.copy(alpha = if (isDark) 0.28f else 0.14f),
                                    SkyBlueSecondary.copy(alpha = if (isDark) 0.16f else 0.08f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (isDark) SkyBlueBright else accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (statusBadge != null) {
                    AnimatedStockStatusBadge(status = statusBadge, compact = true)
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else DeepNavyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) SkyBlueBright else accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Large Premium Quick Action Tile (min 76dp height, >= 48dp accessible touch target).
 */
@Composable
fun PremiumQuickActionButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    highlightOrange: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val gradientColors = if (highlightOrange) {
        listOf(MetallicOrange, MetallicOrangeBright)
    } else {
        listOf(accentColor, SkyBlueSecondary)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) ObsidianSurface else PureWhite,
        border = BorderStroke(
            width = 1.25.dp,
            brush = Brush.linearGradient(
                listOf(
                    (if (highlightOrange) MetallicOrange else accentColor).copy(alpha = if (enabled) 0.48f else 0.18f),
                    SkyBlueSecondary.copy(alpha = if (enabled) 0.30f else 0.12f)
                )
            )
        ),
        shadowElevation = if (enabled) 4.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 78.dp)
            .luxuryTapScale()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (enabled) Brush.linearGradient(gradientColors)
                        else Brush.linearGradient(listOf(Color.Gray.copy(alpha = 0.35f), Color.Gray.copy(alpha = 0.25f)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else DeepNavyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp
            )
        }
    }
}

/**
 * Dedicated Company-Wise LPG Tracking Card:
 * Strictly separates Arab Gas (11/22/44 KG) and Emirates Gas (11/22/44 KG) — NEVER combines them.
 */
@Composable
fun ArabVsEmiratesTrackingCard(
    stockRows: List<CompanyStockRow>,
    modifier: Modifier = Modifier,
    onSelectBrandFilter: ((String) -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val arabRows = stockRows.filter {
        it.product.name.contains("Arab", ignoreCase = true)
    }
    val emiratesRows = stockRows.filter {
        it.product.name.contains("Emirates", ignoreCase = true)
    }

    val arabFull = arabRows.sumOf { it.totalFull }
    val arabEmpty = arabRows.sumOf { it.totalEmpty }
    val emiratesFull = emiratesRows.sumOf { it.totalFull }
    val emiratesEmpty = emiratesRows.sumOf { it.totalEmpty }

    Premium3DBlueCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("arab_vs_emirates_tracking_card"),
        accentColor = RoyalBluePrimary,
        showTopAccentStripe = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalGasStation,
                        contentDescription = null,
                        tint = RoyalBluePrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "LPG Company-Wise Tracking",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) ArcticWhite else DeepNavyText
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isDark) RoyalBluePrimary.copy(alpha = 0.25f) else SkyBlueSoft
                ) {
                    Text(
                        text = "11 • 22 • 44 KG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) SkyBlueBright else RoyalBluePrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BrandLpgSplitPill(
                    brandName = "Arab Gas",
                    fullCount = arabFull,
                    emptyCount = arabEmpty,
                    accent = RoyalBluePrimary,
                    softBg = if (isDark) RoyalBluePrimary.copy(alpha = 0.22f) else ElectricBlueSoft,
                    onClick = onSelectBrandFilter?.let { cb -> { cb("Arab") } },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brand_split_arab_gas")
                )
                BrandLpgSplitPill(
                    brandName = "Emirates Gas",
                    fullCount = emiratesFull,
                    emptyCount = emiratesEmpty,
                    accent = MetallicOrange,
                    softBg = if (isDark) MetallicOrange.copy(alpha = 0.20f) else MetallicOrangeSoft,
                    onClick = onSelectBrandFilter?.let { cb -> { cb("Emirates") } },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("brand_split_emirates_gas")
                )
            }
        }
    }
}

@Composable
private fun BrandLpgSplitPill(
    brandName: String,
    fullCount: Int,
    emptyCount: Int,
    accent: Color,
    softBg: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = brandName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) ArcticWhite else accent
            )
            Text(
                text = "${fullCount} Full • ${emptyCount} Empty",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = if (isDark) TextSecondaryDark else DeepNavyText
            )
            AnimatedStockStatusBadge(
                status = classifyCylinderStockStatus(fullCount),
                compact = true
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            color = softBg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = modifier
        ) { content() }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = softBg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = modifier
        ) { content() }
    }
}

/**
 * Computes transparent UAE AED valuation across active company stock rows.
 */
fun estimateStockValuationAed(companyStockRows: List<CompanyStockRow>): Long {
    return companyStockRows.sumOf { row ->
        val name = row.product.name.lowercase(Locale.US)
        val fullRateAed = when {
            name.contains("44") -> 245L
            name.contains("22") -> 125L
            name.contains("11") -> 65L
            name.contains("co2") && name.contains("30") -> 210L
            name.contains("co2") -> 150L
            name.contains("acetylene") -> 240L
            name.contains("argon") -> 195L
            name.contains("oxygen") || name.contains("nitrogen") -> 140L
            name.contains("mcg") -> 320L
            name.contains("48 cft") || name.contains("cutting") -> 130L
            row.product.category == ProductCategory.INDUSTRIAL_GAS ||
                row.product.category == ProductCategory.SMALL_48_CFT ||
                row.product.category == ProductCategory.MCG_CUTTING_GAS -> 175L
            row.product.category == ProductCategory.COOKING_GAS -> 125L
            else -> 45L
        }
        val emptyDepositAed = if (row.product.isCylinderType) 85L else 0L
        (row.totalFull.coerceAtLeast(0) * fullRateAed) + (row.totalEmpty.coerceAtLeast(0) * emptyDepositAed)
    }
}

fun formatAedAmount(amountAed: Long): String {
    val formatter = NumberFormat.getIntegerInstance(Locale.US)
    return "AED ${formatter.format(amountAed)}"
}
