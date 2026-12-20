package com.example.ui.orders

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DeliveryBoy
import com.example.data.Order
import com.example.data.PricingCalculator
import com.example.data.STORE_LAT
import com.example.data.STORE_LNG
import com.example.util.PlayServicesLocationState
import com.example.util.PlayServicesLocationTracker
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveDeliveryTrackingScreen(
    order: Order,
    allActiveOrders: List<Order>,
    isAdmin: Boolean,
    deliveryBoys: List<DeliveryBoy>,
    isBusy: Boolean,
    onSelectOrder: (Order) -> Unit,
    onBack: () -> Unit,
    onUpdateOrderStatus: (Order, String, DeliveryBoy?) -> Unit,
    onBroadcastRiderLocation: (orderId: String, lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(PlayServicesLocationTracker.hasLocationPermission(context))
    }
    var locationState by remember {
        mutableStateOf<PlayServicesLocationState>(
            if (hasLocationPermission) PlayServicesLocationState.Locating
            else PlayServicesLocationState.PermissionRequired
        )
    }
    var broadcastLiveGps by remember { mutableStateOf(false) }
    var lastBroadcastMillis by remember { mutableLongStateOf(0L) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted || PlayServicesLocationTracker.hasLocationPermission(context)
        if (!hasLocationPermission) {
            locationState = PlayServicesLocationState.PermissionRequired
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            locationState = PlayServicesLocationState.PermissionRequired
        } else {
            PlayServicesLocationTracker.observeLiveLocation(context, intervalMillis = 3_000L)
                .collect { state ->
                    locationState = state
                }
        }
    }

    // Stream live Google Play services coordinates to the order when Admin toggles Broadcast Mode
    LaunchedEffect(broadcastLiveGps, locationState, order.id, isAdmin) {
        if (isAdmin && broadcastLiveGps && locationState is PlayServicesLocationState.Active) {
            val active = locationState as PlayServicesLocationState.Active
            val now = System.currentTimeMillis()
            if (now - lastBroadcastMillis >= 4_000L) {
                lastBroadcastMillis = now
                onBroadcastRiderLocation(order.id, active.latitude, active.longitude)
            }
        }
    }

    BackHandler(enabled = true) {
        onBack()
    }

    val riderLat = order.riderLat.takeIf { it != 0.0 } ?: STORE_LAT
    val riderLng = order.riderLng.takeIf { it != 0.0 } ?: STORE_LNG
    val destLat = order.destLat.takeIf { it != 0.0 } ?: (STORE_LAT + 0.008)
    val destLng = order.destLng.takeIf { it != 0.0 } ?: (STORE_LNG + 0.007)

    val storeToDestKm = remember(destLat, destLng, order.distanceKm) {
        val computed = PricingCalculator.haversineKm(STORE_LAT, STORE_LNG, destLat, destLng)
        max(order.distanceKm, computed).takeIf { order.distanceKm > 0.0 } ?: computed
    }
    val riderToDestKm = remember(riderLat, riderLng, destLat, destLng, order.status) {
        if (order.status == "DELIVERED") 0.0
        else PricingCalculator.haversineKm(riderLat, riderLng, destLat, destLng)
    }
    val riderToStoreKm = remember(riderLat, riderLng) {
        PricingCalculator.haversineKm(STORE_LAT, STORE_LNG, riderLat, riderLng)
    }
    val liveEtaMins = remember(riderToDestKm, order.status) {
        when (order.status) {
            "DELIVERED", "CANCELLED", "RETURNED" -> 0
            "OUT_FOR_DELIVERY" -> max(2, (riderToDestKm * 4.5).roundToInt())
            "PACKED" -> max(5, (riderToDestKm * 5.0 + 4).roundToInt())
            else -> max(8, (riderToDestKm * 5.5 + 8).roundToInt())
        }
    }
    val activeDeviceLoc = locationState as? PlayServicesLocationState.Active
    val deviceToRiderKm = remember(activeDeviceLoc, riderLat, riderLng) {
        activeDeviceLoc?.let {
            PricingCalculator.haversineKm(it.latitude, it.longitude, riderLat, riderLng)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("live_map_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back from live map"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Live GPS Delivery Map",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Order #${order.id.take(6).uppercase()} • Google Play services",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    StatusBadge(order.status)
                    Spacer(Modifier.width(12.dp))
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (allActiveOrders.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(allActiveOrders, key = { it.id }) { candidate ->
                            FilterChip(
                                selected = candidate.id == order.id,
                                onClick = {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                    onSelectOrder(candidate)
                                },
                                label = {
                                    Text("#${candidate.id.take(6).uppercase()} • ${candidate.distanceKm} km")
                                },
                                modifier = Modifier.testTag("switch_track_order_${candidate.id}")
                            )
                        }
                    }
                }
            }

            // Google Play Services Live Location Status Card
            item {
                PlayServicesStatusCard(
                    state = locationState,
                    deviceToRiderKm = deviceToRiderKm,
                    onRequestPermission = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            }

            // Interactive Distance-Based Geo-Projected Live Map Canvas
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(310.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFFEAF5EC))
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        zoomScale = (zoomScale * zoom).coerceIn(0.75f, 3.5f)
                                        panOffset = Offset(
                                            x = (panOffset.x + pan.x).coerceIn(-350f, 350f),
                                            y = (panOffset.y + pan.y).coerceIn(-350f, 350f)
                                        )
                                    }
                                }
                        ) {
                            LiveGeoMapCanvas(
                                storeLat = STORE_LAT,
                                storeLng = STORE_LNG,
                                riderLat = riderLat,
                                riderLng = riderLng,
                                destLat = destLat,
                                destLng = destLng,
                                deviceLat = activeDeviceLoc?.latitude,
                                deviceLng = activeDeviceLoc?.longitude,
                                zoomScale = zoomScale,
                                panOffset = panOffset,
                                modifier = Modifier.fillMaxSize()
                            )

                            // Top-left distance zone & fee pill
                            Surface(
                                color = Color(0xEEFFFFFF),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text(
                                        text = if (order.distanceKm <= 1.0) "0–1 km FREE Delivery Zone"
                                        else "Distance Fee Tier: ${order.distanceKm} km",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF14532D)
                                    )
                                    Text(
                                        text = if (order.status == "DELIVERED") "Delivered at customer doorstep"
                                        else "Rider $riderToDestKm km from drop • ETA ~$liveEtaMins min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF335C41)
                                    )
                                }
                            }

                            // Top-right Zoom & Recenter Controls (48dp touch targets)
                            Column(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = Color(0xEEFFFFFF),
                                    shape = CircleShape,
                                    shadowElevation = 2.dp
                                ) {
                                    IconButton(
                                        onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(3.5f) },
                                        modifier = Modifier.testTag("map_zoom_in_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Zoom in map",
                                            tint = Color(0xFF14532D),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0xEEFFFFFF),
                                    shape = CircleShape,
                                    shadowElevation = 2.dp
                                ) {
                                    IconButton(
                                        onClick = { zoomScale = (zoomScale - 0.35f).coerceAtLeast(0.75f) },
                                        modifier = Modifier.testTag("map_zoom_out_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Remove,
                                            contentDescription = "Zoom out map",
                                            tint = Color(0xFF14532D),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = Color(0xEEFFFFFF),
                                    shape = CircleShape,
                                    shadowElevation = 2.dp
                                ) {
                                    IconButton(
                                        onClick = {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        },
                                        modifier = Modifier.testTag("map_recenter_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.MyLocation,
                                            contentDescription = "Recenter live map",
                                            tint = Color(0xFF14532D),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom-left Legend Strip
                            Surface(
                                color = Color(0xDD14532D),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Green: Store • Orange: Delivery Boy • Red: Home${if (activeDeviceLoc != null) " • Blue: Your GPS" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // Distance Telemetry Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryTile(
                                label = "Rider -> Drop",
                                value = if (order.status == "DELIVERED") "0.0 km" else "$riderToDestKm km",
                                sublabel = if (order.status == "DELIVERED") "Delivered" else "ETA ~$liveEtaMins min",
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryTile(
                                label = "Store -> Drop",
                                value = "$storeToDestKm km",
                                sublabel = if (order.deliveryFee == 0.0) "FREE (<=1 km)" else "Fee ₹${order.deliveryFee.toInt()}",
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryTile(
                                label = "Rider Covered",
                                value = "$riderToStoreKm km",
                                sublabel = "${String.format(Locale.US, "%.3f", riderLat)}, ${String.format(Locale.US, "%.3f", riderLng)}",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Delivery Boy Contact + Turn-by-Turn Google Maps Navigation
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = order.deliveryBoyName.ifBlank { "Chhota Bazaar Dispatch Queue" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (order.deliveryBoyPhone.isNotBlank()) {
                                        "Mobile: ${order.deliveryBoyPhone} • Drop: ${order.deliveryAddress}"
                                    } else {
                                        "Drop: ${order.deliveryAddress}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val geoUri = Uri.parse(
                                        "geo:$riderLat,$riderLng?q=$destLat,$destLng(Chhota+Bazaar+Delivery)"
                                    )
                                    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                    runCatching { context.startActivity(mapIntent) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("open_google_maps_button")
                            ) {
                                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Google Maps")
                            }

                            if (order.deliveryBoyPhone.isNotBlank()) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.deliveryBoyPhone}"))
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("live_map_call_rider_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Call Rider")
                                }
                            }
                        }
                    }
                }
            }

            // Admin / Rider Controls: Broadcast Real Play Services GPS + Status Progression
            if (isAdmin) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Delivery Boy Live GPS Broadcast", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Stream your Play Services GPS coordinates live to this order every 4s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = broadcastLiveGps,
                                    onCheckedChange = { checked ->
                                        if (checked && !hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                        broadcastLiveGps = checked
                                    },
                                    modifier = Modifier.testTag("broadcast_rider_gps_switch")
                                )
                            }

                            if (activeDeviceLoc != null) {
                                OutlinedButton(
                                    onClick = {
                                        onBroadcastRiderLocation(order.id, activeDeviceLoc.latitude, activeDeviceLoc.longitude)
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("push_rider_gps_once_button")
                                ) {
                                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Push Current Play Services GPS Now")
                                }
                            }

                            Text("Quick Order Status Update:", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf("PACKED", "OUT_FOR_DELIVERY", "DELIVERED")) { nextStatus ->
                                    FilterChip(
                                        selected = order.status == nextStatus,
                                        onClick = {
                                            val autoBoy = deliveryBoys.firstOrNull { it.available } ?: deliveryBoys.firstOrNull()
                                            onUpdateOrderStatus(
                                                order,
                                                nextStatus,
                                                if (nextStatus == "OUT_FOR_DELIVERY" && order.deliveryBoyId.isBlank()) autoBoy else null
                                            )
                                        },
                                        label = { Text(nextStatus.replace("_", " ")) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Route Waypoints Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WaypointRow(
                            icon = Icons.Rounded.Storefront,
                            tint = MaterialTheme.colorScheme.primary,
                            title = "Chhota Bazaar Store (0.0 km)",
                            subtitle = String.format(Locale.US, "Lat %.4f, Lng %.4f", STORE_LAT, STORE_LNG)
                        )
                        WaypointRow(
                            icon = Icons.Rounded.LocalShipping,
                            tint = MaterialTheme.colorScheme.secondary,
                            title = "Delivery Partner (${riderToStoreKm} km out)",
                            subtitle = String.format(Locale.US, "Lat %.4f, Lng %.4f", riderLat, riderLng)
                        )
                        WaypointRow(
                            icon = Icons.Rounded.LocationOn,
                            tint = MaterialTheme.colorScheme.tertiary,
                            title = "${order.customerName} (${order.distanceKm} km)",
                            subtitle = order.deliveryAddress
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayServicesStatusCard(
    state: PlayServicesLocationState,
    deviceToRiderKm: Double?,
    onRequestPermission: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (state) {
                is PlayServicesLocationState.Active -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                is PlayServicesLocationState.PermissionRequired -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                is PlayServicesLocationState.PlayServicesUnavailable,
                is PlayServicesLocationState.GpsError -> MaterialTheme.colorScheme.errorContainer
                PlayServicesLocationState.Locating -> MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                when (state) {
                    PlayServicesLocationState.Locating -> {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    }
                    is PlayServicesLocationState.Active -> {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Play Services GPS active",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    else -> {
                        Icon(
                            Icons.Rounded.GpsFixed,
                            contentDescription = "Google Play services location",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    val title = when (state) {
                        PlayServicesLocationState.PermissionRequired -> "Enable Google Play services GPS"
                        is PlayServicesLocationState.PlayServicesUnavailable -> "Play services Unavailable"
                        PlayServicesLocationState.Locating -> "Acquiring Play services GPS fix..."
                        is PlayServicesLocationState.Active -> "Play Services GPS Active (±${state.accuracyMeters.roundToInt()}m)"
                        is PlayServicesLocationState.GpsError -> "Device GPS Paused"
                    }
                    val subtitle = when (state) {
                        PlayServicesLocationState.PermissionRequired ->
                            "Grant Location permission to measure live distance between you and the delivery boy."
                        is PlayServicesLocationState.PlayServicesUnavailable -> state.message
                        PlayServicesLocationState.Locating ->
                            "Connecting to FusedLocationProviderClient high-accuracy updates..."
                        is PlayServicesLocationState.Active ->
                            "Your GPS is ${deviceToRiderKm ?: 0.0} km from rider • Speed ${state.speedKmh} km/h"
                        is PlayServicesLocationState.GpsError -> state.message
                    }
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (state is PlayServicesLocationState.PermissionRequired) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("grant_play_services_gps_button")
                ) {
                    Text("Enable")
                }
            }
        }
    }
}

@Composable
private fun LiveGeoMapCanvas(
    storeLat: Double,
    storeLng: Double,
    riderLat: Double,
    riderLng: Double,
    destLat: Double,
    destLng: Double,
    deviceLat: Double?,
    deviceLng: Double?,
    zoomScale: Float,
    panOffset: Offset,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "riderBeaconPulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseFraction"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val centerCanvas = Offset(w / 2f, h / 2f) + panOffset

        // Convert lat/lng into local km coordinates centered around Store anchor
        val cosLat = cos(Math.toRadians(storeLat)).coerceAtLeast(0.2)
        fun toKmOffset(lat: Double, lng: Double): Offset {
            val dxKm = ((lng - storeLng) * 111.32 * cosLat).toFloat()
            val dyKm = -((lat - storeLat) * 110.574).toFloat() // North is up (-Y)
            return Offset(dxKm, dyKm)
        }

        val storeKm = Offset.Zero
        val destKm = toKmOffset(destLat, destLng)
        val riderKm = toKmOffset(riderLat, riderLng)
        val deviceKm = if (deviceLat != null && deviceLng != null) toKmOffset(deviceLat, deviceLng) else null

        val allPts = listOfNotNull(storeKm, destKm, riderKm, deviceKm)
        val minX = allPts.minOf { it.x }
        val maxX = allPts.maxOf { it.x }
        val minY = allPts.minOf { it.y }
        val maxY = allPts.maxOf { it.y }

        val spanX = max(1.6f, (maxX - minX) * 1.45f)
        val spanY = max(1.6f, (maxY - minY) * 1.45f)
        val midKm = Offset((minX + maxX) / 2f, (minY + maxY) / 2f)

        val basePixelsPerKm = minOf(w / spanX, h / spanY) * 0.85f
        val pxPerKm = basePixelsPerKm * zoomScale

        fun project(kmPt: Offset): Offset {
            return Offset(
                x = centerCanvas.x + (kmPt.x - midKm.x) * pxPerKm,
                y = centerCanvas.y + (kmPt.y - midKm.y) * pxPerKm
            )
        }

        val storePx = project(storeKm)
        val destPx = project(destKm)
        val riderPx = project(riderKm)
        val devicePx = deviceKm?.let { project(it) }

        // Background neighborhood grid
        val gridColor = Color(0xFFD2E6D6)
        val gridStep = (0.5f * pxPerKm).coerceIn(28f, 160f)
        var gx = ((centerCanvas.x % gridStep) + gridStep) % gridStep
        while (gx < w) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 2f)
            gx += gridStep
        }
        var gy = ((centerCanvas.y % gridStep) + gridStep) % gridStep
        while (gy < h) {
            drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 2f)
            gy += gridStep
        }

        // True-scale Distance Rings centered at Chhota Bazaar Store (1 km FREE, 2 km, 3 km)
        val oneKmRadiusPx = 1.0f * pxPerKm
        drawCircle(
            color = primaryColor.copy(alpha = 0.12f),
            radius = oneKmRadiusPx,
            center = storePx
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.50f),
            radius = oneKmRadiusPx,
            center = storePx,
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        )
        drawCircle(
            color = Color(0xFF7FA389).copy(alpha = 0.35f),
            radius = 2.0f * pxPerKm,
            center = storePx,
            style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 12f)))
        )
        drawCircle(
            color = Color(0xFF7FA389).copy(alpha = 0.25f),
            radius = 3.0f * pxPerKm,
            center = storePx,
            style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 12f)))
        )

        // Planned route (Store -> Destination)
        drawLine(
            color = Color(0xFF94A3B8),
            start = storePx,
            end = destPx,
            strokeWidth = 7f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))
        )
        // Traveled route (Store -> Rider)
        drawLine(
            color = primaryColor,
            start = storePx,
            end = riderPx,
            strokeWidth = 9f,
            cap = StrokeCap.Round
        )
        // Remaining rider-to-drop leg highlight
        val distRiderDestPx = sqrt(
            (destPx.x - riderPx.x) * (destPx.x - riderPx.x) +
                (destPx.y - riderPx.y) * (destPx.y - riderPx.y)
        )
        if (distRiderDestPx > 12f) {
            drawLine(
                color = secondaryColor.copy(alpha = 0.75f),
                start = riderPx,
                end = destPx,
                strokeWidth = 5f,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            )
        }

        // Play Services Live Device Blue GPS Dot (only when within reasonable 25km range or projected)
        if (devicePx != null) {
            drawCircle(
                color = Color(0xFF1D4ED8).copy(alpha = 0.16f),
                radius = 36f,
                center = devicePx
            )
            drawCircle(color = Color.White, radius = 14f, center = devicePx)
            drawCircle(color = Color(0xFF2563EB), radius = 10f, center = devicePx)
        }

        // Store Marker
        drawCircle(color = Color.White, radius = 20f, center = storePx)
        drawCircle(color = primaryColor, radius = 15f, center = storePx)
        drawCircle(color = Color.White, radius = 5f, center = storePx)

        // Destination Marker
        drawCircle(color = Color.White, radius = 20f, center = destPx)
        drawCircle(color = tertiaryColor, radius = 15f, center = destPx)
        drawCircle(color = Color.White, radius = 5f, center = destPx)

        // Animated Live Delivery Boy Beacon
        drawCircle(
            color = secondaryColor.copy(alpha = (1f - pulseFraction) * 0.45f),
            radius = 18f + pulseFraction * 36f,
            center = riderPx
        )
        drawCircle(color = Color.White, radius = 19f, center = riderPx)
        drawCircle(color = secondaryColor, radius = 14f, center = riderPx)
        drawCircle(color = Color.White, radius = 5f, center = riderPx)
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(sublabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun WaypointRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
