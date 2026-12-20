package com.example.ui.orders

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Order
import com.example.data.STORE_LAT
import com.example.data.STORE_LNG
import com.example.viewmodel.DataState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun OrdersTrackingScreen(
    ordersState: DataState<List<Order>>,
    currentUserId: String,
    customerPhone: String,
    isBusy: Boolean,
    onReturnOrderToWallet: (Order, String) -> Unit,
    onOpenHelpForOrder: (Order) -> Unit,
    onOpenLiveMap: (Order) -> Unit
) {
    val context = LocalContext.current
    var returnTargetOrder by remember { mutableStateOf<Order?>(null) }
    var returnReason by remember { mutableStateOf("") }

    val allOrders = (ordersState as? DataState.Success)?.data.orEmpty()
    val myOrders = remember(allOrders, currentUserId) {
        allOrders.filter { it.userId == currentUserId }
    }
    val activeTrackOrder = remember(myOrders) {
        myOrders.firstOrNull { it.status in listOf("PLACED", "PACKED", "OUT_FOR_DELIVERY") }
            ?: myOrders.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Live Delivery Tracking & Orders", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Track your Chhota Bazaar rider in real time • Returns refund strictly to Wallet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when (ordersState) {
            is DataState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataState.Error -> {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(ordersState.message, modifier = Modifier.padding(16.dp))
                    }
                }
            }
            is DataState.Success -> {
                if (myOrders.isEmpty()) {
                    item {
                        EmptyOrdersCard()
                    }
                } else {
                    if (activeTrackOrder != null) {
                        item {
                            LiveDeliveryMapCard(
                                order = activeTrackOrder,
                                onOpenLiveMap = { onOpenLiveMap(activeTrackOrder) },
                                onCallRider = { phone ->
                                    if (phone.isNotBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                        }
                                    }
                                }
                            )
                        }
                    }

                    item {
                        Text("Order History (${myOrders.size})", style = MaterialTheme.typography.titleMedium)
                    }

                    items(myOrders, key = { it.id }) { order ->
                        OrderHistoryCard(
                            order = order,
                            onLiveMapClick = { onOpenLiveMap(order) },
                            onSendBillSms = {
                                val billText = com.example.util.OrderBillSmsHelper.formatBillFromOrder(order, customerPhone)
                                com.example.util.OrderBillSmsHelper.launchSmsComposer(context, customerPhone, billText)
                            },
                            onReturnClick = {
                                returnTargetOrder = order
                                returnReason = ""
                            },
                            onHelpClick = { onOpenHelpForOrder(order) }
                        )
                    }
                }
            }
        }
    }

    // Wallet-Only Return Refund Dialog
    returnTargetOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { returnTargetOrder = null },
            icon = {
                Icon(
                    Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Return Order #${order.id.take(6)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Refund Policy: ₹${String.format(Locale.US, "%.2f", order.totalAmount)} will be credited strictly to your Chhota Bazaar Wallet (never to bank accounts) for instant use on your next Kirana order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = returnReason,
                        onValueChange = { returnReason = it },
                        label = { Text("Reason for return (e.g. damaged / missing item)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReturnOrderToWallet(order, returnReason)
                        returnTargetOrder = null
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("confirm_wallet_return_button")
                ) {
                    Text("Refund to Wallet")
                }
            },
            dismissButton = {
                TextButton(onClick = { returnTargetOrder = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LiveDeliveryMapCard(
    order: Order,
    onOpenLiveMap: () -> Unit,
    onCallRider: (String) -> Unit
) {
    val progress = when (order.status) {
        "PLACED" -> 0.12f
        "PACKED" -> 0.35f
        "OUT_FOR_DELIVERY" -> 0.72f
        "DELIVERED" -> 1.0f
        else -> 0.0f
    }
    val etaMinutes = when (order.status) {
        "PLACED" -> (12 + order.distanceKm * 4).toInt()
        "PACKED" -> (8 + order.distanceKm * 4).toInt()
        "OUT_FOR_DELIVERY" -> (3 + order.distanceKm * 2).toInt()
        "DELIVERED" -> 0
        else -> 0
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Order #${order.id.take(6)} • Live Map", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (order.status == "DELIVERED") "Delivered at your doorstep"
                        else if (order.status == "RETURNED") "Returned • Refunded to Wallet"
                        else "ETA ~$etaMinutes mins • ${order.distanceKm} km from Chhota Bazaar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(order.status)
            }

            // Interactive Neighborhood Map Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFEDF6EE))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val storePt = Offset(w * 0.16f, h * 0.72f)
                    val destPt = Offset(w * 0.84f, h * 0.28f)
                    val riderPt = Offset(
                        x = storePt.x + (destPt.x - storePt.x) * progress,
                        y = storePt.y + (destPt.y - storePt.y) * progress
                    )

                    // Subtle neighborhood road grid
                    val gridColor = Color(0xFFD5E8D8)
                    for (i in 1..5) {
                        val y = h * (i / 6f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 3f)
                    }
                    for (j in 1..6) {
                        val x = w * (j / 7f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 3f)
                    }

                    // 1 km FREE Delivery Radius Circle around Chhota Bazaar Store
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.12f),
                        radius = w * 0.28f,
                        center = storePt
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.45f),
                        radius = w * 0.28f,
                        center = storePt,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                        )
                    )

                    // Full planned route dashed line
                    drawLine(
                        color = Color(0xFF9CA3AF),
                        start = storePt,
                        end = destPt,
                        strokeWidth = 6f,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
                    )
                    // Completed route solid emerald line
                    drawLine(
                        color = primaryColor,
                        start = storePt,
                        end = riderPt,
                        strokeWidth = 8f,
                        cap = StrokeCap.Round
                    )

                    // Store pin
                    drawCircle(primaryColor, radius = 16f, center = storePt)
                    drawCircle(Color.White, radius = 6f, center = storePt)

                    // Destination home pin
                    drawCircle(tertiaryColor, radius = 16f, center = destPt)
                    drawCircle(Color.White, radius = 6f, center = destPt)

                    // Live Rider pulsing beacon
                    drawCircle(secondaryColor.copy(alpha = 0.30f), radius = 28f, center = riderPt)
                    drawCircle(secondaryColor, radius = 14f, center = riderPt)
                    drawCircle(Color.White, radius = 5f, center = riderPt)
                }

                // Map Legend Overlay Pills
                Surface(
                    color = Color(0xDDFFFFFF),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (order.distanceKm <= 1.0) "Inside 1 km FREE Zone" else "Distance: ${order.distanceKm} km",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF14532D),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    color = Color(0xDD14532D),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "GPS: ${String.format(Locale.US, "%.4f, %.4f", order.riderLat.takeIf { it != 0.0 } ?: STORE_LAT, order.riderLng.takeIf { it != 0.0 } ?: STORE_LNG)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Progress Stepper
            val steps = listOf("PLACED" to "Placed", "PACKED" to "Packed", "OUT_FOR_DELIVERY" to "On Way", "DELIVERED" to "Delivered")
            val activeIndex = steps.indexOfFirst { it.first == order.status }.coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                steps.forEachIndexed { idx, (_, label) ->
                    val reached = idx <= activeIndex && order.status != "CANCELLED"
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Assigned Delivery Boy Card
            if (order.deliveryBoyName.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Delivery Partner: ${order.deliveryBoyName}", style = MaterialTheme.typography.labelLarge)
                                Text(order.deliveryBoyPhone, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        OutlinedButton(onClick = { onCallRider(order.deliveryBoyPhone) }) {
                            Icon(Icons.Rounded.Call, contentDescription = "Call rider", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call")
                        }
                    }
                }
            }

            Button(
                onClick = onOpenLiveMap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_full_live_map_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open Full Play Services GPS Map")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderHistoryCard(
    order: Order,
    onLiveMapClick: () -> Unit,
    onSendBillSms: () -> Unit,
    onReturnClick: () -> Unit,
    onHelpClick: () -> Unit
) {
    val dateStr = order.createdAt?.toDate()?.let {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
    } ?: "Just now"

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Order #${order.id.take(6)}", style = MaterialTheme.typography.titleMedium)
                    Text("$dateStr • ${order.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusBadge(order.status)
            }

            Text(
                text = order.items.joinToString(" • ") { "${it.name} x${it.quantity}" },
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Deliver to: ${order.deliveryAddress} (${order.distanceKm} km)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Paid: ₹${String.format(Locale.US, "%.2f", order.totalAmount)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (order.bulkDiscount > 0) {
                        Text(
                            text = "Saved ₹${String.format(Locale.US, "%.2f", order.bulkDiscount)} (5% > ₹1,111)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (order.status == "RETURNED") {
                        Text(
                            text = "Refunded to Chhota Bazaar Wallet",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onLiveMapClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("order_live_map_btn_${order.id}")
                    ) {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Live Map", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onSendBillSms,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("order_bill_sms_btn_${order.id}")
                    ) {
                        Text("Bill SMS", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = onHelpClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("order_help_btn_${order.id}")
                    ) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Help", style = MaterialTheme.typography.labelSmall)
                    }
                    if (order.status == "DELIVERED") {
                        Button(
                            onClick = onReturnClick,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("order_return_btn_${order.id}")
                        ) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Return", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyOrdersCard() {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = R.drawable.img_delivery_banner_1797271138166,
                contentDescription = "Chhota Bazaar delivery rider illustration",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(8.dp))
                Text("No Orders Placed Yet", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Order your daily groceries from the Shop tab to watch your rider live on the map!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun StatusBadge(status: String) {
    val (bg, fg) = when (status) {
        "DELIVERED" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        "OUT_FOR_DELIVERY" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        "RETURNED" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "CANCELLED" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = status.replace("_", " "),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
