package com.example.data.local

import android.content.Context
import android.util.LruCache
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import com.example.data.model.NotePayloadSerializer
import com.example.data.model.NoteType
import com.example.security.CryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * Local Room entity where the entire note body, title, checklist, AI summary,
 * transcripts, and OCR text are stored encrypted at rest using the hardware-backed
 * Android Keystore AES-256-GCM master key.
 */
@Entity(tableName = "encrypted_notes")
data class EncryptedNoteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val encryptedJson: String,
    val localIv: String,
    val noteType: String,
    val folderId: String,
    val colorIndex: Int,
    val pinned: Boolean,
    val archived: Boolean,
    val trashed: Boolean,
    val reminderAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncedToCloud: Boolean
)

@Entity(tableName = "encrypted_folders")
data class EncryptedFolderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val encryptedName: String,
    val localIv: String,
    val colorIndex: Int,
    val sortOrder: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Dao
interface EncryptedNoteDao {
    @Query("SELECT * FROM encrypted_notes WHERE userId = :userId ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeNotes(userId: String): Flow<List<EncryptedNoteEntity>>

    @Query("SELECT * FROM encrypted_notes WHERE userId = :userId")
    suspend fun getAllNotesSnapshot(userId: String): List<EncryptedNoteEntity>

    @Query("SELECT * FROM encrypted_notes WHERE id = :noteId AND userId = :userId LIMIT 1")
    suspend fun getNoteById(userId: String, noteId: String): EncryptedNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: EncryptedNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<EncryptedNoteEntity>)

    @Query("DELETE FROM encrypted_notes WHERE id = :noteId AND userId = :userId")
    suspend fun deleteNoteById(userId: String, noteId: String)

    @Query("DELETE FROM encrypted_notes WHERE userId = :userId AND trashed = 1")
    suspend fun emptyTrash(userId: String)
}

@Dao
interface EncryptedFolderDao {
    @Query("SELECT * FROM encrypted_folders WHERE userId = :userId ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeFolders(userId: String): Flow<List<EncryptedFolderEntity>>

    @Query("SELECT * FROM encrypted_folders WHERE userId = :userId")
    suspend fun getAllFoldersSnapshot(userId: String): List<EncryptedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: EncryptedFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<EncryptedFolderEntity>)

    @Query("DELETE FROM encrypted_folders WHERE id = :folderId AND userId = :userId")
    suspend fun deleteFolderById(userId: String, folderId: String)
}

