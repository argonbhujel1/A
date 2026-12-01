package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

data class RemoteOrderItem(
    @Json(name = "menu_item_id") val menuItemId: Int,
    @Json(name = "variant_id") val variantId: Int? = null,
    @Json(name = "quantity") val quantity: Int,
    @Json(name = "addon_ids") val addonIds: List<Int> = emptyList(),
    @Json(name = "special_instructions") val specialInstructions: String? = null
)

data class SubmitOrderRequest(
    @Json(name = "items") val items: List<RemoteOrderItem>,
    @Json(name = "order_type") val orderType: String, // "delivery" or "takeaway"
    @Json(name = "table_token") val tableToken: String? = null,
    @Json(name = "special_instructions") val specialInstructions: String? = null,
    @Json(name = "customer_name") val customerName: String?,
    @Json(name = "customer_phone") val customerPhone: String?,
    @Json(name = "customer_email") val customerEmail: String,
    @Json(name = "delivery_address") val deliveryAddress: String?,
    @Json(name = "delivery_notes") val deliveryNotes: String?,
    @Json(name = "delivery_fee_paisa") val deliveryFeePaisa: Int = 0,
    @Json(name = "customer_lat") val customerLat: String? = null,
    @Json(name = "customer_lng") val customerLng: String? = null
)

data class SubmitOrderResponse(
    @Json(name = "tracking_url") val trackingUrl: String? = null,
    @Json(name = "order_id") val orderId: String? = null,
    @Json(name = "order_number") val orderNumber: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

data class ServerTimeResponse(
    @Json(name = "bs_year") val bsYear: Int? = null,
    @Json(name = "bs_month") val bsMonth: Int? = null,
    @Json(name = "bs_day") val bsDay: Int? = null,
    @Json(name = "time") val timeString: String? = null
)

data class AdminServerConfigRequest(
    @Json(name = "database_url") val databaseUrl: String,
    @Json(name = "smtp_host") val smtpHost: String,
    @Json(name = "smtp_port") val smtpPort: Int,
    @Json(name = "smtp_username") val smtpUsername: String,
    @Json(name = "smtp_password") val smtpPassword: String,
    @Json(name = "smtp_from_email") val smtpFromEmail: String,
    @Json(name = "smtp_from_name") val smtpFromName: String,
    @Json(name = "smtp_use_tls") val smtpUseTls: Boolean,
    @Json(name = "google_web_client_id") val googleWebClientId: String = "",
    @Json(name = "google_android_client_id") val googleAndroidClientId: String = "",
    @Json(name = "google_client_secret") val googleClientSecret: String = "",
    @Json(name = "google_redirect_uri") val googleRedirectUri: String = ""
)

data class AdminConfigResponse(
    @Json(name = "success") val success: Boolean? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

data class SendOtpRequest(
    @Json(name = "email") val email: String,
    @Json(name = "purpose") val purpose: String,
    @Json(name = "full_name") val fullName: String? = null,
    @Json(name = "otp_code") val otpCode: String? = null
)

data class VerifyOtpRequest(
    @Json(name = "email") val email: String,
    @Json(name = "otp_code") val otpCode: String,
    @Json(name = "purpose") val purpose: String
)

data class OtpResponse(
    @Json(name = "success") val success: Boolean? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

interface MeghaApiService {

    @POST("/orders/submit")
    suspend fun submitOrder(
        @Header("X-Idempotency-Key") idempotencyKey: String,
        @Body request: SubmitOrderRequest
    ): Response<SubmitOrderResponse>

    @GET("/api/time")
    suspend fun getServerTime(): Response<ServerTimeResponse>

    @POST("/api/admin/config")
    suspend fun syncAdminConfig(
        @Body request: AdminServerConfigRequest
    ): Response<AdminConfigResponse>

    @POST("/api/auth/send-otp")
    suspend fun sendOtp(
        @Body request: SendOtpRequest
    ): Response<OtpResponse>

    @POST("/api/auth/verify-otp")
    suspend fun verifyOtp(
        @Body request: VerifyOtpRequest
    ): Response<OtpResponse>
}

object ApiClient {
    const val DEFAULT_BASE_URL = "https://meghahotelapkfinal.vercel.app/"

    @Volatile
    private var currentBaseUrl: String = DEFAULT_BASE_URL

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    @Volatile
    private var _apiService: MeghaApiService = buildService(DEFAULT_BASE_URL)

    val apiService: MeghaApiService
        get() = _apiService

    fun getBaseUrl(): String = currentBaseUrl

    fun updateBaseUrl(newUrl: String) {
        val trimmed = newUrl.trim()
        if (trimmed.isBlank()) return
        val normalized = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) return
        if (normalized != currentBaseUrl) {
            currentBaseUrl = normalized
            _apiService = buildService(normalized)
        }
    }

    private fun buildService(baseUrl: String): MeghaApiService {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MeghaApiService::class.java)
    }
}
