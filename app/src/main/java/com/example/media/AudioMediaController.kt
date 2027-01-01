package com.example.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages real Android microphone recording (MediaRecorder -> AAC .m4a),
 * mirrors recordings to shared internal storage (`Documents/NotaVault/Audio/`) just like `.txt`,
 * and handles audio playback (MediaPlayer) for NotaVault Audio AI notes.
 */
class AudioMediaController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentRecordingFile: File? = null

    fun startRecording(): Result<File> = runCatching {
        stopPlayback()
        stopRecordingInternal()
        val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = File(audioDir, "NotaVault_Audio_${System.currentTimeMillis()}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        currentRecordingFile = outFile
        outFile
    }

    fun getNormalizedAmplitude(): Float {
        return try {
            val raw = recorder?.maxAmplitude ?: 0
            (raw / 32767f).coerceIn(0.05f, 1f)
        } catch (_: Exception) {
            0.05f
        }
    }

    fun stopRecording(): File? {
        val file = currentRecordingFile
        stopRecordingInternal()
        if (file != null && file.exists() && file.length() > 0L) {
            // Mirror audio file into user-accessible internal storage (Documents/NotaVault/Audio/) just like .txt
            SharedMediaStorageHelper.mirrorFileToInternalDocuments(
                context = context,
                sourceBytes = runCatching { file.readBytes() }.getOrNull(),
                fileName = file.name,
                subFolder = "Audio",
                mimeType = "audio/mp4"
            )
            return file
        }
        return null
    }

    private fun stopRecordingInternal() {
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w("AudioMedia", "Recorder stop warning: ${e.message}")
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
    }

    fun playAudio(filePath: String, onCompletion: () -> Unit): Result<Unit> = runCatching {
        stopPlayback()
        val file = File(filePath)
        require(file.exists() && file.length() > 0L) { "File rekaman audio tidak ditemukan di perangkat ini." }
        val mp = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener {
                stopPlayback()
                onCompletion()
            }
            prepare()
            start()
        }
        player = mp
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun releaseAll() {
        stopRecordingInternal()
        stopPlayback()
    }
}

/**
 * Zero-permission MediaStore mirror helper so Audio (`.m4a`) and Canvas (`.png`) files
 * are saved directly in user-accessible internal storage (`Documents/NotaVault/Audio/`
 * and `Documents/NotaVault/Kanvas/`) right alongside `.txt` notes!
 */
object SharedMediaStorageHelper {
    private const val TAG = "SharedMediaStorage"

    fun mirrorFileToInternalDocuments(
        context: Context,
        sourceBytes: ByteArray?,
        fileName: String,
        subFolder: String,
        mimeType: String
    ) {
        if (sourceBytes == null || sourceBytes.isEmpty()) return
        val safeSubFolder = subFolder.replace(Regex("[^a-zA-Z0-9_\\-]"), "").ifBlank { "Media" }
        val safeFileName = File(fileName).name.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(96).ifBlank { "media_${System.currentTimeMillis()}" }
        val relativeDir = "Documents/NotaVault/$safeSubFolder/"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri("external")
                val selection =
                    "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
                val selectionArgs = arrayOf(safeFileName, relativeDir)
                var uri = resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    selection,
                    selectionArgs,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) ContentUris.withAppendedId(collection, cursor.getLong(0))
                    else null
                }
                if (uri == null) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, safeFileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                    }
                    uri = resolver.insert(collection, values)
                }
                if (uri != null) {
                    resolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(sourceBytes)
                        out.flush()
                    }
                }
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                    "NotaVault/$safeSubFolder"
                ).apply { mkdirs() }
                val target = File(dir, safeFileName)
                if (target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                    target.writeBytes(sourceBytes)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore mirror failed for $safeFileName; saving app-external fallback", e)
            runCatching {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                    "NotaVault/$safeSubFolder"
                ).apply { mkdirs() }
                val target = File(dir, safeFileName)
                if (target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                    target.writeBytes(sourceBytes)
                }
            }
        }
    }
}

