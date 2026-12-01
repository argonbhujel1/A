package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.BAMStudioFooter
import com.example.ui.components.MeghaBrandLogo
import com.example.ui.components.SocialLoginButton
import com.example.ui.theme.*
import kotlinx.coroutines.launch

private enum class AuthTabMode {
    SIGN_IN,
    OTP_LOGIN,
    SIGN_UP
}

@Composable
fun AuthLoginScreen(
    language: AppLanguage,
    splashImageUrl: String = "",
    isGoogleConfigured: Boolean = false,
    onToggleLanguage: () -> Unit,
    onLogin: (email: String, pass: String) -> Unit,
    onValidateRegistration: (fullName: String, email: String, phone: String, pass: String) -> Result<Unit> = { _, _, _, _ -> Result.success(Unit) },
    onSendOtp: suspend (email: String, purpose: OtpPurpose, fullName: String) -> Result<OtpSendResult> = { _, _, _ -> Result.failure(Exception("OTP unavailable")) },
    onVerifyOtpLogin: suspend (email: String, otpCode: String) -> Result<UserProfile> = { _, _ -> Result.failure(Exception("OTP unavailable")) },
    onVerifyOtpRegister: suspend (fullName: String, email: String, phone: String, pass: String, otpCode: String) -> Result<UserProfile> = { _, _, _, _, _ -> Result.failure(Exception("OTP unavailable")) },
    onAuthSuccess: (UserProfile) -> Unit = {},
    onGoogleSignIn: () -> Unit = {},
    onContinueAsGuest: () -> Unit,
    onSocialUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    var authMode by remember { mutableStateOf(AuthTabMode.SIGN_IN) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // OTP states (shared safely per mode)
    var otpCode by remember { mutableStateOf("") }
    var otpSentForEmail by remember { mutableStateOf<String?>(null) }
    var otpStatusMessage by remember { mutableStateOf<String?>(null) }
    var otpFallbackHint by remember { mutableStateOf<String?>(null) }
    var resendCooldownSec by remember { mutableStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            kotlinx.coroutines.delay(1000L)
            resendCooldownSec -= 1
        }
    }

    fun resetOtpFlow() {
        otpCode = ""
        otpSentForEmail = null
        otpStatusMessage = null
        otpFallbackHint = null
        resendCooldownSec = 0
        errorMessage = null
    }

    Scaffold(
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MeghaBrandLogo(
                            imageUrl = splashImageUrl,
                            size = 34.dp
                        )
                        Text(
                            text = "Megha Hotel",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.height(34.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RedBrand),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RedBrand),
                        shape = RoundedCornerShape(17.dp)
                    ) {
                        Text(
                            text = if (language == AppLanguage.ENGLISH) "नेपाली" else "EN",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = RedBrand,
                                fontSize = 12.sp
                            )
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Title Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MeghaBrandLogo(
                        imageUrl = splashImageUrl,
                        size = 76.dp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (language == AppLanguage.NEPALI) "मेघा होटलमा स्वागत छ!" else "Welcome to Megha Hotel!",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldPrimary
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.NEPALI) "उर्लाबारी, मोरङ • स्वादिलो तथा ताजा खाना" else "Urlabari, Morang • Order Fresh Food Directly",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Continue as Guest Prominent Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = GoldContainer),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, GoldAccent)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsRun,
                                    contentDescription = null,
                                    tint = GoldAccent
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == AppLanguage.NEPALI) "लगइन नगरी तुरुन्त अर्डर गर्नुहोस्" else "Instant Guest Ordering",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                )
                                Text(
                                    text = if (language == AppLanguage.NEPALI) "खाता नबनाई सिधै मेनु हेर्न र अर्डर गर्न सक्नुहुन्छ।" else "Browse delicious dishes & place order without an account.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onContinueAsGuest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("continue_as_guest_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RedBrand,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (language == AppLanguage.NEPALI) "अतिथि (Guest) को रूपमा अगाडि बढ्नुहोस् →" else "Continue as Guest →",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Unified Sign In / OTP Login / Create Account Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        // 3-Mode Auth Selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CreamSurfaceVariant)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Button(
                                onClick = {
                                    authMode = AuthTabMode.SIGN_IN
                                    resetOtpFlow()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("auth_tab_signin"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (authMode == AuthTabMode.SIGN_IN) RedBrand else Color.Transparent,
                                    contentColor = if (authMode == AuthTabMode.SIGN_IN) Color.White else RedBrand
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (language == AppLanguage.NEPALI) "लगइन" else "Sign In",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = {
                                    authMode = AuthTabMode.OTP_LOGIN
                                    resetOtpFlow()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("auth_tab_otp"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (authMode == AuthTabMode.OTP_LOGIN) RedBrand else Color.Transparent,
                                    contentColor = if (authMode == AuthTabMode.OTP_LOGIN) Color.White else RedBrand
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (language == AppLanguage.NEPALI) "OTP लगइन" else "OTP Login",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = {
                                    authMode = AuthTabMode.SIGN_UP
                                    resetOtpFlow()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("auth_tab_signup"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (authMode == AuthTabMode.SIGN_UP) RedBrand else Color.Transparent,
                                    contentColor = if (authMode == AuthTabMode.SIGN_UP) Color.White else RedBrand
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = if (language == AppLanguage.NEPALI) "नयाँ खाता" else "Sign Up",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = when (authMode) {
                                AuthTabMode.SIGN_IN -> if (language == AppLanguage.NEPALI) "खातामा लगइन गर्नुहोस्" else "Sign In to Your Account"
                                AuthTabMode.OTP_LOGIN -> if (language == AppLanguage.NEPALI) "OTP बाट छिटो लगइन गर्नुहोस्" else "Sign In with Email OTP"
                                AuthTabMode.SIGN_UP -> if (language == AppLanguage.NEPALI) "नयाँ ग्राहक खाता बनाउनुहोस्" else "Create Your Account"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (authMode) {
                                AuthTabMode.SIGN_IN -> if (language == AppLanguage.NEPALI) "कृपया आफ्नो दर्ता भएको ईमेल र पासवर्ड प्रविष्ट गर्नुहोस्।" else "Enter your registered email and password."
                                AuthTabMode.OTP_LOGIN -> if (language == AppLanguage.NEPALI) "ईमेल हाल्नुहोस् र ६ अंकको OTP बाट पासवर्ड बिना लगइन गर्नुहोस्।" else "Enter your email to receive a 6-digit one-time verification code."
                                AuthTabMode.SIGN_UP -> if (language == AppLanguage.NEPALI) "विवरण भरेर OTP प्रमाणित गरी नयाँ खाता बनाउनुहोस्।" else "Fill your details and verify with a 6-digit OTP."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        if (errorMessage != null) {
                            Surface(
                                color = RedLight,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Text(
                                    text = errorMessage!!,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = RedBrand,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        if (otpStatusMessage != null) {
                            Surface(
                                color = EmeraldContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        text = otpStatusMessage!!,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = EmeraldDark,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (!otpFallbackHint.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (language == AppLanguage.NEPALI) {
                                                "नोटिफिकेसन अनुमति बन्द भएकोले OTP कोड: $otpFallbackHint"
                                            } else {
                                                "Notifications disabled — Verification OTP: $otpFallbackHint"
                                            },
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = EmeraldPrimary,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        when (authMode) {
                            AuthTabMode.SIGN_IN -> {
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        errorMessage = null
                                    },
                                    label = { Text(if (language == AppLanguage.NEPALI) "ईमेल (Email)" else "Email Address *") },
                                    placeholder = { Text("your.email@example.com") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldPrimary)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        errorMessage = null
                                    },
                                    label = { Text(if (language == AppLanguage.NEPALI) "पासवर्ड (Password)" else "Password *") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null, tint = EmeraldPrimary)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (passwordVisible) "Hide Password" else "Show Password"
                                            )
                                        }
                                    },
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = {
                                        if (email.isBlank() || password.isBlank()) {
                                            errorMessage = if (language == AppLanguage.NEPALI) "कृपया ईमेल र पासवर्ड दुवै लेख्नुहोस्।" else "Please enter both email and password."
                                            return@Button
                                        }
                                        onLogin(email.trim(), password)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("login_submit_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RedBrand,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (language == AppLanguage.NEPALI) "लगइन गर्नुहोस् (Sign In)" else "Sign In",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    )
                                }
                            }

                            AuthTabMode.OTP_LOGIN -> {
                                val isOtpStep = otpSentForEmail != null
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        errorMessage = null
                                    },
                                    enabled = !isOtpStep && !isBusy,
                                    label = { Text(if (language == AppLanguage.NEPALI) "ईमेल (Email)" else "Email Address *") },
                                    placeholder = { Text("your.email@example.com") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldPrimary)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_login_email_input"),
                                    shape = RoundedCornerShape(10.dp)
                                )

                                if (isOtpStep) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedTextField(
                                        value = otpCode,
                                        onValueChange = { input ->
                                            otpCode = input.filter { it.isDigit() }.take(6)
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "६ अंकको OTP कोड" else "6-Digit OTP Code *") },
                                        placeholder = { Text("123456") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Pin, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("otp_login_code_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { resetOtpFlow() },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.textButtonColors(contentColor = RedBrand)
                                        ) {
                                            Text(if (language == AppLanguage.NEPALI) "ईमेल परिवर्तन" else "Change Email")
                                        }
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    errorMessage = null
                                                    val res = onSendOtp(email.trim(), OtpPurpose.LOGIN, "")
                                                    isBusy = false
                                                    res.onSuccess { info ->
                                                        otpStatusMessage = if (language == AppLanguage.NEPALI) info.messageNp else info.messageEn
                                                        otpFallbackHint = info.notificationFallbackHint
                                                        resendCooldownSec = 30
                                                    }.onFailure { err ->
                                                        errorMessage = err.message ?: "Failed to resend OTP"
                                                    }
                                                }
                                            },
                                            enabled = resendCooldownSec == 0 && !isBusy,
                                            colors = ButtonDefaults.textButtonColors(contentColor = RedBrand),
                                            modifier = Modifier.testTag("otp_login_resend_button")
                                        ) {
                                            Text(
                                                text = if (resendCooldownSec > 0) {
                                                    if (language == AppLanguage.NEPALI) "पुनः पठाउनुहोस् (${resendCooldownSec}s)" else "Resend (${resendCooldownSec}s)"
                                                } else {
                                                    if (language == AppLanguage.NEPALI) "OTP पुनः पठाउनुहोस्" else "Resend OTP"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        if (!isOtpStep) {
                                            if (email.isBlank() || !email.contains("@")) {
                                                errorMessage = if (language == AppLanguage.NEPALI) "कृपया सही ईमेल ठेगाना हाल्नुहोस्।" else "Please enter a valid email address."
                                                return@Button
                                            }
                                            scope.launch {
                                                isBusy = true
                                                errorMessage = null
                                                val res = onSendOtp(email.trim(), OtpPurpose.LOGIN, "")
                                                isBusy = false
                                                res.onSuccess { info ->
                                                    otpSentForEmail = info.email
                                                    otpStatusMessage = if (language == AppLanguage.NEPALI) info.messageNp else info.messageEn
                                                    otpFallbackHint = info.notificationFallbackHint
                                                    resendCooldownSec = 30
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "Failed to send OTP"
                                                }
                                            }
                                        } else {
                                            if (otpCode.length != 6) {
                                                errorMessage = if (language == AppLanguage.NEPALI) "कृपया ६ अंकको OTP कोड लेख्नुहोस्।" else "Please enter the 6-digit OTP code."
                                                return@Button
                                            }
                                            scope.launch {
                                                isBusy = true
                                                errorMessage = null
                                                val res = onVerifyOtpLogin(email.trim(), otpCode)
                                                isBusy = false
                                                res.onSuccess { user ->
                                                    onAuthSuccess(user)
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "OTP verification failed"
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag(if (isOtpStep) "otp_login_verify_button" else "otp_login_send_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RedBrand,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Text(
                                            text = if (isOtpStep) {
                                                if (language == AppLanguage.NEPALI) "OTP प्रमाणित गरी लगइन गर्नुहोस्" else "Verify OTP & Sign In"
                                            } else {
                                                if (language == AppLanguage.NEPALI) "OTP पठाउनुहोस् (Send OTP)" else "Send Login OTP"
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }

                            AuthTabMode.SIGN_UP -> {
                                val isSignupOtpStep = otpSentForEmail != null
                                if (!isSignupOtpStep) {
                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = {
                                            fullName = it
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "पूरा नाम (Full Name)" else "Full Name *") },
                                        placeholder = { Text("Aarav Sharma") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_name_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = {
                                            email = it
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "ईमेल (Email)" else "Email Address *") },
                                        placeholder = { Text("your.email@example.com") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Email, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_email_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = phone,
                                        onValueChange = {
                                            phone = it
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "फोन नम्बर (Phone)" else "Phone Number *") },
                                        placeholder = { Text("98XXXXXXXX") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Phone, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_phone_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = {
                                            password = it
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "पासवर्ड (Password)" else "Password *") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                Icon(
                                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (passwordVisible) "Hide Password" else "Show Password"
                                                )
                                            }
                                        },
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_password_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    OutlinedTextField(
                                        value = confirmPassword,
                                        onValueChange = {
                                            confirmPassword = it
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "पासवर्ड पक्का गर्नुहोस् (Confirm)" else "Confirm Password *") },
                                        leadingIcon = {
                                            Icon(Icons.Default.LockReset, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_confirm_password_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                } else {
                                    Text(
                                        text = if (language == AppLanguage.NEPALI) {
                                            "ईमेल: ${email.trim()} • फोन: ${phone.trim()}"
                                        } else {
                                            "Verifying: ${email.trim()} • ${phone.trim()}"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))

                                    OutlinedTextField(
                                        value = otpCode,
                                        onValueChange = { input ->
                                            otpCode = input.filter { it.isDigit() }.take(6)
                                            errorMessage = null
                                        },
                                        label = { Text(if (language == AppLanguage.NEPALI) "६ अंकको OTP कोड" else "6-Digit Verification OTP *") },
                                        placeholder = { Text("123456") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Pin, contentDescription = null, tint = EmeraldPrimary)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("signup_otp_input"),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { resetOtpFlow() },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.textButtonColors(contentColor = RedBrand)
                                        ) {
                                            Text(if (language == AppLanguage.NEPALI) "विवरण सच्याउनुहोस्" else "Edit Details")
                                        }
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    errorMessage = null
                                                    val res = onSendOtp(email.trim(), OtpPurpose.REGISTER, fullName.trim())
                                                    isBusy = false
                                                    res.onSuccess { info ->
                                                        otpStatusMessage = if (language == AppLanguage.NEPALI) info.messageNp else info.messageEn
                                                        otpFallbackHint = info.notificationFallbackHint
                                                        resendCooldownSec = 30
                                                    }.onFailure { err ->
                                                        errorMessage = err.message ?: "Failed to resend OTP"
                                                    }
                                                }
                                            },
                                            enabled = resendCooldownSec == 0 && !isBusy,
                                            colors = ButtonDefaults.textButtonColors(contentColor = RedBrand),
                                            modifier = Modifier.testTag("signup_resend_otp_button")
                                        ) {
                                            Text(
                                                text = if (resendCooldownSec > 0) {
                                                    if (language == AppLanguage.NEPALI) "पुनः पठाउनुहोस् (${resendCooldownSec}s)" else "Resend (${resendCooldownSec}s)"
                                                } else {
                                                    if (language == AppLanguage.NEPALI) "OTP पुनः पठाउनुहोस्" else "Resend OTP"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = {
                                        if (!isSignupOtpStep) {
                                            if (password != confirmPassword) {
                                                errorMessage = if (language == AppLanguage.NEPALI) "पासवर्ड मेल खाएन। पुनः जाँच गर्नुहोस्।" else "Passwords do not match."
                                                return@Button
                                            }
                                            val validRes = onValidateRegistration(fullName, email, phone, password)
                                            if (validRes.isFailure) {
                                                errorMessage = validRes.exceptionOrNull()?.message ?: "Invalid details"
                                                return@Button
                                            }
                                            scope.launch {
                                                isBusy = true
                                                errorMessage = null
                                                val res = onSendOtp(email.trim(), OtpPurpose.REGISTER, fullName.trim())
                                                isBusy = false
                                                res.onSuccess { info ->
                                                    otpSentForEmail = info.email
                                                    otpStatusMessage = if (language == AppLanguage.NEPALI) info.messageNp else info.messageEn
                                                    otpFallbackHint = info.notificationFallbackHint
                                                    resendCooldownSec = 30
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "Failed to send OTP"
                                                }
                                            }
                                        } else {
                                            if (otpCode.length != 6) {
                                                errorMessage = if (language == AppLanguage.NEPALI) "कृपया ६ अंकको OTP कोड लेख्नुहोस्।" else "Please enter the 6-digit OTP code."
                                                return@Button
                                            }
                                            scope.launch {
                                                isBusy = true
                                                errorMessage = null
                                                val res = onVerifyOtpRegister(fullName.trim(), email.trim(), phone.trim(), password, otpCode)
                                                isBusy = false
                                                res.onSuccess { user ->
                                                    onAuthSuccess(user)
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "OTP verification failed"
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag(if (isSignupOtpStep) "signup_verify_otp_button" else "signup_send_otp_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RedBrand,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                    } else {
                                        Text(
                                            text = if (isSignupOtpStep) {
                                                if (language == AppLanguage.NEPALI) "OTP प्रमाणित गरी खाता बनाउनुहोस्" else "Verify OTP & Create Account"
                                            } else {
                                                if (language == AppLanguage.NEPALI) "OTP पठाउनुहोस् (Send OTP)" else "Send OTP & Continue"
                                            },
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Social Logins (Google Live via Credential Manager + Facebook/X Coming Soon)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (language == AppLanguage.NEPALI) "सामाजिक खाताबाट लगइन" else "Or Continue With",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        SocialLoginButton(
                            providerName = "Google",
                            icon = Icons.Default.Mail,
                            brandColor = Color(0xFFDB4437),
                            badgeText = if (isGoogleConfigured) "Active ✓" else "Setup Env",
                            onUnavailableClick = onGoogleSignIn
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SocialLoginButton(
                            providerName = "Facebook",
                            icon = Icons.Default.Share,
                            brandColor = Color(0xFF1877F2),
                            onUnavailableClick = onSocialUnavailable
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        SocialLoginButton(
                            providerName = "X (Twitter)",
                            icon = Icons.Default.Tag,
                            brandColor = Color(0xFF000000),
                            onUnavailableClick = onSocialUnavailable
                        )
                    }
                }
            }

            // Footer
            item {
                BAMStudioFooter(language = language)
            }
        }
    }
}
