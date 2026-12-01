package com.example.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppLanguage
import com.example.model.AppNotification
import com.example.model.Order
import com.example.model.OrderStatus

class MeghaNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_ID_ORDERS = "megha_orders_channel"
        const val CHANNEL_NAME_ORDERS = "Megha Hotel Orders & Delivery"
        const val CHANNEL_DESC_ORDERS = "Real-time notifications for order placement and status updates"

        private var instance: MeghaNotificationHelper? = null
        fun getInstance(context: Context): MeghaNotificationHelper {
            return instance ?: synchronized(this) {
                instance ?: MeghaNotificationHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val orderChannel = NotificationChannel(
                CHANNEL_ID_ORDERS,
                CHANNEL_NAME_ORDERS,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC_ORDERS
                enableLights(true)
                enableVibration(true)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(orderChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showAdminNewOrderNotification(order: Order, language: AppLanguage) {
        val title = if (language == AppLanguage.NEPALI) {
            "नयाँ अर्डर प्राप्त भयो • #${order.orderNumber}"
        } else {
            "New Order Sent • #${order.orderNumber}"
        }
        val message = if (language == AppLanguage.NEPALI) {
            "${order.customerName} बाट रु. ${order.totalPayableNpr.toInt()} (${order.items.size} परिकार) को अर्डर आएको छ।"
        } else {
            "Order from ${order.customerName} for Rs. ${order.totalPayableNpr.toInt()} (${order.items.size} items) at ${order.locality}."
        }
        sendNotification(
            notificationId = ("admin_" + order.orderId).hashCode(),
            title = title,
            message = message
        )
    }

    fun showCustomerOrderUpdateNotification(order: Order, language: AppLanguage) {
        val statusText = when (order.orderStatus) {
            OrderStatus.PENDING -> if (language == AppLanguage.NEPALI) "अर्डर प्राप्त भयो" else "Order Received"
            OrderStatus.CONFIRMED -> if (language == AppLanguage.NEPALI) "अर्डर स्वीकृत भयो ✓" else "Order Confirmed ✓"
            OrderStatus.PREPARING -> if (language == AppLanguage.NEPALI) "भान्छामा खाना बन्दैछ 🍲" else "Kitchen is preparing your food 🍲"
            OrderStatus.READY -> if (language == AppLanguage.NEPALI) "खाना तयार भयो ✓" else "Food is packed and ready ✓"
            OrderStatus.ASSIGNED -> if (language == AppLanguage.NEPALI) "राइडर ${order.assignedRiderName ?: ""} तोकियो 🛵" else "Rider ${order.assignedRiderName ?: ""} assigned 🛵"
            OrderStatus.ON_THE_WAY -> if (language == AppLanguage.NEPALI) "राइडर बाटोमा छ, छिट्टै पुग्नेछ 🚀" else "Rider is on the way to ${order.deliveryAddress} 🚀"
            OrderStatus.DELIVERED -> if (language == AppLanguage.NEPALI) "अर्डर डिलिभर भयो! खानाको मज्जा लिनुहोस् 🎉" else "Order Delivered! Enjoy your meal 🎉"
            OrderStatus.CANCELLED -> if (language == AppLanguage.NEPALI) "अर्डर रद्द गरिएको छ।" else "Order #${order.orderNumber} was cancelled."
        }

        val title = "Megha Hotel • #${order.orderNumber}"
        val message = "${order.customerName}: $statusText"

        sendNotification(
            notificationId = ("cust_" + order.orderId + "_" + order.orderStatus.name).hashCode(),
            title = title,
            message = message
        )
    }

    fun showAppNotification(notification: AppNotification, language: AppLanguage) {
        val title = if (language == AppLanguage.NEPALI) notification.titleNp else notification.titleEn
        val message = if (language == AppLanguage.NEPALI) notification.messageNp else notification.messageEn
        sendNotification(
            notificationId = notification.id.hashCode(),
            title = title,
            message = message
        )
    }

    fun showOtpVerificationNotification(
        email: String,
        otpCode: String,
        purpose: String,
        language: AppLanguage
    ) {
        val isSignup = purpose == "REGISTER"
        val title = if (language == AppLanguage.NEPALI) {
            if (isSignup) "खाता प्रमाणीकरण OTP • $otpCode" else "लगइन OTP कोड • $otpCode"
        } else {
            if (isSignup) "Megha Hotel Sign-Up OTP • $otpCode" else "Megha Hotel Login OTP • $otpCode"
        }
        val message = if (language == AppLanguage.NEPALI) {
            "$email का लागि तपाईंको ६ अंकको OTP कोड: $otpCode (५ मिनेट भित्र मान्य)।"
        } else {
            "Your 6-digit verification OTP for $email is $otpCode (valid for 5 minutes)."
        }
        sendNotification(
            notificationId = ("otp_${email}_$purpose").hashCode(),
            title = title,
            message = message
        )
    }

    private fun sendNotification(notificationId: Int, title: String, message: String) {
        try {
            if (!hasNotificationPermission()) return

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            )

            val largeBitmap = try {
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_megha_splash_logo)
            } catch (e: Exception) {
                null
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID_ORDERS)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .apply {
                    if (largeBitmap != null) {
                        setLargeIcon(largeBitmap)
                    }
                }
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            // Permission denied or revoked by user
        } catch (e: Exception) {
            // Other non-fatal issues
        }
    }
}
