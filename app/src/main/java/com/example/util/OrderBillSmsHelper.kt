package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.CartItem
import com.example.data.Order
import com.example.data.PaymentMethodOption
import com.example.data.PricingSummary
import java.util.Locale

object OrderBillSmsHelper {

    fun formatFullBillText(
        orderId: String,
        customerName: String,
        phoneNumber: String,
        items: List<CartItem>,
        pricing: PricingSummary,
        paymentMethod: PaymentMethodOption,
        deliveryAddress: String,
        distanceKm: Double,
        unlockedSixthBox: Boolean
    ): String = buildString {
        appendLine("CHHOTA BAZAAR - ORDER BILL")
        appendLine("Order #${orderId.take(6).uppercase()}")
        appendLine("Customer: $customerName")
        if (phoneNumber.isNotBlank()) appendLine("Phone: $phoneNumber")
        appendLine("--------------------------")
        items.forEach { ci ->
            val lineTotal = ci.product.price * ci.quantity
            appendLine("${ci.product.name} (${ci.product.unit}) x${ci.quantity} = Rs ${lineTotal.toInt()}")
        }
        appendLine("--------------------------")
        appendLine(String.format(Locale.US, "Subtotal: Rs %.2f", pricing.subtotal))
        if (pricing.bulkDiscount > 0) {
            appendLine(String.format(Locale.US, "Extra 5%% Off (>1111): -Rs %.2f", pricing.bulkDiscount))
        }
        if (pricing.loyaltyDiscount > 0) {
            appendLine(String.format(Locale.US, "Loyalty Discount: -Rs %.2f", pricing.loyaltyDiscount))
        }
        appendLine(
            if (pricing.deliveryFee == 0.0) "Delivery (${distanceKm} km): FREE"
            else String.format(Locale.US, "Delivery (%.1f km): Rs %.2f", distanceKm, pricing.deliveryFee)
        )
        if (pricing.walletUsed > 0) {
            appendLine(String.format(Locale.US, "Wallet Used: -Rs %.2f", pricing.walletUsed))
        }
        appendLine(String.format(Locale.US, "TOTAL PAYABLE: Rs %.2f (%s)", pricing.payableAmount, paymentMethod.code))
        appendLine("Points Earned: +${pricing.pointsEarned} pts")
        appendLine("Address: $deliveryAddress")
        if (unlockedSixthBox) {
            appendLine("BONUS: Your 6th-Order Mystery Reward Box is UNLOCKED!")
        }
        append("Note: Return refunds credit strictly to Chhota Bazaar Wallet.")
    }

    fun formatBillFromOrder(order: Order, phoneNumber: String): String = buildString {
        appendLine("CHHOTA BAZAAR - ORDER BILL")
        appendLine("Order #${order.id.take(6).uppercase()} | Status: ${order.status}")
        appendLine("Customer: ${order.customerName}")
        if (phoneNumber.isNotBlank()) appendLine("Phone: $phoneNumber")
        appendLine("--------------------------")
        order.items.forEach { item ->
            appendLine("${item.name} (${item.unit}) x${item.quantity} = Rs ${(item.price * item.quantity).toInt()}")
        }
        appendLine("--------------------------")
        appendLine(String.format(Locale.US, "Subtotal: Rs %.2f", order.subtotal))
        if (order.bulkDiscount > 0) {
            appendLine(String.format(Locale.US, "Extra 5%% Off (>1111): -Rs %.2f", order.bulkDiscount))
        }
        if (order.loyaltyDiscount > 0) {
            appendLine(String.format(Locale.US, "Loyalty Discount: -Rs %.2f", order.loyaltyDiscount))
        }
        appendLine(
            if (order.deliveryFee == 0.0) "Delivery (${order.distanceKm} km): FREE"
            else String.format(Locale.US, "Delivery (%.1f km): Rs %.2f", order.distanceKm, order.deliveryFee)
        )
        if (order.walletUsed > 0) {
            appendLine(String.format(Locale.US, "Wallet Used: -Rs %.2f", order.walletUsed))
        }
        appendLine(String.format(Locale.US, "TOTAL: Rs %.2f (%s)", order.totalAmount, order.paymentMethod))
        appendLine("Address: ${order.deliveryAddress}")
        if (order.deliveryBoyName.isNotBlank()) {
            appendLine("Rider: ${order.deliveryBoyName} (${order.deliveryBoyPhone})")
        }
        append("Thank you for shopping with Chhota Bazaar!")
    }

    /**
     * Launches the user's default SMS app pre-addressed to [phoneNumber] with the full plain-text bill.
     * Uses zero-permission ACTION_SENDTO ("smsto:") for full Google Play policy compliance.
     */
    fun launchSmsComposer(context: Context, phoneNumber: String, billMessage: String): Boolean {
        val cleanPhone = phoneNumber.filter { it.isDigit() || it == '+' }
        val smsUri = Uri.parse("smsto:$cleanPhone")
        val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            putExtra("sms_body", billMessage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            // Fallback to generic text share sheet if no SMS app is installed on emulator
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, billMessage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(Intent.createChooser(share, "Send Chhota Bazaar Bill SMS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
    }
}
