package com.callocorp.oauthkit

import com.callocorp.oauthkit.google.GoogleAuth
import com.facebook.react.bridge.BridgeReactContext
import com.facebook.react.bridge.JavaOnlyMap
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OAuthKitModuleTest {

  private val reactContext = BridgeReactContext(RuntimeEnvironment.getApplication())
  private val google = mock(GoogleAuth::class.java)
  private val module = OAuthKitModule(reactContext, google)

  @Test
  fun `delegates Google sign in with the current activity`() {
    val options = JavaOnlyMap()
    val promise = TestPromise()

    module.signInWithGoogle(options, promise)

    verify(google).signIn(null, options, promise)
  }

  @Test
  fun `delegates Google sign out`() {
    val promise = TestPromise()

    module.signOutFromGoogle(promise)

    verify(google).signOut(promise)
  }

  @Test
  fun `cancels the pending Google sign in when invalidated`() {
    module.invalidate()

    verify(google).cancel()
  }

  @Test
  fun `registers the TurboModule in the package`() {
    val provider = OAuthKitPackage().getReactModuleInfoProvider()

    assertTrue(provider.getReactModuleInfos().getValue("NativeOAuthKit").isTurboModule)
    assertTrue(OAuthKitPackage().getModule("NativeOAuthKit", reactContext) is OAuthKitModule)
    assertNull(OAuthKitPackage().getModule("Other", reactContext))
  }
}
