package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CaGasBorderSubtle
import com.example.ui.theme.CaGasDeepBlue
import com.example.ui.theme.CaGasElectricCyan
import com.example.ui.theme.CaGasElectricCyanSoft
import com.example.ui.theme.CaGasError
import com.example.ui.theme.CaGasErrorSoft
import com.example.ui.theme.CaGasLightBg
import com.example.ui.theme.CaGasPrimaryBlue
import com.example.ui.theme.CaGasPrimarySoft
import com.example.ui.theme.CaGasPureWhite
import com.example.ui.theme.CaGasSuccess
import com.example.ui.theme.CaGasSuccessSoft
import com.example.ui.theme.CaGasTextSecondary
import com.example.ui.theme.CaGasWarning
import com.example.ui.theme.CaGasWarningSoft
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface

/**
 * C&A GAS Premium Brand Update V1 — Modern Executive Analytics Card for Admin Dashboard.
 * Combines:
 * 1. Purchase, Sales & Exchange Daily Summary tiles.
 * 2. Smooth animated Full vs Empty Stock Distribution Chart across Main Store & Vehicles.
 * 3. Instant Low-Stock status indicator pill.
 */
@Composable
fun PremiumV1AdminAnalyticsChartCard(
    storeFull: Int,
    storeEmpty: Int,
    vehicleFull: Int,
    vehicleEmpty: Int,
    todayPurchases: Int,
    todaySales: Int,
    todayExchanges: Int,
    lowStockCount: Int,
    selectedDate: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val totalStore = (storeFull + storeEmpty).coerceAtLeast(1)
    val totalFleet = (vehicleFull + vehicleEmpty).coerceAtLeast(1)
    val maxFlow = maxOf(todayPurchases, todaySales, todayExchanges, 1)

    val storeFullRatio by animateFloatAsState(
        targetValue = storeFull.toFloat() / totalStore.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "store_full_ratio"
    )
    val fleetFullRatio by animateFloatAsState(
        targetValue = vehicleFull.toFloat() / totalFleet.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "fleet_full_ratio"
    )
    val purchaseBarRatio by animateFloatAsState(
        targetValue = todayPurchases.toFloat() / maxFlow.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "purchase_bar_ratio"
    )
    val salesBarRatio by animateFloatAsState(
        targetValue = todaySales.toFloat() / maxFlow.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "sales_bar_ratio"
    )
    val exchangeBarRatio by animateFloatAsState(
        targetValue = todayExchanges.toFloat() / maxFlow.toFloat(),
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "exchange_bar_ratio"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) ObsidianSurface else CaGasPureWhite,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    CaGasPrimaryBlue.copy(alpha = if (isDark) 0.45f else 0.24f),
                    CaGasElectricCyan.copy(alpha = if (isDark) 0.45f else 0.30f)
                )
            )
        ),
        shadowElevation = if (isDark) 4.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_v1_modern_stock_chart")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header + Low Stock Health Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STOCK & ACTIVITY OVERVIEW",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) CaGasElectricCyan else CaGasDeepBlue
                    )
                    Text(
                        text = "Full vs Empty Distribution • $selectedDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = CaGasTextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (lowStockCount > 0) CaGasErrorSoft else CaGasSuccessSoft,
                    border = BorderStroke(
                        1.dp,
                        if (lowStockCount > 0) CaGasError.copy(alpha = 0.45f) else CaGasSuccess.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (lowStockCount > 0) "$lowStockCount LOW STOCK" else "STOCK HEALTHY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (lowStockCount > 0) CaGasError else CaGasSuccess,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Purchase • Sales • Exchange Summary Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_v1_pse_summary_card"),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                V1FlowMetricTile(
                    label = "Purchases",
                    value = "$todayPurchases",
                    icon = Icons.Default.AddShoppingCart,
                    accent = CaGasPrimaryBlue,
                    softBg = if (isDark) ObsidianElevated else CaGasPrimarySoft,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                V1FlowMetricTile(
                    label = "Sales",
                    value = "$todaySales",
                    icon = Icons.Default.Sell,
                    accent = CaGasSuccess,
                    softBg = if (isDark) ObsidianElevated else CaGasSuccessSoft,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
                V1FlowMetricTile(
                    label = "Exchanges",
                    value = "$todayExchanges",
                    icon = Icons.Default.SwapHoriz,
                    accent = CaGasElectricCyan,
                    softBg = if (isDark) ObsidianElevated else CaGasElectricCyanSoft,
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }

            // Modern Stacked Distribution Bars (Store & Fleet Full vs Empty)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StackedStockBarRow(
                    title = "Main Store Yard",
                    leftLabel = "Full $storeFull",
                    rightLabel = "Empty $storeEmpty",
                    leftRatio = if (storeFull + storeEmpty == 0) 0f else storeFullRatio,
                    leftColor = CaGasSuccess,
                    rightColor = CaGasWarning,
                    trackBg = if (isDark) ObsidianElevated else CaGasLightBg,
                    isDark = isDark
                )
                StackedStockBarRow(
                    title = "Active Fleet Vehicles",
                    leftLabel = "Full $vehicleFull",
                    rightLabel = "Empty $vehicleEmpty",
                    leftRatio = if (vehicleFull + vehicleEmpty == 0) 0f else fleetFullRatio,
                    leftColor = CaGasPrimaryBlue,
                    rightColor = CaGasElectricCyan,
                    trackBg = if (isDark) ObsidianElevated else CaGasLightBg,
                    isDark = isDark
                )
            }

            // Lightweight Vertical Activity Pulse Bars (Purchase / Sales / Exchange)
            val gridLineColor = if (isDark) ObsidianBorder else CaGasBorderSubtle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDark) ObsidianElevated else CaGasLightBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    drawLine(
                        color = gridLineColor,
                        start = Offset(0f, h - 2f),
                        end = Offset(w, h - 2f),
                        strokeWidth = 1.5f
                    )
                    val bars = listOf(
                        purchaseBarRatio to CaGasPrimaryBlue,
                        salesBarRatio to CaGasSuccess,
                        exchangeBarRatio to CaGasElectricCyan
                    )
                    val slotW = w / bars.size
                    val barW = (slotW * 0.42f).coerceAtMost(38.dp.toPx())
                    bars.forEachIndexed { idx, (ratio, color) ->
                        val barH = ((h - 8.dp.toPx()) * ratio.coerceIn(0.08f, 1f))
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = h - 3f - barH
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ChartLegendDot("Purchases ($todayPurchases)", CaGasPrimaryBlue, isDark)
                    ChartLegendDot("Sales ($todaySales)", CaGasSuccess, isDark)
                    ChartLegendDot("Exchanges ($todayExchanges)", CaGasElectricCyan, isDark)
                }
            }
        }
    }
}

