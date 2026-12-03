package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.UserRole
import com.example.data.repository.DashboardLayoutStyle
import com.example.data.repository.DashboardWidgetId
import com.example.data.repository.ResolvedDashboardConfig
import com.example.i18n.StrKey
import com.example.i18n.tr
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalElectricBlue

/**
 * Module 5: Customizable Admin & Staff Dashboard Sheet with EDIT | SAVE | RESET.
 * - Strictly role-isolated: Staff see ONLY Staff-authorized widgets and cannot add Admin widgets.
 * - Owner View is strictly view-only and cannot open or save layout customizations.
 */
@Composable
fun DashboardCustomizerSheet(
    role: UserRole,
    currentConfig: ResolvedDashboardConfig,
    onSave: (orderedKeys: List<String>, hiddenKeys: Set<String>, layoutStyle: DashboardLayoutStyle) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    if (role.isReadOnlyRole) {
        onDismiss()
        return
    }

    val allowed = remember(role) { DashboardWidgetId.allowedFor(role) }
    val workingOrder = remember(currentConfig) {
        mutableStateListOf<DashboardWidgetId>().apply {
            addAll(currentConfig.orderedWidgets.filter { it in allowed })
            allowed.filter { it !in this }.forEach { add(it) }
        }
    }
    var hiddenSet by remember(currentConfig) {
        mutableStateOf(currentConfig.hiddenWidgets.filter { it in allowed }.toSet())
    }
    var layoutStyle by remember(currentConfig) { mutableStateOf(currentConfig.layoutStyle) }
    var isEditMode by remember { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.2.dp, RoyalElectricBlue.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("dashboard_customizer_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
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
                            imageVector = Icons.Default.DashboardCustomize,
                            contentDescription = null,
                            tint = RoyalElectricBlue
                        )
                        Column {
                            Text(
                                text = tr(StrKey.CUSTOMIZE_TITLE),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (role == UserRole.ADMIN) "Admin Workspace Layout" else "Staff Authorized Layout",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("customizer_close_btn")) {
                        Icon(Icons.Default.Close, contentDescription = tr(StrKey.CLOSE_LABEL))
                    }
                }

                // EDIT | SAVE | RESET Action Toolbar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { isEditMode = !isEditMode },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("customizer_edit_btn")
                    ) {
                        Text(tr(StrKey.CUSTOMIZE_EDIT), fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onSave(
                                workingOrder.map { it.key },
                                hiddenSet.map { it.key }.toSet(),
                                layoutStyle
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("customizer_save_btn")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(StrKey.CUSTOMIZE_SAVE), fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = {
                            workingOrder.clear()
                            workingOrder.addAll(allowed)
                            hiddenSet = emptySet()
                            layoutStyle = DashboardLayoutStyle.STANDARD
                            onReset()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("customizer_reset_btn")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr(StrKey.CUSTOMIZE_RESET), fontWeight = FontWeight.Bold, color = MetallicOrange)
                    }
                }

                // Supported Layout Styles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DashboardLayoutStyle.entries.forEach { style ->
                        FilterChip(
                            selected = layoutStyle == style,
                            onClick = { if (isEditMode) layoutStyle = style },
                            label = { Text(tr(style.strKey), fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("customizer_layout_${style.name}")
                        )
                    }
                }

                // Reorderable + Toggleable Widgets List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(workingOrder, key = { _, w -> w.key }) { idx, widget ->
                        val isVisible = widget !in hiddenSet
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isVisible) 0.55f else 0.25f),
                            border = BorderStroke(
                                1.dp,
                                if (isVisible) RoyalElectricBlue.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("customizer_widget_row_${widget.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${widget.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isVisible) "Visible on dashboard" else "Hidden (operation still active)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isEditMode) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            enabled = idx > 0,
                                            onClick = {
                                                if (idx > 0) {
                                                    val item = workingOrder.removeAt(idx)
                                                    workingOrder.add(idx - 1, item)
                                                }
                                            },
                                            modifier = Modifier.testTag("customizer_move_up_${widget.key}")
                                        ) {
                                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up")
                                        }
                                        IconButton(
                                            enabled = idx < workingOrder.lastIndex,
                                            onClick = {
                                                if (idx < workingOrder.lastIndex) {
                                                    val item = workingOrder.removeAt(idx)
                                                    workingOrder.add(idx + 1, item)
                                                }
                                            },
                                            modifier = Modifier.testTag("customizer_move_down_${widget.key}")
                                        ) {
                                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down")
                                        }
                                        Switch(
                                            checked = isVisible,
                                            onCheckedChange = { checked ->
                                                hiddenSet = if (checked) hiddenSet - widget else hiddenSet + widget
                                            },
                                            modifier = Modifier.testTag("customizer_toggle_${widget.key}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
