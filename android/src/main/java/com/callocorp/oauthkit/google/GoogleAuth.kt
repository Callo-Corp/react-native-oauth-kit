package com.callocorp.oauthkit.google

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.callocorp.oauthkit.OAuthKitError
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.SecureRandom

class GoogleAuth(
  private val context: Context,
  private val credentialManager: CredentialManager = CredentialManager.create(context)
) {

  @Volatile
  private var signInCancellation: CancellationSignal? = null

  fun signIn(activity: Activity?, options: ReadableMap, promise: Promise) {
    val webClientId = options.getString("webClientId")?.trim().orEmpty()

    if (webClientId.isEmpty()) {
      promise.reject(OAuthKitError.INVALID_ARGUMENT, "webClientId is required")

      return
    }

    if (activity == null) {
      promise.reject(OAuthKitError.NO_UI, "Google sign in needs a foreground Activity")

      return
    }

    if (signInCancellation != null) {
      promise.reject(OAuthKitError.IN_PROGRESS, "Google sign in is already in progress")

      return
    }

    val nonce = options.getString("nonce") ?: createNonce()

    val request = GetCredentialRequest.Builder()
      .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).setNonce(nonce).build())
      .build()

    val cancellation = CancellationSignal()
    signInCancellation = cancellation

    val callback = object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
      override fun onResult(result: GetCredentialResponse) {
        signInCancellation = null

        val credential = result.credential

        if (credential !is CustomCredential ||
          credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
          promise.reject(OAuthKitError.UNEXPECTED_CREDENTIAL, "Google returned an unexpected credential type")

          return
        }

        try {
          val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)

          promise.resolve(writeGoogleSignInResult(googleCredential, nonce, Arguments.createMap()))
        } catch (error: GoogleIdTokenParsingException) {
          promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Google returned an invalid ID token", error)
        }
      }

      override fun onError(error: GetCredentialException) {
        signInCancellation = null

        when (error) {
          is GetCredentialCancellationException -> {
            promise.reject(OAuthKitError.CANCELLED, "Google sign in was cancelled", error)
          }

          is NoCredentialException -> {
            promise.reject(OAuthKitError.NO_CREDENTIAL, "No Google account is available on this device", error)
          }

          else -> {
            promise.reject(OAuthKitError.SIGN_IN_FAILED, error.message ?: "Google sign in failed", error)
          }
        }
      }
    }

    try {
      credentialManager.getCredentialAsync(
        activity,
        request,
        cancellation,
        ContextCompat.getMainExecutor(context),
        callback
      )
    } catch (error: Exception) {
      signInCancellation = null

      promise.reject(OAuthKitError.SIGN_IN_FAILED, error.message ?: "Google sign in failed", error)
    }
  }

  fun signOut(promise: Promise) {
    credentialManager.clearCredentialStateAsync(
      ClearCredentialStateRequest(),
      null,
      ContextCompat.getMainExecutor(context),
      object : CredentialManagerCallback<Void?, ClearCredentialException> {
        override fun onResult(result: Void?) {
          promise.resolve(null)
        }

        override fun onError(error: ClearCredentialException) {
          promise.reject(OAuthKitError.SIGN_OUT_FAILED, error.message ?: "Google sign out failed", error)
        }
      }
    )
  }

  fun cancel() {
    signInCancellation?.cancel()
    signInCancellation = null
  }
}

private const val NONCE_BYTE_COUNT = 32

internal fun createNonce(): String {
  val bytes = ByteArray(NONCE_BYTE_COUNT)

  SecureRandom().nextBytes(bytes)

  return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}

internal fun writeGoogleSignInResult(
  credential: GoogleIdTokenCredential,
  nonce: String,
  map: WritableMap
): WritableMap {
  map.putString("idToken", credential.idToken)
  map.putString("nonce", nonce)
  map.putString("email", credential.id)
  map.putString("name", credential.displayName)
  map.putString("givenName", credential.givenName)
  map.putString("familyName", credential.familyName)
  map.putString("photoUrl", credential.profilePictureUri?.toString())

  return map
}
