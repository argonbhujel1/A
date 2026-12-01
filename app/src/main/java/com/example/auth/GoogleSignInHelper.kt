package com.example.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

data class GoogleSignInAccountResult(
    val email: String,
    val displayName: String,
    val profilePictureUrl: String,
    val idToken: String
)

object GoogleSignInHelper {

    suspend fun signInWithGoogle(
        activityContext: Context,
        webClientId: String
    ): Result<GoogleSignInAccountResult> {
        val cleanClientId = webClientId.trim()
        if (cleanClientId.isBlank()) {
            return Result.failure(IllegalStateException("GOOGLE_WEB_CLIENT_ID is not configured."))
        }

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(cleanClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = result.credential

            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(
                    GoogleSignInAccountResult(
                        email = googleIdTokenCredential.id,
                        displayName = googleIdTokenCredential.displayName ?: googleIdTokenCredential.id.substringBefore("@"),
                        profilePictureUrl = googleIdTokenCredential.profilePictureUri?.toString() ?: "",
                        idToken = googleIdTokenCredential.idToken
                    )
                )
            } else {
                Result.failure(IllegalStateException("Unexpected credential type received."))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(Exception("Google sign-in cancelled"))
        } catch (e: NoCredentialException) {
            Result.failure(Exception("No Google account available on device. Please add a Google account or verify your Google Client ID."))
        } catch (e: GoogleIdTokenParsingException) {
            Result.failure(Exception("Failed to parse Google ID token: ${e.message}"))
        } catch (e: GetCredentialException) {
            Result.failure(Exception("Google sign-in failed: ${e.message}"))
        } catch (e: Exception) {
            Result.failure(Exception("Google sign-in error: ${e.message}"))
        }
    }
}
