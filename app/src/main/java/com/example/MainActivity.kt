package com.example

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiAssistantRepository
import com.example.data.AppNotification
import com.example.data.KiranaRepository
import com.example.data.configureAppCheck
import com.example.ui.admin.AdminPanelScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.orders.LiveDeliveryTrackingScreen
import com.example.ui.orders.OrdersTrackingScreen
import com.example.ui.rewards.RewardsWalletScreen
import com.example.ui.shop.ShopScreen
import com.example.ui.support.HelpChatScreen
import com.example.ui.theme.ChhotaBazaarTheme
import com.example.util.AmbientInstrument
import com.example.util.AmbientMusicEngine
import com.example.util.AmbientMusicUiState
import com.example.util.OrderBillSmsHelper
import com.example.util.OrderNotificationHelper
import com.example.viewmodel.DataState
import com.example.viewmodel.KiranaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check BEFORE any Firebase AI or Firestore call
        configureAppCheck(this, intent)
        OrderNotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        setContent {
            ChhotaBazaarTheme {
                ChhotaBazaarRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AmbientMusicEngine.startIfUserEnabled()
    }

    override fun onPause() {
        super.onPause()
        AmbientMusicEngine.pauseForLifecycle()
    }
}

private enum class StoreTab(val label: String, val icon: ImageVector) {
    SHOP("Shop", Icons.Rounded.Storefront),
    ORDERS("Orders", Icons.Rounded.LocalShipping),
    WALLET("Wallet", Icons.Rounded.AccountBalanceWallet),
    HELP("Help", Icons.Rounded.SupportAgent)
}

private data class OrderReceiptDialogState(
    val orderId: String,
    val phoneNumber: String,
    val fullBillText: String,
    val unlockedSixthBox: Boolean
)

