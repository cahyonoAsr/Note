package com.example.data.local

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.data.model.NoteItem
import com.example.data.model.NotePayloadSerializer
import com.example.data.model.NoteType
import com.example.data.model.RecoveryReport
import com.example.security.CryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKey

/**
 * Dual-purpose External `.txt` Storage & Automatic Crash-Recovery Manager.
 *
 * - Writes every note as a `.txt` file into external `Documents/NotaVault/` via MediaStore
 *   (zero broad storage permissions on Android 10+) or app-scoped external Documents on API 24-28.
 * - Any standard Android File Manager can open these `.txt` files without any special app.
 * - Appends an authenticated `--- NOTAVAULT-E2EE-BLOCK v1 ---` AES-256-GCM encrypted envelope
 *   so NotaVault's internal encryption system can verify integrity and recover notes automatically
 *   if the local database or app state ever experiences a failure.
 * - Maintains an atomic crash-recovery backup journal (`recovery_journal.nvbackup`) in app storage.
 */
class ExternalTxtStorageManager(private val context: Context) {

    companion object {
        private const val TAG = "ExternalTxtStorage"
        private const val RELATIVE_DOC_DIR = "Documents/NotaVault/"
        private const val E2EE_HEADER = "--- NOTAVAULT-E2EE-BLOCK v1 ---"
        private const val E2EE_FOOTER = "--- END-NOTAVAULT-E2EE-BLOCK ---"
        private const val JOURNAL_PREFIX = "recovery_journal_"
    }

