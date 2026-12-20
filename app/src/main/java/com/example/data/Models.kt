package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Chhota Bazaar Store Anchor Coordinates (Central Market)
const val STORE_LAT = 28.6139
const val STORE_LNG = 77.2090
const val BOOTSTRAPPED_ADMIN_EMAIL = "kumarshivam33623@gmail.com"
const val BOOTSTRAPPED_ADMIN_PHONE = "+919045779716"
const val BOOTSTRAPPED_ADMIN_PHONE_LOCAL = "9045779716"

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconName: String = "basket",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val unit: String = "1 kg",
    val price: Double = 0.0,
    val mrp: Double = 0.0,
    val stock: Long = 0L,
    val emojiTag: String = "basket",
    val imageUrl: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductReview(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val walletBalance: Double = 0.0,
    val loyaltyPoints: Long = 0L,
    val completedOrdersCount: Long = 0L,
    val unclaimedRewardBoxes: Long = 0L,
    val lastRefundOrderId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedAddress(
    @DocumentId val id: String = "",
    val label: String = "Home",
    val fullAddress: String = "",
    val landmark: String = "",
    val distanceKm: Double = 0.7,
    val latitude: Double = STORE_LAT + 0.005,
    val longitude: Double = STORE_LNG + 0.004,
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val type: String = "CREDIT_REFUND",
    val amount: Double = 0.0,
    val description: String = "",
    val orderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoyaltyTransaction(
    @DocumentId val id: String = "",
    val type: String = "EARNED_ORDER",
    val points: Long = 0L,
    val description: String = "",
    val orderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val orderId: String = "",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val name: String = "",
    val unit: String = "",
    val price: Double = 0.0,
    val quantity: Long = 1L
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotal: Double = 0.0,
    val bulkDiscount: Double = 0.0,
    val loyaltyDiscount: Double = 0.0,
    val rewardBoxDiscount: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val walletUsed: Double = 0.0,
    val totalAmount: Double = 0.0,
    val distanceKm: Double = 0.5,
    val deliveryAddress: String = "",
    val destLat: Double = STORE_LAT,
    val destLng: Double = STORE_LNG,
    val riderLat: Double = STORE_LAT,
    val riderLng: Double = STORE_LNG,
    val paymentMethod: String = "COD",
    val paymentRef: String = "",
    val status: String = "PLACED",
    val deliveryBoyId: String = "",
    val deliveryBoyName: String = "",
    val deliveryBoyPhone: String = "",
    val refundDestination: String = "",
    val returnReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeliveryBoy(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val vehicleNumber: String = "",
    val available: Boolean = true,
    val activeDeliveries: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val orderId: String = "",
    val subject: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportMessage(
    @DocumentId val id: String = "",
    val ticketOwnerId: String = "",
    val senderId: String = "",
    val senderRole: String = "CUSTOMER",
    val text: String = "",
    val mediaType: String = "NONE",
    val mediaLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartItem(
    val product: Product,
    val quantity: Int
)

data class PricingSummary(
    val subtotal: Double,
    val bulkDiscount: Double,         // Extra 5% off when subtotal > Rs 1,111
    val loyaltyDiscount: Double,
    val deliveryFee: Double,          // Rs 0 within 1 km; distance-based beyond 1 km
    val walletUsed: Double,
    val payableAmount: Double,
    val pointsEarned: Long,
    val qualifiesForBulkDiscount: Boolean,
    val amountNeededForBulkDiscount: Double,
    val isFreeDeliveryZone: Boolean
)

enum class PaymentMethodOption(val code: String, val label: String, val subtitle: String) {
    COD("COD", "Cash on Delivery", "Pay cash at your doorstep")
}

object PricingCalculator {
    const val BULK_DISCOUNT_THRESHOLD = 1111.0
    const val BULK_DISCOUNT_RATE = 0.05
    const val FREE_DELIVERY_RADIUS_KM = 1.0
    const val BASE_BEYOND_1KM_FEE = 15.0
    const val PER_EXTRA_KM_RATE = 10.0

    fun calculateDeliveryFee(distanceKm: Double): Double {
        if (distanceKm <= FREE_DELIVERY_RADIUS_KM) return 0.0
        val extraKm = max(0.0, distanceKm - FREE_DELIVERY_RADIUS_KM)
        return ((BASE_BEYOND_1KM_FEE + extraKm * PER_EXTRA_KM_RATE) * 100.0).roundToInt() / 100.0
    }

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return ((earthRadiusKm * c) * 10.0).roundToInt() / 10.0
    }

    fun calculate(
        cartItems: List<CartItem>,
        distanceKm: Double,
        pointsToRedeem: Long,
        walletBalance: Double,
        useWallet: Boolean
    ): PricingSummary {
        val subtotal = cartItems.sumOf { it.product.price * it.quantity }
        val qualifiesBulk = subtotal > BULK_DISCOUNT_THRESHOLD
        val bulkDiscount = if (qualifiesBulk) {
            ((subtotal * BULK_DISCOUNT_RATE) * 100.0).roundToInt() / 100.0
        } else 0.0

        val afterBulk = max(0.0, subtotal - bulkDiscount)
        // 1 Loyalty Point = Rs 1 discount (capped at 30% of subtotal after bulk discount)
        val maxRedeemable = (afterBulk * 0.30).toLong()
        val loyaltyDiscount = pointsToRedeem.coerceIn(0L, maxRedeemable).toDouble()
        val deliveryFee = calculateDeliveryFee(distanceKm)

        val preWalletTotal = max(0.0, afterBulk - loyaltyDiscount + deliveryFee)
        val walletUsed = if (useWallet && walletBalance > 0.0) {
            minOf(walletBalance, preWalletTotal)
        } else 0.0

        val payable = max(0.0, ((preWalletTotal - walletUsed) * 100.0).roundToInt() / 100.0)
        // Earn 2 loyalty points per Rs 100 spent (capped at 250 per order to match Firestore rules)
        val pointsEarned = ((subtotal / 100.0) * 2.0).toLong().coerceIn(5L, 250L)

        return PricingSummary(
            subtotal = subtotal,
            bulkDiscount = bulkDiscount,
            loyaltyDiscount = loyaltyDiscount,
            deliveryFee = deliveryFee,
            walletUsed = ((walletUsed) * 100.0).roundToInt() / 100.0,
            payableAmount = payable,
            pointsEarned = pointsEarned,
            qualifiesForBulkDiscount = qualifiesBulk,
            amountNeededForBulkDiscount = max(0.0, (BULK_DISCOUNT_THRESHOLD + 1.0) - subtotal),
            isFreeDeliveryZone = distanceKm <= FREE_DELIVERY_RADIUS_KM
        )
    }
}