@Composable
private fun V1FlowMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    softBg: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = softBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) CaGasPureWhite.copy(alpha = 0.85f) else CaGasTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) CaGasPureWhite else CaGasDeepBlue
            )
        }
    }
}

@Composable
private fun StackedStockBarRow(
    title: String,
    leftLabel: String,
    rightLabel: String,
    leftRatio: Float,
    leftColor: Color,
    rightColor: Color,
    trackBg: Color,
    isDark: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDark) CaGasPureWhite else CaGasDeepBlue
            )
            Text(
                text = "$leftLabel  •  $rightLabel",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = CaGasTextSecondary,
                fontSize = 10.5.sp
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
        ) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = trackBg,
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f)
            )
            if (leftRatio > 0f || rightLabel != "Empty 0") {
                val leftW = (w * leftRatio.coerceIn(0f, 1f))
                if (leftW > 0f) {
                    drawRoundRect(
                        color = leftColor,
                        size = Size(leftW, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                }
                val rightW = (w - leftW).coerceAtLeast(0f)
                if (rightW > 2f) {
                    drawRoundRect(
                        color = rightColor,
                        topLeft = Offset(leftW, 0f),
                        size = Size(rightW, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    label: String,
    color: Color,
    isDark: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isDark) CaGasPureWhite else CaGasDeepBlue,
            fontSize = 10.5.sp
        )
    }
}
