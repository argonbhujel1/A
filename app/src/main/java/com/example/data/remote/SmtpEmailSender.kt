package com.example.data.remote

import com.example.model.Order
import com.example.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

object SmtpEmailSender {

    fun effectiveUsername(config: ServerConfig): String {
        return config.smtpUsername.trim().ifBlank { config.smtpFromEmail.trim() }
    }

    fun effectiveFromEmail(config: ServerConfig): String {
        return config.smtpFromEmail.trim().ifBlank { effectiveUsername(config) }
    }

    fun normalizePassword(host: String, rawPassword: String): String {
        val cleanHost = host.trim().lowercase()
        return if (cleanHost.contains("gmail") || cleanHost.contains("googlemail")) {
            // Google displays 16-char App Passwords with spaces ("xxxx xxxx xxxx xxxx")
            rawPassword.replace("\\s+".toRegex(), "")
        } else {
            rawPassword.trim()
        }
    }

    fun isSmtpConfigured(config: ServerConfig): Boolean {
        return config.smtpHost.trim().isNotBlank() &&
                effectiveUsername(config).isNotBlank() &&
                config.smtpPassword.isNotBlank()
    }

    suspend fun sendOtpEmail(
        config: ServerConfig,
        recipientEmail: String,
        recipientName: String,
        otpCode: String,
        purposeLabel: String
    ): Result<Unit> {
        val safeName = recipientName.ifBlank { "Customer" }
        val subject = "Megha Hotel Verification Code: $otpCode"
        val htmlBody = """
            <div style="font-family: Arial, sans-serif; max-width: 480px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden;">
              <div style="background: #1B4332; color: #FFFFFF; padding: 20px; text-align: center;">
                <h2 style="margin: 0; color: #D4AF37;">Megha Hotel • Urlabari</h2>
                <p style="margin: 4px 0 0; font-size: 13px; color: #E2E8F0;">$purposeLabel</p>
              </div>
              <div style="padding: 24px; background: #FFFFFF; color: #1E293B;">
                <p>Namaste <strong>$safeName</strong>,</p>
                <p>Your 6-digit verification OTP code is:</p>
                <div style="margin: 20px 0; padding: 14px; background: #F1F8F5; border: 2px dashed #1B4332; border-radius: 8px; text-align: center;">
                  <span style="font-size: 28px; font-weight: bold; letter-spacing: 6px; color: #1B4332;">$otpCode</span>
                </div>
                <p style="font-size: 13px; color: #64748B;">This code expires in <strong>5 minutes</strong>. Do not share this code with anyone.</p>
              </div>
            </div>
        """.trimIndent()

        return sendHtmlEmail(
            config = config,
            recipientEmail = recipientEmail,
            subject = subject,
            htmlBody = htmlBody
        )
    }

    suspend fun verifyAndSendConfirmationEmail(
        config: ServerConfig,
        recipientEmail: String
    ): Result<Unit> {
        val target = recipientEmail.trim().ifBlank { effectiveFromEmail(config) }
        if (!target.contains("@")) {
            return Result.failure(IllegalArgumentException("Valid recipient or sender email is required"))
        }
        val subject = "Megha Hotel SMTP Configuration Verified"
        val htmlBody = """
            <div style="font-family: Arial, sans-serif; max-width: 500px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden;">
              <div style="background: #1B4332; color: #FFFFFF; padding: 20px; text-align: center;">
                <h2 style="margin: 0; color: #D4AF37;">Megha Hotel • Urlabari</h2>
                <p style="margin: 4px 0 0; font-size: 13px; color: #E2E8F0;">SMTP Connection Active</p>
              </div>
              <div style="padding: 24px; background: #FFFFFF; color: #1E293B;">
                <p>Namaste Admin,</p>
                <p>Your SMTP mail configuration is active and verified.</p>
                <p style="font-size: 13px; color: #475569;">OTP codes, new order alerts, and customer order status updates will now be delivered via <strong>${config.smtpHost.trim()}:${if (config.smtpPort > 0) config.smtpPort else 587}</strong>.</p>
              </div>
            </div>
        """.trimIndent()

        return sendHtmlEmail(
            config = config,
            recipientEmail = target,
            subject = subject,
            htmlBody = htmlBody
        )
    }

