package com.callocorp.oauthkit.apple

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.browser.auth.AuthTabIntent
import com.callocorp.oauthkit.TestPromise
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.JavaOnlyMap
import com.facebook.react.bridge.ReadableMap
import com.facebook.react.bridge.WritableMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockStatic
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class AppleAuthTest {

  private lateinit var activity: ComponentActivity

  private var authTabSupported = true

  private lateinit var apple: AppleAuth

  private val android = JavaOnlyMap.of(
    "serviceId",
    SERVICE_ID,
    "redirectUri",
    REDIRECT_URI,
    "callbackScheme",
    "example"
  )

  @Before
  fun setUp() {
    activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    apple = AppleAuth(RuntimeEnvironment.getApplication()) { authTabSupported }
  }

  private fun createOptions(nonce: String? = null, android: ReadableMap? = this.android) =
    JavaOnlyMap.of("nonce", nonce, "android", android)

  private fun createIdToken(claims: String): String {
    val payload = Base64.encodeToString(
      claims.toByteArray(),
      Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
    )

    return "eyJhbGciOiJSUzI1NiJ9.$payload.c2lnbmF0dXJl"
  }

  private fun createResult(resultCode: Int, uri: String? = null): AuthTabIntent.AuthResult {
    val intent = uri?.let { Intent().setData(Uri.parse(it)) }

    return AuthTabIntent.AuthenticateUserResultContract().parseResult(resultCode, intent)
  }

  private fun handle(uri: String, state: String = "state", nonce: String = "nonce"): TestPromise {
    val promise = TestPromise()

    mockStatic(Arguments::class.java).use { arguments ->
      arguments.`when`<WritableMap> { Arguments.createMap() }.thenAnswer { JavaOnlyMap() }

      handleAuthResult(createResult(AuthTabIntent.RESULT_OK, uri), state, nonce, "verifier", promise)
    }

    return promise
  }

  @Test
  fun `opens Apple authorization in an Auth Tab with PKCE, state and nonce`() {
    apple.signIn(activity, createOptions(nonce = "server-nonce"), TestPromise())

    val intent = shadowOf(activity).nextStartedActivity
    val uri = intent.data!!

    assertEquals("appleid.apple.com", uri.host)
    assertEquals("/auth/authorize", uri.path)
    assertEquals(SERVICE_ID, uri.getQueryParameter("client_id"))
    assertEquals(REDIRECT_URI, uri.getQueryParameter("redirect_uri"))
    assertEquals("code id_token", uri.getQueryParameter("response_type"))
    assertEquals("form_post", uri.getQueryParameter("response_mode"))
    assertEquals("name email", uri.getQueryParameter("scope"))
    assertEquals("server-nonce", uri.getQueryParameter("nonce"))
    assertEquals("S256", uri.getQueryParameter("code_challenge_method"))
    assertTrue(uri.getQueryParameter("state")!!.matches(RANDOM_PATTERN))
    assertTrue(uri.getQueryParameter("code_challenge")!!.matches(RANDOM_PATTERN))
    assertEquals("example", intent.getStringExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME))
  }

  @Test
  fun `creates the S256 code challenge of RFC 7636`() {
    assertEquals(
      "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
      createCodeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")
    )
  }

  @Test
  fun `rejects missing Android options`() {
    val promise = TestPromise()

    apple.signIn(activity, createOptions(android = null), promise)

    assertEquals("E_INVALID_ARGUMENT", promise.rejectionCode)
  }

  @Test
  fun `rejects when there is no foreground activity`() {
    val promise = TestPromise()
    val plainActivity = Robolectric.buildActivity(Activity::class.java).setup().get()

    apple.signIn(plainActivity, createOptions(), promise)

    assertEquals("E_NO_UI", promise.rejectionCode)
  }

  @Test
  fun `rejects when the browser does not support Auth Tab`() {
    val promise = TestPromise()
    authTabSupported = false

    apple.signIn(activity, createOptions(), promise)

    assertEquals("E_UNSUPPORTED", promise.rejectionCode)
  }

  @Test
  fun `rejects a second sign in while one is in progress and allows one after cancel`() {
    val promise = TestPromise()

    apple.signIn(activity, createOptions(), TestPromise())
    apple.signIn(activity, createOptions(), promise)

    assertEquals("E_IN_PROGRESS", promise.rejectionCode)

    apple.cancel()
    apple.signIn(activity, createOptions(), TestPromise())

    assertTrue(shadowOf(activity).nextStartedActivity != null)
  }

  @Test
  fun `resolves the Apple credential from the callback`() {
    val idToken = createIdToken("""{"sub":"001234.abcd","email":"ada@privaterelay.appleid.com","nonce":"nonce"}""")
    val user = Uri.encode("""{"name":{"firstName":"Ada","lastName":"Lovelace"}}""")

    val promise = handle("example://callback?state=state&code=code&id_token=$idToken&user=$user")
    val result = promise.value as ReadableMap

    assertEquals(idToken, result.getString("idToken"))
    assertEquals("code", result.getString("authorizationCode"))
    assertEquals("nonce", result.getString("nonce"))
    assertEquals("001234.abcd", result.getString("user"))
    assertEquals("ada@privaterelay.appleid.com", result.getString("email"))
    assertEquals("Ada", result.getString("givenName"))
    assertEquals("Lovelace", result.getString("familyName"))
    assertEquals("verifier", result.getString("codeVerifier"))
  }

  @Test
  fun `resolves null profile fields when Apple sends no user`() {
    val idToken = createIdToken("""{"sub":"001234.abcd","nonce":"nonce"}""")

    val result = handle("example://callback?state=state&code=code&id_token=$idToken").value as ReadableMap

    assertNull(result.getString("email"))
    assertNull(result.getString("givenName"))
    assertNull(result.getString("familyName"))
  }

  @Test
  fun `rejects with E_CANCELLED when the Auth Tab is closed`() {
    val promise = TestPromise()

    handleAuthResult(createResult(AuthTabIntent.RESULT_CANCELED), "state", "nonce", "verifier", promise)

    assertEquals("E_CANCELLED", promise.rejectionCode)
  }

  @Test
  fun `rejects with E_CANCELLED when the user cancels on Apple`() {
    assertEquals("E_CANCELLED", handle("example://callback?error=user_cancelled_authorize").rejectionCode)
  }

  @Test
  fun `rejects with the Apple error`() {
    val promise = handle("example://callback?error=invalid_client")

    assertEquals("E_SIGN_IN_FAILED", promise.rejectionCode)
    assertEquals("Apple returned invalid_client", promise.rejectionMessage)
  }

  @Test
  fun `rejects a callback with a different state`() {
    val idToken = createIdToken("""{"sub":"1","nonce":"nonce"}""")

    val promise = handle("example://callback?state=other&code=code&id_token=$idToken")

    assertEquals("E_INVALID_CREDENTIAL", promise.rejectionCode)
  }

  @Test
  fun `rejects an ID token with a different nonce`() {
    val idToken = createIdToken("""{"sub":"1","nonce":"other"}""")

    val promise = handle("example://callback?state=state&code=code&id_token=$idToken")

    assertEquals("E_INVALID_CREDENTIAL", promise.rejectionCode)
  }

  @Test
  fun `rejects a callback without ID token or code`() {
    assertEquals("E_INVALID_CREDENTIAL", handle("example://callback?state=state&code=code").rejectionCode)
  }

  @Test
  fun `rejects an ID token that is not a JWT`() {
    assertEquals(
      "E_INVALID_CREDENTIAL",
      handle("example://callback?state=state&code=code&id_token=invalid").rejectionCode
    )
  }

  companion object {
    private const val SERVICE_ID = "com.example.signin"
    private const val REDIRECT_URI = "https://example.com/apple/callback"
    private val RANDOM_PATTERN = Regex("^[A-Za-z0-9_-]{43}$")
  }
}
