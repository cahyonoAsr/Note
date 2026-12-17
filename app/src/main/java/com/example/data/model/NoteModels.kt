package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class NoteType(val label: String) {
    TEXT("Teks"),
    CHECKLIST("Daftar"),
    AUDIO("Audio AI"),
    IMAGE("Gambar & Scan"),
    CANVAS("Kanvas");

    companion object {
        fun fromRaw(raw: String?): NoteType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

enum class NoteSection(val label: String) {
    NOTES("Catatan"),
    REMINDERS("Pengingat"),
    FOLDER("Folder"),
    ARCHIVE("Arsip"),
    TRASH("Sampah")
}

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    TXT("txt", "text/plain", "Teks (.txt)"),
    PDF("pdf", "application/pdf", "Dokumen PDF (.pdf)"),
    CSV("csv", "text/csv", "Spreadsheet CSV (.csv)"),
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word (.docx)")
}

enum class SyncState {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_LOCAL,
    ERROR
}

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val checked: Boolean = false
)

data class FolderItem(
    val id: String = "",
    val name: String = "",
    val colorIndex: Int = 1,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Decrypted domain representation of a note (in memory only; never stored in plaintext in Room or Firestore).
 */
data class NoteItem(
    val id: String = UUID.randomUUID().toString().replace("-", ""),
    val title: String = "",
    val content: String = "",
    val noteType: NoteType = NoteType.TEXT,
    val checklist: List<ChecklistItem> = emptyList(),
    val folderId: String = "",
    val colorIndex: Int = 0,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val reminderAtMillis: Long = 0L,
    val aiSummary: String = "",
    val audioLocalPath: String = "",
    val audioTranscript: String = "",
    val audioKeyPoints: String = "",
    val audioTranslation: String = "",
    val audioTranslationLang: String = "",
    val imageLocalPath: String = "",
    val imageThumbBase64: String = "",
    val ocrText: String = "",
    val canvasLocalPath: String = "",
    val canvasThumbBase64: String = "",
    val txtFileName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val syncedToCloud: Boolean = false,
    val decryptionLocked: Boolean = false
) {
    val hasAudio: Boolean
        get() = audioLocalPath.isNotBlank() || audioTranscript.isNotBlank()

    val hasImage: Boolean
        get() = imageLocalPath.isNotBlank() || imageThumbBase64.isNotBlank()

    val hasCanvas: Boolean
        get() = canvasLocalPath.isNotBlank() || canvasThumbBase64.isNotBlank()

    val totalCharCount: Int
        get() = title.length + content.length + checklist.sumOf { it.text.length } + audioTranscript.length

    val searchablePlaintext: String
        get() = buildString {
            append(title).append(' ')
            append(content).append(' ')
            append(aiSummary).append(' ')
            append(audioTranscript).append(' ')
            append(audioKeyPoints).append(' ')
            append(audioTranslation).append(' ')
            append(ocrText).append(' ')
            checklist.forEach { append(it.text).append(' ') }
        }
}

data class RecoveryReport(
    val recoveredFromTxt: Int = 0,
    val recoveredFromJournal: Int = 0,
    val alreadyPresent: Int = 0,
    val unreadableEncrypted: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis()
)

/**
 * Canonical JSON serializer for the E2EE payload stored inside Firestore & external `.txt` vault blocks.
 */
object NotePayloadSerializer {
    fun toJson(note: NoteItem): String {
        val obj = JSONObject()
        obj.put("title", note.title)
        obj.put("content", note.content)
        obj.put("aiSummary", note.aiSummary)
        obj.put("audioLocalPath", note.audioLocalPath)
        obj.put("audioTranscript", note.audioTranscript)
        obj.put("audioKeyPoints", note.audioKeyPoints)
        obj.put("audioTranslation", note.audioTranslation)
        obj.put("audioTranslationLang", note.audioTranslationLang)
        obj.put("imageLocalPath", note.imageLocalPath)
        obj.put("imageThumbBase64", note.imageThumbBase64)
        obj.put("ocrText", note.ocrText)
        obj.put("canvasLocalPath", note.canvasLocalPath)
        obj.put("canvasThumbBase64", note.canvasThumbBase64)
        obj.put("txtFileName", note.txtFileName)
        obj.put("clientCreatedAtMillis", note.createdAtMillis)

        val checklistArr = JSONArray()
        note.checklist.forEach { item ->
            checklistArr.put(JSONObject().apply {
                put("id", item.id)
                put("text", item.text)
                put("checked", item.checked)
            })
        }
        obj.put("checklist", checklistArr)
        return obj.toString()
    }

    fun fromJson(
        jsonString: String,
        id: String,
        noteType: NoteType,
        folderId: String,
        colorIndex: Int,
        pinned: Boolean,
        archived: Boolean,
        trashed: Boolean,
        reminderAtMillis: Long,
        createdAtMillis: Long,
        updatedAtMillis: Long,
        syncedToCloud: Boolean
    ): NoteItem {
        val obj = JSONObject(jsonString)
        val checklist = mutableListOf<ChecklistItem>()
        val arr = obj.optJSONArray("checklist")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val itemObj = arr.optJSONObject(i) ?: continue
                checklist.add(
                    ChecklistItem(
                        id = itemObj.optString("id", UUID.randomUUID().toString()),
                        text = itemObj.optString("text", ""),
                        checked = itemObj.optBoolean("checked", false)
                    )
                )
            }
        }
        val persistedCreatedAt = obj.optLong("clientCreatedAtMillis", 0L)
        val effectiveCreatedAt = if (persistedCreatedAt > 0L) persistedCreatedAt else createdAtMillis
        return NoteItem(
            id = id,
            title = obj.optString("title", ""),
            content = obj.optString("content", ""),
            noteType = noteType,
            checklist = checklist,
            folderId = folderId,
            colorIndex = colorIndex,
            pinned = pinned,
            archived = archived,
            trashed = trashed,
            reminderAtMillis = reminderAtMillis,
            aiSummary = obj.optString("aiSummary", ""),
            audioLocalPath = obj.optString("audioLocalPath", ""),
            audioTranscript = obj.optString("audioTranscript", ""),
            audioKeyPoints = obj.optString("audioKeyPoints", ""),
            audioTranslation = obj.optString("audioTranslation", ""),
            audioTranslationLang = obj.optString("audioTranslationLang", ""),
            imageLocalPath = obj.optString("imageLocalPath", ""),
            imageThumbBase64 = obj.optString("imageThumbBase64", ""),
            ocrText = obj.optString("ocrText", ""),
            canvasLocalPath = obj.optString("canvasLocalPath", ""),
            canvasThumbBase64 = obj.optString("canvasThumbBase64", ""),
            txtFileName = obj.optString("txtFileName", ""),
            createdAtMillis = effectiveCreatedAt,
            updatedAtMillis = updatedAtMillis,
            syncedToCloud = syncedToCloud,
            decryptionLocked = false
        )
    }
}

// --- FIRESTORE WIRE MODELS (1:1 PARITY WITH firestore.rules & firebase-blueprint.json) ---

@Keep
@IgnoreExtraProperties
data class FirestoreVaultProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val vaultSalt: String = "",
    val keyCheckToken: String = "",
    val encryptionVersion: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreFolder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val encryptedName: String = "",
    val iv: String = "",
    val colorIndex: Long = 1L,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val encryptedPayload: String = "",
    val iv: String = "",
    val encryptionVersion: Long = 1L,
    val noteType: String = "TEXT",
    val folderId: String = "",
    val colorIndex: Long = 0L,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val hasAudio: Boolean = false,
    val hasImage: Boolean = false,
    val hasCanvas: Boolean = false,
    val reminderAtMillis: Long = 0L,
    val charCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
