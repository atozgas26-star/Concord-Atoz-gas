package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FleetDispatchAssignmentEntity
import com.example.data.local.FleetGeofenceEntity
import com.example.data.local.OfflineGpsSyncQueueEntity
import com.example.data.repository.FleetVehicleStatus
import com.example.data.repository.VehicleLiveOverview
import com.example.location.GoogleMapsNavigator
import com.example.ui.theme.ChromeBorderLight
import com.example.ui.theme.DarkSlateSecondary
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.ErrorDarkRed
import com.example.ui.theme.GlossyCardWhite
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.RoyalElectricBlue
import com.example.ui.theme.SuccessDarkGreen
import java.util.Locale

data class MapFocusTarget(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Keyless Fleet Coordinate View for C&A GAS Smart Fleet (Umm Al Quwain, UAE).
 * - Requires ZERO Google Maps API key and ZERO Google Maps SDK dependency.
 * - Renders live GPS coordinates, geofences, customer dispatches, and recorded route polylines
 *   directly on a precision coordinate canvas.
 * - Launches keyless external map pin & turn-by-turn navigation links via [GoogleMapsNavigator].
 */
@Composable
fun SmartFleetGoogleMapCard(
    storeName: String,
    storeLat: Double,
    storeLng: Double,
    vehicles: List<VehicleLiveOverview>,
    geofences: List<FleetGeofenceEntity>,
    dispatches: List<FleetDispatchAssignmentEntity>,
    routePoints: List<OfflineGpsSyncQueueEntity>,
    selectedTarget: MapFocusTarget?,
    onSelectVehicle: (VehicleLiveOverview) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isDarkGrid by remember { mutableStateOf(false) }
    var zoomLevel by remember { mutableFloatStateOf(12.5f) }
    var centeredOnStore by remember { mutableStateOf(false) }

    val focusLat = if (centeredOnStore) storeLat else (selectedTarget?.latitude ?: storeLat)
    val focusLng = if (centeredOnStore) storeLng else (selectedTarget?.longitude ?: storeLng)
    val focusLabel = if (centeredOnStore) storeName else (selectedTarget?.label ?: storeName)
    val trackedVehicles = remember(vehicles) {
        vehicles.filter { it.latitude != null && it.longitude != null }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("smart_fleet_map_card"),
        shape = RoundedCornerShape(20.dp),
        color = GlossyCardWhite,
        border = BorderStroke(1.dp, ChromeBorderLight),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = focusLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.5f", focusLat)}, ${String.format(Locale.US, "%.5f", focusLng)} • ${if (isDarkGrid) "Night Grid" else "Live GPS"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { isDarkGrid = !isDarkGrid },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkGrid) RoyalElectricBlue else ElectricBlueSoft,
                        modifier = Modifier.testTag("map_toggle_satellite_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = "Toggle Coordinate Grid Theme",
                                tint = if (isDarkGrid) Color.White else RoyalElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isDarkGrid) "Dark" else "Grid",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkGrid) Color.White else RoyalElectricBlue
                            )
                        }
                    }
                }
            }

            // Keyless Live GPS Coordinate Plotter Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(if (isDarkGrid) DeepNavyText else ElectricBlueSoft)
            ) {
                PrecisionGeoPlotterCanvas(
                    centerLat = focusLat,
                    centerLng = focusLng,
                    storeLat = storeLat,
                    storeLng = storeLng,
                    vehicles = vehicles,
                    geofences = geofences,
                    dispatches = dispatches,
                    routePoints = routePoints,
                    isDarkGrid = isDarkGrid,
                    zoomLevel = zoomLevel,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = GlossyCardWhite.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ChromeBorderLight)
                ) {
                    Text(
                        text = "Live GPS Plotter • Tap OPEN MAP or NAVIGATE for external map",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeepNavyText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Zoom & Re-Center Controls
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MapControlFab(
                        icon = Icons.Default.Add,
                        contentDescription = "Zoom In",
                        testTag = "map_zoom_in_btn",
                        onClick = { zoomLevel = (zoomLevel + 1f).coerceAtMost(18f) }
                    )
                    MapControlFab(
                        icon = Icons.Default.Remove,
                        contentDescription = "Zoom Out",
                        testTag = "map_zoom_out_btn",
                        onClick = { zoomLevel = (zoomLevel - 1f).coerceAtLeast(8f) }
                    )
                    MapControlFab(
                        icon = Icons.Default.MyLocation,
                        contentDescription = "Center on Umm Al Quwain Store",
                        testTag = "map_center_store_btn",
                        onClick = {
                            zoomLevel = 13f
                            centeredOnStore = true
                        }
                    )
                }
            }

            // Interactive Tracked Vehicle Quick-Select Bar (replaces SDK marker click)
            if (trackedVehicles.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(trackedVehicles, key = { it.vehicle.id }) { vehicleOverview ->
                        val isFocused = !centeredOnStore && selectedTarget?.label == vehicleOverview.vehicle.name
                        FilterChip(
                            selected = isFocused,
                            onClick = {
                                centeredOnStore = false
                                onSelectVehicle(vehicleOverview)
                            },
                            label = {
                                Text(
                                    text = "${vehicleOverview.vehicle.name} • ${vehicleOverview.computedStatus.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalElectricBlue,
                                selectedLabelColor = Color.White,
                                containerColor = ElectricBlueSoft,
                                labelColor = DeepNavyText
                            ),
                            modifier = Modifier.testTag("fleet_map_vehicle_chip_${vehicleOverview.vehicle.id}")
                        )
                    }
                }
            }

            // Legend + Keyless External Map / Navigation Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapLegendDot(color = RoyalElectricBlue, label = "Store")
                    MapLegendDot(color = SuccessDarkGreen, label = "Live (${vehicles.count { it.latitude != null && !it.isStale }})")
                    MapLegendDot(color = MetallicOrange, label = "Customer")
                    MapLegendDot(color = ErrorDarkRed, label = "Alert")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            GoogleMapsNavigator.openLocationInGoogleMaps(
                                context = context,
                                latitude = focusLat,
                                longitude = focusLng,
                                label = focusLabel
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("fleet_open_google_map_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricBlue)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("OPEN MAP", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            GoogleMapsNavigator.openDirectionsInGoogleMaps(
                                context = context,
                                latitude = focusLat,
                                longitude = focusLng
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("fleet_navigate_google_map_btn"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MetallicOrange)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, tint = MetallicOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("NAVIGATE", fontWeight = FontWeight.Bold, color = MetallicOrange)
                    }
                }
            }
        }
    }
}

