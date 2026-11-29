package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ProductCategoryEntity
import com.example.data.local.ProductEntity
import com.example.ui.theme.ArcticWhite
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.TextSecondaryDark
import java.util.Locale

/**
 * Pure, deterministic Global Quick Item Search engine for C&A GAS products & inventory items.
 * Strictly searches products (NOT suppliers) without modifying product IDs, duplicates, or stock balances.
 *
 * Supports:
 * - Product name
 * - Product category (live category folder name, category code, enum display name & shortCode)
 * - Product code (e.g. "P-01", "P-1", "IND-1", "LPG-10")
 * - Product ID (numeric ID or "#12")
 * - Cylinder size (e.g. "47L", "11 KG", "48 CFT", "22 KG")
 * - Product type / unit (e.g. "Cylinder", "Piece", "PCS", "Meter", "M", "KG", "CFT")
 * - Partial text, case-insensitive, and multi-token matching.
 */
object ProductSearchEngine {

    fun productCodeFor(product: ProductEntity): String {
        val prefix = product.category.shortCode.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        val padded = product.id.toString().padStart(2, '0')
        return "$prefix-$padded"
    }

    fun matches(
        product: ProductEntity,
        rawQuery: String,
        categoryName: String? = null,
        categoryCode: String? = null
    ): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return true

        val normalizedQuery = trimmed.lowercase(Locale.US)
        val tokens = normalizedQuery.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true

        val idStr = product.id.toString()
        val paddedId = idStr.padStart(3, '0')
        val code = productCodeFor(product)
        val searchableBlob = buildString {
            append(product.name).append(' ')
            append(product.category.displayName).append(' ')
            append(product.category.shortCode).append(' ')
            append(product.category.name).append(' ')
            if (!categoryName.isNullOrBlank()) append(categoryName).append(' ')
            if (!categoryCode.isNullOrBlank()) append(categoryCode).append(' ')
            append(code).append(' ')
            append("p-").append(idStr).append(' ')
            append("p-").append(paddedId).append(' ')
            append('#').append(idStr).append(' ')
            append(idStr).append(' ')
            append(product.cylinderSizeKg).append(' ')
            append(product.unit).append(' ')
            append(product.unitType.name).append(' ')
            append(product.unitType.displayName).append(' ')
            append(product.unitType.shortUnit).append(' ')
            append(product.effectiveUnitLabel).append(' ')
            append(product.description)
        }.lowercase(Locale.US)

        return tokens.all { token ->
            val cleanToken = token.removePrefix("#")
            searchableBlob.contains(token) || (cleanToken.isNotEmpty() && searchableBlob.contains(cleanToken))
        }
    }

    fun filterProducts(
        products: List<ProductEntity>,
        rawQuery: String,
        categories: List<ProductCategoryEntity> = emptyList()
    ): List<ProductEntity> {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return products
        val catById = categories.associateBy { it.id }
        return products.filter { prod ->
            val cat = catById[prod.categoryId]
            matches(
                product = prod,
                rawQuery = trimmed,
                categoryName = cat?.name,
                categoryCode = cat?.code
            )
        }
    }
}

/**
 * Reusable high-contrast Quick Item Search bar with Clear button.
 */
