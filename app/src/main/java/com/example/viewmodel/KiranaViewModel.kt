package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AppNotification
import com.example.data.CartItem
import com.example.data.Category
import com.example.data.DeliveryBoy
import com.example.data.KiranaRepository
import com.example.data.LoyaltyTransaction
import com.example.data.Order
import com.example.data.PaymentMethodOption
import com.example.data.PricingCalculator
import com.example.data.PricingSummary
import com.example.data.Product
import com.example.data.ProductReview
import com.example.data.SavedAddress
import com.example.data.SupportMessage
import com.example.data.SupportTicket
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.util.OrderBillSmsHelper
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface AiTextState {
    data object Idle : AiTextState
    data object Loading : AiTextState
    data class Streaming(val text: String) : AiTextState
    data class Success(val text: String) : AiTextState
    data class Error(val message: String) : AiTextState
}

sealed interface AiBannerState {
    data object Idle : AiBannerState
    data object Loading : AiBannerState
    data class Success(val bitmap: Bitmap) : AiBannerState
    data class Error(val message: String) : AiBannerState
}

@OptIn(ExperimentalCoroutinesApi::class)
class KiranaViewModel(
    private val repository: KiranaRepository,
    private val aiRepository: AiAssistantRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Cart & Checkout State
    private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cartQuantities: StateFlow<Map<String, Int>> = _cartQuantities.asStateFlow()

    private val _selectedAddressId = MutableStateFlow<String?>(null)
    val selectedAddressId: StateFlow<String?> = _selectedAddressId.asStateFlow()

    private val _redeemPoints = MutableStateFlow(false)
    val redeemPoints: StateFlow<Boolean> = _redeemPoints.asStateFlow()

    private val _useWallet = MutableStateFlow(false)
    val useWallet: StateFlow<Boolean> = _useWallet.asStateFlow()

    // Product detail reviews stream selector
    private val _selectedProductId = MutableStateFlow<String?>(null)

    // Support ticket message stream selector
    private val _selectedTicket = MutableStateFlow<SupportTicket?>(null)
    val selectedTicket: StateFlow<SupportTicket?> = _selectedTicket.asStateFlow()

    // Reward Box celebration modal
    private val _rewardCelebrationMessage = MutableStateFlow<String?>(null)
    val rewardCelebrationMessage: StateFlow<String?> = _rewardCelebrationMessage.asStateFlow()

    // AI States
    private val _aiSupportState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val aiSupportState: StateFlow<AiTextState> = _aiSupportState.asStateFlow()

    private val _aiAdminInsightsState = MutableStateFlow<AiTextState>(AiTextState.Idle)
    val aiAdminInsightsState: StateFlow<AiTextState> = _aiAdminInsightsState.asStateFlow()

    private val _aiBannerState = MutableStateFlow<AiBannerState>(AiBannerState.Idle)
    val aiBannerState: StateFlow<AiBannerState> = _aiBannerState.asStateFlow()

    private fun <T> Flow<T>.toSafeStateFlow(tag: String, fallbackMessage: String): StateFlow<DataState<T>> =
        this.map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error [$tag]", root)
                emit(DataState.Error(root.message ?: fallbackMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataState.Loading
            )

    val userProfile: StateFlow<DataState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toSafeStateFlow("profile", "Unable to load profile")

    val categories: StateFlow<DataState<List<Category>>> =
        _isAdmin.flatMapLatest { admin -> repository.observeCategories(currentUserId, admin) }
            .toSafeStateFlow("categories", "Unable to load categories")

    val products: StateFlow<DataState<List<Product>>> =
        _isAdmin.flatMapLatest { admin -> repository.observeProducts(currentUserId, admin) }
            .toSafeStateFlow("products", "Unable to load products")

    val addresses: StateFlow<DataState<List<SavedAddress>>> =
        repository.observeAddresses(currentUserId)
            .toSafeStateFlow("addresses", "Unable to load saved addresses")

    val walletTransactions: StateFlow<DataState<List<WalletTransaction>>> =
        repository.observeWalletTransactions(currentUserId)
            .toSafeStateFlow("walletTx", "Unable to load wallet ledger")

    val loyaltyTransactions: StateFlow<DataState<List<LoyaltyTransaction>>> =
        repository.observeLoyaltyTransactions(currentUserId)
            .toSafeStateFlow("loyaltyTx", "Unable to load loyalty history")

    val notifications: StateFlow<DataState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId)
            .toSafeStateFlow("notifications", "Unable to load notifications")

    val orders: StateFlow<DataState<List<Order>>> =
        _isAdmin.flatMapLatest { admin -> repository.observeOrders(currentUserId, admin) }
            .toSafeStateFlow("orders", "Unable to load orders")

    val supportTickets: StateFlow<DataState<List<SupportTicket>>> =
        _isAdmin.flatMapLatest { admin -> repository.observeSupportTickets(currentUserId, admin) }
            .toSafeStateFlow("tickets", "Unable to load help tickets")

    val selectedProductReviews: StateFlow<DataState<List<ProductReview>>> =
        _selectedProductId.flatMapLatest { prodId ->
            if (prodId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeReviews(currentUserId, prodId)
        }.toSafeStateFlow("reviews", "Unable to load product reviews")

    val selectedTicketMessages: StateFlow<DataState<List<SupportMessage>>> =
        combine(_selectedTicket, _isAdmin) { ticket, admin -> ticket to admin }
            .flatMapLatest { (ticket, admin) ->
                if (ticket == null) flowOf(emptyList())
                else repository.observeTicketMessages(currentUserId, ticket.id, ticket.userId, admin)
            }.toSafeStateFlow("ticketMessages", "Unable to load help messages")

    // Admin-only streams (strictly gated behind _isAdmin so non-admins NEVER attach admin listeners)
    val allCustomers: StateFlow<DataState<List<UserProfile>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllCustomers(currentUserId) else flowOf(emptyList())
        }.toSafeStateFlow("customers", "Unable to load customers")

    val deliveryBoys: StateFlow<DataState<List<DeliveryBoy>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeDeliveryBoys(currentUserId) else flowOf(emptyList())
        }.toSafeStateFlow("deliveryBoys", "Unable to load delivery fleet")

    // Derived Cart Items
    val cartItems: StateFlow<List<CartItem>> = combine(products, _cartQuantities) { prodState, qtyMap ->
        val list = (prodState as? DataState.Success)?.data.orEmpty()
        val byId = list.associateBy { it.id }
        qtyMap.entries.mapNotNull { (id, qty) ->
            val p = byId[id]
            if (p != null && qty > 0) CartItem(p, qty) else null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeAddress: StateFlow<SavedAddress?> = combine(addresses, _selectedAddressId) { addrState, selId ->
        val list = (addrState as? DataState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selId } ?: list.firstOrNull { it.defaultAddress } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val pricingSummary: StateFlow<PricingSummary> = combine(
        cartItems,
        activeAddress,
        userProfile,
        _redeemPoints,
        _useWallet
    ) { items, addr, profState, redeem, walletOn ->
        val profile = (profState as? DataState.Success)?.data
        val distKm = addr?.distanceKm ?: 0.7
        val pts = if (redeem) (profile?.loyaltyPoints ?: 0L) else 0L
        val walletBal = profile?.walletBalance ?: 0.0
        PricingCalculator.calculate(
            cartItems = items,
            distanceKm = distKm,
            pointsToRedeem = pts,
            walletBalance = walletBal,
            useWallet = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        PricingCalculator.calculate(emptyList(), 0.7, 0L, 0.0, false)
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val adminResult = withTimeoutOrNull(10_000L) { repository.checkIsAdmin() } ?: false
            _isAdmin.value = adminResult
            withTimeoutOrNull(12_000L) {
                repository.ensureUserProfile().onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Failed to initialize profile"
                }
            }
        }
    }

    fun refreshStore() {
        viewModelScope.launch(Dispatchers.IO) {
            val adminResult = withTimeoutOrNull(8_000L) { repository.checkIsAdmin() } ?: _isAdmin.value
            _isAdmin.value = adminResult
            withTimeoutOrNull(8_000L) { repository.ensureUserProfile() }
            _snackbarMessage.value = "Chhota Bazaar refreshed!"
        }
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearRewardCelebration() {
        _rewardCelebrationMessage.value = null
    }

    // --- Cart Controls ---
    fun incrementCart(product: Product) {
        val current = _cartQuantities.value[product.id] ?: 0
        if (current < product.stock.toInt()) {
            _cartQuantities.value = _cartQuantities.value + (product.id to (current + 1))
        } else {
            _snackbarMessage.value = "Max available stock (${product.stock}) reached for ${product.name}"
        }
    }

    fun decrementCart(productId: String) {
        val current = _cartQuantities.value[productId] ?: 0
        _cartQuantities.value = if (current <= 1) {
            _cartQuantities.value - productId
        } else {
            _cartQuantities.value + (productId to (current - 1))
        }
    }

    fun selectAddress(addressId: String) {
        _selectedAddressId.value = addressId
    }

    fun toggleRedeemPoints(enabled: Boolean) {
        _redeemPoints.value = enabled
    }

    fun toggleUseWallet(enabled: Boolean) {
        _useWallet.value = false
    }

    fun selectProductForReviews(productId: String?) {
        _selectedProductId.value = productId
    }

    fun selectSupportTicket(ticket: SupportTicket?) {
        _selectedTicket.value = ticket
    }

    // --- Customer Mutations ---
    fun submitProductReview(productId: String, rating: Int, comment: String) {
        val profile = (userProfile.value as? DataState.Success)?.data
        val userName = profile?.name ?: "Shopper"
        viewModelScope.launch {
            _isBusy.value = true
            repository.addProductReview(productId, userName, rating, comment)
                .onSuccess { _snackbarMessage.value = "Thank you! Review posted." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not post review." }
            _isBusy.value = false
        }
    }

    fun saveAddress(
        addressId: String?,
        label: String,
        fullAddress: String,
        landmark: String,
        distanceKm: Double,
        lat: Double,
        lng: Double,
        isDefault: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveAddress(addressId, label, fullAddress, landmark, distanceKm, lat, lng, isDefault)
                .onSuccess { _snackbarMessage.value = "Address saved!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save address." }
            _isBusy.value = false
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId)
                .onSuccess { _snackbarMessage.value = "Address removed." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to remove address." }
        }
    }

    fun updateContactInfo(name: String, phone: String) {
        viewModelScope.launch {
            repository.updateProfileContact(name, phone)
                .onSuccess { _snackbarMessage.value = "Profile updated." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to update profile." }
        }
    }

    fun placeOrder(
        paymentMethod: PaymentMethodOption,
        paymentRef: String,
        customerPhone: String,
        onOrderPlaced: (orderId: String, unlockedSixthBox: Boolean, fullBillText: String) -> Unit
    ) {
        val profile = (userProfile.value as? DataState.Success)?.data ?: return
        val items = cartItems.value
        val address = activeAddress.value ?: SavedAddress(
            label = "Nearby Default",
            fullAddress = "Near Chhota Bazaar Main Market",
            landmark = "Main Chowk",
            distanceKm = 0.7
        )
        val pricing = pricingSummary.value
        val redeemedPts = pricing.loyaltyDiscount.toLong()
        val effectivePhone = customerPhone.trim().ifBlank { profile.phone }

        viewModelScope.launch {
            _isBusy.value = true
            if (effectivePhone.isNotBlank() && effectivePhone != profile.phone) {
                repository.updateProfileContact(profile.name.ifBlank { "Shopper" }, effectivePhone)
            }
            repository.placeOrder(
                profile = profile.copy(phone = effectivePhone),
                cartItems = items,
                address = address,
                pricing = pricing,
                pointsRedeemed = redeemedPts,
                paymentMethod = PaymentMethodOption.COD,
                paymentRef = "COD-DOORSTEP"
            ).onSuccess { (orderId, unlockedBox) ->
                val fullBillText = OrderBillSmsHelper.formatFullBillText(
                    orderId = orderId,
                    customerName = profile.name.ifBlank { "Shopper" },
                    phoneNumber = effectivePhone,
                    items = items,
                    pricing = pricing,
                    paymentMethod = PaymentMethodOption.COD,
                    deliveryAddress = address.fullAddress,
                    distanceKm = address.distanceKm,
                    unlockedSixthBox = unlockedBox
                )
                _cartQuantities.value = emptyMap()
                _redeemPoints.value = false
                _useWallet.value = false
                _snackbarMessage.value = if (unlockedBox) {
                    "Order placed! 6th-Order Mystery Reward Box unlocked!"
                } else {
                    "Order #${orderId.take(6).uppercase()} placed! Full bill ready."
                }
                onOrderPlaced(orderId, unlockedBox, fullBillText)
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Order placement failed."
            }
            _isBusy.value = false
        }
    }

    fun claimMysteryRewardBox() {
        val profile = (userProfile.value as? DataState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.claimMysteryRewardBox(profile)
                .onSuccess { summary ->
                    _rewardCelebrationMessage.value = summary
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not open reward box."
                }
            _isBusy.value = false
        }
    }

    fun returnOrderToWallet(order: Order, reason: String, onRefundDone: (Double) -> Unit) {
        val profile = (userProfile.value as? DataState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.returnOrderToWallet(profile, order, reason)
                .onSuccess { refunded ->
                    _snackbarMessage.value = "₹${String.format("%.2f", refunded)} refunded strictly to Chhota Bazaar Wallet!"
                    onRefundDone(refunded)
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Return failed."
                }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notifId)
        }
    }

    // --- Support Help Chat + Multimodal Gemini AI ---
    fun createTicketAndOpen(orderId: String, subject: String) {
        val profile = (userProfile.value as? DataState.Success)?.data
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSupportTicket(profile?.name ?: "Customer", orderId, subject)
                .onSuccess { newId ->
                    _selectedTicket.value = SupportTicket(
                        id = newId,
                        userId = currentUserId,
                        customerName = profile?.name ?: "Customer",
                        orderId = orderId,
                        subject = subject,
                        status = "OPEN"
                    )
                    _snackbarMessage.value = "Help chat opened for your issue."
                }
                .onFailure {
                    _snackbarMessage.value = it.localizedMessage ?: "Could not open help ticket."
                }
            _isBusy.value = false
        }
    }

    fun sendHelpMessageWithAi(
        ticket: SupportTicket,
        text: String,
        mediaType: String,
        mediaLabel: String,
        attachedBitmap: Bitmap?,
        askAi: Boolean
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() && mediaType == "NONE") return
        val senderRole = if (_isAdmin.value && ticket.userId != currentUserId) "ADMIN" else "CUSTOMER"

        viewModelScope.launch {
            val sendText = cleanText.ifBlank { "Attached $mediaType: $mediaLabel" }
            repository.sendSupportMessage(
                ticketId = ticket.id,
                ticketOwnerId = ticket.userId,
                senderRole = senderRole,
                text = sendText,
                mediaType = mediaType,
                mediaLabel = mediaLabel
            ).onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "Failed to send message."
                return@launch
            }

            if (askAi && senderRole == "CUSTOMER") {
                _aiSupportState.value = AiTextState.Loading
                try {
                    val existingMsgs = (selectedTicketMessages.value as? DataState.Success)?.data.orEmpty()
                    val history = existingMsgs.takeLast(8).map { msg ->
                        val role = if (msg.senderRole == "CUSTOMER") "user" else "model"
                        content(role) { text(msg.text) }
                    }
                    val contextPrompt = buildString {
                        append("Order ID: ${ticket.orderId.ifBlank { "General Inquiry" }}\n")
                        append("Subject: ${ticket.subject}\n")
                        if (mediaType != "NONE") {
                            append("Customer attached $mediaType ($mediaLabel).\n")
                        }
                        append("Customer message: $sendText")
                    }
                    val reply = aiRepository.streamSupportReply(
                        chatHistory = history,
                        userPrompt = contextPrompt,
                        attachedImage = attachedBitmap
                    ) { streamed ->
                        _aiSupportState.value = AiTextState.Streaming(streamed)
                    }
                    if (reply.isNotBlank()) {
                        _aiSupportState.value = AiTextState.Success(reply)
                        repository.sendSupportMessage(
                            ticketId = ticket.id,
                            ticketOwnerId = ticket.userId,
                            senderRole = "AI",
                            text = reply
                        )
                    } else {
                        _aiSupportState.value = AiTextState.Error("AI assistant returned an empty response.")
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(TAG, "AI support reply timed out", e)
                    _aiSupportState.value = AiTextState.Error("AI response timed out. Our store team still received your ticket.")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "AI support reply failed", e)
                    _aiSupportState.value = AiTextState.Error(e.localizedMessage ?: "AI assistant unavailable right now.")
                }
            }
        }
    }

    // --- Admin Actions ---
    fun seedStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedKiranaStarterCatalog()
                .onSuccess { count -> _snackbarMessage.value = "Loaded $count Kirana products, 6 categories & 2 riders!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Admin seed failed." }
            _isBusy.value = false
        }
    }

    fun saveCategory(id: String?, name: String, iconName: String, sortOrder: Long, active: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCategory(id, name, iconName, sortOrder, active)
                .onSuccess { _snackbarMessage.value = "Category saved!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save category." }
            _isBusy.value = false
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            repository.deleteCategory(id)
                .onSuccess { _snackbarMessage.value = "Category deleted." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun saveProduct(
        id: String?, name: String, description: String, categoryId: String, categoryName: String,
        unit: String, price: Double, mrp: Double, stock: Long, emojiTag: String, active: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveProduct(id, name, description, categoryId, categoryName, unit, price, mrp, stock, emojiTag, active)
                .onSuccess { _snackbarMessage.value = "Product saved to store!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save product." }
            _isBusy.value = false
        }
    }

    fun deleteProduct(id: String) {
        viewModelScope.launch {
            repository.deleteProduct(id)
                .onSuccess { _snackbarMessage.value = "Product deleted." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun saveDeliveryBoy(id: String?, name: String, phone: String, vehicle: String, available: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveDeliveryBoy(id, name, phone, vehicle, available)
                .onSuccess { _snackbarMessage.value = "Delivery partner saved!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Failed to save delivery partner." }
            _isBusy.value = false
        }
    }

    fun deleteDeliveryBoy(id: String) {
        viewModelScope.launch {
            repository.deleteDeliveryBoy(id)
                .onSuccess { _snackbarMessage.value = "Delivery partner removed." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun adminUpdateOrder(order: Order, newStatus: String, boy: DeliveryBoy?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminUpdateOrderStatus(order, newStatus, boy)
                .onSuccess { _snackbarMessage.value = "Order updated to $newStatus & customer notified!" }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Order update failed." }
            _isBusy.value = false
        }
    }

    fun updateOrderRiderLocation(orderId: String, riderLat: Double, riderLng: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateOrderRiderLocation(orderId, riderLat, riderLng)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not broadcast rider GPS." }
        }
    }

    fun resolveTicket(ticketId: String) {
        viewModelScope.launch {
            repository.resolveSupportTicket(ticketId)
                .onSuccess { _snackbarMessage.value = "Support ticket marked Resolved." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "Could not resolve ticket." }
        }
    }

    fun generateAdminAiInsights() {
        val orderList = (orders.value as? DataState.Success)?.data.orEmpty()
        val prodList = (products.value as? DataState.Success)?.data.orEmpty()
        val custCount = (allCustomers.value as? DataState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _aiAdminInsightsState.value = AiTextState.Loading
            try {
                val result = aiRepository.streamAdminBusinessInsights(orderList, prodList, custCount) { streamed ->
                    _aiAdminInsightsState.value = AiTextState.Streaming(streamed)
                }
                if (result.isNotBlank()) {
                    _aiAdminInsightsState.value = AiTextState.Success(result)
                } else {
                    _aiAdminInsightsState.value = AiTextState.Error("No insights returned.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Admin insights timed out", e)
                _aiAdminInsightsState.value = AiTextState.Error("AI insight generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Admin insights failed", e)
                _aiAdminInsightsState.value = AiTextState.Error(e.localizedMessage ?: "Failed to generate insights.")
            }
        }
    }

    fun generateAdminPromoBanner(prompt: String, aspectRatio: String, imageSize: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            _aiBannerState.value = AiBannerState.Error("Please enter a banner description.")
            return
        }
        viewModelScope.launch {
            _aiBannerState.value = AiBannerState.Loading
            try {
                val bitmap = aiRepository.generatePromoBanner(cleanPrompt, aspectRatio, imageSize)
                if (bitmap != null) {
                    _aiBannerState.value = AiBannerState.Success(bitmap)
                } else {
                    _aiBannerState.value = AiBannerState.Error("No image was returned by the model.")
                }
            } catch (e: TimeoutCancellationException) {
                _aiBannerState.value = AiBannerState.Error("Banner generation timed out after 60 seconds.")
            } catch (e: QuotaExceededException) {
                _aiBannerState.value = AiBannerState.Error("Image generation quota reached. Please try again later.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Promo banner generation failed", e)
                _aiBannerState.value = AiBannerState.Error(e.localizedMessage ?: "Banner generation failed.")
            }
        }
    }

    private companion object {
        const val TAG = "KiranaVM"
    }
}