    suspend fun sendOrderNotificationEmail(
        config: ServerConfig,
        recipientEmail: String,
        order: Order,
        headline: String,
        bodyLine: String
    ): Result<Unit> {
        if (!recipientEmail.contains("@")) {
            return Result.failure(IllegalArgumentException("Invalid recipient email"))
        }
        val itemsHtml = order.items.joinToString("") { item ->
            "<li>${item.nameEn} × ${item.quantity} — Rs. ${(item.unitPriceNpr * item.quantity).toInt()}</li>"
        }
        val subject = "Megha Hotel #${order.orderNumber} • $headline"
        val htmlBody = """
            <div style="font-family: Arial, sans-serif; max-width: 520px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden;">
              <div style="background: #1B4332; color: #FFFFFF; padding: 20px; text-align: center;">
                <h2 style="margin: 0; color: #D4AF37;">Megha Hotel • Urlabari</h2>
                <p style="margin: 4px 0 0; font-size: 13px; color: #E2E8F0;">Order #${order.orderNumber}</p>
              </div>
              <div style="padding: 24px; background: #FFFFFF; color: #1E293B;">
                <h3 style="margin-top: 0; color: #1B4332;">$headline</h3>
                <p>$bodyLine</p>
                <p><strong>Customer:</strong> ${order.customerName} (${order.customerPhone})<br/>
                <strong>Address:</strong> ${order.deliveryAddress}, ${order.locality}<br/>
                <strong>Status:</strong> ${order.orderStatus.titleEn}<br/>
                <strong>Total Payable:</strong> Rs. ${order.totalPayableNpr.toInt()} (${order.paymentMethod.name})</p>
                <ul style="padding-left: 18px; color: #334155;">$itemsHtml</ul>
              </div>
            </div>
        """.trimIndent()

        return sendHtmlEmail(
            config = config,
            recipientEmail = recipientEmail,
            subject = subject,
            htmlBody = htmlBody
        )
    }

    suspend fun sendHtmlEmail(
        config: ServerConfig,
        recipientEmail: String,
        subject: String,
        htmlBody: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isSmtpConfigured(config)) {
            return@withContext Result.failure(
                IllegalStateException("SMTP Host, Username, and Password are required")
            )
        }

        val host = config.smtpHost.trim()
        val port = if (config.smtpPort > 0) config.smtpPort else 587
        val username = effectiveUsername(config)
        val password = normalizePassword(host, config.smtpPassword)
        val fromEmail = effectiveFromEmail(config)
        val fromName = config.smtpFromName.trim().ifBlank { "Megha Hotel Urlabari" }
        val toEmail = recipientEmail.trim()

        if (!toEmail.contains("@")) {
            return@withContext Result.failure(IllegalArgumentException("Invalid recipient email: $toEmail"))
        }

        var rawSocket: Socket? = null
        var activeSocket: Socket? = null

