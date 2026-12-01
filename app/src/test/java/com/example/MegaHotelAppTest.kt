package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.MeghaRepository
import com.example.model.OrderStatus
import com.example.model.PaymentMethod
import com.example.model.UserRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MegaHotelAppTest {

    private lateinit var context: Context
    private lateinit var repository: MeghaRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        repository = MeghaRepository(context)
    }

    @Test
    fun testAppNameResource() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Mega Hotel", appName)
    }

    @Test
    fun testInitialMenuLoadedFromVerifiedWebsite() {
        val menu = repository.menuItems.value
        assertTrue("Menu should contain verified dishes", menu.isNotEmpty())
        assertEquals(12, menu.size)

        // Verify specific dishes from meghahotel.vercel.app
        assertTrue(menu.any { it.nameEn == "Chicken Wings" && it.priceNpr == 500.0 })
        assertTrue(menu.any { it.nameEn == "Steam Momo (Chicken)" && it.priceNpr == 150.0 })
        assertTrue(menu.any { it.nameEn == "Jhol Momo" && it.priceNpr == 160.0 })
        assertTrue(menu.any { it.nameEn == "Chicken Chowmein" && it.priceNpr == 200.0 })
        assertTrue(menu.any { it.nameEn == "Chicken Roast" && it.priceNpr == 200.0 })
    }

    @Test
    fun testCartOperationsAndTotals() {
        repository.clearCart()
        val steamMomo = repository.menuItems.value.first { it.nameEn == "Steam Momo (Chicken)" } // Rs. 150
        val chowmein = repository.menuItems.value.first { it.nameEn == "Chicken Chowmein" } // Rs. 200

        repository.addToCart(steamMomo, 2) // 2 * 150 = 300
        repository.addToCart(chowmein, 1)  // 1 * 200 = 200

        assertEquals(2, repository.cartItems.value.size)
        assertEquals(500.0, repository.calculateSubtotal(), 0.01)

        // Apply MEGHA50 coupon (Rs. 50 off on orders >= 400)
        val couponResult = repository.applyCoupon("MEGHA50")
        assertTrue(couponResult.isSuccess)
        assertEquals(50.0, repository.calculateDiscount(), 0.01)

        // Update quantity
        repository.updateCartQuantity(steamMomo.id, 1) // 1 * 150 = 150; subtotal now 350
        assertEquals(350.0, repository.calculateSubtotal(), 0.01)
    }

    @Test
    fun testDeliveryChargeRules() {
        // Center location: 26.665420913346072, 87.63826396825684
        // Within 2km (e.g. Urlabari 26.664175, 87.637234) -> FREE delivery (Rs. 0)
        val freeChargeWithin2km = repository.calculateDeliveryCharge(26.664175, 87.637234)
        assertEquals(0.0, freeChargeWithin2km, 0.01)

        // Beyond 2km (e.g. Damak 26.6631, 87.6975 is ~6km away) -> Fixed delivery charge Rs. 100
        val damakCharge = repository.calculateDeliveryCharge(26.6631, 87.6975)
        assertEquals(100.0, damakCharge, 0.01)

        // Null coordinates -> Fixed delivery charge Rs. 100
        val unknownLocCharge = repository.calculateDeliveryCharge(null, null)
        assertEquals(100.0, unknownLocCharge, 0.01)
    }

    @Test
    fun testMinimumOrderAmountEnforced() = runBlocking {
        repository.clearCart()
        val momo = repository.menuItems.value.first { it.nameEn == "Steam Momo (Chicken)" }
        repository.addToCart(momo, 2) // 2 * 150 = 300 < 500

        val result = repository.placeOrder(
            customerName = "Bikash Nepal",
            customerPhone = "9819329559",
            customerEmail = "bikash@example.com",
            deliveryAddress = "Urlabari-5, Morang",
            locality = "Urlabari",
            landmark = "Near Hospital",
            deliveryNotes = "Call gate",
            specialInstructions = "Extra spicy chutney",
            orderType = "delivery",
            paymentMethod = PaymentMethod.COD,
            customerLat = 26.665421,
            customerLng = 87.638264
        )

        assertFalse("Order below Rs. 500 must be rejected", result.isSuccess)
        assertTrue(result.exceptionOrNull()?.message?.contains("500") == true)
    }

    @Test
    fun testOrderPlacementAndTrackingToken() = runBlocking {
        repository.clearCart()
        val momo = repository.menuItems.value.first { it.nameEn == "Steam Momo (Chicken)" }
        repository.addToCart(momo, 4) // 4 * 150 = 600 >= 500

        val result = repository.placeOrder(
            customerName = "Bikash Nepal",
            customerPhone = "9819329559",
            customerEmail = "bikash@example.com",
            deliveryAddress = "Urlabari-5, Morang",
            locality = "Urlabari",
            landmark = "Near Hospital",
            deliveryNotes = "Call gate",
            specialInstructions = "Extra spicy chutney",
            orderType = "delivery",
            paymentMethod = PaymentMethod.COD,
            customerLat = 26.665421,
            customerLng = 87.638264
        )

        assertTrue(result.isSuccess)
        val order = result.getOrThrow()
        assertTrue(order.orderNumber.startsWith("MH-"))
        assertTrue(order.trackingToken.startsWith("trk_"))
        assertEquals(OrderStatus.PENDING, order.orderStatus)
        assertEquals(600.0, order.subtotalNpr, 0.01)
        assertEquals(1, order.items.size)

        // Verify retrieval by token
        val retrieved = repository.getOrderByToken(order.trackingToken)
        assertNotNull(retrieved)
        assertEquals(order.orderNumber, retrieved?.orderNumber)
    }

    @Test
    fun testStaffAndAdminAuthentication() {
        // Exclusive Admin: argonbhujel1@gmail.com (password: megahotel@123)
        val adminRes = repository.login("argonbhujel1@gmail.com", "megahotel@123")
        assertTrue(adminRes.isSuccess)
        assertEquals(UserRole.ADMIN, adminRes.getOrNull()?.role)
        assertEquals("argonbhujel1@gmail.com", adminRes.getOrNull()?.email)

        // Legacy admin@megahotel.com & admin@meghahotel.np must be rejected
        val legacyAdmin1 = repository.login("admin@megahotel.com", "megahotel@123")
        assertFalse(legacyAdmin1.isSuccess)
        val legacyAdmin2 = repository.login("admin@meghahotel.np", "megahotel@123")
        assertFalse(legacyAdmin2.isSuccess)

        // Kitchen Staff: kitchen@megahotel.com (password: megahotel@123)
        val kitchenRes = repository.login("kitchen@megahotel.com", "megahotel@123")
        assertTrue(kitchenRes.isSuccess)
        assertEquals(UserRole.KITCHEN, kitchenRes.getOrNull()?.role)

        // Rider: rider@megahotel.com (password: megahotel@123)
        val riderRes1 = repository.login("rider@megahotel.com", "megahotel@123")
        assertTrue(riderRes1.isSuccess)
        assertEquals(UserRole.RIDER, riderRes1.getOrNull()?.role)

        // Rider 2: rider2@megahotel.com (password: megahotel@123)
        val riderRes2 = repository.login("rider2@megahotel.com", "megahotel@123")
        assertTrue(riderRes2.isSuccess)
        assertEquals(UserRole.RIDER, riderRes2.getOrNull()?.role)

        // Invalid Password for Admin must fail
        val badRes = repository.login("argonbhujel1@gmail.com", "wrongpassword")
        assertFalse(badRes.isSuccess)
    }

    @Test
    fun testAdminCouponCreationAndApplication() {
        val addRes = repository.addCoupon(
            com.example.model.PromotionCoupon(
                code = "ADMIN100",
                titleEn = "Admin Special Rs. 100 Off",
                titleNp = "एडमिन विशेष रु. १०० छुट",
                flatDiscountNpr = 100.0,
                minOrderAmountNpr = 500.0,
                isActive = true
            )
        )
        assertTrue(addRes.isSuccess)
        assertTrue(repository.coupons.value.any { it.code == "ADMIN100" })

        repository.clearCart()
        val wings = repository.menuItems.value.first { it.nameEn == "Chicken Wings" } // Rs. 500
        repository.addToCart(wings, 1)

        val applyRes = repository.applyCoupon("ADMIN100")
        assertTrue(applyRes.isSuccess)
        assertEquals(100.0, repository.calculateDiscount(), 0.01)

        // Disable and delete coupon
        repository.toggleCouponStatus("ADMIN100")
        assertFalse(repository.coupons.value.first { it.code == "ADMIN100" }.isActive)
        repository.deleteCoupon("ADMIN100")
        assertFalse(repository.coupons.value.any { it.code == "ADMIN100" })
    }

    @Test
    fun testTargetedOrderNotifications() = runBlocking {
        // Customer A logs in and places an order
        repository.login("customera@example.com", "pass1234")
        repository.clearCart()
        val wings = repository.menuItems.value.first { it.nameEn == "Chicken Wings" }
        repository.addToCart(wings, 1)

        val orderRes = repository.placeOrder(
            customerName = "Customer A",
            customerPhone = "9800000001",
            customerEmail = "customera@example.com",
            deliveryAddress = "Urlabari-5",
            locality = "Urlabari",
            landmark = "Chowk",
            deliveryNotes = "",
            specialInstructions = "",
            orderType = "delivery",
            paymentMethod = PaymentMethod.COD,
            customerLat = 26.6654,
            customerLng = 87.6382
        )
        assertTrue(orderRes.isSuccess)
        val order = orderRes.getOrThrow()

        // Customer A should NOT see Admin's new order notification
        assertTrue(repository.getNotificationsForCurrentUser().none { it.orderId == order.orderId })

        // Admin logs in -> Admin MUST see the new order notification
        repository.login("argonbhujel1@gmail.com", "megahotel@123")
        val adminNotifs = repository.getNotificationsForCurrentUser()
        assertTrue(adminNotifs.any { it.orderId == order.orderId && it.targetRole == UserRole.ADMIN })

        // Admin updates Customer A's order status
        repository.updateOrderStatus(order.orderId, OrderStatus.PREPARING)

        // Customer B logs in -> Customer B must NOT receive Customer A's notification
        repository.login("customerb@example.com", "pass1234")
        val custBNotifs = repository.getNotificationsForCurrentUser()
        assertFalse(custBNotifs.any { it.orderId == order.orderId })

        // Customer A logs in -> Customer A MUST receive ONLY their own update notification
        repository.login("customera@example.com", "pass1234")
        val custANotifs = repository.getNotificationsForCurrentUser()
        assertTrue(custANotifs.any { it.orderId == order.orderId && it.targetRole == UserRole.CUSTOMER })
    }

    @Test
    fun testServerConfigDefaultsAndUpdate() = runBlocking {
        assertEquals("https://meghahotelapkfinal.vercel.app/", repository.serverConfig.value.apiBaseUrl)
        val newConfig = com.example.model.ServerConfig(
            apiBaseUrl = "https://meghahotelapkfinal.vercel.app/",
            databaseUrl = "postgresql://admin:secret@db.example.com:5432/megahotel",
            smtpHost = "smtp.gmail.com",
            smtpPort = 587,
            smtpUsername = "info@megahotel.com",
            smtpPassword = "app-password-123",
            smtpFromEmail = "orders@megahotel.com",
            googleWebClientId = "123456-abc.apps.googleusercontent.com",
            googleAndroidClientId = "123456-android.apps.googleusercontent.com",
            googleClientSecret = "GOCSPX-test-secret",
            googleRedirectUri = "https://meghahotelapkfinal.vercel.app/api/auth/google/callback"
        )
        val res = repository.updateServerConfig(newConfig)
        assertTrue(res.isSuccess)
        val msg = res.getOrNull() ?: ""
        assertFalse("Should not show alarming 404 message", msg.contains("404"))
        assertEquals("postgresql://admin:secret@db.example.com:5432/megahotel", repository.serverConfig.value.databaseUrl)
        assertEquals("smtp.gmail.com", repository.serverConfig.value.smtpHost)
        assertEquals("orders@megahotel.com", repository.serverConfig.value.smtpFromEmail)
        assertEquals("123456-abc.apps.googleusercontent.com", repository.serverConfig.value.googleWebClientId)
        assertEquals("GOCSPX-test-secret", repository.serverConfig.value.googleClientSecret)

        val envExport = repository.formatServerEnvText(repository.serverConfig.value)
        assertTrue(envExport.contains("GOOGLE_WEB_CLIENT_ID=123456-abc.apps.googleusercontent.com"))
        assertTrue(envExport.contains("SMTP_HOST=smtp.gmail.com"))
    }

    @Test
    fun testCustomerRegistrationAndLogin() {
        val regRes = repository.registerCustomer(
            fullName = "Sita Gurung",
            email = "sita.gurung@example.com",
            phone = "9812345678",
            password = "password123"
        )
        assertTrue(regRes.isSuccess)
        val user = regRes.getOrThrow()
        assertEquals("Sita Gurung", user.fullName)
        assertEquals("9812345678", user.phone)
        assertEquals(UserRole.CUSTOMER, user.role)

        // Duplicate registration must fail
        val dupRes = repository.registerCustomer("Sita Gurung", "sita.gurung@example.com", "9812345678", "password123")
        assertFalse(dupRes.isSuccess)

        // Wrong password for registered customer must fail
        val badLogin = repository.login("sita.gurung@example.com", "wrongpass")
        assertFalse(badLogin.isSuccess)

        // Correct password restores fullName & phone
        val goodLogin = repository.login("sita.gurung@example.com", "password123")
        assertTrue(goodLogin.isSuccess)
        assertEquals("Sita Gurung", goodLogin.getOrNull()?.fullName)
        assertEquals("9812345678", goodLogin.getOrNull()?.phone)
    }

    @Test
    fun testGoogleSignInSession() {
        val gRes = repository.loginWithGoogle(
            email = "aarav.google@gmail.com",
            fullName = "Aarav Google",
            photoUrl = "https://example.com/avatar.png"
        )
        assertTrue(gRes.isSuccess)
        val gUser = gRes.getOrThrow()
        assertEquals("aarav.google@gmail.com", gUser.email)
        assertEquals("Aarav Google", gUser.fullName)
        assertEquals(UserRole.CUSTOMER, gUser.role)

        // Google Sign-In as argonbhujel1@gmail.com grants ADMIN role
        val adminGoogleRes = repository.loginWithGoogle(
            email = "argonbhujel1@gmail.com",
            fullName = "Argon Bhujel",
            photoUrl = ""
        )
        assertTrue(adminGoogleRes.isSuccess)
        assertEquals(UserRole.ADMIN, adminGoogleRes.getOrThrow().role)
    }

    @Test
    fun testOtpRegistrationAndOtpLogin() = runBlocking {
        // Staff & Admin accounts must be blocked from OTP bypass
        val adminOtpRes = repository.sendOtp("argonbhujel1@gmail.com", com.example.model.OtpPurpose.LOGIN)
        assertFalse(adminOtpRes.isSuccess)
        val staffOtpRes = repository.sendOtp("kitchen@megahotel.com", com.example.model.OtpPurpose.LOGIN)
        assertFalse(staffOtpRes.isSuccess)

        val email = "nisha.thapa@example.com"
        val sendRegRes = repository.sendOtp(email, com.example.model.OtpPurpose.REGISTER, "Nisha Thapa")
        assertTrue(sendRegRes.isSuccess)
        val regOtp = repository.getPendingOtpCodeForTest(email, com.example.model.OtpPurpose.REGISTER)
        assertNotNull(regOtp)
        assertEquals(6, regOtp!!.length)

        // Wrong OTP must fail
        val wrongRegRes = repository.verifyOtpAndRegister("Nisha Thapa", email, "9841234567", "pass1234", "000000")
        assertFalse(wrongRegRes.isSuccess)

        // Correct OTP creates account and logs in
        val okRegRes = repository.verifyOtpAndRegister("Nisha Thapa", email, "9841234567", "pass1234", regOtp)
        assertTrue(okRegRes.isSuccess)
        assertEquals("Nisha Thapa", okRegRes.getOrNull()?.fullName)
        assertEquals("9841234567", okRegRes.getOrNull()?.phone)

        // Logout & test OTP Login
        repository.logout()
        val sendLoginRes = repository.sendOtp(email, com.example.model.OtpPurpose.LOGIN)
        assertTrue(sendLoginRes.isSuccess)
        val loginOtp = repository.getPendingOtpCodeForTest(email, com.example.model.OtpPurpose.LOGIN)
        assertNotNull(loginOtp)

        val wrongLoginRes = repository.verifyOtpAndLogin(email, "111111")
        assertFalse(wrongLoginRes.isSuccess)

        val okLoginRes = repository.verifyOtpAndLogin(email, loginOtp!!)
        assertTrue(okLoginRes.isSuccess)
        assertEquals("Nisha Thapa", okLoginRes.getOrNull()?.fullName)
        assertEquals("9841234567", okLoginRes.getOrNull()?.phone)
    }

    @Test
    fun testSmtpPasswordNormalizationAndProtocolDelivery() = runBlocking {
        // Gmail App Password spaces must be stripped automatically
        assertEquals(
            "abcdwxyz12345678",
            com.example.data.remote.SmtpEmailSender.normalizePassword("smtp.gmail.com", "abcd wxyz 1234 5678")
        )
        assertEquals(
            "SG123",
            com.example.data.remote.SmtpEmailSender.normalizePassword("smtp.sendgrid.net", "  SG123  ")
        )

        // Local loopback SMTP server verifies full handshake, AUTH LOGIN, MAIL FROM, RCPT TO, DATA & MIME
        val receivedCommands = mutableListOf<String>()
        val server = java.net.ServerSocket(0)
        val port = server.localPort
        val serverThread = Thread {
            server.accept().use { client ->
                val reader = java.io.BufferedReader(java.io.InputStreamReader(client.getInputStream()))
                val writer = java.io.BufferedWriter(java.io.OutputStreamWriter(client.getOutputStream()))
                writer.write("220 localhost ESMTP ready\r\n")
                writer.flush()
                var inData = false
                while (true) {
                    val line = reader.readLine() ?: break
                    receivedCommands.add(line)
                    if (inData) {
                        if (line == ".") {
                            inData = false
                            writer.write("250 2.0.0 OK queued\r\n")
                            writer.flush()
                        }
                    } else {
                        val upper = line.uppercase()
                        when {
                            upper.startsWith("EHLO") || upper.startsWith("HELO") -> {
                                writer.write("250-localhost\r\n250 AUTH LOGIN PLAIN\r\n")
                                writer.flush()
                            }
                            upper == "AUTH LOGIN" -> {
                                writer.write("334 VXNlcm5hbWU6\r\n")
                                writer.flush()
                                val userB64 = reader.readLine() ?: break
                                receivedCommands.add("USER_B64:$userB64")
                                writer.write("334 UGFzc3dvcmQ6\r\n")
                                writer.flush()
                                val passB64 = reader.readLine() ?: break
                                receivedCommands.add("PASS_B64:$passB64")
                                writer.write("235 2.7.0 Authentication successful\r\n")
                                writer.flush()
                            }
                            upper.startsWith("MAIL FROM:") -> {
                                writer.write("250 2.1.0 OK\r\n")
                                writer.flush()
                            }
                            upper.startsWith("RCPT TO:") -> {
                                writer.write("250 2.1.5 OK\r\n")
                                writer.flush()
                            }
                            upper == "DATA" -> {
                                inData = true
                                writer.write("354 Start mail input\r\n")
                                writer.flush()
                            }
                            upper == "QUIT" -> {
                                writer.write("221 2.0.0 Bye\r\n")
                                writer.flush()
                                break
                            }
                            else -> {
                                writer.write("250 OK\r\n")
                                writer.flush()
                            }
                        }
                    }
                }
            }
        }
        serverThread.start()

        val cfg = com.example.model.ServerConfig(
            smtpHost = "127.0.0.1",
            smtpPort = port,
            smtpUsername = "argonbhujel1@gmail.com",
            smtpPassword = "test-app-password",
            smtpFromEmail = "argonbhujel1@gmail.com",
            smtpUseTls = false
        )
        val sendRes = com.example.data.remote.SmtpEmailSender.sendOtpEmail(
            config = cfg,
            recipientEmail = "customer@example.com",
            recipientName = "Customer",
            otpCode = "654321",
            purposeLabel = "Login Verification"
        )
        serverThread.join(5000)
        server.close()

        assertTrue("Expected SMTP send to succeed: ${sendRes.exceptionOrNull()?.message}", sendRes.isSuccess)
        assertTrue(receivedCommands.any { it.startsWith("MAIL FROM:<argonbhujel1@gmail.com>") })
        assertTrue(receivedCommands.any { it.startsWith("RCPT TO:<customer@example.com>") })
        assertTrue(receivedCommands.any { it.startsWith("Subject: Megha Hotel Verification Code: 654321") })
        assertTrue(receivedCommands.any { it.startsWith("Message-ID:") })
        assertTrue(receivedCommands.any { it.startsWith("Date:") })
    }

    @Test
    fun testPerUserOrderIsolationAndAdminOnlyNotification() = runBlocking {
        val wings = repository.menuItems.value.first { it.nameEn == "Chicken Wings" }

        // 1. Customer A logs in and places an order with a different receipt email in Checkout
        repository.login("customera@example.com", "pass1234")
        repository.clearCart()
        repository.addToCart(wings, 1)
        val custAOrderRes = repository.placeOrder(
            customerName = "Customer A",
            customerPhone = "9800000011",
            customerEmail = "other-receipt@example.com",
            deliveryAddress = "Urlabari-5",
            locality = "Urlabari",
            landmark = "Chowk",
            deliveryNotes = "",
            specialInstructions = "",
            orderType = "delivery",
            paymentMethod = PaymentMethod.COD,
            customerLat = 26.6654,
            customerLng = 87.6382
        )
        assertTrue(custAOrderRes.isSuccess)
        val custAOrder = custAOrderRes.getOrThrow()

        // Customer A sees their own order, and receives NO new-order notification
        assertTrue(repository.getOrdersForCurrentUser().any { it.orderId == custAOrder.orderId })
        assertTrue(repository.getNotificationsForCurrentUser().none { it.orderId == custAOrder.orderId })

        // Verify ONLY Admin notification was created for the new order (no customer/kitchen/rider duplicate)
        val newOrderNotifs = repository.notifications.value.filter { it.orderId == custAOrder.orderId }
        assertEquals(1, newOrderNotifs.size)
        assertEquals(UserRole.ADMIN, newOrderNotifs.first().targetRole)

        // 2. Customer B logs in -> must NOT see Customer A's order or notification
        repository.login("customerb@example.com", "pass1234")
        assertFalse(repository.getOrdersForCurrentUser().any { it.orderId == custAOrder.orderId })
        assertFalse(repository.getNotificationsForCurrentUser().any { it.orderId == custAOrder.orderId })

        // Even if a user logs in with the receipt email entered at checkout, they must NOT see Customer A's order
        repository.login("other-receipt@example.com", "pass1234")
        assertFalse(repository.getOrdersForCurrentUser().any { it.orderId == custAOrder.orderId })
        assertFalse(repository.getNotificationsForCurrentUser().any { it.orderId == custAOrder.orderId })

        // 3. Guest session 1 places an order -> visible to Guest 1, NOT to Guest 2 after logout
        repository.continueAsGuest()
        repository.clearCart()
        repository.addToCart(wings, 1)
        val guestOrderRes = repository.placeOrder(
            customerName = "Guest One",
            customerPhone = "9800000022",
            customerEmail = "guest1@example.com",
            deliveryAddress = "Damak-6",
            locality = "Damak",
            landmark = "Buspark",
            deliveryNotes = "",
            specialInstructions = "",
            orderType = "delivery",
            paymentMethod = PaymentMethod.COD,
            customerLat = 26.6654,
            customerLng = 87.6382
        )
        assertTrue(guestOrderRes.isSuccess)
        val guestOrder = guestOrderRes.getOrThrow()
        assertTrue(repository.getOrdersForCurrentUser().any { it.orderId == guestOrder.orderId })
        assertFalse(repository.getOrdersForCurrentUser().any { it.orderId == custAOrder.orderId })

        // Logout starts a fresh Guest 2 session -> Guest 2 must NOT see Guest 1's or Customer A's orders
        repository.logout()
        assertTrue(repository.getOrdersForCurrentUser().isEmpty())
        assertFalse(repository.getNotificationsForCurrentUser().any { it.orderId == guestOrder.orderId })

        // 4. Admin sees both orders operationally in repository.orders and receives both new-order notifications
        repository.login("argonbhujel1@gmail.com", "megahotel@123")
        assertTrue(repository.orders.value.any { it.orderId == custAOrder.orderId })
        assertTrue(repository.orders.value.any { it.orderId == guestOrder.orderId })
        val adminNotifs = repository.getNotificationsForCurrentUser()
        assertTrue(adminNotifs.any { it.orderId == custAOrder.orderId && it.targetRole == UserRole.ADMIN })
        assertTrue(adminNotifs.any { it.orderId == guestOrder.orderId && it.targetRole == UserRole.ADMIN })

        // Admin updates Customer A's order -> Customer B still sees nothing, Customer A gets only their update
        repository.updateOrderStatus(custAOrder.orderId, OrderStatus.CONFIRMED)
        repository.login("customerb@example.com", "pass1234")
        assertTrue(repository.getOrdersForCurrentUser().isEmpty())
        assertTrue(repository.getNotificationsForCurrentUser().isEmpty())

        repository.login("customera@example.com", "pass1234")
        val custAOrders = repository.getOrdersForCurrentUser()
        assertEquals(1, custAOrders.size)
        assertEquals(custAOrder.orderId, custAOrders.first().orderId)
        assertTrue(repository.getNotificationsForCurrentUser().any { it.orderId == custAOrder.orderId && it.targetRole == UserRole.CUSTOMER })
    }
}

