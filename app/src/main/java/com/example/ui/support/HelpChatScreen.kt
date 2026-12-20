package com.example.ui.support

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Order
import com.example.data.SupportMessage
import com.example.data.SupportTicket
import com.example.viewmodel.AiTextState
import com.example.viewmodel.DataState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun HelpChatScreen(
    ticketsState: DataState<List<SupportTicket>>,
    selectedTicket: SupportTicket?,
    messagesState: DataState<List<SupportMessage>>,
    myOrders: List<Order>,
    aiSupportState: AiTextState,
    prefillOrderId: String?,
    onSelectTicket: (SupportTicket?) -> Unit,
    onCreateTicket: (String, String) -> Unit,
    onSendMessage: (SupportTicket, String, String, String, Bitmap?, Boolean) -> Unit,
    onClearPrefillOrder: () -> Unit
) {
    val context = LocalContext.current
    var showNewTicketDialog by remember(prefillOrderId) { mutableStateOf(!prefillOrderId.isNullOrBlank()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }

    fun speakText(text: String) {
        val existing = tts
        if (existing != null) {
            existing.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cb_ai_reply")
        } else {
            var engineRef: TextToSpeech? = null
            engineRef = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    engineRef?.language = Locale("en", "IN")
                    engineRef?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cb_ai_reply")
                }
            }
            tts = engineRef
        }
    }

    BackHandler(enabled = selectedTicket != null || showNewTicketDialog) {
        if (showNewTicketDialog) {
            showNewTicketDialog = false
            onClearPrefillOrder()
        } else {
            onSelectTicket(null)
        }
    }

    if (selectedTicket != null) {
        TicketConversationView(
            ticket = selectedTicket,
            messagesState = messagesState,
            aiSupportState = aiSupportState,
            onBack = { onSelectTicket(null) },
            onSpeak = { text -> speakText(text) },
            onSend = { text, mediaType, mediaLabel, bitmap, askAi ->
                onSendMessage(selectedTicket, text, mediaType, mediaLabel, bitmap, askAi)
            }
        )
    } else {
        val tickets = (ticketsState as? DataState.Success)?.data.orEmpty()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Chhota Bazaar Help & Missing Item Chat", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Found a missing or damaged item after checking your delivery? Open a help chat, attach photos or videos, and get instant AI inspection + store manager support!",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = { showNewTicketDialog = true },
                            modifier = Modifier.testTag("new_help_ticket_button")
                        ) {
                            Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Start Help Chat / Report Missing Item")
                        }
                    }
                }
            }

            item {
                Text("Your Help Conversations (${tickets.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (tickets.isEmpty()) {
                item {
                    Text(
                        "No support tickets yet. Tap above anytime if you need help with an order, delivery, or wallet refund.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(tickets, key = { it.id }) { ticket ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTicket(ticket) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (ticket.orderId.isNotBlank()) "Order #${ticket.orderId.take(6)}" else "General Store Inquiry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (ticket.status == "OPEN") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = ticket.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewTicketDialog) {
        var subject by remember {
            mutableStateOf(if (!prefillOrderId.isNullOrBlank()) "Missing item in order #${prefillOrderId.take(6)}" else "")
        }
        var chosenOrderId by remember { mutableStateOf(prefillOrderId.orEmpty()) }

        AlertDialog(
            onDismissRequest = {
                showNewTicketDialog = false
                onClearPrefillOrder()
            },
            title = { Text("Report Order Issue / Help Chat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("What went wrong? (e.g. Missing 1kg Sugar)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (myOrders.isNotEmpty()) {
                        Text("Link to recent order (optional):", style = MaterialTheme.typography.labelMedium)
                        myOrders.take(4).forEach { ord ->
                            FilterChip(
                                selected = chosenOrderId == ord.id,
                                onClick = { chosenOrderId = if (chosenOrderId == ord.id) "" else ord.id },
                                label = { Text("Order #${ord.id.take(6)} • ₹${ord.totalAmount.toInt()}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateTicket(chosenOrderId, subject.ifBlank { "Order Missing Item Help" })
                        showNewTicketDialog = false
                        onClearPrefillOrder()
                    }
                ) {
                    Text("Open Chat")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewTicketDialog = false
                    onClearPrefillOrder()
                }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TicketConversationView(
    ticket: SupportTicket,
    messagesState: DataState<List<SupportMessage>>,
    aiSupportState: AiTextState,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onSend: (String, String, String, Bitmap?, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    var askAiInstant by remember { mutableStateOf(true) }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var attachedMediaType by remember { mutableStateOf("NONE") }
    var attachedMediaLabel by remember { mutableStateOf("") }

    // Zero-permission Android Photo & Video Picker (Google Play Policy Compliant)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.startsWith("video/")) {
                attachedBitmap = null
                attachedMediaType = "VIDEO"
                attachedMediaLabel = uri.lastPathSegment?.take(60) ?: "order_video.mp4"
            } else {
                attachedMediaType = "PHOTO"
                attachedMediaLabel = uri.lastPathSegment?.take(60) ?: "order_photo.jpg"
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                BitmapFactory.decodeStream(stream, null, opts)
                            }
                        }.getOrNull()
                    }
                    attachedBitmap = bmp
                }
            }
        }
    }

    val messages = (messagesState as? DataState.Success)?.data.orEmpty()

    Column(modifier = Modifier.fillMaxSize()) {
        // Chat Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to tickets")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(ticket.subject, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (ticket.orderId.isNotBlank()) "Order #${ticket.orderId.take(6)} • Photo/Video & AI Care" else "Chhota Bazaar Support",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("AI", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.width(4.dp))
                    Switch(checked = askAiInstant, onCheckedChange = { askAiInstant = it })
                }
            }
        }

        // Messages Thread
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tell us which item is missing or damaged, and tap the gallery button below to attach a Photo or Video. Our Gemini Vision Assistant inspects photos immediately!",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isCustomer = msg.senderRole == "CUSTOMER"
                val isAi = msg.senderRole == "AI"
                val bubbleColor = when {
                    isCustomer -> MaterialTheme.colorScheme.primary
                    isAi -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer
                }
                val textColor = when {
                    isCustomer -> MaterialTheme.colorScheme.onPrimary
                    isAi -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onTertiaryContainer
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (isCustomer) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        color = bubbleColor,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(0.86f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when (msg.senderRole) {
                                        "AI" -> "Chhota Bazaar AI Care"
                                        "ADMIN" -> "Store Manager"
                                        else -> "You"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.85f)
                                )
                                if (isAi) {
                                    IconButton(
                                        onClick = { onSpeak(msg.text) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VolumeUp,
                                            contentDescription = "Read AI reply aloud",
                                            tint = textColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (msg.mediaType != "NONE") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            if (msg.mediaType == "VIDEO") Icons.Rounded.Videocam else Icons.Rounded.PhotoLibrary,
                                            contentDescription = null,
                                            tint = textColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("${msg.mediaType}: ${msg.mediaLabel}", style = MaterialTheme.typography.labelSmall, color = textColor)
                                    }
                                }
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                        }
                    }
                }
            }

            // Streaming / Loading / Error AI Status
            when (aiSupportState) {
                is AiTextState.Loading -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Analyzing your message & media...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is AiTextState.Streaming -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Care typing...", style = MaterialTheme.typography.labelSmall)
                                }
                                Text(aiSupportState.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is AiTextState.Error -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Text(
                                aiSupportState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        // Attachment Preview Chip
        if (attachedMediaType != "NONE") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (attachedBitmap != null) {
                            Image(
                                bitmap = attachedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected photo preview",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Selected video", tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text("$attachedMediaType attached: $attachedMediaLabel", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = {
                        attachedBitmap = null
                        attachedMediaType = "NONE"
                        attachedMediaLabel = ""
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment")
                    }
                }
            }
        }

        // Composer Row
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        mediaPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("attach_media_button")
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Attach photo or video", modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Describe missing item or issue...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("help_chat_input"),
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        onSend(inputText, attachedMediaType, attachedMediaLabel, attachedBitmap, askAiInstant)
                        inputText = ""
                        attachedBitmap = null
                        attachedMediaType = "NONE"
                        attachedMediaLabel = ""
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("send_help_message_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send help message",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}
