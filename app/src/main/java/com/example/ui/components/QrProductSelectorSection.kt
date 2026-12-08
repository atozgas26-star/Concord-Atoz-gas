package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ProductEntity
import com.example.data.model.ProductCategory
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.CategoryMetallicOrange
import com.example.ui.theme.RoyalElectricBlue

private enum class QrProductCategoryTab(val label: String) {
    ALL("All"),
    LPG("LPG"),
    INDUSTRIAL("Industrial"),
    MCG("MCG")
}

/**
 * Mandatory Product Selection card displayed BEFORE enabling QR scanning in all applicable
 * C&A GAS QR workflows (supports LPG, Industrial Gas, and MCG Cutting Gas multi-product selection).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrProductSelectorSection(
    title: String,
    subtitle: String,
    products: List<ProductEntity>,
    selectedProductIds: Set<Long>,
    onToggleProduct: (Long) -> Unit,
    onClearSelection: () -> Unit,
    onSelectSuggested: (() -> Unit)? = null,
    suggestedLabel: String? = null,
    accentColor: Color = RoyalElectricBlue,
    tagPrefix: String = "qr_product_select",
    enabled: Boolean = true
) {
    var activeTab by remember { mutableStateOf(QrProductCategoryTab.ALL) }

    val activeCylinderProducts = remember(products) {
        products.filter { it.isActive && it.isCylinderType }
            .ifEmpty { products.filter { it.isActive } }
    }
    val lpgProducts = remember(activeCylinderProducts) {
        activeCylinderProducts.filter { it.category == ProductCategory.COOKING_GAS }
    }
    val industrialProducts = remember(activeCylinderProducts) {
        activeCylinderProducts.filter {
            it.category == ProductCategory.INDUSTRIAL_GAS || it.category == ProductCategory.SMALL_48_CFT
        }
    }
    val mcgProducts = remember(activeCylinderProducts) {
        activeCylinderProducts.filter { it.category == ProductCategory.MCG_CUTTING_GAS }
    }

    val hasSelection = selectedProductIds.isNotEmpty()
    val borderColor = if (hasSelection) BrandGreenPrimary.copy(alpha = 0.6f) else CategoryMetallicOrange.copy(alpha = 0.7f)

    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.2.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (hasSelection) Icons.Default.CheckCircle else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (hasSelection) BrandGreenPrimary else CategoryMetallicOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (hasSelection) BrandGreenPrimary else CategoryMetallicOrange).copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${selectedProductIds.size} Selected",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (hasSelection) BrandGreenPrimary else CategoryMetallicOrange
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Category Filter Tabs: All / LPG / Industrial / MCG (keeps multi-category selections intact!)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("${tagPrefix}_category_tabs")
            ) {
                QrProductCategoryTab.entries.forEach { tab ->
                    val isSelected = activeTab == tab
                    val countInTab = when (tab) {
                        QrProductCategoryTab.ALL -> selectedProductIds.size
                        QrProductCategoryTab.LPG -> lpgProducts.count { it.id in selectedProductIds }
                        QrProductCategoryTab.INDUSTRIAL -> industrialProducts.count { it.id in selectedProductIds }
                        QrProductCategoryTab.MCG -> mcgProducts.count { it.id in selectedProductIds }
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { activeTab = tab },
                        enabled = enabled,
                        label = {
                            Text(
                                text = if (countInTab > 0 && tab != QrProductCategoryTab.ALL) "${tab.label} ($countInTab)" else tab.label,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("${tagPrefix}_cat_${tab.name.lowercase()}")
                    )
                }
            }

            if (onSelectSuggested != null && !suggestedLabel.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onSelectSuggested,
                        enabled = enabled,
                        modifier = Modifier.testTag("${tagPrefix}_match_suggested")
                    ) {
                        Text(suggestedLabel, fontWeight = FontWeight.Bold)
                    }
                    if (hasSelection) {
                        TextButton(
                            onClick = onClearSelection,
                            enabled = enabled,
                            modifier = Modifier.testTag("${tagPrefix}_clear")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            } else if (hasSelection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onClearSelection,
                        enabled = enabled,
                        modifier = Modifier.testTag("${tagPrefix}_clear")
                    ) {
                        Text("Clear Selection")
                    }
                }
            }

            val showLpg = (activeTab == QrProductCategoryTab.ALL || activeTab == QrProductCategoryTab.LPG) && lpgProducts.isNotEmpty()
            val showIndustrial = (activeTab == QrProductCategoryTab.ALL || activeTab == QrProductCategoryTab.INDUSTRIAL) && industrialProducts.isNotEmpty()
            val showMcg = (activeTab == QrProductCategoryTab.ALL || activeTab == QrProductCategoryTab.MCG) && mcgProducts.isNotEmpty()

            if (showLpg) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = CategoryMetallicOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "LPG GAS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = CategoryMetallicOrange
                    )
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lpgProducts.forEach { prod ->
                        val selected = prod.id in selectedProductIds
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleProduct(prod.id) },
                            enabled = enabled,
                            label = {
                                Text(
                                    text = prod.name,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("${tagPrefix}_item_${prod.id}")
                        )
                    }
                }
            }

            if (showIndustrial) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Factory,
                        contentDescription = null,
                        tint = RoyalElectricBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "INDUSTRIAL GAS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = RoyalElectricBlue
                    )
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    industrialProducts.forEach { prod ->
                        val selected = prod.id in selectedProductIds
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleProduct(prod.id) },
                            enabled = enabled,
                            label = {
                                val labelText = if (prod.category == ProductCategory.SMALL_48_CFT && !prod.name.contains("48", ignoreCase = true)) {
                                    "${prod.name} (48 CFT)"
                                } else {
                                    prod.name
                                }
                                Text(
                                    text = labelText,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("${tagPrefix}_item_${prod.id}")
                        )
                    }
                }
            }

            if (showMcg) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "MCG / CUTTING GAS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF7C3AED)
                    )
                }
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    mcgProducts.forEach { prod ->
                        val selected = prod.id in selectedProductIds
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleProduct(prod.id) },
                            enabled = enabled,
                            label = {
                                Text(
                                    text = prod.name,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.18f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("${tagPrefix}_item_${prod.id}")
                        )
                    }
                }
            }

            if (!hasSelection) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CategoryMetallicOrange.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Select one or more products across LPG, Industrial, or MCG above to unlock the QR Scanner.",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = CategoryMetallicOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
