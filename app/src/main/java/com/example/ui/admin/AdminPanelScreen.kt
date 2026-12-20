package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Category
import com.example.data.DeliveryBoy
import com.example.data.Order
import com.example.data.Product
import com.example.data.SupportTicket
import com.example.data.UserProfile
import com.example.ui.orders.StatusBadge
import com.example.util.OrderBillSmsHelper
import com.example.util.PdfSalesReportExporter
import com.example.viewmodel.AiBannerState
import com.example.viewmodel.AiTextState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    orders: List<Order>,
    products: List<Product>,
    categories: List<Category>,
    customers: List<UserProfile>,
    deliveryBoys: List<DeliveryBoy>,
    supportTickets: List<SupportTicket>,
    aiInsightsState: AiTextState,
    aiBannerState: AiBannerState,
    isBusy: Boolean,
    onBack: () -> Unit,
    onLockAdmin: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveCategory: (String?, String, String, Long, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveProduct: (String?, String, String, String, String, String, Double, Double, Long, String, Boolean) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSaveDeliveryBoy: (String?, String, String, String, Boolean) -> Unit,
    onDeleteDeliveryBoy: (String) -> Unit,
    onUpdateOrder: (Order, String, DeliveryBoy?) -> Unit,
    onTrackOrderLive: (Order) -> Unit,
    onResolveTicket: (String) -> Unit,
    onOpenTicket: (SupportTicket) -> Unit,
    onGenerateInsights: () -> Unit,
    onGenerateBanner: (String, String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    val sections = listOf("Dashboard", "Orders", "Inventory", "Categories", "Riders", "Customers", "Support")

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }

    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    var editingBoy by remember { mutableStateOf<DeliveryBoy?>(null) }
    var showBoyDialog by remember { mutableStateOf(false) }

    var pendingDeleteProduct by remember { mutableStateOf<Product?>(null) }
    var pendingDeleteCategory by remember { mutableStateOf<Category?>(null) }
    var pendingDeleteBoy by remember { mutableStateOf<DeliveryBoy?>(null) }

    BackHandler(enabled = true) {
        when {
            pendingDeleteProduct != null -> pendingDeleteProduct = null
            pendingDeleteCategory != null -> pendingDeleteCategory = null
            pendingDeleteBoy != null -> pendingDeleteBoy = null
            showProductDialog -> showProductDialog = false
            showCategoryDialog -> showCategoryDialog = false
            showBoyDialog -> showBoyDialog = false
            selectedSection != 0 -> selectedSection = 0
            else -> onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "Chhota Bazaar Admin",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Secured • ${com.example.data.BOOTSTRAPPED_ADMIN_EMAIL}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to Store")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onLockAdmin,
                        modifier = Modifier.testTag("lock_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Lock Admin Portal",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sections.indices.toList()) { idx ->
                    FilterChip(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        label = { Text(sections[idx]) },
                        modifier = Modifier.testTag("admin_tab_${sections[idx].lowercase()}")
                    )
                }
            }

            when (selectedSection) {
                0 -> AdminDashboardTab(
                    orders = orders,
                    products = products,
                    customers = customers,
                    aiInsightsState = aiInsightsState,
                    aiBannerState = aiBannerState,
                    isBusy = isBusy,
                    onExportPdf = {
                        PdfSalesReportExporter.exportAndShare(context, orders, customers.size, products.size)
                            .onSuccess { file -> onShowMessage("Sales Report PDF saved: ${file.name}") }
                            .onFailure { err -> onShowMessage(err.localizedMessage ?: "PDF export failed") }
                    },
                    onSeedCatalog = onSeedCatalog,
                    onGenerateInsights = onGenerateInsights,
                    onGenerateBanner = onGenerateBanner
                )

                1 -> AdminOrdersTab(
                    orders = orders,
                    customers = customers,
                    deliveryBoys = deliveryBoys,
                    onUpdateOrder = onUpdateOrder,
                    onTrackOrderLive = onTrackOrderLive,
                    onSendBillSms = { order, phone ->
                        val text = OrderBillSmsHelper.formatBillFromOrder(order, phone)
                        OrderBillSmsHelper.launchSmsComposer(context, phone, text)
                    }
                )

                2 -> AdminInventoryTab(
                    products = products,
                    onAddProduct = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    onEditProduct = {
                        editingProduct = it
                        showProductDialog = true
                    },
                    onDeleteProduct = { prodId ->
                        pendingDeleteProduct = products.firstOrNull { it.id == prodId }
                    }
                )

                3 -> AdminCategoriesTab(
                    categories = categories,
                    onAddCategory = {
                        editingCategory = null
                        showCategoryDialog = true
                    },
                    onEditCategory = {
                        editingCategory = it
                        showCategoryDialog = true
                    },
                    onDeleteCategory = { catId ->
                        pendingDeleteCategory = categories.firstOrNull { it.id == catId }
                    }
                )

                4 -> AdminDeliveryBoysTab(
                    boys = deliveryBoys,
                    orders = orders,
                    onAddBoy = {
                        editingBoy = null
                        showBoyDialog = true
                    },
                    onEditBoy = {
                        editingBoy = it
                        showBoyDialog = true
                    },
                    onDeleteBoy = { boyId ->
                        pendingDeleteBoy = deliveryBoys.firstOrNull { it.id == boyId }
                    },
                    onTrackBoyOrder = onTrackOrderLive
                )

                5 -> AdminCustomersTab(customers = customers)

                6 -> AdminSupportTab(
                    tickets = supportTickets,
                    onOpenTicket = onOpenTicket,
                    onResolveTicket = onResolveTicket
                )
            }
        }
    }

    if (showProductDialog) {
        ProductEditorDialog(
            initial = editingProduct,
            categories = categories,
            onDismiss = { showProductDialog = false },
            onSave = { name, desc, catId, catName, unit, price, mrp, stock, tag, active ->
                onSaveProduct(editingProduct?.id, name, desc, catId, catName, unit, price, mrp, stock, tag, active)
                showProductDialog = false
            }
        )
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(
            initial = editingCategory,
            onDismiss = { showCategoryDialog = false },
            onSave = { name, icon, sort, active ->
                onSaveCategory(editingCategory?.id, name, icon, sort, active)
                showCategoryDialog = false
            }
        )
    }

    if (showBoyDialog) {
        DeliveryBoyEditorDialog(
            initial = editingBoy,
            onDismiss = { showBoyDialog = false },
            onSave = { name, phone, vehicle, available ->
                onSaveDeliveryBoy(editingBoy?.id, name, phone, vehicle, available)
                showBoyDialog = false
            }
        )
    }

    pendingDeleteProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProduct = null },
            title = { Text("Delete Product?") },
            text = { Text("Remove \"${product.name}\" from store inventory? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(product.id)
                        pendingDeleteProduct = null
                    },
                    modifier = Modifier.testTag("confirm_delete_product_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProduct = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteCategory?.let { category ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCategory = null },
            title = { Text("Delete Category?") },
            text = { Text("Remove category \"${category.name}\"? Existing products keep their history.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(category.id)
                        pendingDeleteCategory = null
                    },
                    modifier = Modifier.testTag("confirm_delete_category_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCategory = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteBoy?.let { boy ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBoy = null },
            title = { Text("Remove Delivery Rider?") },
            text = { Text("Remove \"${boy.name}\" (${boy.phone}) from the rider roster?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDeliveryBoy(boy.id)
                        pendingDeleteBoy = null
                    },
                    modifier = Modifier.testTag("confirm_delete_rider_button")
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBoy = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminDashboardTab(
    orders: List<Order>,
    products: List<Product>,
    customers: List<UserProfile>,
    aiInsightsState: AiTextState,
    aiBannerState: AiBannerState,
    isBusy: Boolean,
    onExportPdf: () -> Unit,
    onSeedCatalog: () -> Unit,
    onGenerateInsights: () -> Unit,
    onGenerateBanner: (String, String, String) -> Unit
) {
    val activeOrders = orders.filter { it.status != "CANCELLED" && it.status != "RETURNED" }
    val revenue = activeOrders.sumOf { it.totalAmount + it.walletUsed }
    val lowStockCount = products.count { it.stock <= 10 }

    var bannerPrompt by remember { mutableStateOf("Festive Diwali Kirana Mega Sale: Extra 5% off above Rs 1111 and Free 1km Delivery") }
    var selectedAspect by remember { mutableStateOf("16:9") }
    var selectedSize by remember { mutableStateOf("1K") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Revenue", "₹${String.format(Locale.US, "%.0f", revenue)}", Modifier.weight(1f))
                KpiCard("Orders", "${orders.size}", Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Customers", "${customers.size}", Modifier.weight(1f))
                KpiCard("Low Stock", "$lowStockCount SKUs", Modifier.weight(1f))
            }
        }

        // Export Sales Report PDF + Starter Seed
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Store Operations & Reports", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_pdf_sales_report_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Sales Report (PDF)")
                    }
                    OutlinedButton(
                        onClick = onSeedCatalog,
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Seed / Restock 16 Kirana Starter Products")
                    }
                }
            }
        }

        // AI Store Strategist Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("AI Kirana Business Analyst", style = MaterialTheme.typography.titleMedium)
                    }
                    Button(onClick = onGenerateInsights, modifier = Modifier.fillMaxWidth()) {
                        Text("Analyze Sales, Stock & Retention")
                    }
                    when (aiInsightsState) {
                        is AiTextState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        is AiTextState.Streaming -> Text(aiInsightsState.text, style = MaterialTheme.typography.bodySmall)
                        is AiTextState.Success -> Text(aiInsightsState.text, style = MaterialTheme.typography.bodySmall)
                        is AiTextState.Error -> Text(aiInsightsState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        AiTextState.Idle -> Text("Tap above to get live Gemini recommendations for your Chhota Bazaar inventory.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // AI Store Promo Banner Studio (Nano Banana 2.1 with Size & Aspect Ratio controls)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AI Store Promo Banner Studio", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = bannerPrompt,
                        onValueChange = { bannerPrompt = it },
                        label = { Text("Offer poster description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                    Text("Aspect Ratio:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("16:9", "4:3", "1:1", "3:4", "9:16")) { ratio ->
                            FilterChip(
                                selected = selectedAspect == ratio,
                                onClick = { selectedAspect = ratio },
                                label = { Text(ratio) }
                            )
                        }
                    }
                    Text("Resolution:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1K", "2K", "4K").forEach { sz ->
                            FilterChip(
                                selected = selectedSize == sz,
                                onClick = { selectedSize = sz },
                                label = { Text(sz) }
                            )
                        }
                    }
                    Button(
                        onClick = { onGenerateBanner(bannerPrompt, selectedAspect, selectedSize) },
                        enabled = aiBannerState !is AiBannerState.Loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Generate Offer Banner ($selectedSize • $selectedAspect)")
                    }
                    when (aiBannerState) {
                        is AiBannerState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                                Text("Generating promo artwork (30–60s)...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiBannerState.Success -> {
                            Image(
                                bitmap = aiBannerState.bitmap.asImageBitmap(),
                                contentDescription = "Generated Chhota Bazaar promo banner",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        is AiBannerState.Error -> {
                            Text(aiBannerState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        AiBannerState.Idle -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun AdminOrdersTab(
    orders: List<Order>,
    customers: List<UserProfile>,
    deliveryBoys: List<DeliveryBoy>,
    onUpdateOrder: (Order, String, DeliveryBoy?) -> Unit,
    onTrackOrderLive: (Order) -> Unit,
    onSendBillSms: (Order, String) -> Unit
) {
    val phoneByUid = remember(customers) { customers.associate { it.userId to it.phone } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (orders.isEmpty()) {
            item { Text("No orders placed yet.", style = MaterialTheme.typography.bodyMedium) }
        }
        items(orders, key = { it.id }) { order ->
            val customerPhone = phoneByUid[order.userId].orEmpty()
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Order #${order.id.take(6)} • ${order.customerName}", style = MaterialTheme.typography.titleSmall)
                            Text("₹${String.format(Locale.US, "%.2f", order.totalAmount)} • ${order.paymentMethod} • ${order.distanceKm} km", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusBadge(order.status)
                    }
                    Text(order.deliveryAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (order.deliveryBoyName.isNotBlank()) {
                        Text("Assigned Rider: ${order.deliveryBoyName} (${order.deliveryBoyPhone})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }

                    // Status Progression Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("PACKED", "OUT_FOR_DELIVERY", "DELIVERED")) { nextStatus ->
                            FilterChip(
                                selected = order.status == nextStatus,
                                onClick = {
                                    val autoBoy = deliveryBoys.firstOrNull { it.available } ?: deliveryBoys.firstOrNull()
                                    onUpdateOrder(order, nextStatus, if (nextStatus == "OUT_FOR_DELIVERY") autoBoy else null)
                                },
                                label = { Text(nextStatus.replace("_", " ")) }
                            )
                        }
                    }

                    // Assign Specific Rider
                    if (deliveryBoys.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(deliveryBoys, key = { it.id }) { boy ->
                                OutlinedButton(
                                    onClick = { onUpdateOrder(order, "OUT_FOR_DELIVERY", boy) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Assign ${boy.name}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onTrackOrderLive(order) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_track_live_map_${order.id}")
                    ) {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Track / Broadcast Live Play Services GPS")
                    }

                    OutlinedButton(
                        onClick = { onSendBillSms(order, customerPhone) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Full Bill SMS${if (customerPhone.isNotBlank()) " ($customerPhone)" else ""}")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminInventoryTab(
    products: List<Product>,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onAddProduct,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_add_product_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add New Kirana Product")
            }
        }
        items(products, key = { it.id }) { p ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall)
                        Text("${p.categoryName} • ${p.unit} • Stock: ${p.stock}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${p.price.toInt()} (MRP ₹${p.mrp.toInt()})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onEditProduct(p) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit product")
                    }
                    IconButton(onClick = { onDeleteProduct(p.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete product", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCategoriesTab(
    categories: List<Category>,
    onAddCategory: () -> Unit,
    onEditCategory: (Category) -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onAddCategory, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Category")
            }
        }
        items(categories, key = { it.id }) { cat ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall)
                        Text("Order: ${cat.sortOrder} • ${if (cat.active) "Active" else "Hidden"}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onEditCategory(cat) }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit category") }
                    IconButton(onClick = { onDeleteCategory(cat.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun AdminDeliveryBoysTab(
    boys: List<DeliveryBoy>,
    orders: List<Order>,
    onAddBoy: () -> Unit,
    onEditBoy: (DeliveryBoy) -> Unit,
    onDeleteBoy: (String) -> Unit,
    onTrackBoyOrder: (Order) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(onClick = onAddBoy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add Delivery Boy")
            }
        }
        items(boys, key = { it.id }) { boy ->
            val assignedOrder = orders.firstOrNull {
                it.deliveryBoyId == boy.id && it.status in listOf("PLACED", "PACKED", "OUT_FOR_DELIVERY")
            } ?: orders.firstOrNull { it.status in listOf("PLACED", "PACKED", "OUT_FOR_DELIVERY") }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(boy.name, style = MaterialTheme.typography.titleSmall)
                            Text("${boy.phone} • ${boy.vehicleNumber}", style = MaterialTheme.typography.bodySmall)
                            Text(if (boy.available) "Available" else "Busy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onEditBoy(boy) }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit rider") }
                        IconButton(onClick = { onDeleteBoy(boy.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete rider", tint = MaterialTheme.colorScheme.error) }
                    }
                    if (assignedOrder != null) {
                        OutlinedButton(
                            onClick = { onTrackBoyOrder(assignedOrder) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_rider_track_btn_${boy.id}")
                        ) {
                            Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Live GPS Map (#${assignedOrder.id.take(6).uppercase()})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCustomersTab(customers: List<UserProfile>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(customers, key = { it.id }) { c ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                    Text("${c.email} ${if (c.phone.isNotBlank()) "• ${c.phone}" else ""}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        "Orders: ${c.completedOrdersCount}  •  Wallet: ₹${String.format(Locale.US, "%.2f", c.walletBalance)}  •  Points: ${c.loyaltyPoints}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminSupportTab(
    tickets: List<SupportTicket>,
    onOpenTicket: (SupportTicket) -> Unit,
    onResolveTicket: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (tickets.isEmpty()) {
            item { Text("No customer support tickets yet.", style = MaterialTheme.typography.bodyMedium) }
        }
        items(tickets, key = { it.id }) { ticket ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                            Text("Customer: ${ticket.customerName} • Order #${ticket.orderId.take(6)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
                            Text(ticket.status, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenTicket(ticket) }) { Text("Reply in Chat") }
                        if (ticket.status == "OPEN") {
                            OutlinedButton(onClick = { onResolveTicket(ticket.id) }) { Text("Mark Resolved") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double, Double, Long, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var unit by remember { mutableStateOf(initial?.unit ?: "1 kg") }
    var price by remember { mutableStateOf(initial?.price?.toInt()?.toString() ?: "") }
    var mrp by remember { mutableStateOf(initial?.mrp?.toInt()?.toString() ?: "") }
    var stock by remember { mutableStateOf(initial?.stock?.toString() ?: "25") }
    var selectedCat by remember { mutableStateOf(categories.firstOrNull { it.id == initial?.categoryId } ?: categories.firstOrNull()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Kirana Product" else "Edit Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2)
                OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Pack Size (e.g. 1 kg, 500 g)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text("MRP ₹") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Stock Units") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                if (categories.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(categories, key = { it.id }) { c ->
                            FilterChip(selected = selectedCat?.id == c.id, onClick = { selectedCat = c }, label = { Text(c.name) })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Visible in Store")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pVal = price.toDoubleOrNull() ?: return@Button
                    val mVal = mrp.toDoubleOrNull() ?: pVal
                    val sVal = stock.toLongOrNull() ?: 10L
                    onSave(
                        name, desc,
                        selectedCat?.id ?: "cat_general",
                        selectedCat?.name ?: "Kirana Essentials",
                        unit, pVal, maxOf(pVal, mVal), sVal,
                        selectedCat?.iconName ?: "basket",
                        active
                    )
                },
                enabled = name.isNotBlank() && (price.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CategoryEditorDialog(
    initial: Category?,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var iconName by remember { mutableStateOf(initial?.iconName ?: "grain") }
    var sortOrder by remember { mutableStateOf((initial?.sortOrder ?: 1L).toString()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") }, singleLine = true)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("grain", "spice", "dairy", "snack", "clean", "care")) { tag ->
                        FilterChip(selected = iconName == tag, onClick = { iconName = tag }, label = { Text(tag) })
                    }
                }
                OutlinedTextField(value = sortOrder, onValueChange = { sortOrder = it }, label = { Text("Display Order") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, iconName, sortOrder.toLongOrNull() ?: 0L, active) },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun DeliveryBoyEditorDialog(
    initial: DeliveryBoy?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phone.orEmpty()) }
    var vehicle by remember { mutableStateOf(initial?.vehicleNumber.orEmpty()) }
    var available by remember { mutableStateOf(initial?.available ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Delivery Boy" else "Edit Delivery Boy") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = vehicle, onValueChange = { vehicle = it }, label = { Text("Vehicle Number") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Available for Delivery")
                    Switch(checked = available, onCheckedChange = { available = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, vehicle, available) },
                enabled = name.isNotBlank() && phone.length >= 5
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