@Composable
private fun MapControlFab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = GlossyCardWhite.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, ChromeBorderLight),
        shadowElevation = 2.dp
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .testTag(testTag)
        ) {
            Icon(icon, contentDescription = contentDescription, tint = DeepNavyText, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = DarkSlateSecondary)
    }
}

@Composable
private fun PrecisionGeoPlotterCanvas(
    centerLat: Double,
    centerLng: Double,
    storeLat: Double,
    storeLng: Double,
    vehicles: List<VehicleLiveOverview>,
    geofences: List<FleetGeofenceEntity>,
    dispatches: List<FleetDispatchAssignmentEntity>,
    routePoints: List<OfflineGpsSyncQueueEntity>,
    isDarkGrid: Boolean,
    zoomLevel: Float,
    modifier: Modifier = Modifier
) {
    val gridColor = if (isDarkGrid) Color.White.copy(alpha = 0.14f) else RoyalElectricBlue.copy(alpha = 0.12f)
    Canvas(modifier = modifier) {
        val step = size.width / 8f
        for (i in 1..7) {
            drawLine(gridColor, Offset(step * i, 0f), Offset(step * i, size.height), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, (size.height / 5f) * i), Offset(size.width, (size.height / 5f) * i), strokeWidth = 1f)
        }

        val spanDeg = (0.14 / (zoomLevel / 12f)).coerceIn(0.015, 0.5)
        fun project(lat: Double, lng: Double): Offset {
            val nx = ((lng - (centerLng - spanDeg)) / (spanDeg * 2.0)).toFloat().coerceIn(0.06f, 0.94f)
            val ny = (1.0 - ((lat - (centerLat - spanDeg)) / (spanDeg * 2.0))).toFloat().coerceIn(0.08f, 0.92f)
            return Offset(nx * size.width, ny * size.height)
        }

        // Geofences
        geofences.filter { it.isActive }.forEach { gf ->
            val pt = project(gf.latitude, gf.longitude)
            val rPx = ((gf.radiusMeters / 111_000.0) / (spanDeg * 2.0) * size.width).toFloat().coerceIn(14f, 80f)
            val color = if (gf.zoneType == "RESTRICTED") ErrorDarkRed else RoyalElectricBlue
            drawCircle(color.copy(alpha = 0.14f), radius = rPx, center = pt)
            drawCircle(color, radius = rPx, center = pt, style = Stroke(width = 2.5f))
        }

        // Route polyline
        if (routePoints.size >= 2) {
            val path = Path()
            routePoints.forEachIndexed { idx, p ->
                val o = project(p.latitude, p.longitude)
                if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
            }
            drawPath(path, color = RoyalElectricBlue, style = Stroke(width = 5f))
        }

        // Umm Al Quwain Store Pin
        val storePt = project(storeLat, storeLng)
        drawCircle(Color.White, radius = 13f, center = storePt)
        drawCircle(RoyalElectricBlue, radius = 9f, center = storePt)

        // Customer Pins
        dispatches.filter { it.customerLat != null && it.customerLng != null }.forEach { d ->
            val p = project(d.customerLat!!, d.customerLng!!)
            drawCircle(Color.White, radius = 10f, center = p)
            drawCircle(MetallicOrange, radius = 7f, center = p)
        }

        // Live Vehicles / Staff Pins
        vehicles.filter { it.latitude != null && it.longitude != null }.forEach { v ->
            val p = project(v.latitude!!, v.longitude!!)
            val c = when (v.computedStatus) {
                FleetVehicleStatus.EMERGENCY -> ErrorDarkRed
                FleetVehicleStatus.MOVING, FleetVehicleStatus.ON_DELIVERY -> SuccessDarkGreen
                FleetVehicleStatus.MAINTENANCE -> MetallicOrange
                else -> RoyalElectricBlue
            }
            drawCircle(Color.White, radius = 12f, center = p)
            drawCircle(c, radius = 8.5f, center = p)
        }
    }
}
