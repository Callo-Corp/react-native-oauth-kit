package com.callocorp.oauthkit

import android.util.Base64
import java.security.SecureRandom

private const val RANDOM_BYTE_COUNT = 32

internal fun createRandomString(): String {
  val bytes = ByteArray(RANDOM_BYTE_COUNT)

  SecureRandom().nextBytes(bytes)

  return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
}