        try {
            val useImplicitSsl = port == 465
            activeSocket = if (useImplicitSsl) {
                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                (sslFactory.createSocket() as SSLSocket).apply {
                    connect(InetSocketAddress(host, port), 15_000)
                    soTimeout = 20_000
                    startHandshake()
                }
            } else {
                Socket().apply {
                    connect(InetSocketAddress(host, port), 15_000)
                    soTimeout = 20_000
                }
            }
            rawSocket = activeSocket

            var reader = BufferedReader(InputStreamReader(activeSocket.getInputStream(), StandardCharsets.UTF_8))
            var writer = BufferedWriter(OutputStreamWriter(activeSocket.getOutputStream(), StandardCharsets.UTF_8))

            // 1. Server greeting (220)
            val greeting = readSmtpResponse(reader)
            if (!greeting.startsWith("220")) {
                val detail = greeting.ifBlank { "Empty greeting (connection closed)" }
                return@withContext Result.failure(Exception("SMTP greeting failed: $detail"))
            }

            // 2. EHLO
            sendCommand(writer, "EHLO meghahotel.com")
            var ehloResp = readSmtpResponse(reader)
            if (!ehloResp.startsWith("250")) {
                sendCommand(writer, "HELO meghahotel.com")
                ehloResp = readSmtpResponse(reader)
                if (!ehloResp.startsWith("250")) {
                    return@withContext Result.failure(Exception("SMTP EHLO/HELO failed: $ehloResp"))
                }
            }

            // 3. Upgrade via STARTTLS if not already implicit SSL
            val shouldStartTls = !useImplicitSsl && (
                config.smtpUseTls ||
                    (ehloResp.contains("STARTTLS", ignoreCase = true) &&
                        host.contains("gmail", ignoreCase = true))
                )
            if (shouldStartTls) {
                sendCommand(writer, "STARTTLS")
                val tlsResp = readSmtpResponse(reader)
                if (!tlsResp.startsWith("220")) {
                    return@withContext Result.failure(Exception("SMTP STARTTLS rejected: $tlsResp"))
                }
                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSocket = (sslFactory.createSocket(activeSocket, host, port, true) as SSLSocket).apply {
                    soTimeout = 20_000
                    startHandshake()
                }
                activeSocket = sslSocket
                reader = BufferedReader(InputStreamReader(sslSocket.getInputStream(), StandardCharsets.UTF_8))
                writer = BufferedWriter(OutputStreamWriter(sslSocket.getOutputStream(), StandardCharsets.UTF_8))

                sendCommand(writer, "EHLO meghahotel.com")
                ehloResp = readSmtpResponse(reader)
                if (!ehloResp.startsWith("250")) {
                    return@withContext Result.failure(Exception("SMTP post-TLS EHLO failed: $ehloResp"))
                }
            }

            // 4. Authenticate (try AUTH LOGIN, fallback to AUTH PLAIN if needed)
            val authError = authenticate(reader, writer, ehloResp, host, username, password)
            if (authError != null) {
                return@withContext Result.failure(Exception(authError))
            }

            // 5. MAIL FROM & RCPT TO
            val envelopeSender = if (host.contains("gmail", ignoreCase = true) && username.contains("@")) {
                username
            } else {
                fromEmail
            }
            sendCommand(writer, "MAIL FROM:<$envelopeSender>")
            val mailFromResp = readSmtpResponse(reader)
            if (!mailFromResp.startsWith("250")) {
                return@withContext Result.failure(Exception("MAIL FROM rejected: $mailFromResp"))
            }

            sendCommand(writer, "RCPT TO:<$toEmail>")
            val rcptResp = readSmtpResponse(reader)
            if (!rcptResp.startsWith("250") && !rcptResp.startsWith("251")) {
                return@withContext Result.failure(Exception("RCPT TO rejected: $rcptResp"))
            }

            // 6. DATA with RFC 5322 headers & Base64 UTF-8 body
            sendCommand(writer, "DATA")
            val dataPrompt = readSmtpResponse(reader)
            if (!dataPrompt.startsWith("354")) {
                return@withContext Result.failure(Exception("DATA rejected: $dataPrompt"))
            }

            val rfcDate = formatRfc2822Date()
            val messageId = "<${UUID.randomUUID()}@meghahotel.com>"
            val safeFromName = fromName.replace("\"", "").replace("\r", "").replace("\n", "")
            val encodedBody = wrapBase64Lines(encodeBase64(htmlBody.toByteArray(StandardCharsets.UTF_8)))

            val mimeMessage = buildString {
                append("Date: $rfcDate\r\n")
                append("Message-ID: $messageId\r\n")
                append("From: \"$safeFromName\" <$fromEmail>\r\n")
                append("To: <$toEmail>\r\n")
                append("Subject: ${encodeMimeSubject(subject)}\r\n")
                append("MIME-Version: 1.0\r\n")
                append("Content-Type: text/html; charset=UTF-8\r\n")
                append("Content-Transfer-Encoding: base64\r\n")
                append("\r\n")
                append(encodedBody)
                append("\r\n.\r\n")
            }

            writer.write(mimeMessage)
            writer.flush()

            val dataEndResp = readSmtpResponse(reader)
            if (!dataEndResp.startsWith("250")) {
                return@withContext Result.failure(Exception("SMTP send rejected: $dataEndResp"))
            }

            runCatching {
                sendCommand(writer, "QUIT")
                readSmtpResponse(reader)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(Exception("SMTP error: ${e.message ?: e.javaClass.simpleName}"))
        } finally {
            runCatching { activeSocket?.close() }
            if (rawSocket != null && rawSocket !== activeSocket) {
                runCatching { rawSocket.close() }
            }
        }
    }

