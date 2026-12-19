package com.senabar.pos.data.sync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed class GoogleAuthResult {
  data class Authorized(val accessToken: String) : GoogleAuthResult()
  data class NeedsConsent(val pendingIntent: PendingIntent) : GoogleAuthResult()
  data class Error(val message: String) : GoogleAuthResult()
}

/**
 * Handles Google Account OAuth 2.0 authorization directly on Android using Google Play Services
 * Identity AuthorizationClient with least-privilege Drive/Sheets scopes (zero Firebase).
 */
class GoogleAuthManager(private val context: Context) {

  companion object {
    const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    const val SCOPE_SHEETS = "https://www.googleapis.com/auth/spreadsheets"
    const val SCOPE_EMAIL = "https://www.googleapis.com/auth/userinfo.email"
  }

  private val requiredScopes = listOf(
    Scope(SCOPE_DRIVE_FILE),
    Scope(SCOPE_SHEETS),
    Scope(SCOPE_EMAIL)
  )

  suspend fun requestAuthorization(): GoogleAuthResult {
    return try {
      val request = AuthorizationRequest.builder()
        .setRequestedScopes(requiredScopes)
        .build()

      val result = Identity.getAuthorizationClient(context)
        .authorize(request)
        .await()

      when {
        result.hasResolution() && result.pendingIntent != null -> {
          GoogleAuthResult.NeedsConsent(result.pendingIntent!!)
        }
        !result.accessToken.isNullOrBlank() -> {
          GoogleAuthResult.Authorized(result.accessToken!!)
        }
        else -> {
          GoogleAuthResult.Error(
            "Google did not return an access token. Ensure Google OAuth Android Client ID is configured (see docs/GOOGLE_SHEETS_SETUP.md)."
          )
        }
      }
    } catch (e: Exception) {
      GoogleAuthResult.Error(
        "Google Account authorization failed: ${e.localizedMessage ?: "Check Google Play Services & OAuth SHA-1 setup"}"
      )
    }
  }

  fun parseAuthorizationResult(data: Intent?): GoogleAuthResult {
    return try {
      val result = Identity.getAuthorizationClient(context)
        .getAuthorizationResultFromIntent(data)
      val token = result.accessToken
      if (!token.isNullOrBlank()) {
        GoogleAuthResult.Authorized(token)
      } else {
        GoogleAuthResult.Error("Authorization cancelled or no access token returned.")
      }
    } catch (e: Exception) {
      GoogleAuthResult.Error("Could not complete Google authorization: ${e.localizedMessage ?: "Unknown error"}")
    }
  }
}
