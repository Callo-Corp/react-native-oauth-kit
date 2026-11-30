package com.callocorp.oauthkit

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RandomStringTest {

  @Test
  fun `creates unique url safe strings from 32 random bytes`() {
    val first = createRandomString()
    val second = createRandomString()

    assertTrue(first.matches(Regex("^[A-Za-z0-9_-]{43}$")))
    assertNotEquals(first, second)
  }
}
