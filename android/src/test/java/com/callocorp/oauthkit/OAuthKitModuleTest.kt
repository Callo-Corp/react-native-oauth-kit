package com.callocorp.oauthkit

import android.app.Activity
import android.os.Bundle
import android.os.CancellationSignal
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.ClearCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.facebook.react.bridge.BridgeReactContext
import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.ReactApplicationContext
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OAuthKitModuleTest {

  private lateinit var reactContext: ReactApplicationContext
  private lateinit var module: OAuthKitModule

  private var credentialRequestCount = 0
  private lateinit var credentialRequest: GetCredentialRequest
  private lateinit var credentialCancellation: CancellationSignal
  private lateinit var credentialCallback: CredentialManagerCallback<GetCredentialResponse, GetCredentialException>
  private lateinit var clearCallback: CredentialManagerCallback<Void?, ClearCredentialException>

  @Before
  fun setUp() {
    reactContext = BridgeReactContext(RuntimeEnvironment.getApplication())
    reactContext.onHostResume(Robolectric.buildActivity(Activity::class.java).setup().get())

    val credentialManager = mock(CredentialManager::class.java) { invocation ->
      if (invocation.method.name == "getCredentialAsync" && invocation.arguments[1] is GetCredentialRequest) {
        credentialRequestCount += 1
        credentialRequest = invocation.getArgument(1)
        credentialCancellation = invocation.getArgument(2)
        credentialCallback = invocation.getArgument(4)
      }

      if (invocation.method.name == "clearCredentialStateAsync") {
        clearCallback = invocation.getArgument(3)
      }

      null
    }

    module = OAuthKitModule(reactContext, credentialManager)
  }

  private fun createOptions(webClientId: String = WEB_CLIENT_ID, nonce: String? = null) =
    JavaOnlyMap.of("webClientId", webClientId, "iosClientId", null, "nonce", nonce)

  @Test
  fun `requests Sign in with Google with the web client id and the given nonce`() {
    module.signInWithGoogle(createOptions(webClientId = "  $WEB_CLIENT_ID  ", nonce = "server-nonce"), TestPromise())

    val option = credentialRequest.credentialOptions.single() as GetSignInWithGoogleOption

    assertEquals(WEB_CLIENT_ID, option.serverClientId)
    assertEquals("server-nonce", option.nonce)
  }

  @Test
  fun `generates a nonce when none is given`() {
    module.signInWithGoogle(createOptions(), TestPromise())

    val option = credentialRequest.credentialOptions.single() as GetSignInWithGoogleOption

    assertTrue(option.nonce!!.matches(NONCE_PATTERN))
  }

  @Test
  fun `generates unique url safe nonces`() {
    val firstNonce = createNonce()
    val secondNonce = createNonce()

    assertTrue(firstNonce.matches(NONCE_PATTERN))
    assertNotEquals(firstNonce, secondNonce)
  }

  @Test
  fun `writes the Google credential and the nonce into the result`() {
    val credential = GoogleIdTokenCredential.Builder()
      .setId("ada@example.com")
      .setIdToken(ID_TOKEN)
      .setDisplayName("Ada Lovelace")
      .setGivenName("Ada")
      .setFamilyName("Lovelace")
      .build()

    val result = writeGoogleSignInResult(credential, "nonce", JavaOnlyMap())

    assertEquals(ID_TOKEN, result.getString("idToken"))
    assertEquals("nonce", result.getString("nonce"))
    assertEquals("ada@example.com", result.getString("email"))
    assertEquals("Ada Lovelace", result.getString("name"))
    assertEquals("Ada", result.getString("givenName"))
    assertEquals("Lovelace", result.getString("familyName"))
    assertNull(result.getString("photoUrl"))
  }

  @Test
  fun `rejects an empty web client id without calling Credential Manager`() {
    val promise = TestPromise()

    module.signInWithGoogle(createOptions(webClientId = "  "), promise)

    assertEquals("E_INVALID_ARGUMENT", promise.rejectionCode)
    assertEquals(0, credentialRequestCount)
  }

  @Test
  fun `rejects when there is no foreground activity`() {
    val promise = TestPromise()
    reactContext.onHostDestroy()

    module.signInWithGoogle(createOptions(), promise)

    assertEquals("E_NO_UI", promise.rejectionCode)
    assertEquals(0, credentialRequestCount)
  }

  @Test
  fun `rejects a second sign in while one is in progress`() {
    val firstPromise = TestPromise()
    val secondPromise = TestPromise()

    module.signInWithGoogle(createOptions(), firstPromise)
    module.signInWithGoogle(createOptions(), secondPromise)

    assertEquals("E_IN_PROGRESS", secondPromise.rejectionCode)
    assertEquals(1, credentialRequestCount)

    credentialCallback.onError(GetCredentialCancellationException())

    assertEquals("E_CANCELLED", firstPromise.rejectionCode)
  }

  @Test
  fun `allows a new sign in after the previous one finished`() {
    module.signInWithGoogle(createOptions(), TestPromise())
    credentialCallback.onError(GetCredentialCancellationException())

    module.signInWithGoogle(createOptions(), TestPromise())

    assertEquals(2, credentialRequestCount)
  }

  @Test
  fun `rejects with E_NO_CREDENTIAL when the device has no Google account`() {
    val promise = TestPromise()

    module.signInWithGoogle(createOptions(), promise)
    credentialCallback.onError(NoCredentialException())

    assertEquals("E_NO_CREDENTIAL", promise.rejectionCode)
  }

  @Test
  fun `rejects with the Credential Manager message when sign in fails`() {
    val promise = TestPromise()

    module.signInWithGoogle(createOptions(), promise)
    credentialCallback.onError(GetCredentialUnknownException("developer console is not set up"))

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertEquals("developer console is not set up", promise.rejectionMessage)
  }

  @Test
  fun `rejects a credential that is not a Google ID token`() {
    val promise = TestPromise()

    module.signInWithGoogle(createOptions(), promise)
    credentialCallback.onResult(GetCredentialResponse(CustomCredential("other.credential", Bundle())))

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertFalse(promise.resolved)
  }

  @Test
  fun `rejects a Google credential without an ID token`() {
    val promise = TestPromise()
    val credential = CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())

    module.signInWithGoogle(createOptions(), promise)
    credentialCallback.onResult(GetCredentialResponse(credential))

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertFalse(promise.resolved)
  }

  @Test
  fun `cancels the pending sign in when the module is invalidated`() {
    module.signInWithGoogle(createOptions(), TestPromise())

    module.invalidate()

    assertTrue(credentialCancellation.isCanceled)
  }

  @Test
  fun `resolves sign out once the credential state is cleared`() {
    val promise = TestPromise()

    module.signOutFromGoogle(promise)
    clearCallback.onResult(null)

    assertTrue(promise.resolved)
  }

  @Test
  fun `rejects sign out when the credential state cannot be cleared`() {
    val promise = TestPromise()

    module.signOutFromGoogle(promise)
    clearCallback.onError(ClearCredentialUnknownException("provider failure"))

    assertEquals("E_SIGN_OUT_FAILED", promise.rejectionCode)
  }

  @Test
  fun `registers the TurboModule in the package`() {
    val provider = OAuthKitPackage().getReactModuleInfoProvider()

    assertTrue(provider.getReactModuleInfos().getValue("NativeOAuthKit").isTurboModule)
    assertTrue(OAuthKitPackage().getModule("NativeOAuthKit", reactContext) is OAuthKitModule)
    assertNull(OAuthKitPackage().getModule("Other", reactContext))
  }

  companion object {
    private const val WEB_CLIENT_ID = "web-client-id.apps.googleusercontent.com"
    private const val ID_TOKEN = "eyJhbGciOiJub25lIn0.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJl"
    private val NONCE_PATTERN = Regex("^[A-Za-z0-9_-]{43}$")
  }
}