@Composable
private fun ChhotaBazaarRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var sessionRefreshNonce by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(signedInUser.uid, sessionRefreshNonce) {
            AuthenticatedStoreApp(
                uid = signedInUser.uid,
                onRefreshApp = { sessionRefreshNonce++ }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStoreApp(
    uid: String,
    onRefreshApp: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KiranaViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                KiranaViewModel(
                    repository = KiranaRepository(appContext),
                    aiRepository = AiAssistantRepository(),
                    currentUserId = uid
                )
            }
        }
    )

    // Request POST_NOTIFICATIONS runtime permission on Android 13+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied handled gracefully by OrderNotificationHelper */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Collect ONLY lightweight shell-level state here; each tab subscribes lazily to its own streams
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val activeAddress by viewModel.activeAddress.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val musicState by AmbientMusicEngine.state.collectAsStateWithLifecycle()
    val notifications = (notificationsState as? DataState.Success)?.data.orEmpty()
    val unreadCount = remember(notifications) { notifications.count { it.unread } }

    LaunchedEffect(Unit) {
        AmbientMusicEngine.startDefaultWelcomeIfNotStopped()
    }

    // Trigger Android status-bar notification when a brand-new unread notification arrives
    var seenNotificationIds by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(notifications) {
        val currentIds = notifications.map { it.id }.toSet()
        val previous = seenNotificationIds
        if (previous == null) {
            if (notificationsState is DataState.Success) {
                seenNotificationIds = currentIds
            }
        } else {
            val newlyArrived = notifications.filter { it.id !in previous && it.unread }
            newlyArrived.firstOrNull()?.let { latest ->
                OrderNotificationHelper.showOrderNotification(
                    context = context,
                    title = latest.title,
                    message = latest.message
                )
            }
            seenNotificationIds = currentIds
        }
    }

    // Navigation & Dialog States
    var currentTab by remember { mutableIntStateOf(0) }
    var tabBackStack by remember { mutableStateOf<List<Int>>(emptyList()) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var adminSessionUnlocked by remember { mutableStateOf(false) }
    var awaitingAdminCredential by remember { mutableStateOf(false) }
    var trackingOrderId by remember { mutableStateOf<String?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var prefillHelpOrderId by remember { mutableStateOf<String?>(null) }
    var orderReceiptDialog by remember { mutableStateOf<OrderReceiptDialogState?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val keyguardManager = remember(context) {
        context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(isAdmin) {
        if (!isAdmin) {
            adminSessionUnlocked = false
            showAdminPanel = false
            awaitingAdminCredential = false
        }
    }

    val currentShowAdminPanel by rememberUpdatedState(showAdminPanel)
    val currentAwaitingCredential by rememberUpdatedState(awaitingAdminCredential)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && currentShowAdminPanel && !currentAwaitingCredential) {
                adminSessionUnlocked = false
                showAdminPanel = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val adminUnlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        awaitingAdminCredential = false
        if (result.resultCode == Activity.RESULT_OK && isAdmin) {
            adminSessionUnlocked = true
            showAdminPanel = true
        } else {
            adminSessionUnlocked = false
            showAdminPanel = false
            viewModel.showSnackbar("Admin verification cancelled.")
        }
    }

    fun openAdminPortal() {
        if (!isAdmin) return
        if (adminSessionUnlocked) {
            showAdminPanel = true
            return
        }
        if (keyguardManager?.isDeviceSecure == true) {
            @Suppress("DEPRECATION")
            val confirmIntent = keyguardManager.createConfirmDeviceCredentialIntent(
                "Unlock Chhota Bazaar Admin",
                "Verify your device PIN, pattern, or biometric to access store controls."
            )
            if (confirmIntent != null) {
                awaitingAdminCredential = true
                adminUnlockLauncher.launch(confirmIntent)
                return
            }
        }
        adminSessionUnlocked = true
        showAdminPanel = true
    }

    fun lockAdminPortal() {
        adminSessionUnlocked = false
        showAdminPanel = false
        awaitingAdminCredential = false
        viewModel.showSnackbar("Admin portal locked.")
    }

    fun navigateToTab(targetTab: Int) {
        if (targetTab != currentTab) {
            tabBackStack = (tabBackStack + currentTab).takeLast(10)
            currentTab = targetTab
        }
    }

    fun navigateBackTab() {
        if (tabBackStack.isNotEmpty()) {
            currentTab = tabBackStack.last()
            tabBackStack = tabBackStack.dropLast(1)
        } else {
            currentTab = 0
        }
    }

    // Unified deterministic System Back Handling (always registered, enabled only when an in-app back target exists)
    val canHandleBackInShell = trackingOrderId != null ||
        orderReceiptDialog != null ||
        showMusicSheet ||
        showNotificationsSheet ||
        (showAdminPanel && isAdmin && adminSessionUnlocked) ||
        currentTab != 0

    BackHandler(enabled = canHandleBackInShell) {
        when {
            trackingOrderId != null -> trackingOrderId = null
            orderReceiptDialog != null -> orderReceiptDialog = null
            showMusicSheet -> showMusicSheet = false
            showNotificationsSheet -> showNotificationsSheet = false
            showAdminPanel && isAdmin && adminSessionUnlocked -> {
                adminSessionUnlocked = false
                showAdminPanel = false
            }
            currentTab != 0 -> navigateBackTab()
        }
    }

    val activeTrackOrderId = trackingOrderId
    if (activeTrackOrderId != null) {
        val ordersState by viewModel.orders.collectAsStateWithLifecycle()
        val deliveryBoysState by viewModel.deliveryBoys.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val allOrders = (ordersState as? DataState.Success)?.data.orEmpty()
        val visibleOrders = remember(allOrders, isAdmin, uid) {
            if (isAdmin) allOrders else allOrders.filter { it.userId == uid }
        }
        val activeCandidates = remember(visibleOrders) {
            visibleOrders.filter { it.status in listOf("PLACED", "PACKED", "OUT_FOR_DELIVERY") }
                .ifEmpty { visibleOrders }
        }
        val targetOrder = visibleOrders.firstOrNull { it.id == activeTrackOrderId }
            ?: activeCandidates.firstOrNull()

        if (targetOrder != null) {
            LiveDeliveryTrackingScreen(
                order = targetOrder,
                allActiveOrders = activeCandidates,
                isAdmin = isAdmin,
                deliveryBoys = (deliveryBoysState as? DataState.Success)?.data.orEmpty(),
                isBusy = isBusy,
                onSelectOrder = { selected -> trackingOrderId = selected.id },
                onBack = { trackingOrderId = null },
                onUpdateOrderStatus = viewModel::adminUpdateOrder,
                onBroadcastRiderLocation = viewModel::updateOrderRiderLocation
            )
            return
        } else {
            trackingOrderId = null
        }
    }

    if (showAdminPanel && isAdmin && adminSessionUnlocked) {
        DisposableEffect(Unit) {
            val window = (context as? Activity)?.window
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            onDispose {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        AdminPanelTabContainer(
            viewModel = viewModel,
            onBack = {
                adminSessionUnlocked = false
                showAdminPanel = false
            },
            onLockAdmin = { lockAdminPortal() },
            onTrackOrderLive = { order -> trackingOrderId = order.id },
            onOpenTicket = { ticket ->
                viewModel.selectSupportTicket(ticket)
                showAdminPanel = false
                navigateToTab(StoreTab.HELP.ordinal)
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    navigationIcon = {
                        if (currentTab != 0) {
                            IconButton(
                                onClick = { navigateBackTab() },
                                modifier = Modifier.testTag("top_bar_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Chhota Bazaar",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (activeAddress != null) {
                                    "${activeAddress!!.label} • ${activeAddress!!.distanceKm} km"
                                } else {
                                    "1 km Free Delivery • 5% Off > ₹1,111"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.refreshStore()
                                onRefreshApp()
                            },
                            modifier = Modifier.testTag("refresh_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Chhota Bazaar"
                            )
                        }
                        IconButton(
                            onClick = { showMusicSheet = true },
                            modifier = Modifier.testTag("open_ambient_music_button")
                        ) {
                            Icon(
                                imageVector = if (musicState.isPlaying) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                contentDescription = "Soft Indian Ambient Music",
                                tint = if (musicState.isPlaying) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = { openAdminPortal() },
                                modifier = Modifier.testTag("open_admin_panel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = "Open Secured Admin Panel",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showNotificationsSheet = true },
                            modifier = Modifier.testTag("open_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge {
                                            Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Order Notifications"
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign Out"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        StoreTab.entries.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = currentTab == index,
                                onClick = { navigateToTab(index) },
                                icon = {
                                    Icon(imageVector = tab.icon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(Modifier.height(12.dp))
                        StoreTab.entries.forEachIndexed { index, tab ->
                            NavigationRailItem(
                                selected = currentTab == index,
                                onClick = { navigateToTab(index) },
                                icon = {
                                    Icon(imageVector = tab.icon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (StoreTab.entries[currentTab]) {
                        StoreTab.SHOP -> ShopTabContainer(
                            viewModel = viewModel,
                            isAdmin = isAdmin,
                            onOrderConfirmed = { orderId, phone, fullBillText, unlockedBox ->
                                OrderNotificationHelper.showOrderNotification(
                                    context = context,
                                    title = "Chhota Bazaar Bill #${orderId.take(6).uppercase()}",
                                    message = fullBillText
                                )
                                orderReceiptDialog = OrderReceiptDialogState(
                                    orderId = orderId,
                                    phoneNumber = phone,
                                    fullBillText = fullBillText,
                                    unlockedSixthBox = unlockedBox
                                )
                            },
                            onNavigateToRewards = { navigateToTab(StoreTab.WALLET.ordinal) },
                            onNavigateToOrders = { navigateToTab(StoreTab.ORDERS.ordinal) }
                        )

                        StoreTab.ORDERS -> OrdersTabContainer(
                            viewModel = viewModel,
                            uid = uid,
                            onOpenHelpForOrder = { orderId ->
                                prefillHelpOrderId = orderId
                                navigateToTab(StoreTab.HELP.ordinal)
                            },
                            onOpenLiveMap = { orderId -> trackingOrderId = orderId }
                        )

                        StoreTab.WALLET -> WalletTabContainer(viewModel = viewModel)

                        StoreTab.HELP -> HelpTabContainer(
                            viewModel = viewModel,
                            uid = uid,
                            prefillOrderId = prefillHelpOrderId,
                            onClearPrefillOrder = { prefillHelpOrderId = null }
                        )
                    }
                }
            }
        }
    }

    // Order Confirmed — Full Itemized Bill & Simple Text SMS Dialog
    orderReceiptDialog?.let { receipt ->
        AlertDialog(
            onDismissRequest = { orderReceiptDialog = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Order Confirmed",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = if (receipt.unlockedSixthBox) {
                        "Order Placed & 6th Box Unlocked!"
                    } else {
                        "Order Bill #${receipt.orderId.take(6).uppercase()}"
                    },
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "A full bill notification has been delivered. Send this plain-text bill SMS directly to your mobile number:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = receipt.fullBillText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val launched = OrderBillSmsHelper.launchSmsComposer(
                            context = context,
                            phoneNumber = receipt.phoneNumber,
                            billMessage = receipt.fullBillText
                        )
                        if (!launched) {
                            viewModel.showSnackbar("No SMS app available on this device.")
                        }
                        orderReceiptDialog = null
                    },
                    modifier = Modifier.testTag("send_bill_sms_dialog_button")
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (receipt.phoneNumber.isNotBlank()) "Send Bill SMS (${receipt.phoneNumber})"
                        else "Send Bill SMS"
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        orderReceiptDialog = null
                        currentTab = StoreTab.ORDERS.ordinal
                    },
                    modifier = Modifier.testTag("close_bill_dialog_button")
                ) {
                    Text("Track Order")
                }
            }
        )
    }

    // Notifications Inbox Bottom Sheet
    if (showNotificationsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            NotificationsInboxSheet(
                notifications = notifications,
                onMarkRead = viewModel::markNotificationRead,
                onClose = { showNotificationsSheet = false }
            )
        }
    }

    // Soft Indian Instrumental Ambient Music Sheet
    if (showMusicSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMusicSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            StoreAmbienceSheet(
                musicState = musicState,
                onTogglePlay = AmbientMusicEngine::togglePlayPause,
                onSelectInstrument = AmbientMusicEngine::selectInstrument,
                onVolumeChange = AmbientMusicEngine::setVolume,
                onClose = { showMusicSheet = false }
            )
        }
    }
}

@Composable
private fun ShopTabContainer(
    viewModel: KiranaViewModel,
    isAdmin: Boolean,
    onOrderConfirmed: (orderId: String, phone: String, fullBillText: String, unlockedBox: Boolean) -> Unit,
    onNavigateToRewards: () -> Unit,
    onNavigateToOrders: () -> Unit
) {
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categories.collectAsStateWithLifecycle()
    val productsState by viewModel.products.collectAsStateWithLifecycle()
    val addressesState by viewModel.addresses.collectAsStateWithLifecycle()
    val selectedProductReviewsState by viewModel.selectedProductReviews.collectAsStateWithLifecycle()
    val cartQuantities by viewModel.cartQuantities.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val activeAddress by viewModel.activeAddress.collectAsStateWithLifecycle()
    val pricingSummary by viewModel.pricingSummary.collectAsStateWithLifecycle()
    val redeemPoints by viewModel.redeemPoints.collectAsStateWithLifecycle()
    val useWallet by viewModel.useWallet.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data
    val addresses = (addressesState as? DataState.Success)?.data.orEmpty()

    ShopScreen(
        profile = profile,
        isAdmin = isAdmin,
        categoriesState = categoriesState,
        productsState = productsState,
        cartQuantities = cartQuantities,
        cartItems = cartItems,
        addresses = addresses,
        activeAddress = activeAddress,
        pricing = pricingSummary,
        redeemPoints = redeemPoints,
        useWallet = useWallet,
        selectedProductReviewsState = selectedProductReviewsState,
        isBusy = isBusy,
        onIncrementCart = viewModel::incrementCart,
        onDecrementCart = viewModel::decrementCart,
        onSelectAddress = viewModel::selectAddress,
        onToggleRedeemPoints = viewModel::toggleRedeemPoints,
        onToggleUseWallet = viewModel::toggleUseWallet,
        onOpenProductReviews = viewModel::selectProductForReviews,
        onSubmitReview = viewModel::submitProductReview,
        onPlaceOrder = { method, ref, phone, onDone ->
            viewModel.placeOrder(method, ref, phone) { orderId, unlockedBox, fullBillText ->
                onOrderConfirmed(
                    orderId,
                    phone.ifBlank { profile?.phone.orEmpty() },
                    fullBillText,
                    unlockedBox
                )
                onDone(orderId, unlockedBox, fullBillText)
            }
        },
        onSeedCatalog = viewModel::seedStarterCatalog,
        onNavigateToRewards = onNavigateToRewards,
        onNavigateToOrders = onNavigateToOrders
    )
}

@Composable
private fun OrdersTabContainer(
    viewModel: KiranaViewModel,
    uid: String,
    onOpenHelpForOrder: (String) -> Unit,
    onOpenLiveMap: (String) -> Unit
) {
    val context = LocalContext.current
    val ordersState by viewModel.orders.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val profile = (profileState as? DataState.Success)?.data

    OrdersTrackingScreen(
        ordersState = ordersState,
        currentUserId = uid,
        customerPhone = profile?.phone.orEmpty(),
        isBusy = isBusy,
        onReturnOrderToWallet = { order, reason ->
            viewModel.returnOrderToWallet(order, reason) { refunded ->
                OrderNotificationHelper.showOrderNotification(
                    context = context,
                    title = "Chhota Bazaar Wallet Refund",
                    message = "Rs ${String.format(Locale.US, "%.2f", refunded)} refunded strictly to your Chhota Bazaar Wallet for Order #${order.id.take(6).uppercase()}."
                )
            }
        },
        onOpenHelpForOrder = { order -> onOpenHelpForOrder(order.id) },
        onOpenLiveMap = { order -> onOpenLiveMap(order.id) }
    )
}

@Composable
private fun WalletTabContainer(viewModel: KiranaViewModel) {
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val walletTxState by viewModel.walletTransactions.collectAsStateWithLifecycle()
    val loyaltyTxState by viewModel.loyaltyTransactions.collectAsStateWithLifecycle()
    val addressesState by viewModel.addresses.collectAsStateWithLifecycle()
    val rewardCelebration by viewModel.rewardCelebrationMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    RewardsWalletScreen(
        profile = (profileState as? DataState.Success)?.data,
        walletTx = (walletTxState as? DataState.Success)?.data.orEmpty(),
        loyaltyTx = (loyaltyTxState as? DataState.Success)?.data.orEmpty(),
        addresses = (addressesState as? DataState.Success)?.data.orEmpty(),
        rewardCelebrationMessage = rewardCelebration,
        isBusy = isBusy,
        onClaimRewardBox = viewModel::claimMysteryRewardBox,
        onDismissCelebration = viewModel::clearRewardCelebration,
        onSaveAddress = viewModel::saveAddress,
        onDeleteAddress = viewModel::deleteAddress
    )
}

@Composable
private fun HelpTabContainer(
    viewModel: KiranaViewModel,
    uid: String,
    prefillOrderId: String?,
    onClearPrefillOrder: () -> Unit
) {
    val supportTicketsState by viewModel.supportTickets.collectAsStateWithLifecycle()
    val selectedTicket by viewModel.selectedTicket.collectAsStateWithLifecycle()
    val selectedTicketMessagesState by viewModel.selectedTicketMessages.collectAsStateWithLifecycle()
    val ordersState by viewModel.orders.collectAsStateWithLifecycle()
    val aiSupportState by viewModel.aiSupportState.collectAsStateWithLifecycle()

    val allOrders = (ordersState as? DataState.Success)?.data.orEmpty()
    val myOrders = remember(allOrders, uid) { allOrders.filter { it.userId == uid } }

    HelpChatScreen(
        ticketsState = supportTicketsState,
        selectedTicket = selectedTicket,
        messagesState = selectedTicketMessagesState,
        myOrders = myOrders,
        aiSupportState = aiSupportState,
        prefillOrderId = prefillOrderId,
        onSelectTicket = viewModel::selectSupportTicket,
        onCreateTicket = viewModel::createTicketAndOpen,
        onSendMessage = viewModel::sendHelpMessageWithAi,
        onClearPrefillOrder = onClearPrefillOrder
    )
}

@Composable
private fun AdminPanelTabContainer(
    viewModel: KiranaViewModel,
    onBack: () -> Unit,
    onLockAdmin: () -> Unit,
    onTrackOrderLive: (com.example.data.Order) -> Unit,
    onOpenTicket: (com.example.data.SupportTicket) -> Unit
) {
    val ordersState by viewModel.orders.collectAsStateWithLifecycle()
    val productsState by viewModel.products.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categories.collectAsStateWithLifecycle()
    val allCustomersState by viewModel.allCustomers.collectAsStateWithLifecycle()
    val deliveryBoysState by viewModel.deliveryBoys.collectAsStateWithLifecycle()
    val supportTicketsState by viewModel.supportTickets.collectAsStateWithLifecycle()
    val aiInsightsState by viewModel.aiAdminInsightsState.collectAsStateWithLifecycle()
    val aiBannerState by viewModel.aiBannerState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    AdminPanelScreen(
        orders = (ordersState as? DataState.Success)?.data.orEmpty(),
        products = (productsState as? DataState.Success)?.data.orEmpty(),
        categories = (categoriesState as? DataState.Success)?.data.orEmpty(),
        customers = (allCustomersState as? DataState.Success)?.data.orEmpty(),
        deliveryBoys = (deliveryBoysState as? DataState.Success)?.data.orEmpty(),
        supportTickets = (supportTicketsState as? DataState.Success)?.data.orEmpty(),
        aiInsightsState = aiInsightsState,
        aiBannerState = aiBannerState,
        isBusy = isBusy,
        onBack = onBack,
        onLockAdmin = onLockAdmin,
        onSeedCatalog = viewModel::seedStarterCatalog,
        onSaveCategory = viewModel::saveCategory,
        onDeleteCategory = viewModel::deleteCategory,
        onSaveProduct = viewModel::saveProduct,
        onDeleteProduct = viewModel::deleteProduct,
        onSaveDeliveryBoy = viewModel::saveDeliveryBoy,
        onDeleteDeliveryBoy = viewModel::deleteDeliveryBoy,
        onUpdateOrder = viewModel::adminUpdateOrder,
        onTrackOrderLive = onTrackOrderLive,
        onResolveTicket = viewModel::resolveTicket,
        onOpenTicket = onOpenTicket,
        onGenerateInsights = viewModel::generateAdminAiInsights,
        onGenerateBanner = viewModel::generateAdminPromoBanner,
        onShowMessage = viewModel::showSnackbar
    )
}

@Composable
private fun NotificationsInboxSheet(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onClose: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Order & Bill Notifications", style = MaterialTheme.typography.titleLarge)
            }
            TextButton(onClick = onClose) {
                Text("Close")
            }
        }
        Spacer(Modifier.height(8.dp))

        if (notifications.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("No notifications yet", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Order bills, rider dispatches, 6th-order rewards, and wallet refunds appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .padding(bottom = 24.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.unread) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (notif.unread) FontWeight.Bold else FontWeight.Medium
                                )
                                if (notif.unread) {
                                    TextButton(onClick = { onMarkRead(notif.id) }) {
                                        Text("Mark read")
                                    }
                                }
                            }
                            Text(
                                text = notif.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            notif.createdAt?.toDate()?.let { date ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = dateFmt.format(date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun StoreAmbienceSheet(
    musicState: AmbientMusicUiState,
    onTogglePlay: () -> Unit,
    onSelectInstrument: (AmbientInstrument) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Calm Store Ambience", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Soft Indian instrumental background music",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = onClose) { Text("Done") }
        }

        // Play / Pause Card
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (musicState.isPlaying) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            ),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (musicState.isPlaying) "Playing • ${musicState.instrument.label}" else "Ambience Paused",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = musicState.instrument.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onTogglePlay,
                    modifier = Modifier.testTag("toggle_ambient_music_button")
                ) {
                    Icon(
                        imageVector = if (musicState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (musicState.isPlaying) "Pause" else "Play")
                }
            }
        }

        // Instrument Selector: Light Bansuri Flute / Soft Sitar / Acoustic Guitar
        Text("Choose Instrument", style = MaterialTheme.typography.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AmbientInstrument.entries.forEach { inst ->
                val selected = musicState.instrument == inst
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectInstrument(inst) }
                        .testTag("select_instrument_${inst.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectInstrument(inst) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(inst.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                inst.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Gentle Volume Control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.VolumeUp,
                contentDescription = "Music Volume",
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Slider(
                value = musicState.volume,
                onValueChange = onVolumeChange,
                valueRange = 0.08f..0.95f,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text("${(musicState.volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(16.dp))
    }
}

