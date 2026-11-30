package com.callocorp.oauthkit

import com.callocorp.oauthkit.apple.AppleAuth
import com.callocorp.oauthkit.google.GoogleAuth
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableMap

class OAuthKitModule(
  reactContext: ReactApplicationContext,
  private val google: GoogleAuth = GoogleAuth(reactContext),
  private val apple: AppleAuth = AppleAuth(reactContext)
) : NativeOAuthKitSpec(reactContext) {

  override fun getName() = NAME

  override fun signInWithGoogle(options: ReadableMap, promise: Promise) {
    google.signIn(reactApplicationContext.currentActivity, options, promise)
  }

  override fun signOutFromGoogle(promise: Promise) {
    google.signOut(promise)
  }

  override fun signInWithApple(options: ReadableMap, promise: Promise) {
    apple.signIn(reactApplicationContext.currentActivity, options, promise)
  }

  override fun createRandomString(): String = com.callocorp.oauthkit.createRandomString()

  override fun invalidate() {
    google.cancel()
    apple.cancel()

    super.invalidate()
  }

  companion object {
    const val NAME = NativeOAuthKitSpec.NAME
  }
}
