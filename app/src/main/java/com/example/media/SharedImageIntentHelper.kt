package com.example.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.IntentCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

data class SharedImageIntentData(
    val imageUris: List<Uri>,
    val subject: String = "",
    val text: String = ""
)

data class ImportedSharedImage(
    val localPath: String,
    val bitmap: Bitmap,
    val thumbBase64: String
)

data class PendingSharedImages(
    val requestId: String = UUID.randomUUID().toString(),
    val images: List<ImportedSharedImage>,
    val subject: String = "",
    val text: String = ""
)

/**
 * Extracts and immediately copies images received from Android's system Share sheet
 * (ACTION_SEND / ACTION_SEND_MULTIPLE for image MIME types) while the temporary URI read grant is active.
 */
object SharedImageIntentHelper {
    private const val MAX_SHARED_IMAGES_PER_INTENT = 20

    fun extractSharedImageIntent(intent: Intent?): SharedImageIntentData? {
        if (intent == null) return null
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null

        val action = intent.action ?: return null
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null

        val mimeType = intent.type.orEmpty()
        val isSupportedMime = mimeType.startsWith("image/", ignoreCase = true) ||
            mimeType == "*/*" ||
            mimeType.isBlank()
        if (!isSupportedMime) return null

        val collectedUris = LinkedHashSet<Uri>()

        when (action) {
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { collectedUris.add(it) }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.forEach { uri -> if (uri != null) collectedUris.add(uri) }
            }
        }

        // Some sharing apps supply image URIs exclusively via ClipData
        val clip = intent.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i)?.uri?.let { collectedUris.add(it) }
            }
        }

        val uris = collectedUris.take(MAX_SHARED_IMAGES_PER_INTENT)
        if (uris.isEmpty()) return null

        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        return SharedImageIntentData(
            imageUris = uris,
            subject = subject,
            text = text
        )
    }

    suspend fun importSharedImages(
        context: Context,
        data: SharedImageIntentData
    ): Result<PendingSharedImages> = withContext(Dispatchers.IO) {
        val imported = mutableListOf<ImportedSharedImage>()
        var firstError: Throwable? = null

        for (uri in data.imageUris) {
            ImageAssetHelper.importImageFromUri(
                context = context,
                uri = uri,
                mirrorToSharedDocuments = true
            ).onSuccess { (path, bitmap, thumbBase64) ->
                imported.add(
                    ImportedSharedImage(
                        localPath = path,
                        bitmap = bitmap,
                        thumbBase64 = thumbBase64
                    )
                )
            }.onFailure { err ->
                if (firstError == null) firstError = err
            }
        }

        if (imported.isNotEmpty()) {
            Result.success(
                PendingSharedImages(
                    images = imported,
                    subject = data.subject,
                    text = data.text
                )
            )
        } else {
            Result.failure(
                firstError ?: IllegalStateException("Gagal menyalin gambar yang dibagikan.")
            )
        }
    }
}