/**
 * Helper for saving picked images, camera scans, and drawn sketches locally
 * AND mirroring canvas drawings into shared internal storage (`Documents/NotaVault/Kanvas/`),
 * plus creating compact Base64 thumbnails for E2EE cloud sync.
 */
object ImageAssetHelper {

    private const val MAX_RAW_IMAGE_BYTES = 32 * 1024 * 1024 // 32 MB safety guard

    suspend fun importImageFromUri(
        context: Context,
        uri: Uri,
        mirrorToSharedDocuments: Boolean = true
    ): Result<Triple<String, Bitmap, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val decoded = decodeUriToBitmap(context, uri, maxDim = 1440)
                    ?: error("Format gambar tidak didukung atau tidak dapat dibaca.")

                val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(6)
                val fileName = "NotaVault_Gambar_${System.currentTimeMillis()}_$uniqueSuffix.jpg"
                val jpegBytesOut = ByteArrayOutputStream()
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, jpegBytesOut)
                val jpegBytes = jpegBytesOut.toByteArray()

                val dir = File(context.filesDir, "images").apply { mkdirs() }
                val destFile = File(dir, fileName)
                FileOutputStream(destFile).use { out ->
                    out.write(jpegBytes)
                }

                if (mirrorToSharedDocuments) {
                    SharedMediaStorageHelper.mirrorFileToInternalDocuments(
                        context = context,
                        sourceBytes = jpegBytes,
                        fileName = fileName,
                        subFolder = "Gambar",
                        mimeType = "image/jpeg"
                    )
                }

                val thumbBase64 = createCompactThumbnailBase64(decoded)
                Triple(destFile.absolutePath, decoded, thumbBase64)
            }
        }

    private fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val viaDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (viaDecoder != null) return viaDecoder
        }

        val input = context.contentResolver.openInputStream(uri)
            ?: error("Tidak dapat membuka gambar yang dipilih.")
        val originalBytes = input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(chunk)
                if (read <= 0) break
                total += read
                if (total > MAX_RAW_IMAGE_BYTES) {
                    error("Ukuran gambar terlalu besar (maks 32 MB).")
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
        return decodeSampledBitmap(originalBytes, maxDim = maxDim)
    }

    suspend fun saveBitmapAsPng(context: Context, bitmap: Bitmap, prefix: String = "Kanvas"): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fileName = "NotaVault_${prefix}_${System.currentTimeMillis()}.png"
                val pngBytesOut = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, pngBytesOut)
                val pngBytes = pngBytesOut.toByteArray()

                // 1. Save in app local storage for instant preview
                val dir = File(context.filesDir, "images").apply { mkdirs() }
                val destFile = File(dir, fileName)
                FileOutputStream(destFile).use { out -> out.write(pngBytes) }

                // 2. Mirror into shared internal storage (Documents/NotaVault/Kanvas/) just like .txt
                SharedMediaStorageHelper.mirrorFileToInternalDocuments(
                    context = context,
                    sourceBytes = pngBytes,
                    fileName = fileName,
                    subFolder = "Kanvas",
                    mimeType = "image/png"
                )

                val thumbBase64 = createCompactThumbnailBase64(bitmap)
                destFile.absolutePath to thumbBase64
            }
        }

    suspend fun loadBitmapForAi(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching null
            decodeSampledBitmap(bytes, maxDim = 1280)
        }.getOrNull()
    }

    private val thumbnailCache = object : LruCache<Int, Bitmap>(32) {}

    fun clearThumbnailCache() {
        thumbnailCache.evictAll()
    }

    fun decodeThumbnailBase64(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val key = base64.hashCode()
        thumbnailCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                thumbnailCache.put(key, bmp)
            }
        }.getOrNull()
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun createCompactThumbnailBase64(bitmap: Bitmap): String {
        val maxThumbDim = 320f
        val scale = minOf(maxThumbDim / bitmap.width, maxThumbDim / bitmap.height, 1f)
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 68, out)
        if (scaled != bitmap) scaled.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
