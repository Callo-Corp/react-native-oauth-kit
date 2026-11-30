package com.callocorp.oauthkit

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
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.SecureRandom

class OAuthKitModule(
  reactContext: ReactApplicationContext,
  private val credentialManager: CredentialManager = CredentialManager.create(reactContext)
) : NativeOAuthKitSpec(reactContext) {

  @Volatile
  private var googleSignInCancellation: CancellationSignal? = null

  override fun getName() = NAME

  override fun signInWithGoogle(options: ReadableMap, promise: Promise) {
    val webClientId = options.getString("webClientId")?.trim().orEmpty()

    if (webClientId.isEmpty()) {
      promise.reject(ERROR_INVALID_ARGUMENT, "webClientId is required")

      return
    }

    val activity = reactApplicationContext.currentActivity

    if (activity == null) {
      promise.reject(ERROR_NO_UI, "Google sign in needs a foreground Activity")

      return
    }

    if (googleSignInCancellation != null) {
      promise.reject(ERROR_IN_PROGRESS, "Google sign in is already in progress")

      return
    }

    val nonce = options.getString("nonce") ?: createNonce()

    val request = GetCredentialRequest.Builder()
      .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).setNonce(nonce).build())
      .build()

    val cancellation = CancellationSignal()
    googleSignInCancellation = cancellation

    credentialManager.getCredentialAsync(
      activity,
      request,
      cancellation,
      ContextCompat.getMainExecutor(reactApplicationContext),
      object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
        override fun onResult(result: GetCredentialResponse) {
          googleSignInCancellation = null

          val credential = result.credential

          if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
          ) {
            promise.reject(ERROR_SIGN_IN_FAILED, "Google returned an unexpected credential type")

            return
          }

          try {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)

            promise.resolve(writeGoogleSignInResult(googleCredential, nonce, Arguments.createMap()))
          } catch (error: GoogleIdTokenParsingException) {
            promise.reject(ERROR_SIGN_IN_FAILED, "Google returned an invalid ID token", error)
          }
        }

        override fun onError(error: GetCredentialException) {
          googleSignInCancellation = null

          when (error) {
            is GetCredentialCancellationException -> {
              promise.reject(ERROR_CANCELLED, "Google sign in was cancelled", error)
            }

            is NoCredentialException -> {
              promise.reject(ERROR_NO_CREDENTIAL, "No Google account is available on this device", error)
            }

            else -> {
              promise.reject(ERROR_SIGN_IN_FAILED, error.message ?: "Google sign in failed", error)
            }
          }
        }
      }
    )
  }

  override fun signOutFromGoogle(promise: Promise) {
    credentialManager.clearCredentialStateAsync(
      ClearCredentialStateRequest(),
      null,
      ContextCompat.getMainExecutor(reactApplicationContext),
      object : CredentialManagerCallback<Void?, ClearCredentialException> {
        override fun onResult(result: Void?) {
          promise.resolve(null)
        }

        override fun onError(error: ClearCredentialException) {
          promise.reject(ERROR_SIGN_OUT_FAILED, error.message ?: "Google sign out failed", error)
        }
      }
    )
  }

  override fun invalidate() {
    googleSignInCancellation?.cancel()
    googleSignInCancellation = null

    super.invalidate()
  }

  companion object {
    const val NAME = NativeOAuthKitSpec.NAME

    const val ERROR_INVALID_ARGUMENT = "E_INVALID_ARGUMENT"
    const val ERROR_IN_PROGRESS = "E_IN_PROGRESS"
    const val ERROR_CANCELLED = "E_CANCELLED"
    const val ERROR_NO_CREDENTIAL = "E_NO_CREDENTIAL"
    const val ERROR_NO_UI = "E_NO_UI"
    const val ERROR_SIGN_IN_FAILED = "E_SIGN_IN_FAILED"
    const val ERROR_SIGN_OUT_FAILED = "E_SIGN_OUT_FAILED"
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
