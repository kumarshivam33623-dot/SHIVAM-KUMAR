package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.Order
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfSalesReportExporter {

    fun exportAndShare(
        context: Context,
        orders: List<Order>,
        totalCustomers: Int,
        totalProducts: Int
    ): Result<File> = runCatching {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
        val pdfFile = File(reportsDir, "ChhotaBazaar_Sales_Report_$dateStamp.pdf")

        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        var page = pdfDocument.startPage(pageInfo)
        var canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.parseColor("#14532D") }
        val accentPaint = Paint().apply { color = Color.parseColor("#D97706") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#D8F3DC")
            textSize = 11f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#14532D")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1C1917")
            textSize = 10.5f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#57534E")
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D6CEC0")
            strokeWidth = 1f
        }

        // Top Header Band
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerBgPaint)
        canvas.drawRect(0f, 88f, pageWidth.toFloat(), 93f, accentPaint)
        canvas.drawText("CHHOTA BAZAAR — SALES REPORT", 32f, 40f, titlePaint)
        val generatedStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        canvas.drawText("Generated on $generatedStr  •  Admin Verified Export", 32f, 64f, subtitlePaint)

        // KPI Summary Block
        val activeOrders = orders.filter { it.status != "CANCELLED" && it.status != "RETURNED" }
        val grossRevenue = activeOrders.sumOf { it.totalAmount + it.walletUsed }
        val returnedTotal = orders.filter { it.status == "RETURNED" }.sumOf { it.totalAmount }
        val bulkDiscounts = orders.sumOf { it.bulkDiscount }
        val deliveryCollected = orders.sumOf { it.deliveryFee }

        var y = 124f
        canvas.drawText("Executive Summary", 32f, y, sectionPaint)
        y += 22f
        canvas.drawText("Total Orders: ${orders.size}   |   Delivered/Active: ${activeOrders.size}   |   Returned (Wallet): ${orders.count { it.status == "RETURNED" }}", 32f, y, bodyPaint)
        y += 18f
        canvas.drawText(String.format(Locale.US, "Gross Sales Revenue: Rs %.2f   |   Wallet Refunds Issued: Rs %.2f", grossRevenue, returnedTotal), 32f, y, bodyPaint)
        y += 18f
        canvas.drawText(String.format(Locale.US, "Extra 5%% (>1111) Discounts: Rs %.2f   |   Delivery Charges Collected: Rs %.2f", bulkDiscounts, deliveryCollected), 32f, y, bodyPaint)
        y += 18f
        canvas.drawText("Registered Customers: $totalCustomers   |   Active Catalog SKUs: $totalProducts", 32f, y, bodyPaint)
        y += 16f
        canvas.drawLine(32f, y, pageWidth - 32f, y, linePaint)

        // Payment Method Breakdown
        y += 24f
        canvas.drawText("Payment Mode Breakdown", 32f, y, sectionPaint)
        y += 20f
        val byPayment = orders.groupBy { it.paymentMethod }
        listOf("COD").forEach { mode ->
            val list = byPayment[mode].orEmpty()
            val sum = list.sumOf { it.totalAmount + it.walletUsed }
            canvas.drawText(
                String.format(Locale.US, "%-8s : %d orders   (Rs %.2f)", mode, list.size, sum),
                32f,
                y,
                bodyPaint
            )
            y += 16f
        }
        y += 8f
        canvas.drawLine(32f, y, pageWidth - 32f, y, linePaint)

        // Order Ledger Table
        y += 24f
        canvas.drawText("Order Ledger", 32f, y, sectionPaint)
        y += 18f
        canvas.drawText("Order ID", 32f, y, mutedPaint)
        canvas.drawText("Customer", 118f, y, mutedPaint)
        canvas.drawText("Pay", 242f, y, mutedPaint)
        canvas.drawText("Dist", 295f, y, mutedPaint)
        canvas.drawText("Status", 345f, y, mutedPaint)
        canvas.drawText("Total (INR)", 475f, y, mutedPaint)
        y += 8f
        canvas.drawLine(32f, y, pageWidth - 32f, y, linePaint)
        y += 16f

        var pageNum = 1
        orders.forEach { order ->
            if (y > pageHeight - 60) {
                pdfDocument.finishPage(page)
                pageNum++
                val nextInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = pdfDocument.startPage(nextInfo)
                canvas = page.canvas
                y = 48f
            }
            val shortId = order.id.take(10)
            val cust = order.customerName.take(18)
            canvas.drawText(shortId, 32f, y, bodyPaint)
            canvas.drawText(cust, 118f, y, bodyPaint)
            canvas.drawText(order.paymentMethod, 242f, y, bodyPaint)
            canvas.drawText(String.format(Locale.US, "%.1fkm", order.distanceKm), 295f, y, bodyPaint)
            canvas.drawText(order.status, 345f, y, bodyPaint)
            canvas.drawText(String.format(Locale.US, "Rs %.2f", order.totalAmount), 475f, y, bodyPaint)
            y += 18f
        }

        pdfDocument.finishPage(page)
        FileOutputStream(pdfFile).use { out ->
            pdfDocument.writeTo(out)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Chhota Bazaar Sales Report ($dateStamp)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Export Chhota Bazaar Sales Report (PDF)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        pdfFile
    }
}