@Database(
    entities = [EncryptedNoteEntity::class, EncryptedFolderEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NotaVaultDatabase : RoomDatabase() {
    abstract fun noteDao(): EncryptedNoteDao
    abstract fun folderDao(): EncryptedFolderDao

    companion object {
        @Volatile
        private var instance: NotaVaultDatabase? = null

        fun getInstance(context: Context): NotaVaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NotaVaultDatabase::class.java,
                    "notavault_encrypted.db"
                ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

object LocalEntityMapper {
    private val noteCache = LruCache<String, NoteItem>(512)
    private val folderCache = LruCache<String, FolderItem>(128)

    fun clearDecryptionCaches() {
        noteCache.evictAll()
        folderCache.evictAll()
    }

    private fun noteCacheKey(entity: EncryptedNoteEntity): String =
        "${entity.userId}|${entity.id}|${entity.localIv}|${entity.updatedAtMillis}|${entity.pinned}|${entity.archived}|${entity.trashed}|${entity.folderId}|${entity.colorIndex}|${entity.syncedToCloud}|${entity.encryptedJson.hashCode()}"

    private fun folderCacheKey(entity: EncryptedFolderEntity): String =
        "${entity.userId}|${entity.id}|${entity.localIv}|${entity.updatedAtMillis}|${entity.colorIndex}|${entity.sortOrder}|${entity.encryptedName.hashCode()}"

    fun toEntity(userId: String, note: NoteItem): EncryptedNoteEntity {
        val rawJson = NotePayloadSerializer.toJson(note)
        val encrypted = CryptoEngine.encryptLocal(rawJson)
        val entity = EncryptedNoteEntity(
            id = note.id,
            userId = userId,
            encryptedJson = encrypted.ciphertextBase64,
            localIv = encrypted.ivBase64,
            noteType = note.noteType.name,
            folderId = note.folderId,
            colorIndex = note.colorIndex,
            pinned = note.pinned,
            archived = note.archived,
            trashed = note.trashed,
            reminderAtMillis = note.reminderAtMillis,
            createdAtMillis = note.createdAtMillis,
            updatedAtMillis = note.updatedAtMillis,
            syncedToCloud = note.syncedToCloud
        )
        // Warm cache immediately on write so the subsequent Room emission renders in <0.1ms with 0 Keystore calls
        noteCache.put(noteCacheKey(entity), note)
        return entity
    }

    fun toDomain(entity: EncryptedNoteEntity): NoteItem {
        val key = noteCacheKey(entity)
        noteCache.get(key)?.let { return it }

        val decrypted = CryptoEngine.decryptLocal(entity.encryptedJson, entity.localIv)
        if (decrypted.isBlank()) {
            return NoteItem(
                id = entity.id,
                title = "Catatan Terenkripsi",
                content = "",
                noteType = NoteType.fromRaw(entity.noteType),
                folderId = entity.folderId,
                colorIndex = entity.colorIndex,
                pinned = entity.pinned,
                archived = entity.archived,
                trashed = entity.trashed,
                reminderAtMillis = entity.reminderAtMillis,
                createdAtMillis = entity.createdAtMillis,
                updatedAtMillis = entity.updatedAtMillis,
                syncedToCloud = entity.syncedToCloud,
                decryptionLocked = true
            )
        }
        return NotePayloadSerializer.fromJson(
            jsonString = decrypted,
            id = entity.id,
            noteType = NoteType.fromRaw(entity.noteType),
            folderId = entity.folderId,
            colorIndex = entity.colorIndex,
            pinned = entity.pinned,
            archived = entity.archived,
            trashed = entity.trashed,
            reminderAtMillis = entity.reminderAtMillis,
            createdAtMillis = entity.createdAtMillis,
            updatedAtMillis = entity.updatedAtMillis,
            syncedToCloud = entity.syncedToCloud
        ).also { noteCache.put(key, it) }
    }

    /**
     * Decrypts a list of encrypted Room entities using parallel chunked workers on cold-start cache misses,
     * cutting initial startup wait dramatically while staying instantaneous on cached re-emissions.
     */
    suspend fun toDomainListFast(entities: List<EncryptedNoteEntity>): List<NoteItem> {
        if (entities.size <= 3) return entities.map { toDomain(it) }
        val uncachedCount = entities.count { noteCache.get(noteCacheKey(it)) == null }
        if (uncachedCount <= 2) return entities.map { toDomain(it) }

        val workerCount = minOf(4, uncachedCount)
        val chunkSize = (entities.size + workerCount - 1) / workerCount
        return coroutineScope {
            entities.chunked(chunkSize).map { chunk ->
                async(Dispatchers.Default) {
                    chunk.map { toDomain(it) }
                }
            }.awaitAll().flatten()
        }
    }

    fun toFolderEntity(userId: String, folder: FolderItem): EncryptedFolderEntity {
        val encrypted = CryptoEngine.encryptLocal(folder.name)
        val entity = EncryptedFolderEntity(
            id = folder.id,
            userId = userId,
            encryptedName = encrypted.ciphertextBase64,
            localIv = encrypted.ivBase64,
            colorIndex = folder.colorIndex,
            sortOrder = folder.sortOrder,
            createdAtMillis = folder.createdAtMillis,
            updatedAtMillis = folder.updatedAtMillis
        )
        folderCache.put(folderCacheKey(entity), folder)
        return entity
    }

    fun toFolderDomain(entity: EncryptedFolderEntity): FolderItem {
        val key = folderCacheKey(entity)
        folderCache.get(key)?.let { return it }

        val name = CryptoEngine.decryptLocal(entity.encryptedName, entity.localIv).ifBlank { "Folder" }
        return FolderItem(
            id = entity.id,
            name = name,
            colorIndex = entity.colorIndex,
            sortOrder = entity.sortOrder,
            createdAtMillis = entity.createdAtMillis,
            updatedAtMillis = entity.updatedAtMillis
        ).also { folderCache.put(key, it) }
    }
}
