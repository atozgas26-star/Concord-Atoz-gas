package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SmartExchangeOperation
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.RoyalElectricBlue

/**
 * **C&A GAS – UNIFIED SMART EXCHANGE DASHBOARD CARD**
 *
 * Rendered identically on BOTH Admin and Staff dashboards (Section 2 & Section 11) so both roles
 * share the exact same bold C&A GAS Smart Exchange card, large QR SCAN entry point, and the
 * four independent QR operations:
 *  1. FULL CYLINDER DELIVERY
 *  2. EMPTY CYLINDER COLLECTION
 *  3. DIRECT FULL CYLINDER SALE
 *  4. OLD EMPTY COLLECTION – CUSTOMER
 * Plus one-tap Store Empty Receive verification access.
 */
@Composable
fun SmartExchangeDashboardCard(
    pendingStoreReceiveCount: Int = 0,
    isReadOnly: Boolean = false,
    onOpenOperation: (SmartExchangeOperation) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_exchange_dashboard_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0E47A1),
                            Color(0xFF1769D2),
                            Color(0xFF0B3578)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bold C&A GAS Branded Header + Large QR Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "C&A GAS Smart Exchange QR Scanner",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "C&A GAS • QR SYSTEM",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = Color(0xFF93C5FD)
                    )
                    Text(
                        text = "SMART EXCHANGE",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isReadOnly) {
                            "View-Only Audit & Live QR Exchange Monitor"
                        } else {
                            "LPG • Industrial • MCG • One-Tap Multi-QR Operations"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Large Bold One-Tap QR SCAN Entry Point
            Button(
                onClick = { onOpenOperation(SmartExchangeOperation.FULL_CYLINDER_DELIVERY) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CategoryMetallicOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("smart_exchange_dashboard_qr_scan_btn")
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isReadOnly) "VIEW SMART EXCHANGE" else "QR SCAN • START SMART EXCHANGE",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Four Independent Operation Cards (2x2 Grid — Identical on Admin & Staff Dashboards)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmartExchangeOperationTile(
                    operation = SmartExchangeOperation.FULL_CYLINDER_DELIVERY,
                    icon = Icons.Default.LocalShipping,
                    accentColor = Color(0xFF60A5FA),
                    onClick = { onOpenOperation(SmartExchangeOperation.FULL_CYLINDER_DELIVERY) },
                    modifier = Modifier.weight(1f)
                )
                SmartExchangeOperationTile(
                    operation = SmartExchangeOperation.EMPTY_CYLINDER_COLLECTION,
                    icon = Icons.Default.Recycling,
                    accentColor = Color(0xFF34D399),
                    onClick = { onOpenOperation(SmartExchangeOperation.EMPTY_CYLINDER_COLLECTION) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmartExchangeOperationTile(
                    operation = SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE,
                    icon = Icons.Default.PointOfSale,
                    accentColor = Color(0xFFFBBF24),
                    onClick = { onOpenOperation(SmartExchangeOperation.DIRECT_FULL_CYLINDER_SALE) },
                    modifier = Modifier.weight(1f)
                )
                SmartExchangeOperationTile(
                    operation = SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER,
                    icon = Icons.Default.RestoreFromTrash,
                    accentColor = Color(0xFFF472B6),
                    onClick = { onOpenOperation(SmartExchangeOperation.OLD_EMPTY_COLLECTION_CUSTOMER) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Store Physical Empty Receive Strip (Scan pending returned & old empties into Store Stock once)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onOpenOperation(SmartExchangeOperation.STORE_EMPTY_RECEIVING) }
                    .testTag(SmartExchangeOperation.STORE_EMPTY_RECEIVING.testTagKey)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = "Store Empty Receive",
                            tint = Color(0xFF86EFAC),
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "STORE PHYSICAL RECEIVE SCAN",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (pendingStoreReceiveCount > 0) {
                                    "$pendingStoreReceiveCount pending empty cylinder(s) awaiting Store scan"
                                } else {
                                    "Verify returned & old empties into Store Empty Stock"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (pendingStoreReceiveCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BrandGreenPrimary
                            ) {
                                Text(
                                    text = "$pendingStoreReceiveCount",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Store Receive",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartExchangeOperationTile(
    operation: SmartExchangeOperation,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = Color.White,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .heightIn(min = 96.dp)
            .testTag(operation.testTagKey)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.16f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = operation.title,
                        tint = RoyalElectricBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = operation.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Black,
                color = Color(0xFF0F2544),
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = operation.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
