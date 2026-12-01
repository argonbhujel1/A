package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.*
import com.example.ui.components.MeghaBrandLogo
import com.example.ui.components.StatusBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    menuItems: List<FoodItem>,
    categories: List<FoodCategory>,
    orders: List<Order>,
    coupons: List<PromotionCoupon>,
    splashConfig: SplashConfig,
    deliverySettings: DeliverySettings,
    serverConfig: ServerConfig,
    unreadNotificationCount: Int = 0,
    language: AppLanguage,
    onAddFoodItem: (FoodItem) -> Unit,
    onUpdateFoodItem: (FoodItem) -> Unit,
    onDeleteFoodItem: (String) -> Unit,
    onResetMenuToDefaults: () -> Unit,
    onAssignRider: (orderId: String, riderId: String, riderName: String, riderPhone: String) -> Unit,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus) -> Unit,
    onVerifyPayment: (orderId: String, verified: Boolean) -> Unit,
    onAddCoupon: (PromotionCoupon) -> Unit,
    onToggleCoupon: (String) -> Unit,
    onDeleteCoupon: (String) -> Unit,
    onUpdateSplashConfig: (SplashConfig) -> Unit,
    onUpdateDeliverySettings: (DeliverySettings) -> Unit,
    onUpdateServerConfig: (ServerConfig) -> Unit,
    onVerifySmtp: suspend (ServerConfig) -> Result<String> = { Result.failure(Exception("Not implemented")) },
    onSavePickedFoodImage: (Uri) -> Result<String> = { Result.failure(Exception("Not implemented")) },
    onFormatEnvExport: (ServerConfig) -> String = { "" },
    onNotificationsClick: () -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Menu, 1: Orders, 2: Coupons, 3: Settings
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToEdit by remember { mutableStateOf<FoodItem?>(null) }
    var showAddCouponDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBackClick) {
                                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                            }
                            MeghaBrandLogo(imageUrl = splashConfig.imageUrl, size = 32.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Admin Panel",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            )
                        }

                        IconButton(
                            onClick = onNotificationsClick,
                            modifier = Modifier.testTag("admin_notifications_bell")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge(containerColor = RedBrand, contentColor = Color.White) {
                                            Text(unreadNotificationCount.toString(), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Admin Notifications",
                                    tint = EmeraldPrimary
                                )
                            }
                        }
                    }

                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = EmeraldPrimary,
                        edgePadding = 8.dp
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Menu (${menuItems.size})", fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Orders (${orders.size})", fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Coupons (${coupons.size})", fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Settings", fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = RedBrand,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_food_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Food Item")
                }
            } else if (selectedTab == 2) {
                FloatingActionButton(
                    onClick = { showAddCouponDialog = true },
                    containerColor = RedBrand,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_coupon_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Create Coupon")
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (selectedTab) {
                0 -> {
                    // Menu Management Tab
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "All Dishes (${menuItems.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                OutlinedButton(
                                    onClick = onResetMenuToDefaults,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset from Website", fontSize = 11.sp)
                                }
                            }
                        }

                        items(menuItems) { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(12.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(item.imageUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = item.nameEn,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CreamSurfaceVariant),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.nameEn,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = if (item.isAvailable) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = if (item.isAvailable) "Available" else "Sold Out",
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = if (item.isAvailable) Color(0xFF2E7D32) else RedBrand,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    )
                                                )
                                            }
                                        }

                                        Text(
                                            text = "Category: ${item.categoryId} • Rs. ${item.effectivePrice.toInt()}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = { itemToEdit = item }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = EmeraldPrimary)
                                        }
                                        IconButton(onClick = { onDeleteFoodItem(item.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RedBrand)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    // Orders Management Tab
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(orders) { order ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = order.orderNumber,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = EmeraldPrimary
                                                )
                                            )
                                            Text(
                                                text = "${order.customerName} • ${order.customerPhone}",
                                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                            )
                                        }
                                        StatusBadge(status = order.orderStatus, language = language)
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "Address: ${order.deliveryAddress}, ${order.locality}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                                    )

                                    Text(
                                        text = "Total: Rs. ${order.totalPayableNpr.toInt()} • Payment: ${order.paymentMethod.name} (${order.paymentStatus.name})",
                                        style = MaterialTheme.typography.bodySmall.copy(color = RedBrand, fontWeight = FontWeight.Bold)
                                    )

                                    if (order.paymentProofReference != null) {
                                        Text(
                                            text = "QR Txn ID: ${order.paymentProofReference}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = GoldDark, fontWeight = FontWeight.Bold)
                                        )
                                    }

                                    Divider(modifier = Modifier.padding(vertical = 10.dp), color = BorderSubtle)

                                    // Status update buttons & Rider assignment
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Assign Rider Dropdown / Buttons
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    onAssignRider(order.orderId, "rider_bikash", "Bikash Rai", "9819329559")
                                                },
                                                border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text("Assign Bikash", fontSize = 10.sp)
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    onAssignRider(order.orderId, "rider_sandesh", "Sandesh Shrestha", "9812387437")
                                                },
                                                border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text("Assign Sandesh", fontSize = 10.sp)
                                            }
                                        }

                                        // Status forward
                                        Button(
                                            onClick = {
                                                val nextStatus = when (order.orderStatus) {
                                                    OrderStatus.PENDING -> OrderStatus.CONFIRMED
                                                    OrderStatus.CONFIRMED -> OrderStatus.PREPARING
                                                    OrderStatus.PREPARING -> OrderStatus.READY
                                                    OrderStatus.READY -> OrderStatus.ON_THE_WAY
                                                    OrderStatus.ASSIGNED -> OrderStatus.ON_THE_WAY
                                                    OrderStatus.ON_THE_WAY -> OrderStatus.DELIVERED
                                                    else -> OrderStatus.DELIVERED
                                                }
                                                onUpdateOrderStatus(order.orderId, nextStatus)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RedBrand,
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text("Next Status →", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    // Coupons Management Tab
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Promo Coupons (${coupons.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Button(
                                    onClick = { showAddCouponDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RedBrand,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Create Coupon", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (coupons.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.LocalOffer, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text("No coupons created yet", fontWeight = FontWeight.Bold)
                                        Text("Tap 'Create Coupon' to add discount codes.", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                                    }
                                }
                            }
                        } else {
                            items(coupons) { coupon ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Surface(
                                                    color = GoldContainer,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = coupon.code,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = EmeraldDark
                                                        )
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (coupon.discountPercentage > 0) "${coupon.discountPercentage.toInt()}% OFF" else "Rs. ${coupon.flatDiscountNpr.toInt()} OFF",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = RedBrand
                                                    )
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = coupon.titleEn.ifBlank { "Discount Coupon" },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                            )
                                            Text(
                                                text = "Min order: Rs. ${coupon.minOrderAmountNpr.toInt()}",
                                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(
                                                checked = coupon.isActive,
                                                onCheckedChange = { onToggleCoupon(coupon.code) }
                                            )
                                            IconButton(onClick = { onDeleteCoupon(coupon.code) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete Coupon", tint = RedBrand)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    // Settings Tab (Splash, Delivery, Database URL, SMTP Mail)
                    var splashTitle by remember { mutableStateOf(splashConfig.title) }
                    var splashSubtitle by remember { mutableStateOf(splashConfig.subtitle) }
                    var splashImage by remember { mutableStateOf(splashConfig.imageUrl) }
                    var baseDeliveryFee by remember { mutableStateOf(deliverySettings.fixedDeliveryChargeNpr.toInt().toString()) }
                    var freeDeliveryThreshold by remember { mutableStateOf(deliverySettings.freeDeliveryOverNpr.toInt().toString()) }
                    var isRestaurantOpen by remember { mutableStateOf(deliverySettings.isRestaurantOpen) }

                    var apiBaseUrl by remember(serverConfig.apiBaseUrl) { mutableStateOf(serverConfig.apiBaseUrl) }
                    var databaseUrl by remember(serverConfig.databaseUrl) { mutableStateOf(serverConfig.databaseUrl) }
                    var smtpHost by remember(serverConfig.smtpHost) { mutableStateOf(serverConfig.smtpHost) }
                    var smtpPort by remember(serverConfig.smtpPort) { mutableStateOf(serverConfig.smtpPort.toString()) }
                    var smtpUsername by remember(serverConfig.smtpUsername) { mutableStateOf(serverConfig.smtpUsername) }
                    var smtpPassword by remember(serverConfig.smtpPassword) { mutableStateOf(serverConfig.smtpPassword) }
                    var smtpFromEmail by remember(serverConfig.smtpFromEmail) { mutableStateOf(serverConfig.smtpFromEmail) }
                    var smtpFromName by remember(serverConfig.smtpFromName) { mutableStateOf(serverConfig.smtpFromName) }
                    var smtpUseTls by remember(serverConfig.smtpUseTls) { mutableStateOf(serverConfig.smtpUseTls) }
                    var smtpPassVisible by remember { mutableStateOf(false) }
                    var isVerifyingSmtp by remember { mutableStateOf(false) }
                    var smtpFeedbackMsg by remember { mutableStateOf<String?>(null) }
                    var smtpFeedbackIsError by remember { mutableStateOf(false) }

                    var googleWebClientId by remember(serverConfig.googleWebClientId) { mutableStateOf(serverConfig.googleWebClientId) }
                    var googleAndroidClientId by remember(serverConfig.googleAndroidClientId) { mutableStateOf(serverConfig.googleAndroidClientId) }
                    var googleClientSecret by remember(serverConfig.googleClientSecret) { mutableStateOf(serverConfig.googleClientSecret) }
                    var googleRedirectUri by remember(serverConfig.googleRedirectUri) { mutableStateOf(serverConfig.googleRedirectUri) }
                    var googleSecretVisible by remember { mutableStateOf(false) }

                    fun buildUpdatedServerConfig(): ServerConfig = serverConfig.copy(
                        apiBaseUrl = apiBaseUrl,
                        databaseUrl = databaseUrl,
                        smtpHost = smtpHost,
                        smtpPort = smtpPort.toIntOrNull() ?: 587,
                        smtpUsername = smtpUsername,
                        smtpPassword = smtpPassword,
                        smtpFromEmail = smtpFromEmail,
                        smtpFromName = smtpFromName,
                        smtpUseTls = smtpUseTls,
                        googleWebClientId = googleWebClientId,
                        googleAndroidClientId = googleAndroidClientId,
                        googleClientSecret = googleClientSecret,
                        googleRedirectUri = googleRedirectUri
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Hosted App & Database URL", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Hosted Backend API & Database connection configuration",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = apiBaseUrl,
                                        onValueChange = { apiBaseUrl = it },
                                        label = { Text("Hosted App URL") },
                                        placeholder = { Text("https://meghahotelapkfinal.vercel.app/") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_api_url_input")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = databaseUrl,
                                        onValueChange = { databaseUrl = it },
                                        label = { Text("DATABASE_URL (PostgreSQL / MongoDB / SQL)") },
                                        placeholder = { Text("postgresql://user:pass@host:5432/megahotel") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_database_url_input")
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { onUpdateServerConfig(buildUpdatedServerConfig()) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("admin_save_db_button")
                                    ) {
                                        Text("Save Database & Host URL")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_google_env_card"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Google Login (.env) Config", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary))
                                        Surface(
                                            color = if (googleWebClientId.isNotBlank()) EmeraldContainer else GoldContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (googleWebClientId.isNotBlank()) "Configured ✓" else "Not Set",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (googleWebClientId.isNotBlank()) EmeraldPrimary else EmeraldDark
                                                )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Add GOOGLE_WEB_CLIENT_ID & OAuth .env values to enable Google Sign-In on the Login screen.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = googleWebClientId,
                                        onValueChange = { googleWebClientId = it },
                                        label = { Text("GOOGLE_WEB_CLIENT_ID *") },
                                        placeholder = { Text("1234567890-xxxx.apps.googleusercontent.com") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_web_client_id_input")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = googleAndroidClientId,
                                        onValueChange = { googleAndroidClientId = it },
                                        label = { Text("GOOGLE_ANDROID_CLIENT_ID (Optional)") },
                                        placeholder = { Text("1234567890-yyyy.apps.googleusercontent.com") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_android_client_id_input")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = googleClientSecret,
                                        onValueChange = { googleClientSecret = it },
                                        label = { Text("GOOGLE_CLIENT_SECRET (Backend .env)") },
                                        visualTransformation = if (googleSecretVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { googleSecretVisible = !googleSecretVisible }) {
                                                Icon(
                                                    imageVector = if (googleSecretVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = "Toggle Google Client Secret"
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_client_secret_input")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = googleRedirectUri,
                                        onValueChange = { googleRedirectUri = it },
                                        label = { Text("GOOGLE_REDIRECT_URI (Optional)") },
                                        placeholder = { Text("https://meghahotelapkfinal.vercel.app/api/auth/google/callback") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_google_redirect_uri_input")
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onUpdateServerConfig(buildUpdatedServerConfig()) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RedBrand,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("admin_save_google_env_button")
                                        ) {
                                            Text("Save Google Env")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val envText = onFormatEnvExport(buildUpdatedServerConfig())
                                                if (envText.isNotBlank()) {
                                                    clipboardManager.setText(AnnotatedString(envText))
                                                    Toast.makeText(context, ".env copied to clipboard ✓", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                            modifier = Modifier.testTag("admin_copy_env_button")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Copy .env")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            val isSmtpReady = smtpHost.isNotBlank() &&
                                (smtpUsername.isNotBlank() || smtpFromEmail.isNotBlank()) &&
                                smtpPassword.isNotBlank()
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_smtp_settings_card"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "SMTP Mail Settings",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPrimary
                                            )
                                        )
                                        Surface(
                                            color = if (isSmtpReady) EmeraldContainer else GoldContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (isSmtpReady) "Configured ✓" else "Not Set",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSmtpReady) EmeraldPrimary else EmeraldDark
                                                )
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Configure SMTP credentials for OTP verification & order email notifications",
                                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = smtpHost,
                                            onValueChange = {
                                                smtpHost = it
                                                smtpFeedbackMsg = null
                                            },
                                            label = { Text("SMTP Host") },
                                            placeholder = { Text("smtp.gmail.com") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(2f)
                                                .testTag("admin_smtp_host_input")
                                        )
                                        OutlinedTextField(
                                            value = smtpPort,
                                            onValueChange = {
                                                smtpPort = it
                                                smtpFeedbackMsg = null
                                            },
                                            label = { Text("Port") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = smtpUsername,
                                        onValueChange = {
                                            smtpUsername = it
                                            smtpFeedbackMsg = null
                                        },
                                        label = { Text("SMTP Username / Email") },
                                        placeholder = { Text("argonbhujel1@gmail.com") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_smtp_username_input")
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = smtpPassword,
                                        onValueChange = {
                                            smtpPassword = it
                                            smtpFeedbackMsg = null
                                        },
                                        label = { Text("SMTP Password / App Key") },
                                        visualTransformation = if (smtpPassVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = { smtpPassVisible = !smtpPassVisible }) {
                                                Icon(
                                                    imageVector = if (smtpPassVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = "Toggle SMTP Password"
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_smtp_password_input")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "For Gmail (smtp.gmail.com), use a 16-digit Google App Password (spaces are stripped automatically).",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = smtpFromEmail,
                                        onValueChange = {
                                            smtpFromEmail = it
                                            smtpFeedbackMsg = null
                                        },
                                        label = { Text("Sender (From) Email") },
                                        placeholder = { Text("argonbhujel1@gmail.com") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = smtpFromName,
                                        onValueChange = { smtpFromName = it },
                                        label = { Text("Sender Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Use TLS / STARTTLS")
                                        Switch(
                                            checked = smtpUseTls,
                                            onCheckedChange = { smtpUseTls = it }
                                        )
                                    }

                                    if (smtpFeedbackMsg != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Surface(
                                            color = if (smtpFeedbackIsError) RedLight else EmeraldContainer,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = smtpFeedbackMsg!!,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = if (smtpFeedbackIsError) RedBrand else EmeraldDark,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onUpdateServerConfig(buildUpdatedServerConfig()) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = RedBrand,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("admin_save_smtp_button")
                                        ) {
                                            Text("Save SMTP")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    isVerifyingSmtp = true
                                                    smtpFeedbackMsg = null
                                                    val res = onVerifySmtp(buildUpdatedServerConfig())
                                                    isVerifyingSmtp = false
                                                    res.onSuccess { msg ->
                                                        smtpFeedbackIsError = false
                                                        smtpFeedbackMsg = msg
                                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        smtpFeedbackIsError = true
                                                        smtpFeedbackMsg = err.message ?: "SMTP verification failed"
                                                    }
                                                }
                                            },
                                            enabled = !isVerifyingSmtp,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                            modifier = Modifier.testTag("admin_verify_smtp_button")
                                        ) {
                                            if (isVerifyingSmtp) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                            }
                                            Text("Verify & Send Email")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Splash Screen Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = splashTitle,
                                        onValueChange = { splashTitle = it },
                                        label = { Text("Splash Title") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = splashSubtitle,
                                        onValueChange = { splashSubtitle = it },
                                        label = { Text("Splash Subtitle") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = splashImage,
                                        onValueChange = { splashImage = it },
                                        label = { Text("Splash Image URL") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            onUpdateSplashConfig(
                                                splashConfig.copy(
                                                    title = splashTitle,
                                                    subtitle = splashSubtitle,
                                                    imageUrl = splashImage
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Save Splash Settings")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Delivery Rules & Operations", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedTextField(
                                        value = baseDeliveryFee,
                                        onValueChange = { baseDeliveryFee = it },
                                        label = { Text("Fixed Delivery Fee beyond 2km (Rs.)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = freeDeliveryThreshold,
                                        onValueChange = { freeDeliveryThreshold = it },
                                        label = { Text("Free Delivery Over (Rs.)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Restaurant Open for Orders")
                                        Switch(
                                            checked = isRestaurantOpen,
                                            onCheckedChange = { isRestaurantOpen = it }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            val fee = baseDeliveryFee.toDoubleOrNull() ?: 100.0
                                            onUpdateDeliverySettings(
                                                deliverySettings.copy(
                                                    fixedDeliveryChargeNpr = fee,
                                                    baseDeliveryChargeNpr = fee,
                                                    freeDeliveryOverNpr = freeDeliveryThreshold.toDoubleOrNull() ?: 1000.0,
                                                    isRestaurantOpen = isRestaurantOpen
                                                )
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Save Delivery Rules")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Coupon Dialog
    if (showAddCouponDialog) {
        var couponCode by remember { mutableStateOf("") }
        var titleEn by remember { mutableStateOf("") }
        var titleNp by remember { mutableStateOf("") }
        var isPercent by remember { mutableStateOf(false) }
        var discountValue by remember { mutableStateOf("50") }
        var minOrderAmount by remember { mutableStateOf("500") }
        var isActive by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddCouponDialog = false },
            title = { Text("Create Promo Coupon", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(
                            value = couponCode,
                            onValueChange = { couponCode = it.uppercase() },
                            label = { Text("Coupon Code * (e.g. MEGHA100)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = titleEn,
                            onValueChange = { titleEn = it },
                            label = { Text("Offer Title (English)") },
                            placeholder = { Text("Flat Rs. 100 Off") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = titleNp,
                            onValueChange = { titleNp = it },
                            label = { Text("Offer Title (Nepali)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !isPercent,
                                onClick = { isPercent = false },
                                label = { Text("Flat Rs.") }
                            )
                            FilterChip(
                                selected = isPercent,
                                onClick = { isPercent = true },
                                label = { Text("Percentage %") }
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = discountValue,
                            onValueChange = { discountValue = it },
                            label = { Text(if (isPercent) "Discount Percentage (%)" else "Flat Discount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = minOrderAmount,
                            onValueChange = { minOrderAmount = it },
                            label = { Text("Minimum Order Amount (Rs.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isActive, onCheckedChange = { isActive = it })
                            Text("Active immediately")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (couponCode.isNotBlank()) {
                            val value = discountValue.toDoubleOrNull() ?: 50.0
                            val minOrder = minOrderAmount.toDoubleOrNull() ?: 500.0
                            onAddCoupon(
                                PromotionCoupon(
                                    code = couponCode.trim().uppercase(),
                                    titleEn = titleEn.ifBlank { if (isPercent) "${value.toInt()}% Off" else "Rs. ${value.toInt()} Off" },
                                    titleNp = titleNp.ifBlank { titleEn },
                                    discountPercentage = if (isPercent) value else 0.0,
                                    flatDiscountNpr = if (isPercent) 0.0 else value,
                                    minOrderAmountNpr = minOrder,
                                    isActive = isActive
                                )
                            )
                            showAddCouponDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RedBrand,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save Coupon")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddCouponDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = RedBrand)
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add / Edit Food Item Dialog (with Zero-Permission Photo Picker)
    if (showAddDialog || itemToEdit != null) {
        val editing = itemToEdit
        var nameEn by remember(editing) { mutableStateOf(editing?.nameEn ?: "") }
        var nameNp by remember(editing) { mutableStateOf(editing?.nameNp ?: "") }
        var price by remember(editing) { mutableStateOf(editing?.priceNpr?.toInt()?.toString() ?: "") }
        var categoryId by remember(editing) { mutableStateOf(editing?.categoryId ?: "momo") }
        var descEn by remember(editing) { mutableStateOf(editing?.descriptionEn ?: "") }
        var imageUrl by remember(editing) { mutableStateOf(editing?.imageUrl ?: "") }
        var isVeg by remember(editing) { mutableStateOf(editing?.isVeg ?: false) }
        var isPopular by remember(editing) { mutableStateOf(editing?.isPopular ?: false) }
        var isAvailable by remember(editing) { mutableStateOf(editing?.isAvailable ?: true) }

        val foodImagePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { pickedUri ->
            if (pickedUri != null) {
                onSavePickedFoodImage(pickedUri)
                    .onSuccess { savedFileUri ->
                        imageUrl = savedFileUri
                        Toast.makeText(context, "Food photo selected ✓", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Could not load photo", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                itemToEdit = null
            },
            title = {
                Text(if (editing != null) "Edit Food Item" else "Add New Food Item", fontWeight = FontWeight.Bold)
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        // Food Photo Preview + Gallery Picker
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CreamSurfaceVariant)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(imageUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Dish Photo Preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = {
                                        foodImagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_pick_food_image_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (language == AppLanguage.NEPALI) "ग्यालेरीबाट फोटो छान्नुहोस्" else "Pick Photo from Gallery",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Or paste an image URL below",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 10.sp)
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = nameEn,
                            onValueChange = { nameEn = it },
                            label = { Text("English Name *") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = nameNp,
                            onValueChange = { nameNp = it },
                            label = { Text("Nepali Name (नेपाली नाम)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = price,
                            onValueChange = { price = it },
                            label = { Text("Price in NPR (Rs.) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = categoryId,
                            onValueChange = { categoryId = it },
                            label = { Text("Category (momo, chicken, snacks, etc.)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = imageUrl,
                            onValueChange = { imageUrl = it },
                            label = { Text("Image URL or Local Gallery Path") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = descEn,
                            onValueChange = { descEn = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isVeg, onCheckedChange = { isVeg = it })
                            Text("Vegetarian")
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isPopular, onCheckedChange = { isPopular = it })
                            Text("Mark Popular")
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isAvailable, onCheckedChange = { isAvailable = it })
                            Text("Available in Stock")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedPrice = price.toDoubleOrNull() ?: 100.0
                        val newItem = FoodItem(
                            id = editing?.id ?: "food_${System.currentTimeMillis()}",
                            nameEn = nameEn.ifBlank { "Custom Dish" },
                            nameNp = nameNp,
                            descriptionEn = descEn,
                            descriptionNp = "",
                            categoryId = categoryId,
                            priceNpr = parsedPrice,
                            imageUrl = imageUrl.ifBlank { "https://meghahotel.vercel.app/static/uploads/menu/chicken-wings.jpg" },
                            isVeg = isVeg,
                            isPopular = isPopular,
                            isAvailable = isAvailable
                        )
                        if (editing != null) {
                            onUpdateFoodItem(newItem)
                        } else {
                            onAddFoodItem(newItem)
                        }
                        showAddDialog = false
                        itemToEdit = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RedBrand,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save Dish")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        itemToEdit = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RedBrand)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun KitchenStaffScreen(
    orders: List<Order>,
    language: AppLanguage,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kitchenQueue = remember(orders) {
        orders.filter {
            it.orderStatus == OrderStatus.PENDING ||
            it.orderStatus == OrderStatus.CONFIRMED ||
            it.orderStatus == OrderStatus.PREPARING ||
            it.orderStatus == OrderStatus.READY
        }
    }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Kitchen Order Queue",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        if (kitchenQueue.isEmpty()) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.SoupKitchen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("No pending kitchen orders!", fontWeight = FontWeight.Bold)
                    Text("New food preparation orders will appear here automatically.", color = TextMuted)
                }
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(kitchenQueue) { order ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = order.orderNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                )
                                StatusBadge(status = order.orderStatus, language = language)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            order.items.forEach { it ->
                                Text(
                                    text = "• ${it.quantity}x ${it.nameEn}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                if (it.specialInstructions.isNotBlank()) {
                                    Text(
                                        text = "   Note: ${it.specialInstructions}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = RedBrand)
                                    )
                                }
                            }

                            if (order.specialInstructions.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Order Note: ${order.specialInstructions}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = GoldDark, fontWeight = FontWeight.Bold)
                                )
                            }

                            Divider(modifier = Modifier.padding(vertical = 10.dp), color = BorderSubtle)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (order.orderStatus == OrderStatus.PENDING || order.orderStatus == OrderStatus.CONFIRMED) {
                                    Button(
                                        onClick = { onUpdateOrderStatus(order.orderId, OrderStatus.PREPARING) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Start Cooking")
                                    }
                                }

                                if (order.orderStatus == OrderStatus.PREPARING) {
                                    Button(
                                        onClick = { onUpdateOrderStatus(order.orderId, OrderStatus.READY) },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Mark Ready for Pickup ✓")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RiderStaffScreen(
    currentRider: UserProfile?,
    orders: List<Order>,
    language: AppLanguage,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus) -> Unit,
    onUpdateRiderGps: (orderId: String, lat: Double, lng: Double) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val assignedDeliveries = remember(orders, currentRider) {
        orders.filter {
            it.assignedRiderId == currentRider?.id ||
            it.orderStatus == OrderStatus.ASSIGNED ||
            it.orderStatus == OrderStatus.ON_THE_WAY
        }
    }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Rider Delivery Console",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        )
                        Text(
                            text = "Logged in: ${currentRider?.fullName ?: "Rider"}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        if (assignedDeliveries.isEmpty()) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Moped, contentDescription = null, tint = TextMuted, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("No active assigned deliveries!", fontWeight = FontWeight.Bold)
                    Text("When the Admin assigns an order, it will appear here.", color = TextMuted)
                }
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(assignedDeliveries) { order ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = order.orderNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                )
                                StatusBadge(status = order.orderStatus, language = language)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "Customer: ${order.customerName} (${order.customerPhone})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Address: ${order.deliveryAddress}, ${order.locality}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                            if (order.deliveryNotes.isNotBlank()) {
                                Text(
                                    text = "Notes: ${order.deliveryNotes}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = RedBrand)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Amount to collect: Rs. ${order.totalPayableNpr.toInt()} (${order.paymentMethod.name})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldDark)
                            )

                            Divider(modifier = Modifier.padding(vertical = 12.dp), color = BorderSubtle)

                            // Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (order.orderStatus != OrderStatus.ON_THE_WAY && order.orderStatus != OrderStatus.DELIVERED) {
                                    Button(
                                        onClick = {
                                            onUpdateOrderStatus(order.orderId, OrderStatus.ON_THE_WAY)
                                            // Start GPS update
                                            onUpdateRiderGps(order.orderId, 26.666500, 87.638100)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Accept & Start Delivery")
                                    }
                                }

                                if (order.orderStatus == OrderStatus.ON_THE_WAY) {
                                    Button(
                                        onClick = {
                                            onUpdateOrderStatus(order.orderId, OrderStatus.DELIVERED)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedBrand,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Mark as Delivered ✓")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
