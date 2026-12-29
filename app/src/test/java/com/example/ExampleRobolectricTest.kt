package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.AccessControlRepository
import com.example.data.remote.AccessGrantStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("CatatanAI", appName)
  }

  @Test
  fun `owner admin check matches only saputragadel gmail`() {
    assertTrue(AccessControlRepository.isOwnerAdmin("saputragadel@gmail.com"))
    assertTrue(AccessControlRepository.isOwnerAdmin("  SAPUTRAGADEL@GMAIL.COM  "))
    assertFalse(AccessControlRepository.isOwnerAdmin("other@gmail.com"))
    assertFalse(AccessControlRepository.isOwnerAdmin(""))
    assertFalse(AccessControlRepository.isOwnerAdmin(null))
  }

  @Test
  fun `email normalization and validation follow firestore rules`() {
    assertEquals("user.test+1@gmail.com", AccessControlRepository.normalizeEmail("  User.Test+1@Gmail.COM "))
    assertTrue(AccessControlRepository.isValidEmail("user.test+1@gmail.com"))
    assertFalse(AccessControlRepository.isValidEmail("invalid-email"))
    assertFalse(AccessControlRepository.isValidEmail("a@b"))
    assertEquals(AccessGrantStatus.APPROVED, AccessGrantStatus.fromRaw("APPROVED"))
    assertEquals(AccessGrantStatus.REVOKED, AccessGrantStatus.fromRaw("revoked"))
    assertEquals(AccessGrantStatus.PENDING, AccessGrantStatus.fromRaw("unknown_value"))
  }
}
