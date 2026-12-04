package com.example.ui.components

import android.os.Bundle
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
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
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import java.util.Locale

data class MapFocusTarget(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

/**
 * Interactive Google Maps Fleet View for C&A GAS Smart Fleet 3.0 (Umm Al Quwain, UAE).
 * - Uses native Google Maps SDK MapView when BuildConfig.MAPS_API_KEY is configured.
 * - Falls back gracefully to a precision coordinate plotter (zero dummy GPS) in headless tests
 *   or before MAPS_API_KEY is added in the AI Studio Secrets panel.
 * - Always provides working OPEN MAP and NAVIGATE actions via GoogleMapsNavigator.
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var isSatellite by remember { mutableStateOf(false) }
    var zoomLevel by remember { mutableFloatStateOf(12.5f) }
    var googleMapRef by remember { mutableStateOf<GoogleMap?>(null) }

    val hasMapsApiKey = remember {
        val k = BuildConfig.MAPS_API_KEY.trim()
        k.isNotEmpty() && !k.startsWith("YOUR_") && !k.equals("placeholder", ignoreCase = true)
    }

    val focusLat = selectedTarget?.latitude ?: storeLat
    val focusLng = selectedTarget?.longitude ?: storeLng
    val focusLabel = selectedTarget?.label ?: storeName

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
            // Map Header Bar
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
                        text = "${String.format(Locale.US, "%.5f", focusLat)}, ${String.format(Locale.US, "%.5f", focusLng)} • ${if (isSatellite) "Satellite" else "Normal"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DarkSlateSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { isSatellite = !isSatellite },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSatellite) RoyalElectricBlue else ElectricBlueSoft,
                        modifier = Modifier.testTag("map_toggle_satellite_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = "Toggle Map Layer",
                                tint = if (isSatellite) Color.White else RoyalElectricBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isSatellite) "Sat" else "Map",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSatellite) Color.White else RoyalElectricBlue
                            )
                        }
                    }
                }
            }

            // Interactive Map Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .background(if (isSatellite) DeepNavyText else ElectricBlueSoft)
            ) {
                if (hasMapsApiKey) {
                    val mapView = remember { MapView(context) }
                    DisposableEffect(lifecycleOwner, mapView) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_CREATE -> runCatching { mapView.onCreate(Bundle()) }
                                Lifecycle.Event.ON_START -> runCatching { mapView.onStart() }
                                Lifecycle.Event.ON_RESUME -> runCatching { mapView.onResume() }
                                Lifecycle.Event.ON_PAUSE -> runCatching { mapView.onPause() }
                                Lifecycle.Event.ON_STOP -> runCatching { mapView.onStop() }
                                Lifecycle.Event.ON_DESTROY -> runCatching { mapView.onDestroy() }
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    AndroidView(
                        factory = {
                            mapView.apply {
                                runCatching {
                                    getMapAsync { gMap ->
                                        googleMapRef = gMap
                                        gMap.uiSettings.isZoomControlsEnabled = false
                                        gMap.uiSettings.isCompassEnabled = true
                                        gMap.setOnMarkerClickListener { marker ->
                                            val vId = marker.tag as? Long
                                            if (vId != null) {
                                                vehicles.firstOrNull { it.vehicle.id == vId }?.let(onSelectVehicle)
                                            }
                                            false
                                        }
                                    }
                                }
                            }
                        },
                        update = { _ ->
                            val gMap = googleMapRef ?: return@AndroidView
                            gMap.mapType = if (isSatellite) GoogleMap.MAP_TYPE_HYBRID else GoogleMap.MAP_TYPE_NORMAL
                            gMap.clear()

                            // Store marker
                            gMap.addMarker(
                                MarkerOptions()
                                    .position(LatLng(storeLat, storeLng))
                                    .title(storeName)
                                    .snippet("C&A GAS Main Depot • Umm Al Quwain")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                            )

                            // Geofence circles
                            geofences.filter { it.isActive }.forEach { gf ->
                                gMap.addCircle(
                                    CircleOptions()
                                        .center(LatLng(gf.latitude, gf.longitude))
                                        .radius(gf.radiusMeters)
                                        .strokeWidth(3f)
                                        .strokeColor(if (gf.zoneType == "RESTRICTED") 0xFFB91C1C.toInt() else 0xFF1D63ED.toInt())
                                        .fillColor(if (gf.zoneType == "RESTRICTED") 0x22B91C1C else 0x221D63ED)
                                )
                            }

                            // Customer delivery markers (real coordinates only)
                            dispatches.filter { it.customerLat != null && it.customerLng != null }.forEach { disp ->
                                gMap.addMarker(
                                    MarkerOptions()
                                        .position(LatLng(disp.customerLat!!, disp.customerLng!!))
                                        .title(disp.customerName)
                                        .snippet("${disp.status} • ${disp.productSummary}")
                                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE))
                                )
                            }

                            // Live vehicles / staff markers (real GPS only)
                            vehicles.filter { it.latitude != null && it.longitude != null }.forEach { v ->
                                val hue = when (v.computedStatus) {
                                    FleetVehicleStatus.EMERGENCY -> BitmapDescriptorFactory.HUE_RED
                                    FleetVehicleStatus.MOVING, FleetVehicleStatus.ON_DELIVERY -> BitmapDescriptorFactory.HUE_GREEN
                                    FleetVehicleStatus.MAINTENANCE -> BitmapDescriptorFactory.HUE_VIOLET
                                    else -> BitmapDescriptorFactory.HUE_BLUE
                                }
                                val marker = gMap.addMarker(
                                    MarkerOptions()
                                        .position(LatLng(v.latitude!!, v.longitude!!))
                                        .title("${v.vehicle.name} (${v.assignedStaffName})")
                                        .snippet("${v.computedStatus.label} • ${v.speedKmh} km/h • ±${v.accuracyMeters.toInt()}m")
                                        .icon(BitmapDescriptorFactory.defaultMarker(hue))
                                )
                                marker?.tag = v.vehicle.id
                            }

                            // Route polyline (real recorded points)
                            if (routePoints.size >= 2) {
                                val poly = PolylineOptions()
                                    .width(7f)
                                    .color(0xFF1D63ED.toInt())
                                routePoints.forEach { pt -> poly.add(LatLng(pt.latitude, pt.longitude)) }
                                gMap.addPolyline(poly)
                            }

                            gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(focusLat, focusLng), zoomLevel))
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // Precision Real-Coordinate Plotter when MAPS_API_KEY is not yet configured in Secrets
                    PrecisionGeoFallbackCanvas(
                        storeLat = storeLat,
                        storeLng = storeLng,
                        vehicles = vehicles,
                        geofences = geofences,
                        dispatches = dispatches,
                        routePoints = routePoints,
                        isSatellite = isSatellite,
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
                            text = "Add MAPS_API_KEY in Secrets for live Google Maps tiles • OPEN MAP works now",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepNavyText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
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
                            googleMapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(storeLat, storeLng), 13f))
                        }
                    )
                }
            }

            // Legend + Working OPEN MAP / NAVIGATE Buttons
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
private fun PrecisionGeoFallbackCanvas(
    storeLat: Double,
    storeLng: Double,
    vehicles: List<VehicleLiveOverview>,
    geofences: List<FleetGeofenceEntity>,
    dispatches: List<FleetDispatchAssignmentEntity>,
    routePoints: List<OfflineGpsSyncQueueEntity>,
    isSatellite: Boolean,
    zoomLevel: Float,
    modifier: Modifier = Modifier
) {
    val gridColor = if (isSatellite) Color.White.copy(alpha = 0.14f) else RoyalElectricBlue.copy(alpha = 0.12f)
    Canvas(modifier = modifier) {
        val step = size.width / 8f
        for (i in 1..7) {
            drawLine(gridColor, Offset(step * i, 0f), Offset(step * i, size.height), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, (size.height / 5f) * i), Offset(size.width, (size.height / 5f) * i), strokeWidth = 1f)
        }

        val spanDeg = (0.14 / (zoomLevel / 12f)).coerceIn(0.015, 0.5)
        fun project(lat: Double, lng: Double): Offset {
            val nx = ((lng - (storeLng - spanDeg)) / (spanDeg * 2.0)).toFloat().coerceIn(0.06f, 0.94f)
            val ny = (1.0 - ((lat - (storeLat - spanDeg)) / (spanDeg * 2.0))).toFloat().coerceIn(0.08f, 0.92f)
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