@Composable
fun QuickItemSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Quick Item Search (name, code, ID, size, type)...",
    testTag: String = "quick_item_search_field",
    clearTestTag: String = "${testTag}_clear",
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                color = if (isDark) PlatinumMuted else DarkSlateSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Quick Item Search",
                tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag(clearTestTag)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear item search",
                        tint = if (isDark) ArcticWhite else DeepNavyText
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = if (isDark) {
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianSurface,
                unfocusedContainerColor = ObsidianSurface,
                focusedBorderColor = ElectricBlueBright,
                unfocusedBorderColor = ObsidianBorder,
                focusedTextColor = ArcticWhite,
                unfocusedTextColor = ArcticWhite
            )
        } else {
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite,
                focusedBorderColor = RoyalElectricBlue,
                unfocusedBorderColor = ChromeBorderLight,
                focusedTextColor = DeepNavyText,
                unfocusedTextColor = DeepNavyText
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

/**
 * Global Quick Item Search dialog accessible across C&A GAS modules.
 * Strictly respects role permissions (only receives products & stock summaries allowed for the signed-in user).
 * Selecting a product navigates cleanly to the relevant module without modifying product IDs or stock quantities.
 */
@Composable
fun GlobalQuickItemSearchDialog(
    title: String = "Quick Item Search",
    subtitle: String = "Search by product name, category, code, ID, cylinder size, or unit type",
    products: List<ProductEntity>,
    categories: List<ProductCategoryEntity> = emptyList(),
    stockSummaryLookup: (ProductEntity) -> String? = { null },
    actionHintLabel: String = "Open",
    onSelectProduct: (ProductEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var query by remember { mutableStateOf("") }
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    val matchingProducts = remember(products, categories, query) {
        ProductSearchEngine.filterProducts(products, query, categories)
            .sortedWith(compareBy({ it.category.sortOrder }, { it.sortOrder }, { it.name }))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, if (isDark) ElectricBlueBright.copy(alpha = 0.5f) else ChromeBorderLight),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .testTag("global_quick_item_search_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SignatureAccentHairline(height = 2.5.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RoyalElectricBlue.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.4f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("quick_item_search_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Quick Item Search",
                                tint = if (isDark) ArcticWhite else DeepNavyText
                            )
                        }
                    }

                    QuickItemSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Type name, category, code (e.g. IND-01), ID, size, PCS, M...",
                        testTag = "quick_item_search_input",
                        clearTestTag = "quick_item_search_clear_btn"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                "Showing all ${matchingProducts.size} product(s)"
                            } else {
                                "${matchingProducts.size} matching product(s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                            modifier = Modifier.testTag("quick_item_search_count")
                        )
                        if (query.isNotBlank()) {
                            TextButton(
                                onClick = { query = "" },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Clear", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (matchingProducts.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quick_item_search_empty")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SearchOff,
                                    contentDescription = null,
                                    tint = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "No matching products found",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) ArcticWhite else DeepNavyText
                                )
                                Text(
                                    text = "Try searching by product name, category, product ID, cylinder size, or unit type.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDark) TextSecondaryDark else DarkSlateSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(min = 180.dp, max = 420.dp)
                                .testTag("quick_item_search_results_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(matchingProducts, key = { it.id }) { product ->
                                val catStyle = categoryVisualStyle(product.category)
                                val liveCatName = categoryById[product.categoryId]?.name ?: product.category.displayName
                                val code = ProductSearchEngine.productCodeFor(product)
                                val stockHint = stockSummaryLookup(product)

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDark) ObsidianSurface else PureWhite,
                                    border = BorderStroke(
                                        1.dp,
                                        catStyle.primaryColor.copy(alpha = if (isDark) 0.45f else 0.3f)
                                    ),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectProduct(product) }
                                        .testTag("quick_item_result_${product.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(catStyle.primaryColor)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = product.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) ArcticWhite else DeepNavyText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = catStyle.primaryColor.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = code,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMono,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDark) ArcticWhite else catStyle.primaryColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = buildString {
                                                    append(liveCatName)
                                                    if (product.cylinderSizeKg.isNotBlank()) {
                                                        append(" • ").append(product.cylinderSizeKg)
                                                    }
                                                    append(" • ").append(product.unitType.shortUnit)
                                                    append(" • ID #").append(product.id)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isDark) TextSecondaryDark else DarkSlateSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!stockHint.isNullOrBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = stockHint,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDark) ElectricBlueGlow else RoyalElectricBlue,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MetallicOrange.copy(alpha = 0.14f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = actionHintLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MetallicOrange
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = MetallicOrange,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