    private fun formatTimestamp(millis: Long): String {
        val formatter = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.forLanguageTag("id-ID"))
        return formatter.format(Date(millis))
    }

    private fun sanitizeFileNameStrict(rawName: String, fallback: String): String {
        val base = File(rawName).name
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .take(80)
            .ifBlank { fallback }
        return if (base.endsWith(".txt", ignoreCase = true)) base else "$base.txt"
    }

    private fun sanitizeUserIdForFile(userId: String): String =
        userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80).ifBlank { "default" }

    private fun writeConfinedBytes(dir: File, fileName: String, bytes: ByteArray) {
        dir.mkdirs()
        val target = File(dir, fileName)
        if (!target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid file path outside storage boundary")
        }
        target.writeBytes(bytes)
    }

    fun getExternalFolderDisplayPath(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Penyimpanan Internal/Documents/NotaVault/"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "NotaVault")
            dir.absolutePath
        }
    }

    fun buildSafeTxtFileName(note: NoteItem): String {
        val rawTitle = note.title.ifBlank { "Catatan_${note.noteType.name.lowercase()}" }
        val sanitized = rawTitle
            .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(36)
            .ifBlank { "Catatan" }
        val shortId = note.id.take(8)
        return "${sanitized}_${shortId}.txt"
    }

    /**
     * Formats the `.txt` file content:
     * - When [hybridReadable] is true, includes a clean human-readable UTF-8 section (openable
     *   in any regular File Manager / text editor) followed by the authenticated E2EE block.
     * - When [hybridReadable] is false, writes strictly the E2EE encrypted vault block inside `.txt`.
     */
    fun buildTxtEnvelope(
        note: NoteItem,
        folderName: String,
        e2eeKey: SecretKey,
        hybridReadable: Boolean
    ): String {
        val canonicalJson = NotePayloadSerializer.toJson(note)
        val encrypted = CryptoEngine.encryptE2ee(canonicalJson, e2eeKey)
        val metaObj = JSONObject().apply {
            put("id", note.id)
            put("noteType", note.noteType.name)
            put("folderId", note.folderId)
            put("colorIndex", note.colorIndex)
            put("pinned", note.pinned)
            put("archived", note.archived)
            put("trashed", note.trashed)
            put("reminderAtMillis", note.reminderAtMillis)
            put("createdAtMillis", note.createdAtMillis)
            put("updatedAtMillis", note.updatedAtMillis)
            put("iv", encrypted.ivBase64)
            put("ciphertext", encrypted.ciphertextBase64)
            put("checksum", CryptoEngine.sha256Short(encrypted.ciphertextBase64))
        }

        return buildString {
            if (hybridReadable) {
                appendLine("==================================================")
                appendLine("NOTAVAULT - CATATAN TERENKRIPSI (.TXT)")
                appendLine("==================================================")
                appendLine("Judul      : ${note.title.ifBlank { "(Tanpa Judul)" }}")
                appendLine("Jenis      : ${note.noteType.label}")
                if (folderName.isNotBlank()) {
                    appendLine("Folder     : $folderName")
                }
                appendLine("Diperbarui : ${formatTimestamp(note.updatedAtMillis)}")
                appendLine("Karakter   : ${note.totalCharCount} (Tanpa batas)")
                appendLine("--------------------------------------------------")
                appendLine()
                if (note.content.isNotBlank()) {
                    appendLine(note.content)
                    appendLine()
                }
                if (note.checklist.isNotEmpty()) {
                    appendLine("[DAFTAR PERIKSA]")
                    note.checklist.forEach { item ->
                        val mark = if (item.checked) "[x]" else "[ ]"
                        appendLine("$mark ${item.text}")
                    }
                    appendLine()
                }
                if (note.aiSummary.isNotBlank()) {
                    appendLine("[RINGKASAN AI]")
                    appendLine(note.aiSummary)
                    appendLine()
                }
                if (note.audioTranscript.isNotBlank()) {
                    appendLine("[TRANSKRIPSI AUDIO AI]")
                    appendLine(note.audioTranscript)
                    appendLine()
                }
                if (note.audioKeyPoints.isNotBlank()) {
                    appendLine("[POIN PENTING AUDIO]")
                    appendLine(note.audioKeyPoints)
                    appendLine()
                }
                if (note.audioTranslation.isNotBlank()) {
                    appendLine("[TERJEMAHAN (${note.audioTranslationLang.ifBlank { "Asing" }})]")
                    appendLine(note.audioTranslation)
                    appendLine()
                }
                if (note.ocrText.isNotBlank()) {
                    appendLine("[TEKS HASIL SCAN / OCR]")
                    appendLine(note.ocrText)
                    appendLine()
                }
            }
            appendLine(E2EE_HEADER)
            appendLine(metaObj.toString())
            appendLine(E2EE_FOOTER)
        }
    }

    /**
     * Saves or updates a note's `.txt` file in external storage (Documents/NotaVault/).
     */
    suspend fun saveNoteAsTxt(
        note: NoteItem,
        folderName: String,
        e2eeKey: SecretKey,
        hybridReadable: Boolean
    ): String = withContext(Dispatchers.IO) {
        val fileName = sanitizeFileNameStrict(
            note.txtFileName.ifBlank { buildSafeTxtFileName(note) },
            buildSafeTxtFileName(note)
        )
        val textContent = buildTxtEnvelope(note, folderName, e2eeKey, hybridReadable)
        val bytes = textContent.toByteArray(StandardCharsets.UTF_8)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                writeViaMediaStore(fileName, bytes)
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                    "NotaVault"
                )
                writeConfinedBytes(dir, fileName, bytes)
            }
        } catch (e: Exception) {
            Log.w(TAG, "External MediaStore TXT write failed; writing app-external fallback", e)
            val fallbackDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                "NotaVault"
            )
            writeConfinedBytes(fallbackDir, fileName, bytes)
        }

        // Also keep a mirrored copy in internal app vault folder for zero-fail auto-recovery
        try {
            val mirrorDir = File(context.filesDir, "txt_mirror")
            writeConfinedBytes(mirrorDir, fileName, bytes)
        } catch (e: Exception) {
            Log.w(TAG, "Internal TXT mirror write failed", e)
        }

        fileName
    }

    private fun writeViaMediaStore(fileName: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri("external")

        val selection =
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(fileName, RELATIVE_DOC_DIR)

        var existingUri = resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            selectionArgs,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                ContentUris.withAppendedId(collection, id)
            } else null
        }

        if (existingUri == null) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, RELATIVE_DOC_DIR)
            }
            existingUri = resolver.insert(collection, values)
        }

        if (existingUri != null) {
            resolver.openOutputStream(existingUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            }
        }
    }

    /**
     * Writes an atomic encrypted crash-recovery journal snapshot of all notes.
     */
    suspend fun writeRecoveryJournal(
        userId: String,
        notes: List<NoteItem>,
        e2eeKey: SecretKey
    ) = withContext(Dispatchers.IO) {
        try {
            val arr = JSONArray()
            notes.forEach { note ->
                val payload = NotePayloadSerializer.toJson(note)
                val enc = CryptoEngine.encryptE2ee(payload, e2eeKey)
                arr.put(JSONObject().apply {
                    put("id", note.id)
                    put("noteType", note.noteType.name)
                    put("folderId", note.folderId)
                    put("colorIndex", note.colorIndex)
                    put("pinned", note.pinned)
                    put("archived", note.archived)
                    put("trashed", note.trashed)
                    put("reminderAtMillis", note.reminderAtMillis)
                    put("createdAtMillis", note.createdAtMillis)
                    put("updatedAtMillis", note.updatedAtMillis)
                    put("iv", enc.ivBase64)
                    put("ciphertext", enc.ciphertextBase64)
                })
            }
            val root = JSONObject().apply {
                put("version", 1)
                put("userId", userId)
                put("savedAt", System.currentTimeMillis())
                put("notes", arr)
            }
            val safeUid = sanitizeUserIdForFile(userId)
            val tmpFile = File(context.filesDir, "${JOURNAL_PREFIX}${safeUid}.tmp")
            val targetFile = File(context.filesDir, "${JOURNAL_PREFIX}${safeUid}.nvbackup")
            if (!tmpFile.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator) ||
                !targetFile.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)
            ) {
                throw SecurityException("Invalid journal path")
            }
            tmpFile.writeText(root.toString(), StandardCharsets.UTF_8)
            if (!tmpFile.renameTo(targetFile)) {
                targetFile.writeText(root.toString(), StandardCharsets.UTF_8)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update crash recovery journal", e)
        }
    }

    /**
     * Background app-health maintenance: prunes stale temporary export files (>24h) and orphaned `.tmp` journals.
     */
    suspend fun pruneStaleTempFiles() = withContext(Dispatchers.IO) {
        val cutoffMillis = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        runCatching {
            val exportCacheDir = File(context.cacheDir, "exports")
            if (exportCacheDir.exists() && exportCacheDir.isDirectory) {
                exportCacheDir.listFiles()?.forEach { file ->
                    if (file.isFile && file.lastModified() < cutoffMillis) {
                        file.delete()
                    }
                }
            }
            context.filesDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith(JOURNAL_PREFIX) && file.name.endsWith(".tmp") &&
                    file.lastModified() < cutoffMillis
                ) {
                    file.delete()
                }
            }
        }
    }

    /**
     * Scans external `.txt` files (via MediaStore + app-external + mirror) and the crash-recovery
     * journal, verifying & decrypting embedded `NOTAVAULT-E2EE-BLOCK` payloads to automatically
     * restore any missing or damaged notes.
     */
    suspend fun recoverNotes(
        userId: String,
        existingIds: Set<String>,
        e2eeKey: SecretKey
    ): Pair<List<NoteItem>, RecoveryReport> = withContext(Dispatchers.IO) {
        val recoveredMap = linkedMapOf<String, NoteItem>()
        var fromTxt = 0
        var fromJournal = 0
        var unreadable = 0
        var alreadyCount = 0

        val txtPayloads = mutableListOf<String>()

        // 1. Scan MediaStore Documents/NotaVault/ on Android 10+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri("external")
                val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
                val selectionArgs = arrayOf("%NotaVault%")
                resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                    selection,
                    selectionArgs,
                    null
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(1) ?: continue
                        if (!name.endsWith(".txt", ignoreCase = true)) continue
                        val uri = ContentUris.withAppendedId(collection, cursor.getLong(0))
                        resolver.openInputStream(uri)?.use { stream ->
                            txtPayloads.add(stream.bufferedReader(StandardCharsets.UTF_8).readText())
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "MediaStore recovery scan skipped", e)
            }
        }

        // 2. Scan app-external and internal mirror `.txt` directories
        val dirs = listOfNotNull(
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "NotaVault"),
            File(context.filesDir, "txt_mirror")
        )
        dirs.filter { it.exists() && it.isDirectory }.forEach { dir ->
            dir.listFiles()?.filter { it.isFile && it.name.endsWith(".txt", ignoreCase = true) }
                ?.forEach { file ->
                    runCatching { txtPayloads.add(file.readText(StandardCharsets.UTF_8)) }
                }
        }

        txtPayloads.forEach { rawTxt ->
            val parsed = parseNoteFromTxtEnvelope(rawTxt, e2eeKey)
            if (parsed == null) {
                if (rawTxt.contains(E2EE_HEADER)) unreadable++
            } else if (parsed.id in existingIds) {
                alreadyCount++
            } else {
                val prev = recoveredMap[parsed.id]
                if (prev == null || parsed.updatedAtMillis > prev.updatedAtMillis) {
                    if (prev == null) fromTxt++
                    recoveredMap[parsed.id] = parsed
                }
            }
        }

        // 3. Scan atomic crash-recovery journal
        val safeUid = sanitizeUserIdForFile(userId)
        val journalFile = File(context.filesDir, "${JOURNAL_PREFIX}${safeUid}.nvbackup")
        if (journalFile.exists()) {
            runCatching {
                val root = JSONObject(journalFile.readText(StandardCharsets.UTF_8))
                val arr = root.optJSONArray("notes") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val parsed = parseEncryptedRecordObject(obj, e2eeKey)
                    if (parsed == null) {
                        unreadable++
                    } else if (parsed.id in existingIds) {
                        alreadyCount++
                    } else if (!recoveredMap.containsKey(parsed.id)) {
                        recoveredMap[parsed.id] = parsed
                        fromJournal++
                    }
                }
            }
        }

        val report = RecoveryReport(
            recoveredFromTxt = fromTxt,
            recoveredFromJournal = fromJournal,
            alreadyPresent = alreadyCount,
            unreadableEncrypted = unreadable,
            timestampMillis = System.currentTimeMillis()
        )
        recoveredMap.values.toList() to report
    }

    fun countStoredTxtFiles(): Int {
        val mirrorDir = File(context.filesDir, "txt_mirror")
        return mirrorDir.listFiles()?.count { it.name.endsWith(".txt", ignoreCase = true) } ?: 0
    }

    private fun parseNoteFromTxtEnvelope(rawTxt: String, e2eeKey: SecretKey): NoteItem? {
        val startIdx = rawTxt.indexOf(E2EE_HEADER)
        val endIdx = rawTxt.indexOf(E2EE_FOOTER)
        if (startIdx == -1 || endIdx == -1 || endIdx <= startIdx) return null
        val jsonPart = rawTxt.substring(startIdx + E2EE_HEADER.length, endIdx).trim()
        return runCatching {
            parseEncryptedRecordObject(JSONObject(jsonPart), e2eeKey)
        }.getOrNull()
    }

    private fun parseEncryptedRecordObject(obj: JSONObject, e2eeKey: SecretKey): NoteItem? {
        val id = obj.optString("id", "").ifBlank { return null }
        val iv = obj.optString("iv", "").ifBlank { return null }
        val ciphertext = obj.optString("ciphertext", "").ifBlank { return null }
        val decrypted = CryptoEngine.decryptE2ee(ciphertext, iv, e2eeKey) ?: return null
        return NotePayloadSerializer.fromJson(
            jsonString = decrypted,
            id = id,
            noteType = NoteType.fromRaw(obj.optString("noteType", "TEXT")),
            folderId = obj.optString("folderId", ""),
            colorIndex = obj.optInt("colorIndex", 0),
            pinned = obj.optBoolean("pinned", false),
            archived = obj.optBoolean("archived", false),
            trashed = obj.optBoolean("trashed", false),
            reminderAtMillis = obj.optLong("reminderAtMillis", 0L),
            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
            updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
            syncedToCloud = false
        )
    }
}
