package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.ExternalTxtStorageManager
import com.example.data.local.LocalEntityMapper
import com.example.data.local.NotaVaultDatabase
import com.example.data.model.FirestoreFolder
import com.example.data.model.FirestoreNote
import com.example.data.model.FirestoreVaultProfile
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import com.example.data.model.NotePayloadSerializer
import com.example.data.model.NoteType
import com.example.data.model.OperationType
import com.example.data.model.RecoveryReport
import com.example.data.model.handleFirestoreError
import com.example.media.ImageAssetHelper
import com.example.security.CryptoEngine
import com.example.security.VaultPreferences
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.crypto.SecretKey

/**
 * Unified NotaVault Repository coordinating:
 * 1. Real-time end-to-end encrypted Firebase Firestore sync (using provisioned named database ID)
 * 2. Hardware-encrypted local Room database cache
 * 3. External `.txt` storage + automatic crash recovery
 */
class NotaVaultRepository(
    private val db: FirebaseFirestore,
    private val localDb: NotaVaultDatabase,
    private val txtStorage: ExternalTxtStorageManager,
    private val preferences: VaultPreferences,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = NotaVaultDatabase.getInstance(context.applicationContext),
        txtStorage = ExternalTxtStorageManager(context.applicationContext),
        preferences = VaultPreferences(context.applicationContext)
    )

    companion object {
        private const val TAG = "NotaVaultRepo"
        private const val MAX_CLOUD_CIPHERTEXT_CHARS = 890_000
        const val LOCAL_OFFLINE_USER_ID = "local_offline_vault"

        fun clearAllStaticCaches() {
            CryptoEngine.clearSensitiveMemoryCaches()
            LocalEntityMapper.clearDecryptionCaches()
            ImageAssetHelper.clearThumbnailCache()
        }
    }

    @Volatile
    private var activeE2eeKey: SecretKey? = null

    @Volatile
    private var activeVaultSalt: String = ""

    @Volatile
    private var cloudQuotaExhausted: Boolean = false

    fun isCloudQuotaExhausted(): Boolean = cloudQuotaExhausted

    fun resetCloudQuotaFlag() {
        cloudQuotaExhausted = false
    }

    fun isQuotaExhaustedError(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            (cause is FirebaseFirestoreException &&
                cause.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED) ||
                cause.message?.contains("RESOURCE_EXHAUSTED", ignoreCase = true) == true ||
                cause.message?.contains("Quota limit exceeded", ignoreCase = true) == true ||
                cause.message?.contains("Quota exceeded", ignoreCase = true) == true
        }
    }

    fun isDatabaseMissingError(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            val msg = cause.message.orEmpty()
            cause is FirebaseFirestoreException &&
                cause.code == FirebaseFirestoreException.Code.NOT_FOUND &&
                msg.contains("database", ignoreCase = true) &&
                msg.contains("does not exist", ignoreCase = true)
        }
    }

    @Volatile
    private var lastCloudProfileAutoCreated: Boolean = false

    fun consumeCloudProfileAutoCreatedFlag(): Boolean {
        val value = lastCloudProfileAutoCreated
        lastCloudProfileAutoCreated = false
        return value
    }

    fun isCloudSignedInFor(userId: String): Boolean {
        return userId != LOCAL_OFFLINE_USER_ID && auth.currentUser?.uid == userId
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    /**
     * Initializes or loads the user's E2EE vault salt and derives the active AES-256-GCM key.
     * In Offline Local Mode (no Google Sign-In) or when the device profile is already synced,
     * derives the key locally with zero Firestore reads.
     */
    suspend fun initializeVaultKey(userId: String, displayName: String): Result<Boolean> =
        withContext(Dispatchers.Default) {
            if (!isCloudSignedInFor(userId)) {
                val localSalt = preferences.getOrCreateLocalSalt(userId)
                activeVaultSalt = localSalt
                val savedPass = preferences.getCustomPassphrase(userId)
                activeE2eeKey = CryptoEngine.deriveE2eeKey(userId, savedPass, localSalt)
                return@withContext Result.success(true)
            }

            if (cloudQuotaExhausted) {
                val localSalt = preferences.getOrCreateLocalSalt(userId)
                activeVaultSalt = localSalt
                val savedPass = preferences.getCustomPassphrase(userId)
                activeE2eeKey = CryptoEngine.deriveE2eeKey(userId, savedPass, localSalt)
                return@withContext Result.failure(IllegalStateException("Kuota harian Firestore tercapai."))
            }

            val docPath = "users/$userId"
            var currentOp = OperationType.GET
            try {
                val uid = requireUserId()
                check(uid == userId) { "UID pengguna tidak cocok." }

                val savedPassphrase = preferences.getCustomPassphrase(userId)
                val userDocRef = db.collection("users").document(userId)

                // Always verify existence against the server once per session so that
                // if the Firestore database contents were cleared, /users/{userId} is recreated
                // automatically instead of staying stuck on a stale local cache entry.
                val profileSnap = try {
                    userDocRef.get(Source.SERVER).await()
                } catch (serverErr: Exception) {
                    if (serverErr is CancellationException) throw serverErr
                    if (isDatabaseMissingError(serverErr)) throw serverErr
                    if (isQuotaExhaustedError(serverErr)) throw serverErr
                    val cached = runCatching { userDocRef.get(Source.CACHE).await() }.getOrNull()
                    if (cached != null && cached.exists()) {
                        cached
                    } else {
                        throw serverErr
                    }
                }

                if (profileSnap.exists()) {
                    val profile = profileSnap.toObject(
                        FirestoreVaultProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val salt = profile?.vaultSalt?.ifBlank { preferences.getOrCreateLocalSalt(userId) }
                        ?: preferences.getOrCreateLocalSalt(userId)
                    preferences.saveLocalSalt(userId, salt)
                    activeVaultSalt = salt

                    val candidateKey = CryptoEngine.deriveE2eeKey(userId, savedPassphrase, salt)
                    val checkToken = profile?.keyCheckToken.orEmpty()
                    val matches = checkToken.isBlank() || CryptoEngine.verifyKeyCheckToken(checkToken, candidateKey)
                    activeE2eeKey = candidateKey
                    if (matches) {
                        preferences.setVaultProfileSynced(userId, true)
                    }
                    Result.success(matches)
                } else {
                    currentOp = OperationType.CREATE
                    preferences.setVaultProfileSynced(userId, false)

                    val hasLocalNotes = runCatching {
                        localDb.noteDao().getAllNotesSnapshot(userId).isNotEmpty()
                    }.getOrDefault(false)
                    val salt = if (hasLocalNotes) {
                        preferences.getOrCreateLocalSalt(userId)
                    } else {
                        CryptoEngine.generateSaltBase64().also { preferences.saveLocalSalt(userId, it) }
                    }
                    activeVaultSalt = salt
                    val passphraseToUse = if (hasLocalNotes) savedPassphrase else ""
                    if (!hasLocalNotes && savedPassphrase.isNotEmpty()) {
                        preferences.saveCustomPassphrase(userId, "")
                    }
                    val key = CryptoEngine.deriveE2eeKey(userId, passphraseToUse, salt)
                    activeE2eeKey = key

                    val token = CryptoEngine.createKeyCheckToken(key)
                    val payload = mapOf(
                        "userId" to userId,
                        "displayName" to displayName.trim().take(120),
                        "vaultSalt" to salt,
                        "keyCheckToken" to token,
                        "encryptionVersion" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    userDocRef.set(payload).await()
                    preferences.setVaultProfileSynced(userId, true)
                    lastCloudProfileAutoCreated = true
                    Log.i(TAG, "Auto-created fresh Firestore vault profile schema at $docPath")
                    Result.success(true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) {
                    cloudQuotaExhausted = true
                }
                handleFirestoreError(e, currentOp, docPath)
                // Fallback to local salt so offline encrypted Room & TXT still work seamlessly
                val localSalt = preferences.getOrCreateLocalSalt(userId)
                activeVaultSalt = localSalt
                val savedPass = preferences.getCustomPassphrase(userId)
                activeE2eeKey = CryptoEngine.deriveE2eeKey(userId, savedPass, localSalt)
                Result.failure(e)
            }
        }

    /**
     * Unlocks an existing vault using a custom passphrase entered by the user.
     */
    suspend fun unlockVaultWithPassphrase(userId: String, passphrase: String): Result<Boolean> =
        withContext(Dispatchers.Default) {
            val docPath = "users/$userId"
            try {
                val userDocRef = db.collection("users").document(userId)
                val cachedProfileSnap = runCatching { userDocRef.get(Source.CACHE).await() }.getOrNull()
                val profileSnap = if (cachedProfileSnap != null && cachedProfileSnap.exists()) {
                    cachedProfileSnap
                } else {
                    userDocRef.get().await()
                }
                val profile = profileSnap.toObject(
                    FirestoreVaultProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val salt = profile?.vaultSalt?.ifBlank { activeVaultSalt }
                    ?: preferences.getOrCreateLocalSalt(userId)
                val candidateKey = CryptoEngine.deriveE2eeKey(userId, passphrase, salt)
                val token = profile?.keyCheckToken.orEmpty()
                val valid = token.isBlank() || CryptoEngine.verifyKeyCheckToken(token, candidateKey)
                if (valid) {
                    activeVaultSalt = salt
                    activeE2eeKey = candidateKey
                    preferences.saveLocalSalt(userId, salt)
                    preferences.saveCustomPassphrase(userId, passphrase)
                    preferences.setVaultProfileSynced(userId, true)
                }
                Result.success(valid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) cloudQuotaExhausted = true
                handleFirestoreError(e, OperationType.GET, docPath)
                Result.failure(e)
            }
        }

    /**
     * Rotates the user's E2EE passphrase, updates the cloud keyCheckToken, and re-encrypts
     * all existing notes & folders seamlessly.
     */
    suspend fun updateVaultPassphrase(userId: String, newPassphrase: String): Result<Unit> =
        withContext(Dispatchers.Default) {
            val docPath = "users/$userId"
            try {
                val currentNotes = LocalEntityMapper.toDomainListFast(localDb.noteDao().getAllNotesSnapshot(userId))
                val currentFolders = localDb.folderDao().getAllFoldersSnapshot(userId).map { LocalEntityMapper.toFolderDomain(it) }

                val newSalt = CryptoEngine.generateSaltBase64()
                val newKey = CryptoEngine.deriveE2eeKey(userId, newPassphrase, newSalt)
                val newCheckToken = CryptoEngine.createKeyCheckToken(newKey)

                val cloudEnabled = isCloudSignedInFor(userId) && !cloudQuotaExhausted
                if (cloudEnabled) {
                    val uid = requireUserId()
                    check(uid == userId) { "UID pengguna tidak cocok." }
                    val userDocRef = db.collection("users").document(userId)
                    val updatePayload = mapOf(
                        "vaultSalt" to newSalt,
                        "keyCheckToken" to newCheckToken,
                        "encryptionVersion" to 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    try {
                        userDocRef.update(updatePayload).await()
                    } catch (notFoundOrOther: FirebaseFirestoreException) {
                        if (notFoundOrOther.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            val fallbackName = auth.currentUser?.displayName
                                ?: auth.currentUser?.email
                                ?: "Pengguna CatatanAI"
                            userDocRef.set(
                                updatePayload + mapOf(
                                    "userId" to userId,
                                    "displayName" to fallbackName.trim().take(120),
                                    "createdAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        } else {
                            throw notFoundOrOther
                        }
                    }
                    preferences.setVaultProfileSynced(userId, true)
                }

                activeVaultSalt = newSalt
                activeE2eeKey = newKey
                preferences.saveLocalSalt(userId, newSalt)
                preferences.saveCustomPassphrase(userId, newPassphrase)

                // Re-encrypt all folders & notes with the new key
                val settings = preferences.observeSettings(userId).first()
                val folderMap = currentFolders.associateBy { it.id }
                currentFolders.forEach { folder ->
                    saveFolder(userId, folder)
                }
                currentNotes.forEach { note ->
                    saveNote(
                        userId = userId,
                        note = note,
                        folderName = folderMap[note.folderId]?.name.orEmpty(),
                        hybridReadableTxt = settings.hybridReadableTxt,
                        syncToCloud = cloudEnabled && settings.autoSyncCloud
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) cloudQuotaExhausted = true
                handleFirestoreError(e, OperationType.UPDATE, docPath)
                Result.failure(e)
            }
        }

    fun getActiveKey(userId: String): SecretKey {
        activeE2eeKey?.let { return it }
        return CryptoEngine.deriveE2eeKey(
            userId,
            "",
            activeVaultSalt.ifBlank { "bm90YXZhdWx0X2ZhbGxiYWNrX3NhbHQ=" }
        ).also { activeE2eeKey = it }
    }

    // --- LOCAL ENCRYPTED ROOM OBSERVERS ---

    fun observeLocalNotes(userId: String): Flow<List<NoteItem>> =
        localDb.noteDao().observeNotes(userId)
            .map { list -> LocalEntityMapper.toDomainListFast(list) }
            .flowOn(Dispatchers.Default)

    fun observeLocalFolders(userId: String): Flow<List<FolderItem>> =
        localDb.folderDao().observeFolders(userId)
            .map { list -> list.map { LocalEntityMapper.toFolderDomain(it) } }
            .flowOn(Dispatchers.Default)

    // --- REAL-TIME CLOUD FIRESTORE LISTENERS ---

    fun observeCloudNotes(userId: String): Flow<List<NoteItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak cocok." }
        if (cloudQuotaExhausted) {
            throw IllegalStateException("Kuota harian Firestore tercapai.")
        }
        val path = "users/$userId/notes"
        emitAll(
            db.collection("users").document(userId).collection("notes")
                .snapshots()
                .map { snapshot ->
                    val key = getActiveKey(userId)
                    snapshot.toObjects(
                        FirestoreNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { remote -> decryptRemoteNote(remote, key) }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (isQuotaExhaustedError(error)) {
                        cloudQuotaExhausted = true
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudFolders(userId: String): Flow<List<FolderItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID pengguna tidak cocok." }
        if (cloudQuotaExhausted) {
            throw IllegalStateException("Kuota harian Firestore tercapai.")
        }
        val path = "users/$userId/folders"
        emitAll(
            db.collection("users").document(userId).collection("folders")
                .snapshots()
                .map { snapshot ->
                    val key = getActiveKey(userId)
                    snapshot.toObjects(
                        FirestoreFolder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { remote -> decryptRemoteFolder(remote, key) }
                }
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (isQuotaExhaustedError(error)) {
                        cloudQuotaExhausted = true
                    }
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun decryptRemoteNote(remote: FirestoreNote, key: SecretKey): NoteItem {
        val createdMillis = remote.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMillis = remote.updatedAt?.toDate()?.time ?: createdMillis
        val decryptedJson = CryptoEngine.decryptE2ee(remote.encryptedPayload, remote.iv, key)
        return if (decryptedJson != null) {
            NotePayloadSerializer.fromJson(
                jsonString = decryptedJson,
                id = remote.id,
                noteType = NoteType.fromRaw(remote.noteType),
                folderId = remote.folderId,
                colorIndex = remote.colorIndex.toInt(),
                pinned = remote.pinned,
                archived = remote.archived,
                trashed = remote.trashed,
                reminderAtMillis = remote.reminderAtMillis,
                createdAtMillis = createdMillis,
                updatedAtMillis = updatedMillis,
                syncedToCloud = true
            )
        } else {
            NoteItem(
                id = remote.id,
                title = "Terkunci (Frasa Sandi E2EE Diperlukan)",
                content = "Masukkan frasa sandi E2EE di Setelan untuk mendekripsi catatan ini.",
                noteType = NoteType.fromRaw(remote.noteType),
                folderId = remote.folderId,
                colorIndex = remote.colorIndex.toInt(),
                pinned = remote.pinned,
                archived = remote.archived,
                trashed = remote.trashed,
                reminderAtMillis = remote.reminderAtMillis,
                createdAtMillis = createdMillis,
                updatedAtMillis = updatedMillis,
                syncedToCloud = true,
                decryptionLocked = true
            )
        }
    }

    private fun decryptRemoteFolder(remote: FirestoreFolder, key: SecretKey): FolderItem {
        val decryptedName = CryptoEngine.decryptE2ee(remote.encryptedName, remote.iv, key)
            ?: "Folder Terkunci"
        val createdMillis = remote.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMillis = remote.updatedAt?.toDate()?.time ?: createdMillis
        return FolderItem(
            id = remote.id,
            name = decryptedName,
            colorIndex = remote.colorIndex.toInt(),
            sortOrder = remote.sortOrder.toInt(),
            createdAtMillis = createdMillis,
            updatedAtMillis = updatedMillis
        )
    }

    /**
     * Merges incoming real-time cloud notes into the local encrypted Room database and external `.txt` files.
     */
    suspend fun mergeCloudNotesToLocal(
        userId: String,
        cloudNotes: List<NoteItem>,
        folders: Map<String, FolderItem>,
        hybridReadableTxt: Boolean
    ) = withContext(Dispatchers.IO) {
        val key = getActiveKey(userId)
        val existingLocal = localDb.noteDao().getAllNotesSnapshot(userId).associateBy { it.id }
        val toUpsert = mutableListOf<NoteItem>()

        cloudNotes.forEach { cloud ->
            if (cloud.decryptionLocked) return@forEach
            val localEntity = existingLocal[cloud.id]
            // Preserve local file paths if the note originated on this device
            val localDomain = localEntity?.let { LocalEntityMapper.toDomain(it) }
            val merged = if (localDomain != null) {
                val earliestCreated = when {
                    localDomain.createdAtMillis > 0L && cloud.createdAtMillis > 0L ->
                        minOf(localDomain.createdAtMillis, cloud.createdAtMillis)
                    localDomain.createdAtMillis > 0L -> localDomain.createdAtMillis
                    else -> cloud.createdAtMillis
                }
                cloud.copy(
                    createdAtMillis = earliestCreated,
                    audioLocalPath = localDomain.audioLocalPath.ifBlank { cloud.audioLocalPath },
                    imageLocalPath = localDomain.imageLocalPath.ifBlank { cloud.imageLocalPath },
                    canvasLocalPath = localDomain.canvasLocalPath.ifBlank { cloud.canvasLocalPath },
                    txtFileName = localDomain.txtFileName.ifBlank { cloud.txtFileName }
                )
            } else {
                cloud
            }
            if (localEntity == null || merged.updatedAtMillis > localEntity.updatedAtMillis) {
                toUpsert.add(merged)
            }
        }

        if (toUpsert.isNotEmpty()) {
            localDb.noteDao().upsertNotes(toUpsert.map { LocalEntityMapper.toEntity(userId, it) })
            toUpsert.forEach { note ->
                val folderName = folders[note.folderId]?.name.orEmpty()
                txtStorage.saveNoteAsTxt(note, folderName, key, hybridReadableTxt)
            }
            val allLocal = LocalEntityMapper.toDomainListFast(localDb.noteDao().getAllNotesSnapshot(userId))
            txtStorage.writeRecoveryJournal(userId, allLocal, key)
        }
    }

    suspend fun mergeCloudFoldersToLocal(userId: String, cloudFolders: List<FolderItem>) =
        withContext(Dispatchers.IO) {
            if (cloudFolders.isEmpty()) return@withContext
            localDb.folderDao().upsertFolders(cloudFolders.map { LocalEntityMapper.toFolderEntity(userId, it) })
        }

    // --- MUTATIONS: LOCAL ROOM + EXTERNAL .TXT + ENCRYPTED CLOUD FIRESTORE ---

    /**
     * Ultra-fast (~1-2ms) local persistence executed on every keystroke so even the very first
     * and very last typed character survives app minimize or sudden force-close.
     */
    suspend fun saveNoteInstantLocal(
        userId: String,
        note: NoteItem
    ): NoteItem = withContext(Dispatchers.IO) {
        val safeId = sanitizeDocId(note.id)
        val now = System.currentTimeMillis()
        val txtName = note.txtFileName.ifBlank { txtStorage.buildSafeTxtFileName(note.copy(id = safeId)) }
        val updatedNote = note.copy(
            id = safeId,
            txtFileName = txtName,
            updatedAtMillis = now,
            syncedToCloud = false
        )
        localDb.noteDao().upsertNote(LocalEntityMapper.toEntity(userId, updatedNote))
        updatedNote
    }

    suspend fun saveNote(
        userId: String,
        note: NoteItem,
        folderName: String,
        hybridReadableTxt: Boolean,
        syncToCloud: Boolean = true
    ): Result<NoteItem> = withContext(Dispatchers.IO) {
        val safeId = sanitizeDocId(note.id)
        val now = System.currentTimeMillis()
        val key = getActiveKey(userId)

        val txtName = note.txtFileName.ifBlank { txtStorage.buildSafeTxtFileName(note.copy(id = safeId)) }
        val updatedNote = note.copy(
            id = safeId,
            txtFileName = txtName,
            updatedAtMillis = now
        )

        val existingLocal = localDb.noteDao().getNoteById(userId, safeId)
        val alreadySynced = note.syncedToCloud || (existingLocal?.syncedToCloud == true)

        // 1. Save immediately to hardware-encrypted Room DB (always succeeds offline)
        localDb.noteDao().upsertNote(LocalEntityMapper.toEntity(userId, updatedNote))

        // 2. Write external `.txt` file + update atomic recovery journal
        txtStorage.saveNoteAsTxt(updatedNote, folderName, key, hybridReadableTxt)
        val allLocal = LocalEntityMapper.toDomainListFast(localDb.noteDao().getAllNotesSnapshot(userId))
        txtStorage.writeRecoveryJournal(userId, allLocal, key)

        if (!syncToCloud || !isCloudSignedInFor(userId) || cloudQuotaExhausted) {
            return@withContext Result.success(updatedNote)
        }

        // 3. Encrypt payload & push to Cloud Firestore (0 extra server reads for already-synced notes)
        val docPath = "users/$userId/notes/$safeId"
        try {
            val uid = requireUserId()
            check(uid == userId) { "UID pengguna tidak cocok." }

            val rawJson = NotePayloadSerializer.toJson(updatedNote)
            val encrypted = CryptoEngine.encryptE2ee(rawJson, key)
            val cloudPayloadCipher = if (encrypted.ciphertextBase64.length > MAX_CLOUD_CIPHERTEXT_CHARS) {
                // Keep full unlimited note locally & in external .txt; sync compact cloud copy without thumbnails
                val slimNote = updatedNote.copy(imageThumbBase64 = "", canvasThumbBase64 = "")
                CryptoEngine.encryptE2ee(NotePayloadSerializer.toJson(slimNote), key)
            } else {
                encrypted
            }

            val docRef = db.collection("users").document(userId).collection("notes").document(safeId)
            val updateFields = mapOf(
                "encryptedPayload" to cloudPayloadCipher.ciphertextBase64,
                "iv" to cloudPayloadCipher.ivBase64,
                "encryptionVersion" to 1L,
                "noteType" to updatedNote.noteType.name,
                "folderId" to updatedNote.folderId.take(128),
                "colorIndex" to updatedNote.colorIndex.coerceIn(0, 12).toLong(),
                "pinned" to updatedNote.pinned,
                "archived" to updatedNote.archived,
                "trashed" to updatedNote.trashed,
                "hasAudio" to updatedNote.hasAudio,
                "hasImage" to updatedNote.hasImage,
                "hasCanvas" to updatedNote.hasCanvas,
                "reminderAtMillis" to updatedNote.reminderAtMillis.coerceAtLeast(0L),
                "charCount" to updatedNote.totalCharCount.toLong().coerceIn(0L, 50_000_000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val createFields = updateFields + mapOf(
                "userId" to userId,
                "createdAt" to FieldValue.serverTimestamp()
            )

            if (alreadySynced) {
                try {
                    docRef.update(updateFields).await()
                } catch (notFoundOrOther: FirebaseFirestoreException) {
                    if (notFoundOrOther.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        docRef.set(createFields).await()
                    } else {
                        throw notFoundOrOther
                    }
                }
            } else {
                val exists = docRef.get().await().exists()
                if (exists) {
                    docRef.update(updateFields).await()
                } else {
                    docRef.set(createFields).await()
                }
            }

            val syncedNote = updatedNote.copy(syncedToCloud = true)
            localDb.noteDao().upsertNote(LocalEntityMapper.toEntity(userId, syncedNote))
            Result.success(syncedNote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isQuotaExhaustedError(e)) {
                cloudQuotaExhausted = true
            }
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotePermanently(userId: String, noteId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val safeId = sanitizeDocId(noteId)
            localDb.noteDao().deleteNoteById(userId, safeId)
            val allLocalAfter = LocalEntityMapper.toDomainListFast(localDb.noteDao().getAllNotesSnapshot(userId))
            txtStorage.writeRecoveryJournal(userId, allLocalAfter, getActiveKey(userId))

            if (!isCloudSignedInFor(userId) || cloudQuotaExhausted) {
                return@withContext Result.success(Unit)
            }
            val docPath = "users/$userId/notes/$safeId"
            try {
                val uid = requireUserId()
                check(uid == userId) { "UID pengguna tidak cocok." }
                db.collection("users").document(userId).collection("notes").document(safeId).delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) {
                    cloudQuotaExhausted = true
                }
                handleFirestoreError(e, OperationType.DELETE, docPath)
                Result.failure(e)
            }
        }

    suspend fun saveFolder(userId: String, folder: FolderItem): Result<FolderItem> =
        withContext(Dispatchers.IO) {
            val safeId = sanitizeDocId(folder.id.ifBlank { "fld_${System.currentTimeMillis()}" })
            val existedLocallyBefore = localDb.folderDao().getAllFoldersSnapshot(userId).any { it.id == safeId }
            val now = System.currentTimeMillis()
            val updatedFolder = folder.copy(id = safeId, updatedAtMillis = now)
            localDb.folderDao().upsertFolder(LocalEntityMapper.toFolderEntity(userId, updatedFolder))

            if (!isCloudSignedInFor(userId) || cloudQuotaExhausted) {
                return@withContext Result.success(updatedFolder)
            }

            val docPath = "users/$userId/folders/$safeId"
            try {
                val uid = requireUserId()
                check(uid == userId) { "UID pengguna tidak cocok." }

                val key = getActiveKey(userId)
                val encryptedName = CryptoEngine.encryptE2ee(updatedFolder.name.trim(), key)
                val docRef = db.collection("users").document(userId).collection("folders").document(safeId)

                val updateFields = mapOf(
                    "encryptedName" to encryptedName.ciphertextBase64,
                    "iv" to encryptedName.ivBase64,
                    "colorIndex" to updatedFolder.colorIndex.coerceIn(0, 12).toLong(),
                    "sortOrder" to updatedFolder.sortOrder.coerceIn(0, 10000).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val createFields = updateFields + mapOf(
                    "userId" to userId,
                    "createdAt" to FieldValue.serverTimestamp()
                )

                if (existedLocallyBefore) {
                    try {
                        docRef.update(updateFields).await()
                    } catch (notFoundOrOther: FirebaseFirestoreException) {
                        if (notFoundOrOther.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            docRef.set(createFields).await()
                        } else {
                            throw notFoundOrOther
                        }
                    }
                } else {
                    val exists = docRef.get().await().exists()
                    if (exists) {
                        docRef.update(updateFields).await()
                    } else {
                        docRef.set(createFields).await()
                    }
                }
                Result.success(updatedFolder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) {
                    cloudQuotaExhausted = true
                }
                handleFirestoreError(e, OperationType.WRITE, docPath)
                Result.failure(e)
            }
        }

    suspend fun deleteFolder(userId: String, folderId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val safeId = sanitizeDocId(folderId)
            localDb.folderDao().deleteFolderById(userId, safeId)
            if (!isCloudSignedInFor(userId) || cloudQuotaExhausted) {
                return@withContext Result.success(Unit)
            }
            val docPath = "users/$userId/folders/$safeId"
            try {
                val uid = requireUserId()
                check(uid == userId) { "UID pengguna tidak cocok." }
                db.collection("users").document(userId).collection("folders").document(safeId).delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isQuotaExhaustedError(e)) {
                    cloudQuotaExhausted = true
                }
                handleFirestoreError(e, OperationType.DELETE, docPath)
                Result.failure(e)
            }
        }

    /**
     * Runs automatic recovery from external `.txt` E2EE blocks and the crash-recovery journal,
     * restoring any recovered notes into the encrypted Room DB and syncing back to Cloud Firestore.
     */
    suspend fun runAutoRecovery(
        userId: String,
        folders: Map<String, FolderItem>,
        hybridReadableTxt: Boolean,
        syncToCloud: Boolean
    ): RecoveryReport = withContext(Dispatchers.IO) {
        val existingIds = localDb.noteDao().getAllNotesSnapshot(userId).map { it.id }.toSet()
        val key = getActiveKey(userId)
        val (recoveredNotes, report) = txtStorage.recoverNotes(userId, existingIds, key)
        recoveredNotes.forEach { note ->
            saveNote(
                userId = userId,
                note = note,
                folderName = folders[note.folderId]?.name.orEmpty(),
                hybridReadableTxt = hybridReadableTxt,
                syncToCloud = syncToCloud
            )
        }
        preferences.recordRecoveryTimestamp(report.timestampMillis)
        report
    }

    fun getExternalTxtFolderPath(): String = txtStorage.getExternalFolderDisplayPath()

    fun countLocalTxtFiles(): Int = txtStorage.countStoredTxtFiles()

    suspend fun countLocalTxtFilesAsync(): Int = withContext(Dispatchers.IO) {
        txtStorage.countStoredTxtFiles()
    }

    suspend fun performBackgroundHealthMaintenance() {
        txtStorage.pruneStaleTempFiles()
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "")
        return cleaned.take(100).ifBlank { "nv_${System.currentTimeMillis()}" }
    }
}
