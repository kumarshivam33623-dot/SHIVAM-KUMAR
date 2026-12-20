package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "ChhotaBazaarAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiAssistantRepository {

    private val supportSystemInstruction = content {
        text(
            """
            You are Chhota Bazaar's warm, trustworthy neighborhood Kirana Store Care & Grocery Assistant.
            Speak clearly in friendly English or Hinglish matching the customer's tone.
            Key store policies you know accurately:
            - Free delivery within 1 km of Chhota Bazaar; beyond 1 km, ₹15 base + ₹10/km applies.
            - Extra 5% automatic bulk discount on orders above ₹1,111.
            - Every 6th completed order unlocks a Mystery Offer Box with instant wallet cashback or loyalty points.
            - Loyalty points: earn 2 points per ₹100 spent; redeem 1 point = ₹1 at checkout.
            - Return policy: returned order refunds are credited strictly to the customer's Chhota Bazaar Wallet (never to bank accounts) for instant reuse.
            - If a customer reports missing or damaged items (with or without photo/video evidence), acknowledge empathetically, inspect any uploaded image carefully, confirm which items appear missing/damaged, and guide them to tap "Return to Wallet" or wait for our store manager's instant replacement.
            Keep answers concise, practical, and helpful (3-5 lines max unless listing steps).
            """.trimIndent()
        )
    }

    private fun createSupportModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = supportSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primarySupportModel by lazy {
        createSupportModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackSupportModel by lazy {
        createSupportModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryAdminModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackAdminModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamSupportReply(
        chatHistory: List<Content>,
        userPrompt: String,
        attachedImage: Bitmap?,
        onChunk: (String) -> Unit
    ): String {
        val messageContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userPrompt)
        }

        return runWithFallback(primarySupportModel, fallbackSupportModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(messageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun streamAdminBusinessInsights(
        orders: List<Order>,
        products: List<Product>,
        customerCount: Int,
        onChunk: (String) -> Unit
    ): String {
        val totalRev = orders.filter { it.status != "CANCELLED" && it.status != "RETURNED" }
            .sumOf { it.totalAmount + it.walletUsed }
        val lowStock = products.filter { it.stock <= 15 }.joinToString { "${it.name} (${it.stock} left)" }
        val returnedCount = orders.count { it.status == "RETURNED" }
        val prompt = """
            Analyze Chhota Bazaar Kirana Store performance and give 4 concise actionable recommendations:
            - Total Orders: ${orders.size} | Returned (Wallet Refund): $returnedCount
            - Active Revenue: ₹${String.format("%.2f", totalRev)}
            - Registered Customers: $customerCount | Active Products: ${products.size}
            - Low Stock Items: ${lowStock.ifBlank { "None" }}
            Focus on: (1) Restock priority, (2) Increasing orders above ₹1,111 for the 5% bulk offer, (3) Retaining customers toward their 6th-order Mystery Box, (4) Reducing delivery friction beyond 1 km.
        """.trimIndent()

        return runWithFallback(primaryAdminModel, fallbackAdminModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun generatePromoBanner(
        prompt: String,
        aspectRatioLabel: String,
        sizeLabel: String
    ): Bitmap? {
        val ratio = when (aspectRatioLabel) {
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "3:4" -> AspectRatio.PORTRAIT_3x4
            "9:16" -> AspectRatio.PORTRAIT_9x16
            else -> AspectRatio.SQUARE_1x1
        }
        val imageSize = when (sizeLabel) {
            "2K" -> ImageSize.SIZE_2K
            "4K" -> ImageSize.SIZE_4K
            else -> ImageSize.SIZE_1K
        }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(ratio)
                .setImageSize(imageSize)
                .build()
        }
        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
        )

        return withTimeout(IMAGE_GEN_TIMEOUT_MS) {
            val response = model.generateContent(
                "Vibrant modern Indian Kirana grocery store promotional artwork for Chhota Bazaar: $prompt. Warm emerald green and marigold saffron tones, clean commercial quality."
            )
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        }
    }
}
