package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.remote.AdminServerConfigRequest
import com.example.data.remote.ApiClient
import com.example.data.remote.RemoteOrderItem
import com.example.data.remote.SendOtpRequest
import com.example.data.remote.SmtpEmailSender
import com.example.data.remote.SubmitOrderRequest
import com.example.data.remote.VerifyOtpRequest
import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.notification.MeghaNotificationHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

class MeghaRepository(private val context: Context) {

    companion object {
        const val ADMIN_EMAIL = "argonbhujel1@gmail.com"
    }

    private val prefs = context.getSharedPreferences("megha_hotel_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(Dispatchers.IO)
    val notificationHelper = MeghaNotificationHelper.getInstance(context)

    // Language state
    private val _language = MutableStateFlow(
        if (prefs.getString("pref_language", "en") == "ne") AppLanguage.NEPALI else AppLanguage.ENGLISH
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        prefs.edit().putString("pref_language", lang.code).apply()
    }

    // Menu Categories
    private val _categories = MutableStateFlow<List<FoodCategory>>(MeghaHotelDefaults.categories)
    val categories: StateFlow<List<FoodCategory>> = _categories.asStateFlow()

    // Menu Items
    private val _menuItems = MutableStateFlow<List<FoodItem>>(loadSavedMenuItems())
    val menuItems: StateFlow<List<FoodItem>> = _menuItems.asStateFlow()

    // Shopping Cart
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    // Coupons & Active Promotion
    private val _coupons = MutableStateFlow<List<PromotionCoupon>>(loadSavedCoupons())
    val coupons: StateFlow<List<PromotionCoupon>> = _coupons.asStateFlow()

    private val _appliedCoupon = MutableStateFlow<PromotionCoupon?>(null)
    val appliedCoupon: StateFlow<PromotionCoupon?> = _appliedCoupon.asStateFlow()

    // Delivery & Restaurant Settings
    private val _deliverySettings = MutableStateFlow(loadDeliverySettings())
    val deliverySettings: StateFlow<DeliverySettings> = _deliverySettings.asStateFlow()

    // Server, Database & SMTP Configuration
    private val _serverConfig = MutableStateFlow(loadServerConfig())
    val serverConfig: StateFlow<ServerConfig> = _serverConfig.asStateFlow()

    // Splash Configuration
    private val _splashConfig = MutableStateFlow(loadSplashConfig())
    val splashConfig: StateFlow<SplashConfig> = _splashConfig.asStateFlow()

    // User Session
    private val _currentUser = MutableStateFlow<UserProfile?>(loadSavedUser())
    val currentUser: StateFlow<UserProfile?> = _currentUser.asStateFlow()

    // Orders List
    private val _orders = MutableStateFlow<List<Order>>(loadSavedOrders())
    val orders: StateFlow<List<Order>> = _orders.asStateFlow()

    // Targeted Notifications
    private val _notifications = MutableStateFlow<List<AppNotification>>(loadSavedNotifications())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    init {
        ApiClient.updateBaseUrl(_serverConfig.value.apiBaseUrl)
    }

    // --- MENU ITEM OPERATIONS ---
    fun addMenuItem(item: FoodItem) {
        val updated = _menuItems.value + item
        _menuItems.value = updated
        saveMenuItems(updated)
    }

    fun updateMenuItem(item: FoodItem) {
        val updated = _menuItems.value.map { if (it.id == item.id) item else it }
        _menuItems.value = updated
        saveMenuItems(updated)
    }

    fun deleteMenuItem(itemId: String) {
        val updated = _menuItems.value.filterNot { it.id == itemId }
        _menuItems.value = updated
        saveMenuItems(updated)
    }

    fun savePickedMenuImage(sourceUri: Uri): Result<String> {
        return try {
            val dir = File(context.filesDir, "menu_images")
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, "food_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(Exception("Could not open selected image"))
            Result.success(outFile.toURI().toString())
        } catch (e: Exception) {
            Result.failure(Exception("Failed to save image: ${e.message}"))
        }
    }

    fun resetMenuToDefaults() {
        val defaults = MeghaHotelDefaults.initialMenuItems
        _menuItems.value = defaults
        saveMenuItems(defaults)
    }

    private fun saveMenuItems(items: List<FoodItem>) {
        val jsonArray = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("nameEn", item.nameEn)
                put("nameNp", item.nameNp)
                put("descriptionEn", item.descriptionEn)
                put("descriptionNp", item.descriptionNp)
                put("categoryId", item.categoryId)
                put("priceNpr", item.priceNpr)
                put("discountPriceNpr", item.discountPriceNpr ?: JSONObject.NULL)
                put("imageUrl", item.imageUrl)
                put("isVeg", item.isVeg)
                put("isPopular", item.isPopular)
                put("isFeatured", item.isFeatured)
                put("isAvailable", item.isAvailable)
                put("prepTime", item.preparationTimeMinutes)
                put("stock", item.stockQuantity)
                put("lastUpdated", item.lastUpdated)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString("saved_menu_items", jsonArray.toString()).apply()
    }

    private fun loadSavedMenuItems(): List<FoodItem> {
        val saved = prefs.getString("saved_menu_items", null) ?: return MeghaHotelDefaults.initialMenuItems
        return try {
            val jsonArray = JSONArray(saved)
            val list = mutableListOf<FoodItem>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    FoodItem(
                        id = obj.getString("id"),
                        nameEn = obj.getString("nameEn"),
                        nameNp = obj.optString("nameNp", ""),
                        descriptionEn = obj.optString("descriptionEn", ""),
                        descriptionNp = obj.optString("descriptionNp", ""),
                        categoryId = obj.getString("categoryId"),
                        priceNpr = obj.getDouble("priceNpr"),
                        discountPriceNpr = if (obj.isNull("discountPriceNpr")) null else obj.getDouble("discountPriceNpr"),
                        imageUrl = obj.getString("imageUrl"),
                        isVeg = obj.optBoolean("isVeg", false),
                        isPopular = obj.optBoolean("isPopular", false),
                        isFeatured = obj.optBoolean("isFeatured", false),
                        isAvailable = obj.optBoolean("isAvailable", true),
                        preparationTimeMinutes = obj.optInt("prepTime", 15),
                        stockQuantity = obj.optInt("stock", 50),
                        lastUpdated = obj.optLong("lastUpdated", System.currentTimeMillis())
                    )
                )
            }
            if (list.isNotEmpty()) list else MeghaHotelDefaults.initialMenuItems
        } catch (e: Exception) {
            MeghaHotelDefaults.initialMenuItems
        }
    }

    // --- CART OPERATIONS ---
    fun addToCart(foodItem: FoodItem, quantity: Int = 1, specialInstructions: String = "") {
        if (!foodItem.isAvailable) return
        val current = _cartItems.value.toMutableList()
        val index = current.indexOfFirst { it.foodItem.id == foodItem.id }
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(
                quantity = existing.quantity + quantity,
                specialInstructions = if (specialInstructions.isNotBlank()) specialInstructions else existing.specialInstructions
            )
        } else {
            current.add(CartItem(foodItem, quantity, specialInstructions))
        }
        _cartItems.value = current
    }

    fun updateCartQuantity(foodItemId: String, quantity: Int) {
        val current = _cartItems.value.toMutableList()
        if (quantity <= 0) {
            current.removeAll { it.foodItem.id == foodItemId }
        } else {
            val index = current.indexOfFirst { it.foodItem.id == foodItemId }
            if (index >= 0) {
                current[index] = current[index].copy(quantity = quantity)
            }
        }
        _cartItems.value = current
    }

    fun removeFromCart(foodItemId: String) {
        _cartItems.value = _cartItems.value.filterNot { it.foodItem.id == foodItemId }
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _appliedCoupon.value = null
    }

    // --- COUPON OPERATIONS ---
    fun applyCoupon(code: String): Result<PromotionCoupon> {
        val trimmed = code.trim().uppercase()
        val coupon = _coupons.value.find { it.code.uppercase() == trimmed && it.isActive }
            ?: return Result.failure(Exception("Invalid or expired coupon code"))

        val subtotal = calculateSubtotal()
        if (subtotal < coupon.minOrderAmountNpr) {
            return Result.failure(Exception("Minimum order of Rs. ${coupon.minOrderAmountNpr.toInt()} required for this coupon"))
        }

        _appliedCoupon.value = coupon
        return Result.success(coupon)
    }

    fun removeCoupon() {
        _appliedCoupon.value = null
    }

    fun addCoupon(coupon: PromotionCoupon): Result<Unit> {
        val cleanCode = coupon.code.trim().uppercase()
        if (cleanCode.isBlank()) {
            return Result.failure(Exception("Coupon code cannot be empty"))
        }
        val normalized = coupon.copy(code = cleanCode)
        val updated = _coupons.value.filterNot { it.code.equals(cleanCode, ignoreCase = true) } + normalized
        _coupons.value = updated
        saveCoupons(updated)
        return Result.success(Unit)
    }

    fun toggleCouponStatus(code: String) {
        val updated = _coupons.value.map {
            if (it.code.equals(code, ignoreCase = true)) it.copy(isActive = !it.isActive) else it
        }
        _coupons.value = updated
        saveCoupons(updated)
    }

    fun deleteCoupon(code: String) {
        val updated = _coupons.value.filterNot { it.code.equals(code, ignoreCase = true) }
        _coupons.value = updated
        saveCoupons(updated)
        if (_appliedCoupon.value?.code.equals(code, ignoreCase = true)) {
            _appliedCoupon.value = null
        }
    }

    private fun saveCoupons(coupons: List<PromotionCoupon>) {
        val arr = JSONArray()
        coupons.forEach { c ->
            arr.put(JSONObject().apply {
                put("code", c.code)
                put("titleEn", c.titleEn)
                put("titleNp", c.titleNp)
                put("discountPercentage", c.discountPercentage)
                put("flatDiscountNpr", c.flatDiscountNpr)
                put("minOrderAmountNpr", c.minOrderAmountNpr)
                put("isActive", c.isActive)
            })
        }
        prefs.edit().putString("saved_coupons", arr.toString()).apply()
    }

    private fun loadSavedCoupons(): List<PromotionCoupon> {
        val saved = prefs.getString("saved_coupons", null) ?: return MeghaHotelDefaults.defaultCoupons
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<PromotionCoupon>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    PromotionCoupon(
                        code = obj.getString("code"),
                        titleEn = obj.optString("titleEn", ""),
                        titleNp = obj.optString("titleNp", ""),
                        discountPercentage = obj.optDouble("discountPercentage", 0.0),
                        flatDiscountNpr = obj.optDouble("flatDiscountNpr", 0.0),
                        minOrderAmountNpr = obj.optDouble("minOrderAmountNpr", 500.0),
                        isActive = obj.optBoolean("isActive", true)
                    )
                )
            }
            list
        } catch (e: Exception) {
            MeghaHotelDefaults.defaultCoupons
        }
    }

    // --- PRICE CALCULATIONS ---
    fun calculateSubtotal(): Double {
        return _cartItems.value.sumOf { it.totalAmount }
    }

    fun calculateDiscount(): Double {
        val coupon = _appliedCoupon.value ?: return 0.0
        val subtotal = calculateSubtotal()
        return if (coupon.discountPercentage > 0) {
            (subtotal * coupon.discountPercentage) / 100.0
        } else {
            min(coupon.flatDiscountNpr, subtotal)
        }
    }

    fun calculateDeliveryCharge(customerLat: Double?, customerLng: Double?): Double {
        val settings = _deliverySettings.value
        val subtotal = calculateSubtotal()
        if (subtotal >= settings.freeDeliveryOverNpr) return 0.0

        if (customerLat == null || customerLng == null) {
            return settings.fixedDeliveryChargeNpr
        }

        val distanceKm = calculateDistanceKm(
            settings.restaurantLat, settings.restaurantLng,
            customerLat, customerLng
        )

        // 2km radius is FREE delivery (Rs. 0)
        return if (distanceKm <= settings.freeDeliveryRadiusKm) {
            0.0
        } else {
            // Beyond 2km, fixed delivery charge is Rs. 100
            settings.fixedDeliveryChargeNpr
        }
    }

    fun calculateDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0 // Radius of earth in km
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    // --- ORDER SUBMISSION & LIFECYCLE ---
    suspend fun placeOrder(
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        deliveryAddress: String,
        locality: String,
        landmark: String,
        deliveryNotes: String,
        specialInstructions: String,
        orderType: String,
        paymentMethod: PaymentMethod,
        customerLat: Double?,
        customerLng: Double?,
        paymentProofRef: String? = null
    ): Result<Order> {
        val cart = _cartItems.value
        if (cart.isEmpty()) return Result.failure(Exception("Cart is empty"))

        val subtotal = calculateSubtotal()
        if (subtotal < _deliverySettings.value.minOrderAmountNpr) {
            return Result.failure(Exception("न्यूनतम अर्डर रु. ५०० हुनुपर्छ। (Minimum order amount is Rs. 500)"))
        }

        // Validate delivery area: Urlabari & Damak
        if (orderType == "delivery") {
            val validAreas = listOf("urlabari", "damak", "उर्लाबारी", "दमक")
            val isAreaMatched = validAreas.any { area ->
                locality.lowercase().contains(area) || deliveryAddress.lowercase().contains(area)
            }
            val distanceKm = if (customerLat != null && customerLng != null) {
                calculateDistanceKm(
                    _deliverySettings.value.restaurantLat,
                    _deliverySettings.value.restaurantLng,
                    customerLat,
                    customerLng
                )
            } else 0.0

            if (!isAreaMatched && distanceKm > 15.0) {
                return Result.failure(Exception("डेलिभरी सेवा उर्लाबारी र दमकमा मात्र उपलब्ध छ। (Delivery is only available in Urlabari and Damak)"))
            }
        }

        val discount = calculateDiscount()
        val deliveryFee = if (orderType == "delivery") calculateDeliveryCharge(customerLat, customerLng) else 0.0
        val total = max(0.0, subtotal - discount + deliveryFee)

        val dateCode = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val randomSuffix = UUID.randomUUID().toString().take(4).uppercase()
        val orderNumber = "MH-$dateCode-$randomSuffix"
        val trackingToken = "trk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val orderId = "ord_${System.currentTimeMillis()}"

        val snapshots = cart.map {
            OrderItemSnapshot(
                foodItemId = it.foodItem.id,
                nameEn = it.foodItem.nameEn,
                nameNp = it.foodItem.nameNp,
                imageUrl = it.foodItem.imageUrl,
                unitPriceNpr = it.foodItem.effectivePrice,
                quantity = it.quantity,
                specialInstructions = it.specialInstructions
            )
        }

        val placingUser = _currentUser.value
        val ownerUserId = placingUser?.id ?: ""
        val ownerEmail = placingUser?.email?.trim()?.lowercase() ?: ""

        val order = Order(
            orderId = orderId,
            orderNumber = orderNumber,
            trackingToken = trackingToken,
            customerName = customerName,
            customerPhone = customerPhone,
            customerEmail = customerEmail,
            customerUserId = ownerUserId,
            ownerEmail = ownerEmail,
            deliveryAddress = deliveryAddress,
            locality = locality,
            landmark = landmark,
            deliveryNotes = deliveryNotes,
            specialInstructions = specialInstructions,
            orderType = orderType,
            items = snapshots,
            subtotalNpr = subtotal,
            discountNpr = discount,
            deliveryFeeNpr = deliveryFee,
            totalPayableNpr = total,
            paymentMethod = paymentMethod,
            paymentStatus = if (paymentMethod == PaymentMethod.QR && paymentProofRef != null) PaymentStatus.PENDING_VERIFICATION else PaymentStatus.PENDING_VERIFICATION,
            paymentProofReference = paymentProofRef,
            orderStatus = OrderStatus.PENDING,
            customerLat = customerLat,
            customerLng = customerLng,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )

        // Attempt submission to real Flask backend endpoint
        val remoteItems = snapshots.mapNotNull { snapshot ->
            snapshot.foodItemId.toIntOrNull()?.let { idInt ->
                RemoteOrderItem(
                    menuItemId = idInt,
                    quantity = snapshot.quantity,
                    specialInstructions = snapshot.specialInstructions.ifBlank { null }
                )
            }
        }

        if (remoteItems.isNotEmpty() && customerEmail.isNotBlank()) {
            try {
                val req = SubmitOrderRequest(
                    items = remoteItems,
                    orderType = orderType,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerEmail = customerEmail,
                    deliveryAddress = deliveryAddress,
                    deliveryNotes = deliveryNotes.ifBlank { null },
                    deliveryFeePaisa = (deliveryFee * 100).toInt(),
                    customerLat = customerLat?.toString(),
                    customerLng = customerLng?.toString(),
                    specialInstructions = specialInstructions.ifBlank { null }
                )
                ApiClient.apiService.submitOrder(
                    idempotencyKey = UUID.randomUUID().toString(),
                    request = req
                )
            } catch (e: Exception) {
                // Non-fatal: if offline or backend returns validation warning, local persistence still guarantees complete ordering workflow
            }
        }

        // Save order locally
        val updatedOrders = listOf(order) + _orders.value
        _orders.value = updatedOrders
        saveOrders(updatedOrders)

        // Clear shopping cart
        clearCart()

        // Track guest order ownership scoped to the current guest session ID
        if (placingUser?.role == UserRole.GUEST) {
            addGuestPlacedOrderId(placingUser.id, order.orderId)
        }

        // Notify Admin ONLY when an order is sent
        notifyAdminOnNewOrder(order)
        sendNewOrderEmails(order)

        return Result.success(order)
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val updated = _orders.value.map {
            if (it.orderId == orderId) {
                it.copy(orderStatus = newStatus, updatedAt = System.currentTimeMillis())
            } else it
        }
        _orders.value = updated
        saveOrders(updated)
        updated.find { it.orderId == orderId }?.let { order ->
            notifySpecificCustomerOnOrderUpdate(order)
            sendOrderStatusEmail(order)
        }
    }

    fun assignRiderToOrder(orderId: String, riderId: String, riderName: String, riderPhone: String) {
        val restaurantLat = _deliverySettings.value.restaurantLat
        val restaurantLng = _deliverySettings.value.restaurantLng
        val updated = _orders.value.map {
            if (it.orderId == orderId) {
                it.copy(
                    orderStatus = OrderStatus.ASSIGNED,
                    assignedRiderId = riderId,
                    assignedRiderName = riderName,
                    assignedRiderPhone = riderPhone,
                    riderLat = restaurantLat,
                    riderLng = restaurantLng,
                    lastRiderUpdate = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            } else it
        }
        _orders.value = updated
        saveOrders(updated)
        updated.find { it.orderId == orderId }?.let { order ->
            notifySpecificCustomerOnOrderUpdate(order)
            sendOrderStatusEmail(order)
        }
    }

    private fun sendNewOrderEmails(order: Order) {
        val cfg = _serverConfig.value
        if (!SmtpEmailSender.isSmtpConfigured(cfg)) return
        scope.launch {
            // New order notifications go ONLY to Admin
            SmtpEmailSender.sendOrderNotificationEmail(
                config = cfg,
                recipientEmail = ADMIN_EMAIL,
                order = order,
                headline = "New Customer Order Received",
                bodyLine = "A new order was placed by ${order.customerName} (${order.customerPhone})."
            )
        }
    }

    private fun sendOrderStatusEmail(order: Order) {
        val cfg = _serverConfig.value
        if (!SmtpEmailSender.isSmtpConfigured(cfg) || !order.customerEmail.contains("@")) return
        scope.launch {
            SmtpEmailSender.sendOrderNotificationEmail(
                config = cfg,
                recipientEmail = order.customerEmail,
                order = order,
                headline = "Order Status: ${order.orderStatus.titleEn}",
                bodyLine = when (order.orderStatus) {
                    OrderStatus.ASSIGNED -> "Rider ${order.assignedRiderName ?: ""} (${order.assignedRiderPhone ?: ""}) has been assigned to your order."
                    OrderStatus.ON_THE_WAY -> "Your rider is on the way to ${order.deliveryAddress}."
                    OrderStatus.DELIVERED -> "Your order has been delivered! Enjoy your meal from Megha Hotel."
                    else -> "Your order status has been updated to ${order.orderStatus.titleEn}."
                }
            )
        }
    }

    fun updateRiderLocation(orderId: String, lat: Double, lng: Double) {
        val updated = _orders.value.map {
            if (it.orderId == orderId) {
                it.copy(
                    riderLat = lat,
                    riderLng = lng,
                    lastRiderUpdate = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            } else it
        }
        _orders.value = updated
        saveOrders(updated)
    }

    fun verifyOrderPayment(orderId: String, verified: Boolean) {
        val updated = _orders.value.map {
            if (it.orderId == orderId) {
                it.copy(
                    paymentStatus = if (verified) PaymentStatus.VERIFIED else PaymentStatus.PENDING_VERIFICATION,
                    updatedAt = System.currentTimeMillis()
                )
            } else it
        }
        _orders.value = updated
        saveOrders(updated)
        updated.find { it.orderId == orderId }?.let { order ->
            if (verified) {
                notifySpecificCustomerOnPaymentVerified(order)
            }
        }
    }

    fun getOrderByToken(token: String): Order? {
        return _orders.value.find { it.trackingToken == token }
    }

    fun getOrderByNumber(orderNumber: String): Order? {
        val clean = orderNumber.trim().uppercase()
        return _orders.value.find { it.orderNumber.uppercase() == clean }
    }

    fun hasNotificationPermission(): Boolean {
        return notificationHelper.hasNotificationPermission()
    }

    // --- TARGETED NOTIFICATION ENGINE ---
    private fun notifyAdminOnNewOrder(order: Order) {
        val isAdminActive = _currentUser.value?.role == UserRole.ADMIN
        val notif = AppNotification(
            id = "notif_admin_${order.orderId}_${System.currentTimeMillis()}",
            titleEn = "New Order Sent • #${order.orderNumber}",
            titleNp = "नयाँ अर्डर प्राप्त भयो • #${order.orderNumber}",
            messageEn = "Order from ${order.customerName} for Rs. ${order.totalPayableNpr.toInt()} (${order.items.size} items) at ${order.locality}.",
            messageNp = "${order.customerName} बाट रु. ${order.totalPayableNpr.toInt()} (${order.items.size} परिकार) को अर्डर आएको छ।",
            orderId = order.orderId,
            orderNumber = order.orderNumber,
            targetRole = UserRole.ADMIN,
            deliveredOnDevice = isAdminActive
        )
        appendNotification(notif)
        if (isAdminActive) {
            notificationHelper.showAdminNewOrderNotification(order, _language.value)
        }
    }

    private fun notifySpecificCustomerOnOrderUpdate(order: Order) {
        val statusEn = when (order.orderStatus) {
            OrderStatus.PENDING -> "Order Received"
            OrderStatus.CONFIRMED -> "Order Confirmed ✓"
            OrderStatus.PREPARING -> "Kitchen is preparing your food 🍲"
            OrderStatus.READY -> "Food is packed and ready ✓"
            OrderStatus.ASSIGNED -> "Rider ${order.assignedRiderName ?: ""} assigned 🛵"
            OrderStatus.ON_THE_WAY -> "Rider is on the way to ${order.deliveryAddress} 🚀"
            OrderStatus.DELIVERED -> "Order Delivered! Enjoy your meal 🎉"
            OrderStatus.CANCELLED -> "Order #${order.orderNumber} was cancelled."
        }
        val statusNp = when (order.orderStatus) {
            OrderStatus.PENDING -> "अर्डर प्राप्त भयो"
            OrderStatus.CONFIRMED -> "अर्डर स्वीकृत भयो ✓"
            OrderStatus.PREPARING -> "भान्छामा खाना बन्दैछ 🍲"
            OrderStatus.READY -> "खाना तयार भयो ✓"
            OrderStatus.ASSIGNED -> "राइडर ${order.assignedRiderName ?: ""} तोकियो 🛵"
            OrderStatus.ON_THE_WAY -> "राइडर बाटोमा छ, छिट्टै पुग्नेछ 🚀"
            OrderStatus.DELIVERED -> "अर्डर डिलिभर भयो! खानाको मज्जा लिनुहोस् 🎉"
            OrderStatus.CANCELLED -> "अर्डर रद्द गरिएको छ।"
        }
        val tempNotif = AppNotification(
            id = "notif_cust_${order.orderId}_${order.orderStatus.name}_${System.currentTimeMillis()}",
            titleEn = "Order Update • #${order.orderNumber}",
            titleNp = "अर्डर अपडेट • #${order.orderNumber}",
            messageEn = "${order.customerName}: $statusEn",
            messageNp = "${order.customerName}: $statusNp",
            orderId = order.orderId,
            orderNumber = order.orderNumber,
            targetRole = UserRole.CUSTOMER,
            targetCustomerUserId = order.customerUserId,
            targetCustomerEmail = order.ownerEmail.ifBlank { order.customerEmail },
            targetCustomerPhone = order.customerPhone,
            deliveredOnDevice = false
        )
        val shouldDeliverNow = isNotificationForUser(tempNotif, _currentUser.value)
        val finalNotif = tempNotif.copy(deliveredOnDevice = shouldDeliverNow)
        appendNotification(finalNotif)
        if (shouldDeliverNow) {
            notificationHelper.showCustomerOrderUpdateNotification(order, _language.value)
        }
    }

    private fun notifySpecificCustomerOnPaymentVerified(order: Order) {
        val tempNotif = AppNotification(
            id = "notif_pay_${order.orderId}_${System.currentTimeMillis()}",
            titleEn = "Payment Verified • #${order.orderNumber}",
            titleNp = "भुक्तानी प्रमाणित • #${order.orderNumber}",
            messageEn = "Your QR payment of Rs. ${order.totalPayableNpr.toInt()} has been verified.",
            messageNp = "तपाईंको रु. ${order.totalPayableNpr.toInt()} को भुक्तानी प्रमाणित भएको छ।",
            orderId = order.orderId,
            orderNumber = order.orderNumber,
            targetRole = UserRole.CUSTOMER,
            targetCustomerUserId = order.customerUserId,
            targetCustomerEmail = order.ownerEmail.ifBlank { order.customerEmail },
            targetCustomerPhone = order.customerPhone,
            deliveredOnDevice = false
        )
        val shouldDeliverNow = isNotificationForUser(tempNotif, _currentUser.value)
        val finalNotif = tempNotif.copy(deliveredOnDevice = shouldDeliverNow)
        appendNotification(finalNotif)
        if (shouldDeliverNow) {
            notificationHelper.showAppNotification(finalNotif, _language.value)
        }
    }

    fun isOrderForUser(order: Order, user: UserProfile?): Boolean {
        if (user == null) return false
        return when (user.role) {
            UserRole.GUEST -> {
                (order.customerUserId.isNotBlank() && order.customerUserId == user.id) ||
                        (order.orderId in getGuestPlacedOrderIds(user.id))
            }
            UserRole.CUSTOMER -> {
                val idMatch = order.customerUserId.isNotBlank() && order.customerUserId == user.id
                val cleanUserEmail = user.email.trim()
                val emailMatch = cleanUserEmail.isNotBlank() && (
                        (order.ownerEmail.isNotBlank() && order.ownerEmail.trim().equals(cleanUserEmail, ignoreCase = true)) ||
                                (order.ownerEmail.isBlank() && order.customerEmail.isNotBlank() && order.customerEmail.trim().equals(cleanUserEmail, ignoreCase = true))
                        )
                val legacyPhoneMatch = order.customerUserId.isBlank() &&
                        order.ownerEmail.isBlank() &&
                        order.customerEmail.isBlank() &&
                        order.customerPhone.isNotBlank() &&
                        user.phone.isNotBlank() &&
                        user.phone != "98XXXXXXXX" &&
                        order.customerPhone == user.phone
                idMatch || emailMatch || legacyPhoneMatch
            }
            UserRole.ADMIN, UserRole.KITCHEN, UserRole.RIDER -> {
                val idMatch = order.customerUserId.isNotBlank() && order.customerUserId == user.id
                val emailMatch = user.email.isNotBlank() &&
                        order.ownerEmail.isNotBlank() &&
                        order.ownerEmail.trim().equals(user.email.trim(), ignoreCase = true)
                idMatch || emailMatch
            }
        }
    }

    fun getOrdersForCurrentUser(): List<Order> {
        val user = _currentUser.value
        return _orders.value.filter { isOrderForUser(it, user) }
    }

    fun isNotificationForUser(notif: AppNotification, user: UserProfile?): Boolean {
        if (user == null) return false
        return when (notif.targetRole) {
            UserRole.ADMIN -> user.role == UserRole.ADMIN
            UserRole.KITCHEN -> user.role == UserRole.KITCHEN
            UserRole.RIDER -> user.role == UserRole.RIDER
            UserRole.CUSTOMER -> {
                when (user.role) {
                    UserRole.CUSTOMER -> {
                        val idMatch = notif.targetCustomerUserId.isNotBlank() &&
                                notif.targetCustomerUserId == user.id
                        val emailMatch = notif.targetCustomerEmail.isNotBlank() &&
                                user.email.isNotBlank() &&
                                user.email.trim().equals(notif.targetCustomerEmail.trim(), ignoreCase = true)
                        val phoneMatch = notif.targetCustomerUserId.isBlank() &&
                                notif.targetCustomerEmail.isBlank() &&
                                notif.targetCustomerPhone.isNotBlank() &&
                                user.phone.isNotBlank() &&
                                user.phone != "98XXXXXXXX" &&
                                user.phone == notif.targetCustomerPhone
                        idMatch || emailMatch || phoneMatch
                    }
                    UserRole.GUEST -> {
                        (notif.targetCustomerUserId.isNotBlank() && notif.targetCustomerUserId == user.id) ||
                                (notif.orderId in getGuestPlacedOrderIds(user.id))
                    }
                    else -> false
                }
            }
            UserRole.GUEST -> user.role == UserRole.GUEST && (
                    (notif.targetCustomerUserId.isNotBlank() && notif.targetCustomerUserId == user.id) ||
                            (notif.orderId in getGuestPlacedOrderIds(user.id))
                    )
        }
    }

    fun getNotificationsForCurrentUser(): List<AppNotification> {
        val user = _currentUser.value
        return _notifications.value
            .filter { isNotificationForUser(it, user) }
            .sortedByDescending { it.createdAt }
    }

    fun markNotificationRead(notificationId: String) {
        val updated = _notifications.value.map {
            if (it.id == notificationId) it.copy(isRead = true) else it
        }
        _notifications.value = updated
        saveNotifications(updated)
    }

    fun markAllNotificationsReadForCurrentUser() {
        val user = _currentUser.value
        val updated = _notifications.value.map {
            if (isNotificationForUser(it, user)) it.copy(isRead = true) else it
        }
        _notifications.value = updated
        saveNotifications(updated)
    }

    private fun deliverPendingNotificationsForCurrentUser() {
        val user = _currentUser.value ?: return
        var changed = false
        val updated = _notifications.value.map { notif ->
            if (!notif.deliveredOnDevice && isNotificationForUser(notif, user)) {
                notificationHelper.showAppNotification(notif, _language.value)
                changed = true
                notif.copy(deliveredOnDevice = true)
            } else {
                notif
            }
        }
        if (changed) {
            _notifications.value = updated
            saveNotifications(updated)
        }
    }

    private fun appendNotification(notif: AppNotification) {
        val updated = (listOf(notif) + _notifications.value).take(100)
        _notifications.value = updated
        saveNotifications(updated)
    }

    private fun addGuestPlacedOrderId(guestUserId: String, orderId: String) {
        val key = "guest_placed_order_ids_$guestUserId"
        val existing = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        existing.add(orderId)
        prefs.edit().putStringSet(key, existing).apply()
    }

    private fun getGuestPlacedOrderIds(guestUserId: String): Set<String> {
        return prefs.getStringSet("guest_placed_order_ids_$guestUserId", emptySet()) ?: emptySet()
    }

    private fun saveNotifications(list: List<AppNotification>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("titleEn", n.titleEn)
                put("titleNp", n.titleNp)
                put("messageEn", n.messageEn)
                put("messageNp", n.messageNp)
                put("orderId", n.orderId)
                put("orderNumber", n.orderNumber)
                put("targetRole", n.targetRole.name)
                put("targetCustomerUserId", n.targetCustomerUserId)
                put("targetCustomerEmail", n.targetCustomerEmail)
                put("targetCustomerPhone", n.targetCustomerPhone)
                put("isRead", n.isRead)
                put("deliveredOnDevice", n.deliveredOnDevice)
                put("createdAt", n.createdAt)
            })
        }
        prefs.edit().putString("saved_notifications", arr.toString()).apply()
    }

    private fun loadSavedNotifications(): List<AppNotification> {
        val saved = prefs.getString("saved_notifications", null) ?: return emptyList()
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<AppNotification>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AppNotification(
                        id = obj.getString("id"),
                        titleEn = obj.optString("titleEn", ""),
                        titleNp = obj.optString("titleNp", ""),
                        messageEn = obj.optString("messageEn", ""),
                        messageNp = obj.optString("messageNp", ""),
                        orderId = obj.optString("orderId", ""),
                        orderNumber = obj.optString("orderNumber", ""),
                        targetRole = try { UserRole.valueOf(obj.getString("targetRole")) } catch (e: Exception) { UserRole.CUSTOMER },
                        targetCustomerUserId = obj.optString("targetCustomerUserId", ""),
                        targetCustomerEmail = obj.optString("targetCustomerEmail", ""),
                        targetCustomerPhone = obj.optString("targetCustomerPhone", ""),
                        isRead = obj.optBoolean("isRead", false),
                        deliveredOnDevice = obj.optBoolean("deliveredOnDevice", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveOrders(orders: List<Order>) {
        val arr = JSONArray()
        orders.forEach { o ->
            val obj = JSONObject().apply {
                put("orderId", o.orderId)
                put("orderNumber", o.orderNumber)
                put("trackingToken", o.trackingToken)
                put("customerName", o.customerName)
                put("customerPhone", o.customerPhone)
                put("customerEmail", o.customerEmail)
                put("customerUserId", o.customerUserId)
                put("ownerEmail", o.ownerEmail)
                put("deliveryAddress", o.deliveryAddress)
                put("locality", o.locality)
                put("landmark", o.landmark)
                put("deliveryNotes", o.deliveryNotes)
                put("specialInstructions", o.specialInstructions)
                put("orderType", o.orderType)
                put("subtotalNpr", o.subtotalNpr)
                put("discountNpr", o.discountNpr)
                put("deliveryFeeNpr", o.deliveryFeeNpr)
                put("totalPayableNpr", o.totalPayableNpr)
                put("paymentMethod", o.paymentMethod.name)
                put("paymentStatus", o.paymentStatus.name)
                put("paymentProofRef", o.paymentProofReference ?: JSONObject.NULL)
                put("orderStatus", o.orderStatus.name)
                put("customerLat", o.customerLat ?: JSONObject.NULL)
                put("customerLng", o.customerLng ?: JSONObject.NULL)
                put("assignedRiderId", o.assignedRiderId ?: JSONObject.NULL)
                put("assignedRiderName", o.assignedRiderName ?: JSONObject.NULL)
                put("assignedRiderPhone", o.assignedRiderPhone ?: JSONObject.NULL)
                put("riderLat", o.riderLat ?: JSONObject.NULL)
                put("riderLng", o.riderLng ?: JSONObject.NULL)
                put("lastRiderUpdate", o.lastRiderUpdate ?: JSONObject.NULL)
                put("createdAt", o.createdAt)
                put("updatedAt", o.updatedAt)

                val itemsArr = JSONArray()
                o.items.forEach { item ->
                    itemsArr.put(JSONObject().apply {
                        put("foodItemId", item.foodItemId)
                        put("nameEn", item.nameEn)
                        put("nameNp", item.nameNp)
                        put("imageUrl", item.imageUrl)
                        put("unitPriceNpr", item.unitPriceNpr)
                        put("quantity", item.quantity)
                        put("specialInstructions", item.specialInstructions)
                    })
                }
                put("items", itemsArr)
            }
            arr.put(obj)
        }
        prefs.edit().putString("saved_orders", arr.toString()).apply()
    }

    private fun loadSavedOrders(): List<Order> {
        val saved = prefs.getString("saved_orders", null) ?: return emptyList()
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<Order>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val itemsArr = o.getJSONArray("items")
                val itemsList = mutableListOf<OrderItemSnapshot>()
                for (j in 0 until itemsArr.length()) {
                    val it = itemsArr.getJSONObject(j)
                    itemsList.add(
                        OrderItemSnapshot(
                            foodItemId = it.getString("foodItemId"),
                            nameEn = it.getString("nameEn"),
                            nameNp = it.optString("nameNp", ""),
                            imageUrl = it.getString("imageUrl"),
                            unitPriceNpr = it.getDouble("unitPriceNpr"),
                            quantity = it.getInt("quantity"),
                            specialInstructions = it.optString("specialInstructions", "")
                        )
                    )
                }

                list.add(
                    Order(
                        orderId = o.getString("orderId"),
                        orderNumber = o.getString("orderNumber"),
                        trackingToken = o.getString("trackingToken"),
                        customerName = o.getString("customerName"),
                        customerPhone = o.getString("customerPhone"),
                        customerEmail = o.optString("customerEmail", ""),
                        customerUserId = o.optString("customerUserId", ""),
                        ownerEmail = o.optString("ownerEmail", ""),
                        deliveryAddress = o.getString("deliveryAddress"),
                        locality = o.optString("locality", "Urlabari"),
                        landmark = o.optString("landmark", ""),
                        deliveryNotes = o.optString("deliveryNotes", ""),
                        specialInstructions = o.optString("specialInstructions", ""),
                        orderType = o.optString("orderType", "delivery"),
                        items = itemsList,
                        subtotalNpr = o.getDouble("subtotalNpr"),
                        discountNpr = o.optDouble("discountNpr", 0.0),
                        deliveryFeeNpr = o.optDouble("deliveryFeeNpr", 0.0),
                        totalPayableNpr = o.getDouble("totalPayableNpr"),
                        paymentMethod = try { PaymentMethod.valueOf(o.getString("paymentMethod")) } catch (e: Exception) { PaymentMethod.COD },
                        paymentStatus = try { PaymentStatus.valueOf(o.getString("paymentStatus")) } catch (e: Exception) { PaymentStatus.PENDING_VERIFICATION },
                        paymentProofReference = if (o.isNull("paymentProofRef")) null else o.getString("paymentProofRef"),
                        orderStatus = try { OrderStatus.valueOf(o.getString("orderStatus")) } catch (e: Exception) { OrderStatus.PENDING },
                        customerLat = if (o.isNull("customerLat")) null else o.getDouble("customerLat"),
                        customerLng = if (o.isNull("customerLng")) null else o.getDouble("customerLng"),
                        assignedRiderId = if (o.isNull("assignedRiderId")) null else o.getString("assignedRiderId"),
                        assignedRiderName = if (o.isNull("assignedRiderName")) null else o.getString("assignedRiderName"),
                        assignedRiderPhone = if (o.isNull("assignedRiderPhone")) null else o.getString("assignedRiderPhone"),
                        riderLat = if (o.isNull("riderLat")) null else o.getDouble("riderLat"),
                        riderLng = if (o.isNull("riderLng")) null else o.getDouble("riderLng"),
                        lastRiderUpdate = if (o.isNull("lastRiderUpdate")) null else o.getLong("lastRiderUpdate"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    // --- AUTHENTICATION & USER SESSIONS ---
    fun login(email: String, password: String):Result<UserProfile> {
        val cleanEmail = email.trim().lowercase()

        // Exclusive Admin account: argonbhujel1@gmail.com
        if (cleanEmail == ADMIN_EMAIL) {
            if (password == "megahotel@123" || password == "admin123") {
                val user = UserProfile(
                    id = "admin_01",
                    email = ADMIN_EMAIL,
                    fullName = "Megha Hotel Admin",
                    phone = "9819329559",
                    role = UserRole.ADMIN,
                    profileImageUrl = "https://res.cloudinary.com/nfolm8hx/image/upload/v1792239079/megha-hotel/settings/oclrqkivkbfgfjt6awfi.png"
                )
                _currentUser.value = user
                saveUser(user)
                deliverPendingNotificationsForCurrentUser()
                return Result.success(user)
            } else {
                return Result.failure(
                    Exception("गलत पासवर्ड! Admin ($ADMIN_EMAIL) को पासवर्ड 'megahotel@123' हो। (Invalid Admin credentials)")
                )
            }
        }

        // Legacy admin@megahotel.com / admin@meghahotel.np explicitly disabled
        if (cleanEmail == "admin@megahotel.com" || cleanEmail == "admin@meghahotel.np" ||
            (cleanEmail.endsWith("@megahotel.com") && cleanEmail.startsWith("admin"))
        ) {
            return Result.failure(
                Exception("Admin login केवल $ADMIN_EMAIL बाट मात्र अनुमति छ। (Admin login is restricted to $ADMIN_EMAIL only)")
            )
        }

        // Kitchen Staff account: kitchen@megahotel.com (password: megahotel@123)
        if ((cleanEmail == "kitchen@megahotel.com" || cleanEmail == "kitchen@meghahotel.np") &&
            (password == "megahotel@123" || password == "kitchen123")) {
            val user = UserProfile(
                id = "kitchen_01",
                email = cleanEmail,
                fullName = "Head Chef Prakash",
                phone = "9819329559",
                role = UserRole.KITCHEN
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        // Delivery Rider 1: rider@megahotel.com or rider1 / bikash (password: megahotel@123)
        if ((cleanEmail in setOf("rider@megahotel.com", "rider1@megahotel.com", "bikash@megahotel.com", "bikash@meghahotel.np")) &&
            (password == "megahotel@123" || password == "rider123")) {
            val user = UserProfile(
                id = "rider_bikash",
                email = cleanEmail,
                fullName = "Bikash Rai",
                phone = "9819329559",
                role = UserRole.RIDER
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        // Delivery Rider 2: rider2@megahotel.com or sandesh (password: megahotel@123)
        if ((cleanEmail in setOf("rider2@megahotel.com", "sandesh@megahotel.com", "sandesh@meghahotel.np")) &&
            (password == "megahotel@123" || password == "rider123")) {
            val user = UserProfile(
                id = "rider_sandesh",
                email = cleanEmail,
                fullName = "Sandesh Shrestha",
                phone = "9812387437",
                role = UserRole.RIDER
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        // Any generic rider email (rider*@megahotel.com) with password megahotel@123
        if ((cleanEmail.startsWith("rider") || cleanEmail.startsWith("driver")) &&
            cleanEmail.endsWith("@megahotel.com") && password == "megahotel@123") {
            val user = UserProfile(
                id = "rider_${UUID.randomUUID().toString().take(6)}",
                email = cleanEmail,
                fullName = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } + " (Rider)",
                phone = "9819329559",
                role = UserRole.RIDER
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        // Staff accounts must not fall through to customer login on wrong password
        val staffEmails = setOf(
            ADMIN_EMAIL,
            "kitchen@megahotel.com", "kitchen@meghahotel.np",
            "rider@megahotel.com", "rider1@megahotel.com", "rider2@megahotel.com",
            "bikash@megahotel.com", "bikash@meghahotel.np",
            "sandesh@megahotel.com", "sandesh@meghahotel.np"
        )
        if (cleanEmail in staffEmails || (cleanEmail.endsWith("@megahotel.com") && (cleanEmail.startsWith("kitchen") || cleanEmail.startsWith("rider")))) {
            return Result.failure(Exception("गलत पासवर्ड! सबै कर्मचारी खाताको पासवर्ड 'megahotel@123' हो। (Invalid staff credentials)"))
        }

        // Check registered customer accounts first
        val registeredList = loadRegisteredCustomers()
        val matchedAccount = registeredList.find { it.email.equals(cleanEmail, ignoreCase = true) }
        if (matchedAccount != null) {
            if (matchedAccount.password != password) {
                return Result.failure(Exception("गलत पासवर्ड! कृपया सही पासवर्ड हाल्नुहोस्। (Invalid password)"))
            }
            val user = UserProfile(
                id = matchedAccount.id,
                email = matchedAccount.email,
                fullName = matchedAccount.fullName,
                phone = matchedAccount.phone,
                role = UserRole.CUSTOMER
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        // Standard customer sign-in fallback
        if (cleanEmail.contains("@") && password.length >= 6) {
            val user = UserProfile(
                id = "cust_${UUID.randomUUID().toString().take(8)}",
                email = cleanEmail,
                fullName = cleanEmail.substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() },
                phone = "98XXXXXXXX",
                role = UserRole.CUSTOMER
            )
            _currentUser.value = user
            saveUser(user)
            deliverPendingNotificationsForCurrentUser()
            return Result.success(user)
        }

        return Result.failure(Exception("Invalid email or password"))
    }

    private fun isReservedStaffEmail(cleanEmail: String): Boolean {
        val reservedStaffEmails = setOf(
            ADMIN_EMAIL,
            "admin@megahotel.com", "admin@meghahotel.np",
            "kitchen@megahotel.com", "kitchen@meghahotel.np",
            "rider@megahotel.com", "rider1@megahotel.com", "rider2@megahotel.com",
            "bikash@megahotel.com", "bikash@meghahotel.np",
            "sandesh@megahotel.com", "sandesh@meghahotel.np"
        )
        return cleanEmail in reservedStaffEmails ||
                (cleanEmail.endsWith("@megahotel.com") &&
                        (cleanEmail.startsWith("admin") || cleanEmail.startsWith("kitchen") || cleanEmail.startsWith("rider")))
    }

    fun validateRegistrationInputs(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim()

        if (cleanName.isBlank()) {
            return Result.failure(Exception("कृपया पूरा नाम लेख्नुहोस्। (Please enter your full name)"))
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(Exception("कृपया सही ईमेल ठेगाना हाल्नुहोस्। (Please enter a valid email)"))
        }
        val digitsOnly = cleanPhone.filter { it.isDigit() }
        if (digitsOnly.length < 7) {
            return Result.failure(Exception("कृपया सही फोन नम्बर हाल्नुहोस्। (Please enter a valid phone number)"))
        }
        if (password.length < 6) {
            return Result.failure(Exception("पासवर्ड कम्तिमा ६ अक्षरको हुनुपर्छ। (Password must be at least 6 characters)"))
        }
        if (isReservedStaffEmail(cleanEmail)) {
            return Result.failure(Exception("यो ईमेल स्टाफ खाताका लागि आरक्षित छ। (Reserved staff email)"))
        }
        if (loadRegisteredCustomers().any { it.email.equals(cleanEmail, ignoreCase = true) }) {
            return Result.failure(Exception("यो ईमेल पहिले नै दर्ता भइसकेको छ। कृपया Sign In गर्नुहोस्। (Email already registered)"))
        }
        return Result.success(Unit)
    }

    fun registerCustomer(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<UserProfile> {
        val validation = validateRegistrationInputs(fullName, email, phone, password)
        if (validation.isFailure) {
            return Result.failure(validation.exceptionOrNull() ?: Exception("Invalid registration details"))
        }

        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = phone.trim()

        val existing = loadRegisteredCustomers().toMutableList()
        val userId = "cust_${UUID.randomUUID().toString().take(8)}"
        existing.add(
            RegisteredCustomerRecord(
                id = userId,
                fullName = cleanName,
                email = cleanEmail,
                phone = cleanPhone,
                password = password
            )
        )
        saveRegisteredCustomers(existing)

        val user = UserProfile(
            id = userId,
            email = cleanEmail,
            fullName = cleanName,
            phone = cleanPhone,
            role = UserRole.CUSTOMER
        )
        _currentUser.value = user
        saveUser(user)
        deliverPendingNotificationsForCurrentUser()
        return Result.success(user)
    }

    // --- OTP SEND & VERIFICATION ENGINE ---
    private data class OtpChallenge(
        val email: String,
        val purpose: OtpPurpose,
        val code: String,
        val expiresAt: Long,
        val attempts: Int = 0
    )

    suspend fun sendOtp(
        email: String,
        purpose: OtpPurpose,
        fullName: String = ""
    ): Result<OtpSendResult> {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(Exception("कृपया सही ईमेल ठेगाना हाल्नुहोस्। (Please enter a valid email address)"))
        }
        if (isReservedStaffEmail(cleanEmail)) {
            return Result.failure(
                Exception(
                    if (purpose == OtpPurpose.REGISTER) {
                        "यो ईमेल स्टाफ खाताका लागि आरक्षित छ। (Reserved staff email)"
                    } else {
                        "स्टाफ खाताको लागि ईमेल र पासवर्ड बाट Sign In गर्नुहोस्। (Staff must sign in with password)"
                    }
                )
            )
        }
        if (purpose == OtpPurpose.REGISTER &&
            loadRegisteredCustomers().any { it.email.equals(cleanEmail, ignoreCase = true) }
        ) {
            return Result.failure(Exception("यो ईमेल पहिले नै दर्ता भइसकेको छ। कृपया Sign In वा OTP Login गर्नुहोस्। (Email already registered)"))
        }

        val otpCode = (100_000 + SecureRandom().nextInt(900_000)).toString()
        val expiresAt = System.currentTimeMillis() + 5 * 60 * 1000L
        saveOtpChallenge(
            OtpChallenge(
                email = cleanEmail,
                purpose = purpose,
                code = otpCode,
                expiresAt = expiresAt,
                attempts = 0
            )
        )

        val config = _serverConfig.value
        val purposeLabel = if (purpose == OtpPurpose.REGISTER) {
            "Account Registration Verification"
        } else {
            "One-Time Login Verification"
        }

        var smtpFailureReason: String? = null

        // 1. Try real SMTP email if Admin configured SMTP credentials
        if (SmtpEmailSender.isSmtpConfigured(config)) {
            val smtpRes = SmtpEmailSender.sendOtpEmail(
                config = config,
                recipientEmail = cleanEmail,
                recipientName = fullName.ifBlank { cleanEmail.substringBefore("@") },
                otpCode = otpCode,
                purposeLabel = purposeLabel
            )
            if (smtpRes.isSuccess) {
                return Result.success(
                    OtpSendResult(
                        email = cleanEmail,
                        purpose = purpose,
                        deliveryChannel = "SMTP_EMAIL",
                        messageEn = "6-digit OTP sent to $cleanEmail via email ✓",
                        messageNp = "$cleanEmail मा ६ अंकको OTP ईमेल पठाइयो ✓"
                    )
                )
            } else {
                smtpFailureReason = smtpRes.exceptionOrNull()?.message
            }
        }

        // 2. Try Backend API OTP endpoint if available
        try {
            val apiResp = ApiClient.apiService.sendOtp(
                SendOtpRequest(
                    email = cleanEmail,
                    purpose = purpose.name,
                    fullName = fullName.ifBlank { null },
                    otpCode = otpCode
                )
            )
            if (apiResp.isSuccessful) {
                return Result.success(
                    OtpSendResult(
                        email = cleanEmail,
                        purpose = purpose,
                        deliveryChannel = "BACKEND_API",
                        messageEn = apiResp.body()?.message ?: "OTP sent to $cleanEmail ✓",
                        messageNp = apiResp.body()?.message ?: "$cleanEmail मा OTP पठाइयो ✓"
                    )
                )
            }
        } catch (_: Exception) {
            // Fall through to device verification notification
        }

        // 3. Deliver OTP via Device System Notification (when SMTP/Backend not active yet)
        notificationHelper.showOtpVerificationNotification(
            email = cleanEmail,
            otpCode = otpCode,
            purpose = purpose.name,
            language = _language.value
        )

        val notifEnabled = notificationHelper.hasNotificationPermission()
        val hintCode = if (!notifEnabled) otpCode else null
        val noteSuffixEn = if (smtpFailureReason != null) " (SMTP error: $smtpFailureReason)" else ""
        val noteSuffixNp = if (smtpFailureReason != null) " (SMTP त्रुटि: $smtpFailureReason)" else ""

        return Result.success(
            OtpSendResult(
                email = cleanEmail,
                purpose = purpose,
                deliveryChannel = "DEVICE_NOTIFICATION",
                messageEn = if (notifEnabled) {
                    "6-digit OTP sent via notification for $cleanEmail ✓$noteSuffixEn"
                } else {
                    "OTP generated for $cleanEmail (Configure SMTP in Admin Settings for email delivery)$noteSuffixEn"
                },
                messageNp = if (notifEnabled) {
                    "$cleanEmail को लागि ६ अंकको OTP नोटिफिकेसन पठाइयो ✓$noteSuffixNp"
                } else {
                    "$cleanEmail को लागि OTP तयार भयो (ईमेलका लागि Admin Settings मा SMTP सेटअप गर्नुहोस्)$noteSuffixNp"
                },
                notificationFallbackHint = hintCode
            )
        )
    }

    private fun verifyStoredOtp(email: String, purpose: OtpPurpose, enteredCode: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val cleanOtp = enteredCode.trim()
        if (cleanOtp.length != 6 || !cleanOtp.all { it.isDigit() }) {
            return Result.failure(Exception("कृपया ६ अंकको सही OTP कोड लेख्नुहोस्। (Please enter a valid 6-digit OTP)"))
        }

        val challenge = loadOtpChallenge(cleanEmail, purpose)
            ?: return Result.failure(Exception("OTP फेला परेन। कृपया पुनः Send OTP थिच्नुहोस्। (No active OTP found, please resend)"))

        if (System.currentTimeMillis() > challenge.expiresAt) {
            clearOtpChallenge(cleanEmail, purpose)
            return Result.failure(Exception("OTP को म्याद सकियो (५ मिनेट)। कृपया पुनः Send OTP थिच्नुहोस्। (OTP expired)"))
        }

        if (challenge.attempts >= 5) {
            clearOtpChallenge(cleanEmail, purpose)
            return Result.failure(Exception("धेरै पटक गलत OTP हालियो। कृपया नयाँ OTP पठाउनुहोस्। (Too many wrong attempts)"))
        }

        if (challenge.code != cleanOtp) {
            saveOtpChallenge(challenge.copy(attempts = challenge.attempts + 1))
            return Result.failure(Exception("गलत OTP कोड! कृपया फेरि जाँच गर्नुहोस्। (Invalid OTP code)"))
        }

        clearOtpChallenge(cleanEmail, purpose)
        return Result.success(Unit)
    }

    suspend fun verifyOtpAndRegister(
        fullName: String,
        email: String,
        phone: String,
        password: String,
        otpCode: String
    ): Result<UserProfile> {
        val otpCheck = verifyStoredOtp(email, OtpPurpose.REGISTER, otpCode)
        if (otpCheck.isFailure) {
            // Also allow backend verification if backend issued OTP independently
            val remoteOk = tryVerifyOtpOnBackend(email.trim().lowercase(), otpCode.trim(), OtpPurpose.REGISTER)
            if (!remoteOk) {
                return Result.failure(otpCheck.exceptionOrNull() ?: Exception("Invalid OTP"))
            }
        }
        return registerCustomer(fullName, email, phone, password)
    }

    suspend fun verifyOtpAndLogin(
        email: String,
        otpCode: String
    ): Result<UserProfile> {
        val cleanEmail = email.trim().lowercase()
        if (isReservedStaffEmail(cleanEmail)) {
            return Result.failure(Exception("स्टाफ खाताको लागि ईमेल र पासवर्ड बाट Sign In गर्नुहोस्।"))
        }

        val otpCheck = verifyStoredOtp(cleanEmail, OtpPurpose.LOGIN, otpCode)
        if (otpCheck.isFailure) {
            val remoteOk = tryVerifyOtpOnBackend(cleanEmail, otpCode.trim(), OtpPurpose.LOGIN)
            if (!remoteOk) {
                return Result.failure(otpCheck.exceptionOrNull() ?: Exception("Invalid OTP"))
            }
        }

        val existing = loadRegisteredCustomers().find { it.email.equals(cleanEmail, ignoreCase = true) }
        val user = UserProfile(
            id = existing?.id ?: "cust_${UUID.randomUUID().toString().take(8)}",
            email = cleanEmail,
            fullName = existing?.fullName ?: cleanEmail.substringBefore("@").replace(".", " ").replaceFirstChar { it.uppercase() },
            phone = existing?.phone ?: "",
            role = UserRole.CUSTOMER
        )
        _currentUser.value = user
        saveUser(user)
        deliverPendingNotificationsForCurrentUser()
        return Result.success(user)
    }

    private suspend fun tryVerifyOtpOnBackend(email: String, otpCode: String, purpose: OtpPurpose): Boolean {
        return try {
            val resp = ApiClient.apiService.verifyOtp(
                VerifyOtpRequest(email = email, otpCode = otpCode, purpose = purpose.name)
            )
            resp.isSuccessful && (resp.body()?.success != false)
        } catch (_: Exception) {
            false
        }
    }

    internal fun getPendingOtpCodeForTest(email: String, purpose: OtpPurpose): String? {
        return loadOtpChallenge(email.trim().lowercase(), purpose)?.code
    }

    private fun otpPrefKey(email: String, purpose: OtpPurpose): String =
        "otp_challenge_${purpose.name}_${email.trim().lowercase()}"

    private fun saveOtpChallenge(challenge: OtpChallenge) {
        val obj = JSONObject().apply {
            put("email", challenge.email)
            put("purpose", challenge.purpose.name)
            put("code", challenge.code)
            put("expiresAt", challenge.expiresAt)
            put("attempts", challenge.attempts)
        }
        prefs.edit().putString(otpPrefKey(challenge.email, challenge.purpose), obj.toString()).apply()
    }

    private fun loadOtpChallenge(email: String, purpose: OtpPurpose): OtpChallenge? {
        val saved = prefs.getString(otpPrefKey(email, purpose), null) ?: return null
        return try {
            val obj = JSONObject(saved)
            OtpChallenge(
                email = obj.getString("email"),
                purpose = OtpPurpose.valueOf(obj.getString("purpose")),
                code = obj.getString("code"),
                expiresAt = obj.getLong("expiresAt"),
                attempts = obj.optInt("attempts", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun clearOtpChallenge(email: String, purpose: OtpPurpose) {
        prefs.edit().remove(otpPrefKey(email, purpose)).apply()
    }

    fun loginWithGoogle(
        email: String,
        fullName: String,
        photoUrl: String = ""
    ): Result<UserProfile> {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(Exception("Invalid Google account email"))
        }
        if (cleanEmail == "admin@megahotel.com" || cleanEmail == "admin@meghahotel.np") {
            return Result.failure(Exception("Admin login केवल $ADMIN_EMAIL बाट मात्र अनुमति छ।"))
        }

        val isDesignatedAdmin = cleanEmail == ADMIN_EMAIL
        val existing = loadRegisteredCustomers().find { it.email.equals(cleanEmail, ignoreCase = true) }
        val user = UserProfile(
            id = if (isDesignatedAdmin) "admin_01" else (existing?.id ?: "google_${UUID.randomUUID().toString().take(8)}"),
            email = cleanEmail,
            fullName = fullName.trim().ifBlank {
                if (isDesignatedAdmin) "Megha Hotel Admin"
                else existing?.fullName ?: cleanEmail.substringBefore("@")
            },
            phone = if (isDesignatedAdmin) "9819329559" else (existing?.phone ?: ""),
            role = if (isDesignatedAdmin) UserRole.ADMIN else UserRole.CUSTOMER,
            profileImageUrl = photoUrl.ifBlank {
                if (isDesignatedAdmin) "https://res.cloudinary.com/nfolm8hx/image/upload/v1792239079/megha-hotel/settings/oclrqkivkbfgfjt6awfi.png" else ""
            }
        )
        _currentUser.value = user
        saveUser(user)
        deliverPendingNotificationsForCurrentUser()
        return Result.success(user)
    }

    private data class RegisteredCustomerRecord(
        val id: String,
        val fullName: String,
        val email: String,
        val phone: String,
        val password: String
    )

    private fun saveRegisteredCustomers(records: List<RegisteredCustomerRecord>) {
        val arr = JSONArray()
        records.forEach { rec ->
            arr.put(JSONObject().apply {
                put("id", rec.id)
                put("fullName", rec.fullName)
                put("email", rec.email)
                put("phone", rec.phone)
                put("password", rec.password)
            })
        }
        prefs.edit().putString("saved_registered_users", arr.toString()).apply()
    }

    private fun loadRegisteredCustomers(): List<RegisteredCustomerRecord> {
        val saved = prefs.getString("saved_registered_users", null) ?: return emptyList()
        return try {
            val arr = JSONArray(saved)
            val list = mutableListOf<RegisteredCustomerRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    RegisteredCustomerRecord(
                        id = obj.getString("id"),
                        fullName = obj.optString("fullName", ""),
                        email = obj.getString("email"),
                        phone = obj.optString("phone", ""),
                        password = obj.getString("password")
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun continueAsGuest() {
        val guest = UserProfile(
            id = "guest_${UUID.randomUUID().toString().take(8)}",
            email = "",
            fullName = "Guest Customer",
            phone = "",
            role = UserRole.GUEST
        )
        _currentUser.value = guest
        saveUser(guest)
        deliverPendingNotificationsForCurrentUser()
    }

    fun logout() {
        continueAsGuest()
    }

    fun updateUserProfile(name: String, phone: String, email: String) {
        val current = _currentUser.value ?: return
        val updated = current.copy(
            fullName = name.ifBlank { current.fullName },
            phone = phone.ifBlank { current.phone },
            email = email.ifBlank { current.email }
        )
        _currentUser.value = updated
        saveUser(updated)

        if (updated.role == UserRole.CUSTOMER) {
            val records = loadRegisteredCustomers().map { rec ->
                if (rec.id == updated.id || rec.email.equals(current.email, ignoreCase = true)) {
                    rec.copy(
                        fullName = updated.fullName,
                        phone = updated.phone,
                        email = updated.email.lowercase()
                    )
                } else rec
            }
            saveRegisteredCustomers(records)
        }
    }

    fun addSavedAddress(address: SavedAddress) {
        val current = _currentUser.value ?: return
        val existing = current.savedAddresses.filterNot { it.id == address.id }
        val updatedList = if (address.isDefault) {
            existing.map { it.copy(isDefault = false) } + address
        } else {
            existing + address
        }
        val updatedUser = current.copy(savedAddresses = updatedList)
        _currentUser.value = updatedUser
        saveUser(updatedUser)
    }

    private fun saveUser(user: UserProfile) {
        val obj = JSONObject().apply {
            put("id", user.id)
            put("email", user.email)
            put("fullName", user.fullName)
            put("phone", user.phone)
            put("role", user.role.name)
            put("profileImageUrl", user.profileImageUrl)
        }
        prefs.edit().putString("saved_user", obj.toString()).apply()
    }

    private fun loadSavedUser(): UserProfile {
        val saved = prefs.getString("saved_user", null)
        if (saved != null) {
            try {
                val obj = JSONObject(saved)
                val loaded = UserProfile(
                    id = obj.getString("id"),
                    email = obj.optString("email", ""),
                    fullName = obj.getString("fullName"),
                    phone = obj.optString("phone", ""),
                    role = UserRole.valueOf(obj.getString("role")),
                    profileImageUrl = obj.optString("profileImageUrl", "")
                )
                // Invalidate legacy non-argonbhujel1@gmail.com persisted Admin sessions
                if (loaded.role == UserRole.ADMIN && !loaded.email.equals(ADMIN_EMAIL, ignoreCase = true)) {
                    return UserProfile(
                        id = "guest_default",
                        email = "",
                        fullName = "Guest Customer",
                        phone = "",
                        role = UserRole.GUEST
                    )
                }
                return loaded
            } catch (e: Exception) {
                // fall back to guest
            }
        }
        return UserProfile(
            id = "guest_default",
            email = "",
            fullName = "Guest Customer",
            phone = "",
            role = UserRole.GUEST
        )
    }

    // --- SPLASH SETTINGS ---
    fun updateSplashConfig(config: SplashConfig) {
        _splashConfig.value = config
        val obj = JSONObject().apply {
            put("imageUrl", config.imageUrl)
            put("title", config.title)
            put("subtitle", config.subtitle)
            put("durationSeconds", config.durationSeconds)
            put("backgroundColorHex", config.backgroundColorHex)
            put("creditText", config.creditText)
        }
        prefs.edit().putString("splash_config", obj.toString()).apply()
    }

    private fun loadSplashConfig(): SplashConfig {
        val saved = prefs.getString("splash_config", null) ?: return SplashConfig()
        return try {
            val obj = JSONObject(saved)
            SplashConfig(
                imageUrl = obj.optString("imageUrl", "https://res.cloudinary.com/nfolm8hx/image/upload/v1792239079/megha-hotel/settings/oclrqkivkbfgfjt6awfi.png"),
                title = obj.optString("title", "Megha Hotel"),
                subtitle = obj.optString("subtitle", "Good Food. Great Moments."),
                durationSeconds = obj.optInt("durationSeconds", 5),
                backgroundColorHex = obj.optString("backgroundColorHex", "#1B4332"),
                creditText = obj.optString("creditText", "Engineered by BAM Studio")
            )
        } catch (e: Exception) {
            SplashConfig()
        }
    }

    // --- DELIVERY SETTINGS ---
    fun updateDeliverySettings(settings: DeliverySettings) {
        _deliverySettings.value = settings
        val obj = JSONObject().apply {
            put("fixedDeliveryChargeNpr", settings.fixedDeliveryChargeNpr)
            put("baseDeliveryChargeNpr", settings.baseDeliveryChargeNpr)
            put("freeDeliveryOverNpr", settings.freeDeliveryOverNpr)
            put("extraKmChargeNpr", settings.extraKmChargeNpr)
            put("maxRadiusKm", settings.maxRadiusKm)
            put("isRestaurantOpen", settings.isRestaurantOpen)
            put("restaurantPhone", settings.restaurantPhone)
            put("restaurantWhatsApp", settings.restaurantWhatsApp)
        }
        prefs.edit().putString("delivery_settings", obj.toString()).apply()
    }

    private fun loadDeliverySettings(): DeliverySettings {
        val saved = prefs.getString("delivery_settings", null) ?: return DeliverySettings()
        return try {
            val obj = JSONObject(saved)
            DeliverySettings(
                fixedDeliveryChargeNpr = obj.optDouble("fixedDeliveryChargeNpr", 100.0),
                baseDeliveryChargeNpr = obj.optDouble("baseDeliveryChargeNpr", 100.0),
                freeDeliveryOverNpr = obj.optDouble("freeDeliveryOverNpr", 1000.0),
                extraKmChargeNpr = obj.optDouble("extraKmChargeNpr", 0.0),
                maxRadiusKm = obj.optDouble("maxRadiusKm", 15.0),
                isRestaurantOpen = obj.optBoolean("isRestaurantOpen", true),
                restaurantPhone = obj.optString("restaurantPhone", "9819329559"),
                restaurantWhatsApp = obj.optString("restaurantWhatsApp", "9779812387437")
            )
        } catch (e: Exception) {
            DeliverySettings()
        }
    }

    // --- SERVER, DATABASE, SMTP MAIL & GOOGLE OAUTH ENV SETTINGS ---
    private fun sanitizeServerConfig(config: ServerConfig): ServerConfig {
        val normalizedUrl = config.apiBaseUrl.trim().let { url ->
            if (url.isBlank()) ApiClient.DEFAULT_BASE_URL
            else if (url.endsWith("/")) url else "$url/"
        }
        val cleanHost = config.smtpHost.trim()
        val cleanUser = config.smtpUsername.trim().ifBlank { config.smtpFromEmail.trim() }
        val cleanFrom = config.smtpFromEmail.trim().ifBlank { cleanUser }
        val cleanPass = SmtpEmailSender.normalizePassword(cleanHost, config.smtpPassword)
        return config.copy(
            apiBaseUrl = normalizedUrl,
            databaseUrl = config.databaseUrl.trim(),
            smtpHost = cleanHost,
            smtpPort = if (config.smtpPort > 0) config.smtpPort else 587,
            smtpUsername = cleanUser,
            smtpPassword = cleanPass,
            smtpFromEmail = cleanFrom,
            smtpFromName = config.smtpFromName.trim().ifBlank { "Megha Hotel Urlabari" },
            googleWebClientId = config.googleWebClientId.trim(),
            googleAndroidClientId = config.googleAndroidClientId.trim(),
            googleClientSecret = config.googleClientSecret.trim(),
            googleRedirectUri = config.googleRedirectUri.trim()
        )
    }

    suspend fun updateServerConfig(config: ServerConfig): Result<String> {
        val sanitized = sanitizeServerConfig(config)
        val normalizedUrl = sanitized.apiBaseUrl
        _serverConfig.value = sanitized
        saveServerConfig(sanitized)
        ApiClient.updateBaseUrl(normalizedUrl)

        return try {
            val resp = ApiClient.apiService.syncAdminConfig(
                AdminServerConfigRequest(
                    databaseUrl = sanitized.databaseUrl,
                    smtpHost = sanitized.smtpHost,
                    smtpPort = sanitized.smtpPort,
                    smtpUsername = sanitized.smtpUsername,
                    smtpPassword = sanitized.smtpPassword,
                    smtpFromEmail = sanitized.smtpFromEmail,
                    smtpFromName = sanitized.smtpFromName,
                    smtpUseTls = sanitized.smtpUseTls,
                    googleWebClientId = sanitized.googleWebClientId,
                    googleAndroidClientId = sanitized.googleAndroidClientId,
                    googleClientSecret = sanitized.googleClientSecret,
                    googleRedirectUri = sanitized.googleRedirectUri
                )
            )
            when {
                resp.isSuccessful -> {
                    Result.success("Settings saved & synced with $normalizedUrl ✓")
                }
                resp.code() == 404 || resp.code() == 405 -> {
                    // Vercel deployment currently doesn't expose /api/admin/config; save cleanly without an alarming 404 error
                    Result.success("Settings saved & active on device ✓")
                }
                else -> {
                    Result.success("Settings saved on device ✓ (Sync note: HTTP ${resp.code()})")
                }
            }
        } catch (e: Exception) {
            Result.success("Settings saved & active on device ✓")
        }
    }

    suspend fun verifySmtpSettings(config: ServerConfig): Result<String> {
        val sanitized = sanitizeServerConfig(config)
        updateServerConfig(sanitized)
        if (!SmtpEmailSender.isSmtpConfigured(sanitized)) {
            return Result.failure(
                IllegalStateException("कृपया SMTP Host, Username/Email र Password (Gmail को App Password) भर्नुहोस्।")
            )
        }
        val recipient = SmtpEmailSender.effectiveFromEmail(sanitized).ifBlank { ADMIN_EMAIL }
        val res = SmtpEmailSender.verifyAndSendConfirmationEmail(sanitized, recipient)
        return res.fold(
            onSuccess = {
                Result.success("SMTP verified! Email sent to $recipient ✓")
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    fun formatServerEnvText(config: ServerConfig): String {
        return buildString {
            appendLine("HOSTED_APP_URL=${config.apiBaseUrl}")
            appendLine("DATABASE_URL=${config.databaseUrl}")
            appendLine("SMTP_HOST=${config.smtpHost}")
            appendLine("SMTP_PORT=${config.smtpPort}")
            appendLine("SMTP_USERNAME=${config.smtpUsername}")
            appendLine("SMTP_PASSWORD=${config.smtpPassword}")
            appendLine("SMTP_FROM_EMAIL=${config.smtpFromEmail}")
            appendLine("SMTP_FROM_NAME=${config.smtpFromName}")
            appendLine("SMTP_USE_TLS=${config.smtpUseTls}")
            appendLine("GOOGLE_WEB_CLIENT_ID=${config.googleWebClientId}")
            appendLine("GOOGLE_ANDROID_CLIENT_ID=${config.googleAndroidClientId}")
            appendLine("GOOGLE_CLIENT_SECRET=${config.googleClientSecret}")
            appendLine("GOOGLE_REDIRECT_URI=${config.googleRedirectUri}")
        }.trim()
    }

    private fun saveServerConfig(config: ServerConfig) {
        val obj = JSONObject().apply {
            put("apiBaseUrl", config.apiBaseUrl)
            put("databaseUrl", config.databaseUrl)
            put("smtpHost", config.smtpHost)
            put("smtpPort", config.smtpPort)
            put("smtpUsername", config.smtpUsername)
            put("smtpPassword", config.smtpPassword)
            put("smtpFromEmail", config.smtpFromEmail)
            put("smtpFromName", config.smtpFromName)
            put("smtpUseTls", config.smtpUseTls)
            put("googleWebClientId", config.googleWebClientId)
            put("googleAndroidClientId", config.googleAndroidClientId)
            put("googleClientSecret", config.googleClientSecret)
            put("googleRedirectUri", config.googleRedirectUri)
        }
        prefs.edit().putString("server_config", obj.toString()).apply()
    }

    private fun loadServerConfig(): ServerConfig {
        val saved = prefs.getString("server_config", null) ?: return ServerConfig()
        return try {
            val obj = JSONObject(saved)
            ServerConfig(
                apiBaseUrl = obj.optString("apiBaseUrl", ApiClient.DEFAULT_BASE_URL).ifBlank { ApiClient.DEFAULT_BASE_URL },
                databaseUrl = obj.optString("databaseUrl", ""),
                smtpHost = obj.optString("smtpHost", "smtp.gmail.com"),
                smtpPort = obj.optInt("smtpPort", 587),
                smtpUsername = obj.optString("smtpUsername", ""),
                smtpPassword = obj.optString("smtpPassword", ""),
                smtpFromEmail = obj.optString("smtpFromEmail", ""),
                smtpFromName = obj.optString("smtpFromName", "Megha Hotel Urlabari"),
                smtpUseTls = obj.optBoolean("smtpUseTls", true),
                googleWebClientId = obj.optString("googleWebClientId", ""),
                googleAndroidClientId = obj.optString("googleAndroidClientId", ""),
                googleClientSecret = obj.optString("googleClientSecret", ""),
                googleRedirectUri = obj.optString("googleRedirectUri", "")
            )
        } catch (e: Exception) {
            ServerConfig()
        }
    }
}
