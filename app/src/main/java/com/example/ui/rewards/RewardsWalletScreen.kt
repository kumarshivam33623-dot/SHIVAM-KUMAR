package com.example.ui.rewards

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Loyalty
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LoyaltyTransaction
import com.example.data.PricingCalculator
import com.example.data.STORE_LAT
import com.example.data.STORE_LNG
import com.example.data.SavedAddress
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.google.android.gms.location.LocationServices
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun RewardsWalletScreen(
    profile: UserProfile?,
    walletTx: List<WalletTransaction>,
    loyaltyTx: List<LoyaltyTransaction>,
    addresses: List<SavedAddress>,
    rewardCelebrationMessage: String?,
    isBusy: Boolean,
    onClaimRewardBox: () -> Unit,
    onDismissCelebration: () -> Unit,
    onSaveAddress: (String?, String, String, String, Double, Double, Double, Boolean) -> Unit,
    onDeleteAddress: (String) -> Unit
) {
    var showAddAddressDialog by remember { mutableStateOf(false) }

    val ordersCount = profile?.completedOrdersCount ?: 0L
    val cycleProgress = (ordersCount % 6L).toInt()
    val unclaimedBoxes = profile?.unclaimedRewardBoxes ?: 0L
    val walletBalance = profile?.walletBalance ?: 0.0
    val loyaltyPoints = profile?.loyaltyPoints ?: 0L

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 6th-Order Mystery Offer Box Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_reward_box_1797271136639,
                            contentDescription = "6th Order Mystery Reward Box",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "EVERY 6TH ORDER REWARD BOX",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (unclaimedBoxes > 0) {
                                "$unclaimedBoxes Mystery Box Ready to Open!"
                            } else {
                                "${6 - cycleProgress} more orders to unlock your Mystery Box"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Every 6th completed Kirana order unlocks a surprise box packed with instant Wallet Cashback (₹45–₹125) or Bonus Loyalty Points!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        // 6-Order Stamp Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            (1..6).forEach { step ->
                                val filled = unclaimedBoxes > 0 || step <= cycleProgress
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (filled) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (step == 6) {
                                        Icon(
                                            Icons.Rounded.CardGiftcard,
                                            contentDescription = "6th order gift",
                                            tint = if (filled) Color(0xFFFDE68A) else MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "$step",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (filled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onClaimRewardBox,
                            enabled = unclaimedBoxes > 0 && !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("claim_reward_box_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.CardGiftcard, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (unclaimedBoxes > 0) "Open Mystery Box Now!" else "Complete 6 Orders to Unlock"
                            )
                        }
                    }
                }
            }
        }

        // 2. Chhota Bazaar Wallet Card (Strict Wallet-Only Refund Policy)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF14532D), Color(0xFF0F3D21))
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color(0xFFFDE68A))
                        Spacer(Modifier.width(8.dp))
                        Text("Chhota Bazaar Wallet", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Text(
                        text = "₹${String.format(Locale.US, "%.2f", walletBalance)}",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Surface(
                        color = Color(0x33FFFFFF),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Return refunds credit strictly to Wallet (not bank) for instant grocery checkout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE7F6EC),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Wallet Transaction Ledger
        item {
            Text("Wallet History (${walletTx.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (walletTx.isEmpty()) {
            item {
                Text(
                    "No wallet transactions yet. Cashback from Mystery Boxes and order returns appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(walletTx.take(10), key = { it.id }) { tx ->
                val isCredit = tx.type.startsWith("CREDIT") || tx.type == "ADMIN_CREDIT"
                LedgerRowCard(
                    title = tx.description,
                    subtitle = tx.createdAt?.toDate()?.let { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it) } ?: "Recent",
                    amountText = "${if (isCredit) "+" else "-"}₹${String.format(Locale.US, "%.2f", tx.amount)}",
                    positive = isCredit
                )
            }
        }

        // 3. Loyalty Points Program Card & History
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Loyalty, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("Loyalty Points Program", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Earn 2 pts per ₹100 spent • Redeem 1 pt = ₹1 at checkout",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$loyaltyPoints pts", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Worth ₹$loyaltyPoints", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        item {
            Text("Loyalty Points History (${loyaltyTx.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (loyaltyTx.isEmpty()) {
            item {
                Text(
                    "Place your first Kirana order to start earning redeemable Loyalty Points!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(loyaltyTx.take(10), key = { it.id }) { tx ->
                val earned = tx.type != "REDEEMED_ORDER"
                LedgerRowCard(
                    title = tx.description,
                    subtitle = tx.createdAt?.toDate()?.let { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it) } ?: "Recent",
                    amountText = "${if (earned) "+" else "-"}${tx.points} pts",
                    positive = earned
                )
            }
        }

        // 4. Saved Delivery Addresses Manager
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Addresses (${addresses.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showAddAddressDialog = true },
                    modifier = Modifier.testTag("add_address_button")
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Address")
                }
            }
        }

        if (addresses.isEmpty()) {
            item {
                Text(
                    "Save your Home or Shop address to check 1 km Free Delivery eligibility automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(addresses, key = { it.id }) { addr ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(addr.label, style = MaterialTheme.typography.titleSmall)
                                Surface(
                                    color = if (addr.distanceKm <= 1.0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (addr.distanceKm <= 1.0) "FREE ≤ 1km" else "${addr.distanceKm} km • ₹${PricingCalculator.calculateDeliveryFee(addr.distanceKm).toInt()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(addr.fullAddress, style = MaterialTheme.typography.bodySmall)
                            if (addr.landmark.isNotBlank()) {
                                Text("Landmark: ${addr.landmark}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { onDeleteAddress(addr.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete address", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    // Mystery Box Celebration Dialog
    rewardCelebrationMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = onDismissCelebration,
            icon = { Icon(Icons.Rounded.Stars, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(36.dp)) },
            title = { Text("Mystery Box Unlocked!") },
            text = { Text(msg, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                Button(onClick = onDismissCelebration) {
                    Text("Awesome!")
                }
            }
        )
    }

    // Add Saved Address Dialog with GPS Distance Detection
    if (showAddAddressDialog) {
        AddAddressDialog(
            onDismiss = { showAddAddressDialog = false },
            onSave = { label, fullAddr, landmark, distKm, lat, lng ->
                onSaveAddress(null, label, fullAddr, landmark, distKm, lat, lng, addresses.isEmpty())
                showAddAddressDialog = false
            }
        )
    }
}

@Composable
private fun LedgerRowCard(
    title: String,
    subtitle: String,
    amountText: String,
    positive: Boolean
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun AddAddressDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double, Double) -> Unit
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf("Home") }
    var fullAddress by remember { mutableStateOf("") }
    var landmark by remember { mutableStateOf("") }
    var distanceInput by remember { mutableStateOf("0.8") }
    var lat by remember { mutableStateOf(STORE_LAT + 0.005) }
    var lng by remember { mutableStateOf(STORE_LNG + 0.004) }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    val fusedClient = remember(context) { LocationServices.getFusedLocationProviderClient(context) }

    fun fetchLocation() {
        gpsStatus = "Detecting GPS location..."
        fusedClient.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                lat = loc.latitude
                lng = loc.longitude
                val km = PricingCalculator.haversineKm(STORE_LAT, STORE_LNG, loc.latitude, loc.longitude)
                    .coerceIn(0.2, 25.0)
                distanceInput = km.toString()
                gpsStatus = "GPS locked! Distance from Chhota Bazaar: $km km"
            } else {
                gpsStatus = "No cached GPS fix — enter distance manually below."
            }
        }.addOnFailureListener {
            gpsStatus = "GPS unavailable — enter distance manually below."
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchLocation() else gpsStatus = "Location permission denied; enter distance manually."
    }

    val parsedDist = distanceInput.toDoubleOrNull()?.coerceIn(0.1, 50.0) ?: 1.0
    val feePreview = PricingCalculator.calculateDeliveryFee(parsedDist)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Delivery Address") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) fetchLocation() else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Current GPS Location")
                }
                if (gpsStatus != null) {
                    Text(gpsStatus.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (Home / Shop / Office)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullAddress,
                    onValueChange = { fullAddress = it },
                    label = { Text("Complete Street & House Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = landmark,
                    onValueChange = { landmark = it },
                    label = { Text("Nearby Landmark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = distanceInput,
                    onValueChange = { distanceInput = it },
                    label = { Text("Distance from Store (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = if (feePreview == 0.0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (feePreview == 0.0) "Eligible for FREE Delivery (within 1 km)!" else "Estimated Delivery Fee: ₹${feePreview.toInt()} (${parsedDist} km)",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullAddress.trim().length >= 5) {
                        onSave(label, fullAddress, landmark, parsedDist, lat, lng)
                    }
                },
                enabled = fullAddress.trim().length >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Save Address")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
