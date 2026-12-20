package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class KiranaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    private fun isBootstrappedAdminUser(user: com.google.firebase.auth.FirebaseUser): Boolean {
        val emailMatch = user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
        val rawPhone = user.phoneNumber.orEmpty().replace(Regex("[\\s\\-()]"), "")
        val phoneMatch = rawPhone == BOOTSTRAPPED_ADMIN_PHONE || rawPhone == BOOTSTRAPPED_ADMIN_PHONE_LOCAL
        return emailMatch || phoneMatch
    }

    // --- Admin Verification ---
    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (isBootstrappedAdminUser(user)) {
            return true
        }
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    private suspend fun requireAdmin(): String {
        val uid = requireUserId()
        if (!checkIsAdmin()) {
            throw SecurityException("Admin authorization required for this action.")
        }
        return uid
    }

    // --- User Profile Initialization & Observation ---
    suspend fun ensureUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        val isBootAdmin = isBootstrappedAdminUser(user)
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val defaultName = user.displayName?.takeIf { it.isNotBlank() }
                ?: if (isBootAdmin) "Chhota Bazaar Admin" else "Chhota Bazaar Shopper"
            val defaultEmail = user.email?.takeIf { it.isNotBlank() }
                ?: if (isBootAdmin) BOOTSTRAPPED_ADMIN_EMAIL else ""
            val defaultPhone = user.phoneNumber?.takeIf { it.isNotBlank() }
                ?: if (isBootAdmin) BOOTSTRAPPED_ADMIN_PHONE_LOCAL else ""

            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to defaultName.take(80),
                    "email" to defaultEmail.take(120),
                    "phone" to defaultPhone.take(20),
                    "walletBalance" to 0.0,
                    "loyaltyPoints" to 0L,
                    "completedOrdersCount" to 0L,
                    "unclaimedRewardBoxes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else if (isBootAdmin && snap.getString("phone").isNullOrBlank()) {
                docRef.update(
                    mapOf(
                        "name" to (snap.getString("name")?.takeIf { it.isNotBlank() } ?: defaultName).take(80),
                        "phone" to BOOTSTRAPPED_ADMIN_PHONE_LOCAL,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (isBootAdmin) {
                val adminRef = db.collection("admins").document(uid)
                val adminSnap = adminRef.get().await()
                if (!adminSnap.exists()) {
                    adminRef.set(
                        mapOf(
                            "email" to defaultEmail.take(120),
                            "name" to defaultName.take(80),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID required" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }.flowOn(Dispatchers.Default)

    suspend fun updateProfileContact(name: String, phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(name.trim().length in 1..80) { "Name must be 1-80 characters" }
            db.collection("users").document(uid).update(
                mapOf(
                    "name" to name.trim().take(80),
                    "phone" to phone.trim().take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Catalog Streams ---
    fun observeCategories(uid: String, isAdmin: Boolean): Flow<List<Category>> = flow {
        val query = if (isAdmin) {
            db.collection("categories")
        } else {
            db.collection("categories").whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "categories")
        )
    }.flowOn(Dispatchers.Default)

    fun observeProducts(uid: String, isAdmin: Boolean): Flow<List<Product>> = flow {
        val query = if (isAdmin) {
            db.collection("products")
        } else {
            db.collection("products").whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "products")
        )
    }.flowOn(Dispatchers.Default)

    fun observeReviews(uid: String, productId: String): Flow<List<ProductReview>> = flow {
        val path = "products/$productId/reviews"
        emitAll(
            db.collection("products").document(productId).collection("reviews")
                .whereEqualTo("verified", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    suspend fun addProductReview(productId: String, userName: String, rating: Int, comment: String): Result<Unit> {
        val path = "products/$productId/reviews"
        return try {
            val uid = requireUserId()
            val cleanComment = comment.trim().take(500)
            require(cleanComment.isNotEmpty()) { "Please write a review comment." }
            val safeRating = rating.coerceIn(1, 5).toLong()
            val docRef = db.collection("products").document(productId).collection("reviews").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "userName" to userName.trim().ifBlank { "Shopper" }.take(80),
                    "rating" to safeRating,
                    "comment" to cleanComment,
                    "verified" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Saved Addresses ---
    fun observeAddresses(uid: String): Flow<List<SavedAddress>> = flow {
        val path = "users/$uid/addresses"
        emitAll(
            db.collection("users").document(uid).collection("addresses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.defaultAddress }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveAddress(
        addressId: String?,
        label: String,
        fullAddress: String,
        landmark: String,
        distanceKm: Double,
        latitude: Double,
        longitude: Double,
        defaultAddress: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/addresses"
        return try {
            val cleanAddr = fullAddress.trim().take(250)
            require(cleanAddr.length >= 5) { "Address must be at least 5 characters." }
            val cleanLabel = label.trim().ifBlank { "Home" }.take(40)
            val safeDist = distanceKm.coerceIn(0.0, 50.0)
            val col = db.collection("users").document(uid).collection("addresses")
            if (addressId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "label" to cleanLabel,
                        "fullAddress" to cleanAddr,
                        "landmark" to landmark.trim().take(100),
                        "distanceKm" to safeDist,
                        "latitude" to latitude.coerceIn(-90.0, 90.0),
                        "longitude" to longitude.coerceIn(-180.0, 180.0),
                        "defaultAddress" to defaultAddress,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(addressId).update(
                    mapOf(
                        "label" to cleanLabel,
                        "fullAddress" to cleanAddr,
                        "landmark" to landmark.trim().take(100),
                        "distanceKm" to safeDist,
                        "latitude" to latitude.coerceIn(-90.0, 90.0),
                        "longitude" to longitude.coerceIn(-180.0, 180.0),
                        "defaultAddress" to defaultAddress,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/addresses/$addressId"
        return try {
            db.collection("users").document(uid).collection("addresses").document(addressId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Wallet, Loyalty & Notifications Streams ---
    fun observeWalletTransactions(uid: String): Flow<List<WalletTransaction>> = flow {
        val path = "users/$uid/walletTransactions"
        emitAll(
            db.collection("users").document(uid).collection("walletTransactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    fun observeLoyaltyTransactions(uid: String): Flow<List<LoyaltyTransaction>> = flow {
        val path = "users/$uid/loyaltyTransactions"
        emitAll(
            db.collection("users").document(uid).collection("loyaltyTransactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LoyaltyTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notifId"
        return try {
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update(mapOf("unread" to false))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Orders Observation & Checkout ---
    fun observeOrders(uid: String, isAdmin: Boolean): Flow<List<Order>> = flow {
        val query = if (isAdmin) {
            db.collection("orders")
        } else {
            db.collection("orders").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "orders")
        )
    }.flowOn(Dispatchers.Default)

    suspend fun placeOrder(
        profile: UserProfile,
        cartItems: List<CartItem>,
        address: SavedAddress,
        pricing: PricingSummary,
        pointsRedeemed: Long,
        paymentMethod: PaymentMethodOption,
        paymentRef: String
    ): Result<Pair<String, Boolean>> {
        val path = "orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Cart is empty." }
            val orderRef = db.collection("orders").document()
            val orderId = orderRef.id

            val itemsPayload = cartItems.take(50).map { item ->
                mapOf(
                    "productId" to item.product.id,
                    "name" to item.product.name.take(80),
                    "unit" to item.product.unit.take(30),
                    "price" to item.product.price,
                    "quantity" to item.quantity.toLong()
                )
            }

            val newOrderCount = profile.completedOrdersCount + 1L
            val unlockedSixthBox = newOrderCount % 6L == 0L
            val newRewardBoxes = if (unlockedSixthBox) profile.unclaimedRewardBoxes + 1L else profile.unclaimedRewardBoxes
            val newWalletBalance = ((profile.walletBalance - pricing.walletUsed).coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0
            val redeemedPts = pointsRedeemed.coerceIn(0L, profile.loyaltyPoints)
            val newLoyaltyPoints = (profile.loyaltyPoints - redeemedPts + pricing.pointsEarned).coerceAtLeast(0L)

            val orderPayload = mapOf(
                "userId" to uid,
                "customerName" to profile.name.ifBlank { "Shopper" }.take(80),
                "customerEmail" to profile.email.take(120),
                "items" to itemsPayload,
                "subtotal" to pricing.subtotal,
                "bulkDiscount" to pricing.bulkDiscount,
                "loyaltyDiscount" to pricing.loyaltyDiscount,
                "rewardBoxDiscount" to 0.0,
                "deliveryFee" to pricing.deliveryFee,
                "walletUsed" to pricing.walletUsed,
                "totalAmount" to pricing.payableAmount,
                "distanceKm" to address.distanceKm.coerceIn(0.0, 50.0),
                "deliveryAddress" to address.fullAddress.take(250),
                "destLat" to address.latitude.coerceIn(-90.0, 90.0),
                "destLng" to address.longitude.coerceIn(-180.0, 180.0),
                "riderLat" to STORE_LAT,
                "riderLng" to STORE_LNG,
                "paymentMethod" to paymentMethod.code,
                "paymentRef" to paymentRef.take(100),
                "status" to "PLACED",
                "deliveryBoyId" to "",
                "deliveryBoyName" to "",
                "deliveryBoyPhone" to "",
                "refundDestination" to "",
                "returnReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(orderRef, orderPayload)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "walletBalance" to newWalletBalance,
                    "loyaltyPoints" to newLoyaltyPoints,
                    "completedOrdersCount" to newOrderCount,
                    "unclaimedRewardBoxes" to newRewardBoxes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (pricing.walletUsed > 0.0) {
                val wRef = db.collection("users").document(uid).collection("walletTransactions").document()
                batch.set(
                    wRef,
                    mapOf(
                        "type" to "DEBIT_ORDER",
                        "amount" to pricing.walletUsed,
                        "description" to "Paid for Chhota Bazaar order #${orderId.take(6)}",
                        "orderId" to orderId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (redeemedPts > 0L) {
                val rRef = db.collection("users").document(uid).collection("loyaltyTransactions").document()
                batch.set(
                    rRef,
                    mapOf(
                        "type" to "REDEEMED_ORDER",
                        "points" to redeemedPts,
                        "description" to "Redeemed Rs $redeemedPts off on order #${orderId.take(6)}",
                        "orderId" to orderId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val earnRef = db.collection("users").document(uid).collection("loyaltyTransactions").document()
            batch.set(
                earnRef,
                mapOf(
                    "type" to "EARNED_ORDER",
                    "points" to pricing.pointsEarned,
                    "description" to "Earned from order #${orderId.take(6)}",
                    "orderId" to orderId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            val itemsSummary = cartItems.take(3).joinToString(", ") { "${it.product.name} x${it.quantity}" } +
                if (cartItems.size > 3) " +${cartItems.size - 3} more" else ""
            val discountText = if (pricing.bulkDiscount > 0) " | 5% Off: -Rs ${pricing.bulkDiscount.toInt()}" else ""
            val delivText = if (pricing.deliveryFee == 0.0) "FREE" else "Rs ${pricing.deliveryFee.toInt()}"
            val boxText = if (unlockedSixthBox) " | 6th-Order Reward Box UNLOCKED!" else ""
            val notifMsg = (
                "Bill #${orderId.take(6).uppercase()}: $itemsSummary | " +
                    "Total: Rs ${String.format(java.util.Locale.US, "%.2f", pricing.payableAmount)} (${paymentMethod.code}) | " +
                    "Delivery: $delivText$discountText$boxText"
                ).take(295)
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Order Bill #${orderId.take(6).uppercase()}",
                    "message" to notifMsg,
                    "orderId" to orderId,
                    "unread" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(orderId to unlockedSixthBox)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 6th-Order Mystery Reward Box Claim ---
    suspend fun claimMysteryRewardBox(profile: UserProfile): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(profile.unclaimedRewardBoxes >= 1L) { "No reward box available to open." }
            val grantCashback = (System.currentTimeMillis() % 2L == 0L)
            val cashbackAmount = if (grantCashback) listOf(45.0, 60.0, 75.0, 100.0, 125.0).random() else 0.0
            val bonusPoints = if (!grantCashback) listOf(100L, 150L, 200L, 250L).random() else 0L

            val newWallet = ((profile.walletBalance + cashbackAmount) * 100.0).roundToInt() / 100.0
            val newPoints = profile.loyaltyPoints + bonusPoints

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "walletBalance" to newWallet,
                    "loyaltyPoints" to newPoints,
                    "unclaimedRewardBoxes" to (profile.unclaimedRewardBoxes - 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val rewardSummary = if (grantCashback) {
                val txRef = db.collection("users").document(uid).collection("walletTransactions").document()
                batch.set(
                    txRef,
                    mapOf(
                        "type" to "CREDIT_CASHBACK",
                        "amount" to cashbackAmount,
                        "description" to "6th-Order Mystery Box Cashback Reward!",
                        "orderId" to "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "You won ₹${cashbackAmount.toInt()} Instant Wallet Cashback!"
            } else {
                val lRef = db.collection("users").document(uid).collection("loyaltyTransactions").document()
                batch.set(
                    lRef,
                    mapOf(
                        "type" to "REWARD_BOX_BONUS",
                        "points" to bonusPoints,
                        "description" to "6th-Order Mystery Box Bonus Points!",
                        "orderId" to "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                "You won $bonusPoints Bonus Loyalty Points (worth ₹$bonusPoints)!"
            }

            val nRef = db.collection("users").document(uid).collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "title" to "Mystery Box Opened!",
                    "message" to rewardSummary,
                    "orderId" to "",
                    "unread" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(rewardSummary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Atomic Wallet-Only Return Refund ---
    suspend fun returnOrderToWallet(profile: UserProfile, order: Order, reason: String): Result<Double> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "orders/${order.id}"
        return try {
            require(order.status == "DELIVERED") { "Only delivered orders can be returned." }
            val refundAmount = order.totalAmount
            val newWallet = profile.walletBalance + refundAmount
            val cleanReason = reason.trim().ifBlank { "Customer requested return" }.take(250)

            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "status" to "RETURNED",
                    "refundDestination" to "WALLET",
                    "returnReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "walletBalance" to newWallet,
                    "lastRefundOrderId" to order.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (refundAmount > 0.0) {
                val txRef = db.collection("users").document(uid).collection("walletTransactions").document()
                batch.set(
                    txRef,
                    mapOf(
                        "type" to "CREDIT_REFUND",
                        "amount" to refundAmount,
                        "description" to "Wallet-only refund for returned order #${order.id.take(6)}",
                        "orderId" to order.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val nRef = db.collection("users").document(uid).collection("notifications").document()
            batch.set(
                nRef,
                mapOf(
                    "title" to "Return Refunded to Wallet",
                    "message" to "₹${String.format("%.2f", refundAmount)} credited strictly to your Chhota Bazaar Wallet for order #${order.id.take(6)}.",
                    "orderId" to order.id,
                    "unread" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(refundAmount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Support Tickets & Help Chat ---
    fun observeSupportTickets(uid: String, isAdmin: Boolean): Flow<List<SupportTicket>> = flow {
        val query = if (isAdmin) {
            db.collection("supportTickets")
        } else {
            db.collection("supportTickets").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "supportTickets")
        )
    }.flowOn(Dispatchers.Default)

    fun observeTicketMessages(uid: String, ticketId: String, ticketOwnerId: String, isAdmin: Boolean): Flow<List<SupportMessage>> = flow {
        val path = "supportTickets/$ticketId/messages"
        val query = if (isAdmin) {
            db.collection("supportTickets").document(ticketId).collection("messages")
        } else {
            db.collection("supportTickets").document(ticketId).collection("messages")
                .whereEqualTo("ticketOwnerId", ticketOwnerId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SupportMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }.flowOn(Dispatchers.Default)

    suspend fun createSupportTicket(customerName: String, orderId: String, subject: String): Result<String> {
        val path = "supportTickets"
        return try {
            val uid = requireUserId()
            val ref = db.collection("supportTickets").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "customerName" to customerName.ifBlank { "Customer" }.take(80),
                    "orderId" to orderId.take(128),
                    "subject" to subject.trim().ifBlank { "Order Help Request" }.take(120),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendSupportMessage(
        ticketId: String,
        ticketOwnerId: String,
        senderRole: String,
        text: String,
        mediaType: String = "NONE",
        mediaLabel: String = ""
    ): Result<Unit> {
        val path = "supportTickets/$ticketId/messages"
        return try {
            val uid = requireUserId()
            val senderId = if (senderRole == "AI") "ai_assistant" else uid
            val msgRef = db.collection("supportTickets").document(ticketId).collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "ticketOwnerId" to ticketOwnerId,
                    "senderId" to senderId,
                    "senderRole" to senderRole,
                    "text" to text.trim().take(2000),
                    "mediaType" to mediaType,
                    "mediaLabel" to mediaLabel.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("supportTickets").document(ticketId),
                mapOf("updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN-ONLY OPERATIONS ---
    fun observeAllCustomers(uid: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users").snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.completedOrdersCount }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "users")
        )
    }.flowOn(Dispatchers.Default)

    fun observeDeliveryBoys(uid: String): Flow<List<DeliveryBoy>> = flow {
        emitAll(
            db.collection("deliveryBoys").snapshots()
                .map { snap ->
                    snap.toObjects(DeliveryBoy::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "deliveryBoys")
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveCategory(categoryId: String?, name: String, iconName: String, sortOrder: Long, active: Boolean): Result<Unit> {
        val path = "categories"
        return try {
            requireAdmin()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Category name required." }
            val col = db.collection("categories")
            if (categoryId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "iconName" to iconName.ifBlank { "basket" }.take(40),
                        "sortOrder" to sortOrder.coerceIn(0L, 999L),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(categoryId).update(
                    mapOf(
                        "name" to cleanName,
                        "iconName" to iconName.ifBlank { "basket" }.take(40),
                        "sortOrder" to sortOrder.coerceIn(0L, 999L),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireAdmin()
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        productId: String?,
        name: String,
        description: String,
        categoryId: String,
        categoryName: String,
        unit: String,
        price: Double,
        mrp: Double,
        stock: Long,
        emojiTag: String,
        active: Boolean
    ): Result<Unit> {
        val path = "products"
        return try {
            requireAdmin()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Product name required." }
            val safePrice = price.coerceIn(1.0, 100000.0)
            val safeMrp = maxOf(safePrice, mrp.coerceIn(1.0, 100000.0))
            val safeStock = stock.coerceIn(0L, 100000L)
            val col = db.collection("products")
            if (productId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(400),
                        "categoryId" to categoryId.ifBlank { "cat_general" }.take(128),
                        "categoryName" to categoryName.ifBlank { "Kirana Essentials" }.take(60),
                        "unit" to unit.trim().ifBlank { "1 pack" }.take(30),
                        "price" to safePrice,
                        "mrp" to safeMrp,
                        "stock" to safeStock,
                        "emojiTag" to emojiTag.ifBlank { "basket" }.take(16),
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(productId).update(
                    mapOf(
                        "name" to cleanName,
                        "description" to description.trim().take(400),
                        "categoryId" to categoryId.ifBlank { "cat_general" }.take(128),
                        "categoryName" to categoryName.ifBlank { "Kirana Essentials" }.take(60),
                        "unit" to unit.trim().ifBlank { "1 pack" }.take(30),
                        "price" to safePrice,
                        "mrp" to safeMrp,
                        "stock" to safeStock,
                        "emojiTag" to emojiTag.ifBlank { "basket" }.take(16),
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireAdmin()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDeliveryBoy(
        boyId: String?,
        name: String,
        phone: String,
        vehicleNumber: String,
        available: Boolean
    ): Result<Unit> {
        val path = "deliveryBoys"
        return try {
            requireAdmin()
            val cleanName = name.trim().take(80)
            val cleanPhone = phone.trim().take(20)
            require(cleanName.isNotEmpty() && cleanPhone.length >= 5) { "Valid name and phone required." }
            val col = db.collection("deliveryBoys")
            if (boyId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicleNumber" to vehicleNumber.trim().ifBlank { "UP-32-CB-1001" }.take(30),
                        "available" to available,
                        "activeDeliveries" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(boyId).update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to cleanPhone,
                        "vehicleNumber" to vehicleNumber.trim().ifBlank { "UP-32-CB-1001" }.take(30),
                        "available" to available,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDeliveryBoy(boyId: String): Result<Unit> {
        val path = "deliveryBoys/$boyId"
        return try {
            requireAdmin()
            db.collection("deliveryBoys").document(boyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateOrderStatus(
        order: Order,
        newStatus: String,
        deliveryBoy: DeliveryBoy? = null
    ): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireAdmin()
            // Move live rider marker smoothly along store -> destination path based on status
            val progress = when (newStatus) {
                "PACKED" -> 0.2
                "OUT_FOR_DELIVERY" -> 0.65
                "DELIVERED" -> 1.0
                else -> 0.0
            }
            val riderLat = STORE_LAT + (order.destLat - STORE_LAT) * progress
            val riderLng = STORE_LNG + (order.destLng - STORE_LNG) * progress

            val updates = mutableMapOf<String, Any>(
                "status" to newStatus,
                "riderLat" to riderLat,
                "riderLng" to riderLng,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (deliveryBoy != null) {
                updates["deliveryBoyId"] = deliveryBoy.id
                updates["deliveryBoyName"] = deliveryBoy.name
                updates["deliveryBoyPhone"] = deliveryBoy.phone
            }

            val batch = db.batch()
            batch.update(db.collection("orders").document(order.id), updates)

            val nRef = db.collection("users").document(order.userId).collection("notifications").document()
            val statusLabel = newStatus.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
            val riderNote = if (deliveryBoy != null) " Rider: ${deliveryBoy.name} (${deliveryBoy.phone})." else ""
            batch.set(
                nRef,
                mapOf(
                    "title" to "Order $statusLabel",
                    "message" to "Your Chhota Bazaar order #${order.id.take(6)} is now $statusLabel.$riderNote",
                    "orderId" to order.id,
                    "unread" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderRiderLocation(orderId: String, riderLat: Double, riderLng: Double): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireAdmin()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "riderLat" to riderLat.coerceIn(-90.0, 90.0),
                    "riderLng" to riderLng.coerceIn(-180.0, 180.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSupportTicket(ticketId: String): Result<Unit> {
        val path = "supportTickets/$ticketId"
        return try {
            requireAdmin()
            db.collection("supportTickets").document(ticketId).update(
                mapOf(
                    "status" to "RESOLVED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Admin Starter Kirana Store Seeder ---
    suspend fun seedKiranaStarterCatalog(): Result<Int> {
        val path = "products"
        return try {
            requireAdmin()
            val batch = db.batch()

            val starterCategories = listOf(
                Triple("cat_staples", "Atta, Rice & Dal", "grain"),
                Triple("cat_oils_masala", "Oils & Masala", "spice"),
                Triple("cat_dairy", "Dairy & Bakery", "dairy"),
                Triple("cat_snacks", "Tea & Snacks", "snack"),
                Triple("cat_household", "Home & Cleaning", "clean"),
                Triple("cat_personal", "Personal Care", "care")
            )
            starterCategories.forEachIndexed { idx, (id, name, icon) ->
                batch.set(
                    db.collection("categories").document(id),
                    mapOf(
                        "name" to name,
                        "iconName" to icon,
                        "sortOrder" to idx.toLong(),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            data class SeedItem(
                val id: String, val name: String, val desc: String, val catId: String,
                val catName: String, val unit: String, val price: Double, val mrp: Double,
                val stock: Long, val tag: String
            )

            val items = listOf(
                SeedItem("prod_atta_5kg", "Aashirvaad Shudh Chakki Atta", "100% MP whole wheat soft roti atta", "cat_staples", "Atta, Rice & Dal", "5 kg", 255.0, 285.0, 45, "grain"),
                SeedItem("prod_basmati_5kg", "India Gate Basmati Rice", "Aged long-grain fragrant basmati rice", "cat_staples", "Atta, Rice & Dal", "5 kg", 540.0, 620.0, 30, "grain"),
                SeedItem("prod_toor_dal", "Tata Sampann Arhar Toor Dal", "Unpolished high-protein yellow toor dal", "cat_staples", "Atta, Rice & Dal", "1 kg", 168.0, 190.0, 60, "grain"),
                SeedItem("prod_sugar_1kg", "Madhur Pure Cane Sugar", "Sulphur-free hygienic crystal sugar", "cat_staples", "Atta, Rice & Dal", "1 kg", 54.0, 60.0, 80, "grain"),
                SeedItem("prod_mustard_oil", "Fortune Kachi Ghani Mustard Oil", "Pure pungent cold-pressed mustard oil", "cat_oils_masala", "Oils & Masala", "1 L", 165.0, 195.0, 50, "spice"),
                SeedItem("prod_garam_masala", "MDH Garam Masala", "Authentic aromatic whole spice blend", "cat_oils_masala", "Oils & Masala", "100 g", 88.0, 96.0, 75, "spice"),
                SeedItem("prod_turmeric", "Everest Haldi Powder", "Pure golden turmeric powder for daily curries", "cat_oils_masala", "Oils & Masala", "200 g", 68.0, 75.0, 65, "spice"),
                SeedItem("prod_amul_ghee", "Amul Pure Cow Ghee", "Rich granular desi ghee in tin pack", "cat_dairy", "Dairy & Bakery", "1 L", 635.0, 675.0, 22, "dairy"),
                SeedItem("prod_amul_butter", "Amul Pasteurised Butter", "Utterly butterly classic salted butter", "cat_dairy", "Dairy & Bakery", "500 g", 275.0, 290.0, 35, "dairy"),
                SeedItem("prod_tata_tea", "Tata Tea Gold Leaf", "Rich Assam tea with 15% long leaves", "cat_snacks", "Tea & Snacks", "500 g", 285.0, 315.0, 40, "snack"),
                SeedItem("prod_parle_g", "Parle-G Family Value Pack", "Classic crispy glucose biscuits", "cat_snacks", "Tea & Snacks", "800 g", 84.0, 90.0, 90, "snack"),
                SeedItem("prod_bhujia", "Haldiram Aloo Bhujia", "Crunchy spiced potato & besan sev", "cat_snacks", "Tea & Snacks", "400 g", 112.0, 125.0, 55, "snack"),
                SeedItem("prod_surf_excel", "Surf Excel Easy Wash", "Tough stain removal laundry detergent", "cat_household", "Home & Cleaning", "1.5 kg", 218.0, 245.0, 38, "clean"),
                SeedItem("prod_vim_gel", "Vim Lemon Dishwash Gel", "Concentrated grease-cutting lemon gel", "cat_household", "Home & Cleaning", "750 ml", 155.0, 175.0, 48, "clean"),
                SeedItem("prod_dettol_soap", "Dettol Original Bath Soap (4 Pack)", "Trusted everyday germ protection soap", "cat_personal", "Personal Care", "4 x 125 g", 162.0, 180.0, 42, "care"),
                SeedItem("prod_colgate", "Colgate Strong Teeth Paste", "Calcium boost cavity protection toothpaste", "cat_personal", "Personal Care", "300 g", 158.0, 176.0, 50, "care")
            )

            items.forEach { p ->
                batch.set(
                    db.collection("products").document(p.id),
                    mapOf(
                        "name" to p.name,
                        "description" to p.desc,
                        "categoryId" to p.catId,
                        "categoryName" to p.catName,
                        "unit" to p.unit,
                        "price" to p.price,
                        "mrp" to p.mrp,
                        "stock" to p.stock,
                        "emojiTag" to p.tag,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Also seed 2 starter delivery boys
            batch.set(
                db.collection("deliveryBoys").document("boy_raju"),
                mapOf(
                    "name" to "Raju Verma",
                    "phone" to "+91 98110 22334",
                    "vehicleNumber" to "DL-04-CB-4821",
                    "available" to true,
                    "activeDeliveries" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("deliveryBoys").document("boy_aman"),
                mapOf(
                    "name" to "Aman Yadav",
                    "phone" to "+91 98712 88990",
                    "vehicleNumber" to "DL-04-CB-7192",
                    "available" to true,
                    "activeDeliveries" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
