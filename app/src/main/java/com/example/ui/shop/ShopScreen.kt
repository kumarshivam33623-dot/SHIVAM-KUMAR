package com.example.ui.shop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CartItem
import com.example.data.Category
import com.example.data.PaymentMethodOption
import com.example.data.PricingCalculator
import com.example.data.PricingSummary
import com.example.data.Product
import com.example.data.ProductReview
import com.example.data.SavedAddress
import com.example.data.UserProfile
import com.example.viewmodel.DataState
import java.util.Locale

fun categoryIconFor(tag: String): ImageVector = when (tag.lowercase()) {
    "grain", "rice" -> Icons.Rounded.Eco
    "spice", "oil" -> Icons.Rounded.WaterDrop
    "dairy" -> Icons.Rounded.LocalCafe
    "snack", "tea" -> Icons.Rounded.Coffee
    "clean", "household" -> Icons.Rounded.CleaningServices
    "care", "personal" -> Icons.Rounded.Face
    else -> Icons.Rounded.ShoppingBasket
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    categoriesState: DataState<List<Category>>,
    productsState: DataState<List<Product>>,
    cartQuantities: Map<String, Int>,
    cartItems: List<CartItem>,
    addresses: List<SavedAddress>,
    activeAddress: SavedAddress?,
    pricing: PricingSummary,
    redeemPoints: Boolean,
    useWallet: Boolean,
    selectedProductReviewsState: DataState<List<ProductReview>>,
    isBusy: Boolean,
    onIncrementCart: (Product) -> Unit,
    onDecrementCart: (String) -> Unit,
    onSelectAddress: (String) -> Unit,
    onToggleRedeemPoints: (Boolean) -> Unit,
    onToggleUseWallet: (Boolean) -> Unit,
    onOpenProductReviews: (String?) -> Unit,
    onSubmitReview: (String, Int, String) -> Unit,
    onPlaceOrder: (PaymentMethodOption, String, String, (String, Boolean, String) -> Unit) -> Unit,
    onSeedCatalog: () -> Unit,
    onNavigateToRewards: () -> Unit,
    onNavigateToOrders: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var detailProduct by remember { mutableStateOf<Product?>(null) }
    var showCheckoutSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = detailProduct != null || showCheckoutSheet) {
        when {
            showCheckoutSheet -> showCheckoutSheet = false
            detailProduct != null -> {
                detailProduct = null
                onOpenProductReviews(null)
            }
        }
    }

    val categories = (categoriesState as? DataState.Success)?.data.orEmpty()
    val allProducts = (productsState as? DataState.Success)?.data.orEmpty().filter { it.active }
    val filteredProducts = remember(allProducts, searchQuery, selectedCategoryId) {
        allProducts.filter { p ->
            val matchesCat = selectedCategoryId == null || p.categoryId == selectedCategoryId
            val matchesQuery = searchQuery.isBlank() ||
                p.name.contains(searchQuery, ignoreCase = true) ||
                p.categoryName.contains(searchQuery, ignoreCase = true) ||
                p.description.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    val totalCartCount = cartItems.sumOf { it.quantity }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (totalCartCount > 0) 96.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Store Banner with Live Offers
            item {
                HeroStoreCard(
                    profile = profile,
                    activeAddress = activeAddress,
                    onRewardsClick = onNavigateToRewards
                )
            }

            // 2. Live >Rs 1,111 Bulk 5% Discount Progress Banner
            item {
                BulkDiscountProgressCard(pricing = pricing)
            }

            // 3. Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search atta, dal, masala, oil, tea...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search groceries") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_search_input")
                )
            }

            // 4. Category Chips
            if (categories.isNotEmpty()) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null },
                                label = { Text("All Kirana") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Storefront,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                },
                                label = { Text(cat.name) },
                                leadingIcon = {
                                    Icon(
                                        categoryIconFor(cat.iconName),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }

            // 5. Catalog Grid / Loading / Error / Empty State
            when (productsState) {
                is DataState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is DataState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = productsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
                is DataState.Success -> {
                    if (filteredProducts.isEmpty()) {
                        item {
                            EmptyCatalogCard(
                                isAdmin = isAdmin,
                                hasFilter = searchQuery.isNotBlank() || selectedCategoryId != null,
                                isBusy = isBusy,
                                onSeedCatalog = onSeedCatalog
                            )
                        }
                    } else {
                        val rows = filteredProducts.chunked(2)
                        items(rows) { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowItems.forEach { product ->
                                    ProductTileCard(
                                        product = product,
                                        qtyInCart = cartQuantities[product.id] ?: 0,
                                        modifier = Modifier.weight(1f),
                                        onCardClick = {
                                            detailProduct = product
                                            onOpenProductReviews(product.id)
                                        },
                                        onIncrement = { onIncrementCart(product) },
                                        onDecrement = { onDecrementCart(product.id) }
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Cart Action Bar
        AnimatedVisibility(
            visible = totalCartCount > 0,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCheckoutSheet = true }
                    .testTag("open_checkout_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.ShoppingCart,
                                contentDescription = "Cart",
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "$totalCartCount items • ₹${String.format(Locale.US, "%.0f", pricing.payableAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = if (pricing.qualifiesForBulkDiscount) {
                                    "Extra 5% bulk discount applied!"
                                } else if (pricing.isFreeDeliveryZone) {
                                    "FREE delivery (within 1 km)"
                                } else {
                                    "Includes ₹${pricing.deliveryFee.toInt()} distance delivery"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Checkout",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    // Product Detail & Reviews Sheet
    detailProduct?.let { product ->
        ModalBottomSheet(
            onDismissRequest = {
                detailProduct = null
                onOpenProductReviews(null)
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ProductReviewsSheetContent(
                product = product,
                qtyInCart = cartQuantities[product.id] ?: 0,
                reviewsState = selectedProductReviewsState,
                isBusy = isBusy,
                onIncrement = { onIncrementCart(product) },
                onDecrement = { onDecrementCart(product.id) },
                onSubmitReview = { rating, comment -> onSubmitReview(product.id, rating, comment) }
            )
        }
    }

    // Checkout Sheet (Cash on Delivery Only)
    if (showCheckoutSheet && cartItems.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showCheckoutSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CheckoutSheetContent(
                profile = profile,
                cartItems = cartItems,
                addresses = addresses,
                activeAddress = activeAddress,
                pricing = pricing,
                redeemPoints = redeemPoints,
                useWallet = useWallet,
                isBusy = isBusy,
                onSelectAddress = onSelectAddress,
                onToggleRedeemPoints = onToggleRedeemPoints,
                onToggleUseWallet = onToggleUseWallet,
                onConfirmOrder = { method, ref, phone ->
                    onPlaceOrder(method, ref, phone) { _, _, _ ->
                        showCheckoutSheet = false
                        onNavigateToOrders()
                    }
                }
            )
        }
    }
}

@Composable
private fun HeroStoreCard(
    profile: UserProfile?,
    activeAddress: SavedAddress?,
    onRewardsClick: () -> Unit
) {
    val ordersCount = profile?.completedOrdersCount ?: 0L
    val progressInCycle = (ordersCount % 6L).toInt()
    val boxesReady = profile?.unclaimedRewardBoxes ?: 0L
    val dist = activeAddress?.distanceKm ?: 0.7

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_hero_kirana_1797271136806,
            contentDescription = "Chhota Bazaar daily kirana banner",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xEE0F3D21),
                            Color(0xBB14532D),
                            Color(0x3314532D)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = if (dist <= 1.0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (dist <= 1.0) "FREE Delivery (${dist} km)" else "${dist} km • ₹${PricingCalculator.calculateDeliveryFee(dist).toInt()} fee",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "Fresh Kirana at Your Doorstep",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "Extra 5% OFF above ₹1,111 • Loyalty points on every order",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE5F6EA)
                )
            }

            Surface(
                color = Color(0x33FFFFFF),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clickable(onClick = onRewardsClick)
                    .testTag("hero_reward_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CardGiftcard,
                        contentDescription = "6th Order Mystery Box",
                        tint = Color(0xFFFDE68A),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (boxesReady > 0) {
                            "$boxesReady Mystery Reward Box Ready! Tap to Open"
                        } else {
                            "6th-Order Offer Box: $progressInCycle/6 orders completed"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun BulkDiscountProgressCard(pricing: PricingSummary) {
    val progress = (pricing.subtotal / (PricingCalculator.BULK_DISCOUNT_THRESHOLD + 1.0)).toFloat().coerceIn(0f, 1f)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (pricing.qualifiesForBulkDiscount) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (pricing.qualifiesForBulkDiscount) Icons.Rounded.Verified else Icons.Rounded.Percent,
                    contentDescription = null,
                    tint = if (pricing.qualifiesForBulkDiscount) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (pricing.qualifiesForBulkDiscount) {
                        "Extra 5% OFF unlocked! Saving ₹${String.format(Locale.US, "%.2f", pricing.bulkDiscount)} on this order"
                    } else if (pricing.subtotal > 0.0) {
                        "Add ₹${String.format(Locale.US, "%.0f", pricing.amountNeededForBulkDiscount)} more above ₹1,111 for Extra 5% OFF"
                    } else {
                        "Shop above ₹1,111 to get automatic Extra 5% Discount!"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (pricing.subtotal > 0.0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun ProductTileCard(
    product: Product,
    qtyInCart: Int,
    modifier: Modifier = Modifier,
    onCardClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit
) {
    val savingsPct = if (product.mrp > product.price) {
        (((product.mrp - product.price) / product.mrp) * 100).toInt()
    } else 0

    Card(
        modifier = modifier
            .clickable(onClick = onCardClick)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconFor(product.emojiTag),
                    contentDescription = product.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                if (savingsPct > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(bottomEnd = 10.dp),
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            text = "$savingsPct% OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (product.stock <= 5) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(topStart = 10.dp),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Text(
                            text = if (product.stock == 0L) "Out" else "${product.stock} left",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = product.unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "₹${product.price.toInt()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (product.mrp > product.price) {
                        Text(
                            text = "₹${product.mrp.toInt()}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = TextDecoration.LineThrough
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (qtyInCart == 0) {
                    Button(
                        onClick = onIncrement,
                        enabled = product.stock > 0,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("add_btn_${product.id}")
                    ) {
                        Text("ADD", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(38.dp)
                        ) {
                            IconButton(
                                onClick = onDecrement,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Remove,
                                    contentDescription = "Decrease quantity",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = qtyInCart.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            IconButton(
                                onClick = onIncrement,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = "Increase quantity",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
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
private fun EmptyCatalogCard(
    isAdmin: Boolean,
    hasFilter: Boolean,
    isBusy: Boolean,
    onSeedCatalog: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Rounded.Inventory2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (hasFilter) "No matching Kirana items found" else "Chhota Bazaar Shelves Are Ready!",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (hasFilter) {
                    "Try clearing your search or choosing another category."
                } else if (isAdmin) {
                    "Stock your store immediately with 16 authentic Indian Kirana essentials, 6 categories & 2 delivery riders."
                } else {
                    "The store administrator is stocking fresh Kirana items right now."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isAdmin && !hasFilter) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onSeedCatalog,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("seed_catalog_button")
                ) {
                    Text(if (isBusy) "Stocking Shelves..." else "Stock Kirana Starter Catalog (16 Items)")
                }
            }
        }
    }
}

@Composable
private fun ProductReviewsSheetContent(
    product: Product,
    qtyInCart: Int,
    reviewsState: DataState<List<ProductReview>>,
    isBusy: Boolean,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onSubmitReview: (Int, String) -> Unit
) {
    var selectedRating by remember { mutableIntStateOf(5) }
    var commentText by remember { mutableStateOf("") }
    val reviews = (reviewsState as? DataState.Success)?.data.orEmpty()
    val avgRating = if (reviews.isNotEmpty()) reviews.map { it.rating }.average() else 0.0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.categoryName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Text(product.name, style = MaterialTheme.typography.headlineSmall)
                Text("${product.unit} • Stock: ${product.stock}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "₹${product.price.toInt()}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (product.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(product.description, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (qtyInCart == 0) {
                Button(
                    onClick = onIncrement,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add to Basket")
                }
            } else {
                OutlinedButton(onClick = onDecrement, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Remove one")
                }
                Text("$qtyInCart in Basket", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onIncrement, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add one")
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider()
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (reviews.isNotEmpty()) {
                    "Customer Reviews (${String.format(Locale.US, "%.1f", avgRating)} ★ • ${reviews.size})"
                } else {
                    "Customer Reviews — Be the first!"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..5).forEach { star ->
                IconButton(onClick = { selectedRating = star }) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Rate $star stars",
                        tint = if (star <= selectedRating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = commentText,
            onValueChange = { commentText = it },
            label = { Text("Write your honest product review") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (commentText.isNotBlank()) {
                    onSubmitReview(selectedRating, commentText)
                    commentText = ""
                }
            },
            enabled = commentText.isNotBlank() && !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submit_review_button")
        ) {
            Text("Post Review")
        }

        Spacer(Modifier.height(14.dp))
        reviews.forEach { rev ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(rev.userName, style = MaterialTheme.typography.labelLarge)
                        Text("${"★".repeat(rev.rating.toInt())}", color = MaterialTheme.colorScheme.secondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CheckoutSheetContent(
    profile: UserProfile?,
    cartItems: List<CartItem>,
    addresses: List<SavedAddress>,
    activeAddress: SavedAddress?,
    pricing: PricingSummary,
    redeemPoints: Boolean,
    useWallet: Boolean,
    isBusy: Boolean,
    onSelectAddress: (String) -> Unit,
    onToggleRedeemPoints: (Boolean) -> Unit,
    onToggleUseWallet: (Boolean) -> Unit,
    onConfirmOrder: (PaymentMethodOption, String, String) -> Unit
) {
    var customerPhone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    val loyaltyPoints = profile?.loyaltyPoints ?: 0L

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Checkout • Cash on Delivery", style = MaterialTheme.typography.headlineSmall)

        // Customer Phone Number for Full Bill SMS & Order Notification
        OutlinedTextField(
            value = customerPhone,
            onValueChange = { if (it.length <= 15) customerPhone = it },
            label = { Text("Phone Number (for Full Bill SMS & Updates)") },
            placeholder = { Text("e.g. +91 9876543210") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_phone_input")
        )

        // Delivery Address Picker
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Delivery Address & Distance Fee", style = MaterialTheme.typography.titleSmall)
                }
                if (addresses.isEmpty()) {
                    Text(
                        text = "Using Default Market Vicinity (0.7 km • FREE Delivery). Add your exact address in the Wallet/Profile tab anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    addresses.forEach { addr ->
                        val isSelected = activeAddress?.id == addr.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectAddress(addr.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { onSelectAddress(addr.id) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${addr.label} (${addr.distanceKm} km)", style = MaterialTheme.typography.labelLarge)
                                Text(addr.fullAddress, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = if (addr.distanceKm <= 1.0) "FREE" else "₹${PricingCalculator.calculateDeliveryFee(addr.distanceKm).toInt()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (addr.distanceKm <= 1.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        // Loyalty Points Discount Switch
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Redeem Loyalty Points ($loyaltyPoints pts)", style = MaterialTheme.typography.titleSmall)
                    Text("1 pt = ₹1 off (up to 30% of bill)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = redeemPoints,
                    onCheckedChange = onToggleRedeemPoints,
                    enabled = loyaltyPoints > 0
                )
            }
        }

        // Cash on Delivery Only
        Text("Payment Method", style = MaterialTheme.typography.titleMedium)
        val codOption = PaymentMethodOption.COD
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("payment_option_${codOption.code}")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = true, onClick = null)
                Icon(Icons.Rounded.Payments, contentDescription = "Cash on Delivery", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(codOption.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = codOption.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Itemized Bill Summary
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Bill Details (${cartItems.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleSmall)
                BillLine("Item Subtotal", "₹${String.format(Locale.US, "%.2f", pricing.subtotal)}")
                if (pricing.bulkDiscount > 0) {
                    BillLine("Extra 5% Off (> ₹1,111)", "-₹${String.format(Locale.US, "%.2f", pricing.bulkDiscount)}", highlight = true)
                }
                if (pricing.loyaltyDiscount > 0) {
                    BillLine("Loyalty Points Discount", "-₹${String.format(Locale.US, "%.2f", pricing.loyaltyDiscount)}", highlight = true)
                }
                BillLine(
                    label = if (pricing.isFreeDeliveryZone) "Delivery (≤ 1 km FREE)" else "Distance Delivery Fee",
                    value = if (pricing.deliveryFee == 0.0) "FREE" else "₹${String.format(Locale.US, "%.2f", pricing.deliveryFee)}",
                    highlight = pricing.deliveryFee == 0.0
                )
                if (pricing.walletUsed > 0) {
                    BillLine("Wallet Applied", "-₹${String.format(Locale.US, "%.2f", pricing.walletUsed)}", highlight = true)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Payable", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "₹${String.format(Locale.US, "%.2f", pricing.payableAmount)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "You will earn +${pricing.pointsEarned} loyalty points on this order! Returns refund strictly to Wallet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = {
                onConfirmOrder(PaymentMethodOption.COD, "COD-DOORSTEP", customerPhone.trim())
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("confirm_place_order_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Place COD Order • ₹${String.format(Locale.US, "%.2f", pricing.payableAmount)}",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BillLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
