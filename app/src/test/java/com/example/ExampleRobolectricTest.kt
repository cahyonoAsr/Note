package com.example

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.AccessControlRepository
import com.example.data.remote.AccessGrantStatus
import com.example.media.SharedImageIntentHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

  @Test
  fun `extractSharedImageIntent handles single shared image with caption`() {
    val uri = Uri.parse("content://media/external/images/media/101")
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "image/jpeg"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, "Struk Belanja")
      putExtra(Intent.EXTRA_TEXT, "Disimpan dari galeri")
    }

    val extracted = SharedImageIntentHelper.extractSharedImageIntent(intent)
    assertNotNull(extracted)
    assertEquals(listOf(uri), extracted!!.imageUris)
    assertEquals("Struk Belanja", extracted.subject)
    assertEquals("Disimpan dari galeri", extracted.text)
  }

  @Test
  fun `extractSharedImageIntent handles multiple images and ClipData deduplication`() {
    val uri1 = Uri.parse("content://media/external/images/media/201")
    val uri2 = Uri.parse("content://media/external/images/media/202")
    val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = "image/*"
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri1, uri2))
      clipData = ClipData.newRawUri("img", uri1)
    }

    val extracted = SharedImageIntentHelper.extractSharedImageIntent(intent)
    assertNotNull(extracted)
    assertEquals(listOf(uri1, uri2), extracted!!.imageUris)
  }

  @Test
  fun `extractSharedImageIntent ignores history relaunch and non-image shares`() {
    val uri = Uri.parse("content://media/external/images/media/301")
    val fromHistory = Intent(Intent.ACTION_SEND).apply {
      type = "image/png"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
    }
    assertNull(SharedImageIntentHelper.extractSharedImageIntent(fromHistory))

    val plainText = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, "Halo dunia")
    }
    assertNull(SharedImageIntentHelper.extractSharedImageIntent(plainText))
  }
}
