package com.callocorp.oauthkit.apple

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.core.net.toUri
import com.callocorp.oauthkit.OAuthKitError
import com.callocorp.oauthkit.createRandomString
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReadableMap
import java.security.MessageDigest
import org.json.JSONException
import org.json.JSONObject

class AppleAuth(
  private val context: Context,
  private val isAuthTabSupported: () -> Boolean = {
    val provider = CustomTabsClient.getPackageName(context, null)

    provider != null && CustomTabsClient.isAuthTabSupported(context, provider)
  }
) {

  @Volatile
  private var signInLauncher: ActivityResultLauncher<Intent>? = null

  fun signIn(activity: Activity?, options: ReadableMap, promise: Promise) {
    val android = options.getMap("android")
    val serviceId = android?.getString("serviceId")?.trim().orEmpty()
    val redirectUri = android?.getString("redirectUri")?.trim().orEmpty()
    val callbackScheme = android?.getString("callbackScheme")?.trim().orEmpty()

    if (serviceId.isEmpty() || redirectUri.isEmpty() || callbackScheme.isEmpty()) {
      promise.reject(
        OAuthKitError.INVALID_ARGUMENT,
        "android.serviceId, android.redirectUri and android.callbackScheme are required on Android"
      )

      return
    }

    if (activity !is ComponentActivity) {
      promise.reject(OAuthKitError.NO_UI, "Apple sign in needs a foreground Activity")

      return
    }

    if (signInLauncher != null) {
      promise.reject(OAuthKitError.IN_PROGRESS, "Apple sign in is already in progress")

      return
    }

    if (!isAuthTabSupported()) {
      promise.reject(OAuthKitError.UNSUPPORTED, "Apple sign in on Android needs a browser that supports Auth Tab")

      return
    }

    val nonce = options.getString("nonce") ?: createRandomString()
    val state = createRandomString()
    val codeVerifier = createRandomString()

    val authorizeUri = createAuthorizeUri(serviceId, redirectUri, state, nonce, codeVerifier)

    val launcher = activity.activityResultRegistry.register(
      LAUNCHER_KEY,
      AuthTabIntent.AuthenticateUserResultContract()
    ) { result ->
      signInLauncher?.unregister()
      signInLauncher = null

      handleAuthResult(result, state, nonce, codeVerifier, promise)
    }

    signInLauncher = launcher

    try {
      AuthTabIntent.Builder().build().launch(launcher, authorizeUri, callbackScheme)
    } catch (error: Exception) {
      launcher.unregister()
      signInLauncher = null

      promise.reject(OAuthKitError.SIGN_IN_FAILED, error.message ?: "Apple sign in failed", error)
    }
  }

  fun cancel() {
    signInLauncher?.unregister()
    signInLauncher = null
  }
}

private const val AUTHORIZE_URL = "https://appleid.apple.com/auth/authorize"
private const val LAUNCHER_KEY = "com.callocorp.oauthkit.apple.signIn"

internal fun createAuthorizeUri(
  serviceId: String,
  redirectUri: String,
  state: String,
  nonce: String,
  codeVerifier: String
): Uri = AUTHORIZE_URL.toUri().buildUpon()
  .appendQueryParameter("client_id", serviceId)
  .appendQueryParameter("redirect_uri", redirectUri)
  .appendQueryParameter("response_type", "code id_token")
  .appendQueryParameter("response_mode", "form_post")
  .appendQueryParameter("scope", "name email")
  .appendQueryParameter("state", state)
  .appendQueryParameter("nonce", nonce)
  .appendQueryParameter("code_challenge", createCodeChallenge(codeVerifier))
  .appendQueryParameter("code_challenge_method", "S256")
  .build()

internal fun handleAuthResult(
  result: AuthTabIntent.AuthResult,
  state: String,
  nonce: String,
  codeVerifier: String,
  promise: Promise
) {
  val uri = result.resultUri

  if (result.resultCode != AuthTabIntent.RESULT_OK || uri == null) {
    promise.reject(OAuthKitError.CANCELLED, "Apple sign in was cancelled")

    return
  }

  val error = uri.getQueryParameter("error")

  if (error == "user_cancelled_authorize") {
    promise.reject(OAuthKitError.CANCELLED, "Apple sign in was cancelled")

    return
  }

  if (error != null) {
    promise.reject(OAuthKitError.SIGN_IN_FAILED, "Apple returned $error")

    return
  }

  if (uri.getQueryParameter("state") != state) {
    promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Apple returned a different state")

    return
  }

  val idToken = uri.getQueryParameter("id_token")
  val authorizationCode = uri.getQueryParameter("code")

  if (idToken == null || authorizationCode == null) {
    promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Apple returned no ID token or authorization code")

    return
  }

  try {
    val claims = decodeJwtPayload(idToken)

    if (claims.optString("nonce") != nonce) {
      promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Apple returned an ID token with a different nonce")

      return
    }

    val name = uri.getQueryParameter("user")?.let { user ->
      JSONObject(user).optJSONObject("name")
    }

    val result = Arguments.createMap()

    result.putString("idToken", idToken)
    result.putString("authorizationCode", authorizationCode)
    result.putString("nonce", nonce)
    result.putString("user", claims.getString("sub"))
    result.putString("email", claims.optStringOrNull("email"))
    result.putString("givenName", name?.optStringOrNull("firstName"))
    result.putString("familyName", name?.optStringOrNull("lastName"))
    result.putString("codeVerifier", codeVerifier)

    promise.resolve(result)
  } catch (error: JSONException) {
    promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Apple returned an invalid ID token", error)
  } catch (error: IllegalArgumentException) {
    promise.reject(OAuthKitError.INVALID_CREDENTIAL, "Apple returned an invalid ID token", error)
  }
}

internal fun decodeJwtPayload(jwt: String): JSONObject {
  val payload = jwt.split(".").getOrNull(1) ?: throw IllegalArgumentException("The ID token is not a JWT")

  val json = Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

  return JSONObject(String(json, Charsets.UTF_8))
}

private fun JSONObject.optStringOrNull(name: String): String? = if (has(name) && !isNull(name)) {
  getString(name)
} else {
  null
}

internal fun createCodeChallenge(codeVerifier: String): String {
  val digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))

  return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
