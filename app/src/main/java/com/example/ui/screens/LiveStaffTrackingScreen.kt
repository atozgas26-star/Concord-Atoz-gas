package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GpsTrackingConfigEntity
import com.example.data.model.UserRole
import com.example.data.repository.GpsIndicatorColor
import com.example.data.repository.LiveFleetTrackingSnapshot
import com.example.data.repository.LiveStaffTrackingCardModel
import com.example.i18n.StrKey
import com.example.i18n.tr
import com.example.ui.components.DateSelectorBar
import com.example.ui.theme.BrandGreenPrimary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalElectricBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FleetTrackingFilter { ALL, ACTIVE, OFFLINE, VEHICLES }

/**
 * Module 9: C&A GAS Live Staff & Fleet GPS Tracking Dashboard.
 * - Admin: Full live fleet map, route history, alerts, and privacy/retention configuration.
 * - Owner: Strictly View-Only monitoring access (cannot modify GPS settings or purge records).
 * - Staff: NEVER permitted to view other staff locations (can only view their own status).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStaffTrackingScreen(
    viewerRole: UserRole,
    currentUserId: Long,
    selectedDate: String,
    snapshot: LiveFleetTrackingSnapshot,
    gpsConfig: GpsTrackingConfigEntity,
    onDateSelected: (String) -> Unit,
    onUpdateGpsConfig: (GpsTrackingConfigEntity) -> Unit,
    onPurgeExpiredHistory: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val isAdmin = viewerRole == UserRole.ADMIN
    val isReadOnly = viewerRole.isReadOnlyRole
    var filter by remember { mutableStateOf(FleetTrackingFilter.ALL) }
    var selectedStaffId by remember { mutableStateOf<Long?>(null) }
    var showRouteModal by remember { mutableStateOf(false) }
    var showPrivacyConfigDialog by remember { mutableStateOf(false) }
    val timeFormat = remember { SimpleDateFormat("hh:mm:ss a", Locale.US) }

    // Role isolation: Staff can ONLY see their own tracking record
    val authorizedCards = remember(snapshot.staffCards, viewerRole, currentUserId) {
        if (viewerRole == UserRole.STAFF) {
            snapshot.staffCards.filter { it.staffId == currentUserId }
        } else {
            snapshot.staffCards
        }
    }

    val filteredCards = remember(authorizedCards, filter) {
        when (filter) {
            FleetTrackingFilter.ALL -> authorizedCards
            FleetTrackingFilter.ACTIVE -> authorizedCards.filter { it.indicator == GpsIndicatorColor.GREEN || it.indicator == GpsIndicatorColor.YELLOW }
            FleetTrackingFilter.OFFLINE -> authorizedCards.filter { it.indicator == GpsIndicatorColor.GREY || it.indicator == GpsIndicatorColor.RED }
            FleetTrackingFilter.VEHICLES -> authorizedCards.sortedBy { it.vehicleName }
        }
    }

    val selectedStaff = remember(authorizedCards, selectedStaffId) {
        authorizedCards.firstOrNull { it.staffId == selectedStaffId } ?: authorizedCards.firstOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = tr(StrKey.GPS_LIVE_TRACKING_TITLE),
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (isReadOnly) "${tr(StrKey.OWNER_READ_ONLY_BADGE)} • $selectedDate" else "Duty-Hours Transparent Fleet GPS • $selectedDate",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("live_gps_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr(StrKey.BACK_LABEL))
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showPrivacyConfigDialog = true },
                            modifier = Modifier.testTag("live_gps_settings_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "GPS Privacy & Retention Settings")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("live_gps_tracking_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top KPI Strip: Online, Offline, Active Deliveries
            item(key = "live_gps_kpi_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GpsKpiPill(
                        label = tr(StrKey.GPS_ONLINE_COUNT),
                        value = snapshot.onlineCount.toString(),
                        color = BrandGreenPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gps_kpi_online")
                    )
                    GpsKpiPill(
                        label = tr(StrKey.GPS_OFFLINE_COUNT),
                        value = snapshot.offlineCount.toString(),
                        color = Color(0xFF64748B),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gps_kpi_offline")
                    )
                    GpsKpiPill(
                        label = tr(StrKey.GPS_ACTIVE_DELIVERY_COUNT),
                        value = snapshot.activeDeliveryCount.toString(),
                        color = RoyalElectricBlue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gps_kpi_active_delivery")
                    )
                }
            }

            // Date Filter Bar (Route History date filtering)
            item(key = "live_gps_date_filter") {
                DateSelectorBar(
                    selectedDate = selectedDate,
                    onDateSelected = onDateSelected,
                    midnightSurface = LocalIsDarkTheme.current,
                    modifier = Modifier.testTag("live_gps_date_selector")
                )
            }

            // View Filters (All, Active, Offline, Vehicles)
            if (viewerRole != UserRole.STAFF) {
                item(key = "live_gps_filter_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filter == FleetTrackingFilter.ALL,
                            onClick = { filter = FleetTrackingFilter.ALL },
                            label = { Text(tr(StrKey.GPS_FILTER_ALL)) },
                            modifier = Modifier.testTag("gps_filter_all")
                        )
                        FilterChip(
                            selected = filter == FleetTrackingFilter.ACTIVE,
                            onClick = { filter = FleetTrackingFilter.ACTIVE },
                            label = { Text(tr(StrKey.GPS_FILTER_ACTIVE)) },
                            modifier = Modifier.testTag("gps_filter_active")
                        )
                        FilterChip(
                            selected = filter == FleetTrackingFilter.OFFLINE,
                            onClick = { filter = FleetTrackingFilter.OFFLINE },
                            label = { Text(tr(StrKey.GPS_FILTER_OFFLINE)) },
                            modifier = Modifier.testTag("gps_filter_offline")
                        )
                        FilterChip(
                            selected = filter == FleetTrackingFilter.VEHICLES,
                            onClick = { filter = FleetTrackingFilter.VEHICLES },
                            label = { Text(tr(StrKey.GPS_FILTER_VEHICLE)) },
                            modifier = Modifier.testTag("gps_filter_vehicles")
                        )
                    }
                }
            }

            // Interactive Fleet Map Canvas + Staff/Vehicle Markers + Recorded Route Polyline
            item(key = "live_gps_interactive_map") {
                LiveFleetCanvasMap(
                    cards = filteredCards,
                    selectedStaff = selectedStaff,
                    onSelectStaff = { selectedStaffId = it.staffId }
                )
            }

            // Selected Staff Detail Panel
            if (selectedStaff != null) {
                item(key = "live_gps_selected_detail") {
                    val indColor = indicatorToColor(selectedStaff.indicator)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.3.dp, indColor.copy(alpha = 0.55f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gps_selected_staff_detail_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${selectedStaff.staffName} (${selectedStaff.employeeCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "Vehicle: ${selectedStaff.vehicleName} • ${selectedStaff.dutyStatus}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = indColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = indicatorToLabel(selectedStaff.indicator),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = indColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${tr(StrKey.GPS_LAST_UPDATED)}: ${
                                    if (selectedStaff.lastUpdatedMs > 0L) timeFormat.format(Date(selectedStaff.lastUpdatedMs)) else "No GPS fix recorded"
                                }${if (selectedStaff.isStale && selectedStaff.lastUpdatedMs > 0L) " (Last Known — Not Live)" else ""}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "${tr(StrKey.GPS_ACCURACY)}: ${
                                    if (selectedStaff.accuracyMeters > 0f) "±${selectedStaff.accuracyMeters.toInt()}m" else "N/A"
                                } • Recorded Route: ${selectedStaff.routePointsToday.size} pts (${selectedStaff.distanceKmToday} km)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (selectedStaff.latitude != null && selectedStaff.longitude != null) {
                                Text(
                                    text = "Coords: ${String.format(Locale.US, "%.5f", selectedStaff.latitude)}, ${String.format(Locale.US, "%.5f", selectedStaff.longitude)} • Activity: ${selectedStaff.deliveryStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalElectricBlue
                                )
                            }
                            selectedStaff.openAlertMessage?.let { alertMsg ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ErrorDarkRed.copy(alpha = 0.12f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = ErrorDarkRed, modifier = Modifier.size(16.dp))
                                        Text(alertMsg, style = MaterialTheme.typography.labelSmall, color = ErrorDarkRed, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showRouteModal = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("gps_view_route_btn")
                            ) {
                                Icon(Icons.Default.Route, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${tr(StrKey.GPS_VIEW_ROUTE)} (${selectedStaff.routePointsToday.size} GPS points)", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Bottom Section: Staff List with Status, Last Update Time, View Route
            item(key = "live_gps_staff_list_header") {
                Text(
                    text = "Fleet & Staff Status (${filteredCards.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            items(filteredCards, key = { "gps_staff_${it.staffId}" }) { card ->
                val indColor = indicatorToColor(card.indicator)
                val isSelected = selectedStaff?.staffId == card.staffId
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) RoyalElectricBlue else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedStaffId = card.staffId }
                        .testTag("gps_staff_list_item_${card.staffId}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(indColor)
                            )
                            Column {
                                Text(
                                    text = "${card.staffName} • ${card.vehicleName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${indicatorToLabel(card.indicator)} • ${
                                        if (card.lastUpdatedMs > 0L) timeFormat.format(Date(card.lastUpdatedMs)) else "No fix"
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                selectedStaffId = card.staffId
                                showRouteModal = true
                            },
                            modifier = Modifier.testTag("gps_staff_view_route_${card.staffId}")
                        ) {
                            Text(tr(StrKey.GPS_VIEW_ROUTE), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Transparent Privacy Notice Footer
            item(key = "live_gps_privacy_notice") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RoyalElectricBlue.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gps_privacy_notice_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = RoyalElectricBlue)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tr(StrKey.GPS_PRIVACY_NOTICE_TITLE),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${tr(StrKey.GPS_PRIVACY_NOTICE_BODY)} Retention policy: ${gpsConfig.retentionDays} days.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Route History Modal (strictly recorded GPS timeline)
    if (showRouteModal && selectedStaff != null) {
        AlertDialog(
            onDismissRequest = { showRouteModal = false },
            title = {
                Text(
                    text = "${tr(StrKey.GPS_ROUTE_HISTORY)} • ${selectedStaff.staffName}",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Vehicle: ${selectedStaff.vehicleName} • Distance: ${selectedStaff.distanceKmToday} km",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = RoyalElectricBlue
                    )
                    Text(
                        text = "Route Start: ${if (selectedStaff.trackingStartedAtMs > 0L) timeFormat.format(Date(selectedStaff.trackingStartedAtMs)) else "N/A"} • End: ${if (selectedStaff.trackingStoppedAtMs > 0L) timeFormat.format(Date(selectedStaff.trackingStoppedAtMs)) else "Active"}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    if (selectedStaff.routePointsToday.isEmpty()) {
                        Text(
                            text = "No recorded GPS points for $selectedDate. Route history only shows actual recorded GPS points.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        selectedStaff.routePointsToday.takeLast(10).forEach { pt ->
                            Text(
                                text = "• ${timeFormat.format(Date(pt.recordedAtMs))} — ${String.format(Locale.US, "%.5f", pt.latitude)}, ${String.format(Locale.US, "%.5f", pt.longitude)} (±${pt.accuracyMeters.toInt()}m) [${pt.deliveryStatus}]",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRouteModal = false }) {
                    Text(tr(StrKey.CLOSE_LABEL), fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Admin-Only GPS Privacy & Retention Configuration Dialog
    if (showPrivacyConfigDialog && isAdmin) {
        var dutyEnabled by remember(gpsConfig) { mutableStateOf(gpsConfig.trackingEnabledDuringDuty) }
        var lunchEnabled by remember(gpsConfig) { mutableStateOf(gpsConfig.continueThroughLunchBreak) }
        var intervalSec by remember(gpsConfig) { mutableStateOf(gpsConfig.updateIntervalSeconds) }
        var retentionDays by remember(gpsConfig) { mutableStateOf(gpsConfig.retentionDays) }

        AlertDialog(
            onDismissRequest = { showPrivacyConfigDialog = false },
            title = { Text("GPS Privacy & Retention Controls", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Duty-Hours GPS Tracking", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Switch(checked = dutyEnabled, onCheckedChange = { dutyEnabled = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Continue During Lunch Break", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Disclosed transparently to Staff", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = lunchEnabled, onCheckedChange = { lunchEnabled = it })
                    }
                    Text("Update Interval", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 60).forEach { sec ->
                            FilterChip(selected = intervalSec == sec, onClick = { intervalSec = sec }, label = { Text("${sec}s") })
                        }
                    }
                    Text(tr(StrKey.GPS_RETENTION_DAYS), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90, 180).forEach { days ->
                            FilterChip(selected = retentionDays == days, onClick = { retentionDays = days }, label = { Text("${days}d") })
                        }
                    }
                    OutlinedButton(onClick = onPurgeExpiredHistory, modifier = Modifier.fillMaxWidth()) {
                        Text("Purge Expired Locations Now", color = MetallicOrange, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateGpsConfig(
                            gpsConfig.copy(
                                trackingEnabledDuringDuty = dutyEnabled,
                                continueThroughLunchBreak = lunchEnabled,
                                updateIntervalSeconds = intervalSec,
                                retentionDays = retentionDays
                            )
                        )
                        showPrivacyConfigDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGreenPrimary)
                ) {
                    Text(tr(StrKey.CUSTOMIZE_SAVE), fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrivacyConfigDialog = false }) {
                    Text(tr(StrKey.CLOSE_LABEL))
                }
            }
        )
    }
}

@Composable
private fun LiveFleetCanvasMap(
    cards: List<LiveStaffTrackingCardModel>,
    selectedStaff: LiveStaffTrackingCardModel?,
    onSelectStaff: (LiveStaffTrackingCardModel) -> Unit
) {
    val withCoords = remember(cards) { cards.filter { it.latitude != null && it.longitude != null } }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0A1D37),
        border = BorderStroke(1.3.dp, RoyalElectricBlue.copy(alpha = 0.55f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag("live_gps_interactive_map_canvas")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Grid lines
                val stepX = size.width / 6f
                val stepY = size.height / 4f
                for (i in 1..5) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(stepX * i, 0f),
                        end = Offset(stepX * i, size.height),
                        strokeWidth = 1f
                    )
                }
                for (j in 1..3) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, stepY * j),
                        end = Offset(size.width, stepY * j),
                        strokeWidth = 1f
                    )
                }

                // Compute bounding box from all real recorded GPS points
                val allPts = buildList {
                    withCoords.forEach { c -> add(c.latitude!! to c.longitude!!) }
                    selectedStaff?.routePointsToday?.forEach { pt -> add(pt.latitude to pt.longitude) }
                }
                if (allPts.isNotEmpty()) {
                    val minLat = allPts.minOf { it.first }
                    val maxLat = allPts.maxOf { it.first }
                    val minLon = allPts.minOf { it.second }
                    val maxLon = allPts.maxOf { it.second }
                    val latSpan = (maxLat - minLat).coerceAtLeast(0.005)
                    val lonSpan = (maxLon - minLon).coerceAtLeast(0.005)

                    fun project(lat: Double, lon: Double): Offset {
                        val pad = 34f
                        val x = pad + ((lon - minLon) / lonSpan).toFloat() * (size.width - pad * 2)
                        val y = size.height - pad - ((lat - minLat) / latSpan).toFloat() * (size.height - pad * 2)
                        return Offset(x.coerceIn(pad, size.width - pad), y.coerceIn(pad, size.height - pad))
                    }

                    // Draw recorded route polyline for selected staff
                    val route = selectedStaff?.routePointsToday.orEmpty()
                    if (route.size >= 2) {
                        val path = Path()
                        route.forEachIndexed { idx, pt ->
                            val o = project(pt.latitude, pt.longitude)
                            if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(listOf(RoyalElectricBlue, Color(0xFF38BDF8), MetallicOrange)),
                            style = Stroke(width = 5f)
                        )
                    }

                    // Draw color-coded live staff & vehicle markers
                    withCoords.forEach { card ->
                        val o = project(card.latitude!!, card.longitude!!)
                        val color = indicatorToColor(card.indicator)
                        val isSelected = selectedStaff?.staffId == card.staffId
                        drawCircle(color = color.copy(alpha = 0.25f), radius = if (isSelected) 24f else 16f, center = o)
                        drawCircle(color = color, radius = if (isSelected) 11f else 8f, center = o)
                        drawCircle(color = Color.White, radius = 3.5f, center = o)
                    }
                }
            }

            // Map Legend & Quick Marker Selector Overlay
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(999.dp), color = Color(0xCC0F172A)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = BrandGreenPrimary, modifier = Modifier.size(14.dp))
                            Text(
                                text = "UAE FLEET LIVE MAP (${withCoords.size} active markers)",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                if (withCoords.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No live GPS markers yet. Markers appear automatically once Staff punch in on duty.",
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cards.take(6).forEach { card ->
                        val c = indicatorToColor(card.indicator)
                        Surface(
                            onClick = { onSelectStaff(card) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selectedStaff?.staffId == card.staffId) RoyalElectricBlue else Color(0xCC0F172A),
                            border = BorderStroke(1.dp, c),
                            modifier = Modifier.testTag("gps_map_marker_chip_${card.staffId}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = c, modifier = Modifier.size(12.dp))
                                Text(
                                    text = card.vehicleName.ifBlank { card.staffName },
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsKpiPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = DeepNavyText, maxLines = 1)
        }
    }
}

private fun indicatorToColor(indicator: GpsIndicatorColor): Color = when (indicator) {
    GpsIndicatorColor.GREEN -> BrandGreenPrimary
    GpsIndicatorColor.YELLOW -> Color(0xFFEAB308)
    GpsIndicatorColor.GREY -> Color(0xFF64748B)
    GpsIndicatorColor.RED -> ErrorDarkRed
}

@Composable
private fun indicatorToLabel(indicator: GpsIndicatorColor): String = when (indicator) {
    GpsIndicatorColor.GREEN -> tr(StrKey.GPS_STATUS_GREEN_LIVE)
    GpsIndicatorColor.YELLOW -> tr(StrKey.GPS_STATUS_YELLOW_SIGNAL)
    GpsIndicatorColor.GREY -> tr(StrKey.GPS_STATUS_GREY_OFFLINE)
    GpsIndicatorColor.RED -> tr(StrKey.GPS_STATUS_RED_ERROR)
}
