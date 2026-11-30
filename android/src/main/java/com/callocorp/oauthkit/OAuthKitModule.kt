package com.callocorp.oauthkit

import com.callocorp.oauthkit.google.GoogleAuth
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReadableMap

class OAuthKitModule(reactContext: ReactApplicationContext, private val google: GoogleAuth = GoogleAuth(reactContext)) :
  NativeOAuthKitSpec(reactContext) {

  override fun getName() = NAME

  override fun signInWithGoogle(options: ReadableMap, promise: Promise) {
    google.signIn(reactApplicationContext.currentActivity, options, promise)
  }

  override fun signOutFromGoogle(promise: Promise) {
    google.signOut(promise)
  }

  override fun invalidate() {
    google.cancel()

    super.invalidate()
  }

  companion object {
    const val NAME = NativeOAuthKitSpec.NAME
  }
}
