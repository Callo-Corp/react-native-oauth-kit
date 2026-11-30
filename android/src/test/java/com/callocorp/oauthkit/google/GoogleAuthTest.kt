package com.callocorp.oauthkit.google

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
import com.callocorp.oauthkit.TestPromise
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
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
import org.mockito.Mockito.mockStatic
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GoogleAuthTest {

  private lateinit var activity: Activity
  private lateinit var google: GoogleAuth

  private var credentialRequestCount = 0
  private var credentialManagerFailure: RuntimeException? = null
  private lateinit var credentialRequest: GetCredentialRequest
  private lateinit var credentialCancellation: CancellationSignal
  private lateinit var credentialCallback: CredentialManagerCallback<GetCredentialResponse, GetCredentialException>
  private lateinit var clearCallback: CredentialManagerCallback<Void?, ClearCredentialException>

  @Before
  fun setUp() {
    activity = Robolectric.buildActivity(Activity::class.java).setup().get()

    val credentialManager = mock(CredentialManager::class.java) { invocation ->
      if (invocation.method.name == "getCredentialAsync" && invocation.arguments[1] is GetCredentialRequest) {
        credentialRequestCount += 1
        credentialRequest = invocation.getArgument(1)
        credentialCancellation = invocation.getArgument(2)
        credentialCallback = invocation.getArgument(4)

        credentialManagerFailure?.let { failure ->
          throw failure
        }
      }

      if (invocation.method.name == "clearCredentialStateAsync") {
        clearCallback = invocation.getArgument(3)
      }

      null
    }

    google = GoogleAuth(RuntimeEnvironment.getApplication(), credentialManager)
  }

  private fun createOptions(webClientId: String = WEB_CLIENT_ID, nonce: String? = null) =
    JavaOnlyMap.of("webClientId", webClientId, "iosClientId", null, "nonce", nonce)

  @Test
  fun `requests Sign in with Google with the web client id and the given nonce`() {
    google.signIn(activity, createOptions(webClientId = "  $WEB_CLIENT_ID  ", nonce = "server-nonce"), TestPromise())

    val option = credentialRequest.credentialOptions.single() as GetSignInWithGoogleOption

    assertEquals(WEB_CLIENT_ID, option.serverClientId)
    assertEquals("server-nonce", option.nonce)
  }

  @Test
  fun `generates a nonce when none is given`() {
    google.signIn(activity, createOptions(), TestPromise())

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
  fun `resolves the Google credential and the nonce`() {
    val promise = TestPromise()
    val credential = GoogleIdTokenCredential.Builder()
      .setId("ada@example.com")
      .setIdToken(ID_TOKEN)
      .build()

    mockStatic(Arguments::class.java).use { arguments ->
      arguments.`when`<WritableMap> { Arguments.createMap() }.thenAnswer { JavaOnlyMap() }

      google.signIn(activity, createOptions(nonce = "server-nonce"), promise)
      credentialCallback.onResult(GetCredentialResponse(credential))
    }

    val result = promise.value as ReadableMap

    assertTrue(promise.resolved)
    assertEquals(ID_TOKEN, result.getString("idToken"))
    assertEquals("server-nonce", result.getString("nonce"))
    assertEquals("ada@example.com", result.getString("email"))
  }

  @Test
  fun `rejects and allows a new sign in when Credential Manager throws`() {
    val promise = TestPromise()
    credentialManagerFailure = IllegalStateException("provider unavailable")

    google.signIn(activity, createOptions(), promise)

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertEquals("provider unavailable", promise.rejectionMessage)

    credentialManagerFailure = null
    google.signIn(activity, createOptions(), TestPromise())

    assertEquals(2, credentialRequestCount)
  }

  @Test
  fun `rejects an empty web client id without calling Credential Manager`() {
    val promise = TestPromise()

    google.signIn(activity, createOptions(webClientId = "  "), promise)

    assertEquals("E_INVALID_ARGUMENT", promise.rejectionCode)
    assertEquals(0, credentialRequestCount)
  }

  @Test
  fun `rejects when there is no foreground activity`() {
    val promise = TestPromise()

    google.signIn(null, createOptions(), promise)

    assertEquals("E_NO_UI", promise.rejectionCode)
    assertEquals(0, credentialRequestCount)
  }

  @Test
  fun `rejects a second sign in while one is in progress`() {
    val firstPromise = TestPromise()
    val secondPromise = TestPromise()

    google.signIn(activity, createOptions(), firstPromise)
    google.signIn(activity, createOptions(), secondPromise)

    assertEquals("E_IN_PROGRESS", secondPromise.rejectionCode)
    assertEquals(1, credentialRequestCount)

    credentialCallback.onError(GetCredentialCancellationException())

    assertEquals("E_CANCELLED", firstPromise.rejectionCode)
  }

  @Test
  fun `allows a new sign in after the previous one finished`() {
    google.signIn(activity, createOptions(), TestPromise())
    credentialCallback.onError(GetCredentialCancellationException())

    google.signIn(activity, createOptions(), TestPromise())

    assertEquals(2, credentialRequestCount)
  }

  @Test
  fun `rejects with E_NO_CREDENTIAL when the device has no Google account`() {
    val promise = TestPromise()

    google.signIn(activity, createOptions(), promise)
    credentialCallback.onError(NoCredentialException())

    assertEquals("E_NO_CREDENTIAL", promise.rejectionCode)
  }

  @Test
  fun `rejects with the Credential Manager message when sign in fails`() {
    val promise = TestPromise()

    google.signIn(activity, createOptions(), promise)
    credentialCallback.onError(GetCredentialUnknownException("developer console is not set up"))

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertEquals("developer console is not set up", promise.rejectionMessage)
  }

  @Test
  fun `rejects a credential that is not a Google ID token`() {
    val promise = TestPromise()

    google.signIn(activity, createOptions(), promise)
    credentialCallback.onResult(GetCredentialResponse(CustomCredential("other.credential", Bundle())))

    assertEquals("E_UNEXPECTED_CREDENTIAL", promise.rejectionCode)
    assertFalse(promise.resolved)
  }

  @Test
  fun `rejects a Google credential without an ID token`() {
    val promise = TestPromise()
    val credential = CustomCredential(GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL, Bundle())

    google.signIn(activity, createOptions(), promise)
    credentialCallback.onResult(GetCredentialResponse(credential))

    assertEquals("E_INVALID_CREDENTIAL", promise.rejectionCode)
    assertFalse(promise.resolved)
  }

  @Test
  fun `cancels the pending sign in`() {
    google.signIn(activity, createOptions(), TestPromise())

    google.cancel()

    assertTrue(credentialCancellation.isCanceled)
  }

  @Test
  fun `resolves sign out once the credential state is cleared`() {
    val promise = TestPromise()

    google.signOut(promise)
    clearCallback.onResult(null)

    assertTrue(promise.resolved)
  }

  @Test
  fun `rejects sign out when the credential state cannot be cleared`() {
    val promise = TestPromise()

    google.signOut(promise)
    clearCallback.onError(ClearCredentialUnknownException("provider failure"))

    assertEquals("E_SIGN_OUT_FAILED", promise.rejectionCode)
  }

  companion object {
    private const val WEB_CLIENT_ID = "web-client-id.apps.googleusercontent.com"
    private const val ID_TOKEN = "eyJhbGciOiJub25lIn0.eyJzdWIiOiIxMjMifQ.c2lnbmF0dXJl"
    private val NONCE_PATTERN = Regex("^[A-Za-z0-9_-]{43}$")
  }
}