    private fun authenticate(
        reader: BufferedReader,
        writer: BufferedWriter,
        ehloCaps: String,
        host: String,
        username: String,
        password: String
    ): String? {
        val capsUpper = ehloCaps.uppercase(Locale.US)
        val prefersPlainOnly = capsUpper.contains("PLAIN") && !capsUpper.contains("LOGIN")

        if (!prefersPlainOnly) {
            sendCommand(writer, "AUTH LOGIN")
            val authPrompt1 = readSmtpResponse(reader)
            if (authPrompt1.startsWith("334")) {
                sendCommand(writer, encodeBase64(username.toByteArray(StandardCharsets.UTF_8)))
                val authPrompt2 = readSmtpResponse(reader)
                if (!authPrompt2.startsWith("334")) {
                    return "SMTP username rejected: $authPrompt2"
                }

                sendCommand(writer, encodeBase64(password.toByteArray(StandardCharsets.UTF_8)))
                val authResult = readSmtpResponse(reader)
                if (authResult.startsWith("235")) {
                    return null
                }
                return formatAuthFailure(host, authResult)
            }
            // If AUTH LOGIN unsupported (e.g. 502/504), fall through to AUTH PLAIN
            if (!authPrompt1.startsWith("502") && !authPrompt1.startsWith("504") && !authPrompt1.startsWith("500")) {
                return formatAuthFailure(host, authPrompt1)
            }
        }

        val plainPayload = "\u0000$username\u0000$password"
        sendCommand(writer, "AUTH PLAIN ${encodeBase64(plainPayload.toByteArray(StandardCharsets.UTF_8))}")
        val plainResult = readSmtpResponse(reader)
        return if (plainResult.startsWith("235")) null else formatAuthFailure(host, plainResult)
    }

    private fun formatAuthFailure(host: String, serverResp: String): String {
        val clean = serverResp.ifBlank { "No response" }
        val isGmail = host.contains("gmail", ignoreCase = true) || host.contains("googlemail", ignoreCase = true)
        return if (isGmail && clean.startsWith("535")) {
            "SMTP auth failed ($clean). Use your Gmail address and a 16-digit Google App Password."
        } else {
            "SMTP authentication failed: $clean"
        }
    }

    private fun sendCommand(writer: BufferedWriter, cmd: String) {
        writer.write(cmd)
        writer.write("\r\n")
        writer.flush()
    }

    private fun readSmtpResponse(reader: BufferedReader): String {
        val sb = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: break
            sb.append(line)
            if (line.length < 4 || line[3] == ' ') {
                break
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    private fun formatRfc2822Date(): String {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("Asia/Kathmandu")
        return fmt.format(Date())
    }

    private fun encodeMimeSubject(subject: String): String {
        val clean = subject.replace("\r", "").replace("\n", "")
        val isAscii = clean.all { it.code in 32..126 }
        return if (isAscii) {
            clean
        } else {
            "=?UTF-8?B?${encodeBase64(clean.toByteArray(StandardCharsets.UTF_8))}?="
        }
    }

    private fun wrapBase64Lines(encoded: String): String {
        if (encoded.length <= 76) return encoded
        val sb = StringBuilder(encoded.length + encoded.length / 38)
        var i = 0
        while (i < encoded.length) {
            if (i > 0) sb.append("\r\n")
            val end = minOf(i + 76, encoded.length)
            sb.append(encoded, i, end)
            i = end
        }
        return sb.toString()
    }

    internal fun encodeBase64(input: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val out = StringBuilder(((input.size + 2) / 3) * 4)
        var i = 0
        while (i < input.size) {
            val b0 = input[i].toInt() and 0xFF
            val b1 = if (i + 1 < input.size) input[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < input.size) input[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            out.append(alphabet[(triple ushr 18) and 0x3F])
            out.append(alphabet[(triple ushr 12) and 0x3F])
            out.append(if (i + 1 < input.size) alphabet[(triple ushr 6) and 0x3F] else '=')
            out.append(if (i + 2 < input.size) alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}
