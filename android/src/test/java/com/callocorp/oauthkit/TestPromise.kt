package com.callocorp.oauthkit

import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.WritableMap

class TestPromise : Promise {

  var resolved = false
  var value: Any? = null
  var rejectionCode: String? = null
  var rejectionMessage: String? = null

  override fun resolve(value: Any?) {
    resolved = true
    this.value = value
  }

  override fun reject(code: String?, message: String?) {
    rejectionCode = code
    rejectionMessage = message
  }

  override fun reject(code: String?, throwable: Throwable?) {
    rejectionCode = code
    rejectionMessage = throwable?.message
  }

  override fun reject(code: String?, message: String?, throwable: Throwable?) {
    rejectionCode = code
    rejectionMessage = message
  }

  override fun reject(throwable: Throwable) {
    rejectionMessage = throwable.message
  }

  override fun reject(throwable: Throwable, userInfo: WritableMap) {
    rejectionMessage = throwable.message
  }

  override fun reject(code: String?, userInfo: WritableMap) {
    rejectionCode = code
  }

  override fun reject(code: String?, throwable: Throwable?, userInfo: WritableMap) {
    rejectionCode = code
    rejectionMessage = throwable?.message
  }

  override fun reject(code: String?, message: String?, userInfo: WritableMap) {
    rejectionCode = code
    rejectionMessage = message
  }

  override fun reject(code: String?, message: String?, throwable: Throwable?, userInfo: WritableMap?) {
    rejectionCode = code
    rejectionMessage = message
  }

  @Deprecated("Prefer passing a code")
  override fun reject(message: String) {
    rejectionMessage = message
  }
}
