package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.data.model.OperationType
import com.example.data.model.handleFirestoreError
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

enum class AccessGrantStatus {
    PENDING,
    APPROVED,
    REVOKED;

    companion object {
        fun fromRaw(raw: String?): AccessGrantStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class AccessGrantDoc(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val uid: String = "",
    val status: String = AccessGrantStatus.PENDING.name,
    val note: String = "",
    val grantedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): AccessGrantStatus = AccessGrantStatus.fromRaw(status)
}

sealed interface UserAccessState {
    data object Checking : UserAccessState
    data class Granted(val isOwnerAdmin: Boolean, val email: String) : UserAccessState
    data class NotRequested(val email: String) : UserAccessState
    data class Pending(val email: String, val note: String) : UserAccessState
    data class Revoked(val email: String, val note: String) : UserAccessState
    data class Error(val email: String, val message: String) : UserAccessState
}

/**
 * Owner-controlled Google account access repository backed by Firestore `/allowed_users/{email}`.
 * Only [OWNER_ADMIN_EMAIL] can approve, revoke, or remove other Google accounts.
 */
class AccessControlRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val OWNER_ADMIN_EMAIL = "saputragadel@gmail.com"
        private const val COLLECTION_ALLOWED_USERS = "allowed_users"
        private val EMAIL_REGEX = Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$")

        fun normalizeEmail(raw: String?): String = raw.orEmpty().trim().lowercase(Locale.ROOT)

        fun isValidEmail(raw: String?): Boolean {
            val normalized = normalizeEmail(raw)
            return normalized.length in 5..128 && EMAIL_REGEX.matches(normalized)
        }

        fun isOwnerAdmin(email: String?): Boolean = normalizeEmail(email) == OWNER_ADMIN_EMAIL
    }

    fun observeMyAccessState(rawEmail: String?): Flow<UserAccessState> = flow {
        val email = normalizeEmail(rawEmail)
        if (!isValidEmail(email)) {
            emit(UserAccessState.Error(email, "Email akun Google tidak valid."))
            return@flow
        }
        if (isOwnerAdmin(email)) {
            emit(UserAccessState.Granted(isOwnerAdmin = true, email = email))
            return@flow
        }

        val path = "$COLLECTION_ALLOWED_USERS/$email"
        emit(UserAccessState.Checking)
        emitAll(
            db.collection(COLLECTION_ALLOWED_USERS)
                .document(email)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        UserAccessState.NotRequested(email)
                    } else {
                        val doc = snapshot.toObject(
                            AccessGrantDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        when (doc?.resolvedStatus()) {
                            AccessGrantStatus.APPROVED ->
                                UserAccessState.Granted(isOwnerAdmin = false, email = email)
                            AccessGrantStatus.REVOKED ->
                                UserAccessState.Revoked(email = email, note = doc.note)
                            else ->
                                UserAccessState.Pending(email = email, note = doc?.note.orEmpty())
                        }
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    if (root is Exception) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    val message = when {
                        firestoreError?.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
                            "Tidak ada koneksi internet untuk memverifikasi izin akses."
                        firestoreError?.code == FirebaseFirestoreException.Code.NOT_FOUND &&
                            firestoreError.message?.contains("database", ignoreCase = true) == true &&
                            firestoreError.message?.contains("does not exist", ignoreCase = true) == true ->
                            "Instance database Firebase belum tersedia. Buat ulang database di Firebase Console dengan ID yang sama agar aplikasi dapat mengisi struktur otomatis."
                        firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                            "Akses belum diizinkan oleh admin ($OWNER_ADMIN_EMAIL)."
                        else -> root.localizedMessage ?: "Gagal memeriksa status izin akses."
                    }
                    emit(UserAccessState.Error(email = email, message = message))
                }
        )
    }

    suspend fun requestAccess(
        rawEmail: String,
        displayName: String,
        uid: String,
        note: String
    ): Result<Unit> {
        val email = normalizeEmail(rawEmail)
        val path = "$COLLECTION_ALLOWED_USERS/$email"
        return try {
            require(isValidEmail(email)) { "Format email tidak valid." }
            require(!isOwnerAdmin(email)) { "Akun pemilik sudah memiliki akses penuh." }
            require(uid.isNotBlank() && uid.length <= 128) { "UID pengguna tidak valid." }

            val payload = mapOf(
                "email" to email,
                "displayName" to displayName.trim().take(120),
                "uid" to uid.trim().take(128),
                "status" to AccessGrantStatus.PENDING.name,
                "note" to note.trim().take(240),
                "grantedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_ALLOWED_USERS).document(email).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllGrants(): Flow<List<AccessGrantDoc>> =
        db.collection(COLLECTION_ALLOWED_USERS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AccessGrantDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<AccessGrantDoc>(
                        { grant ->
                            when (grant.resolvedStatus()) {
                                AccessGrantStatus.PENDING -> 0
                                AccessGrantStatus.APPROVED -> 1
                                AccessGrantStatus.REVOKED -> 2
                            }
                        },
                        { -(it.updatedAt?.seconds ?: 0L) },
                        { it.email }
                    )
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                if (root is Exception) {
                    handleFirestoreError(root, OperationType.LIST, COLLECTION_ALLOWED_USERS)
                }
                emit(emptyList())
            }

    suspend fun setUserAccessStatus(
        targetRawEmail: String,
        status: AccessGrantStatus,
        displayName: String = "",
        note: String = ""
    ): Result<Unit> {
        val email = normalizeEmail(targetRawEmail)
        val path = "$COLLECTION_ALLOWED_USERS/$email"
        return try {
            require(isValidEmail(email)) { "Masukkan alamat email Google yang valid." }
            require(!isOwnerAdmin(email)) { "$OWNER_ADMIN_EMAIL adalah pemilik utama (selalu diizinkan)." }
            require(status == AccessGrantStatus.APPROVED || status == AccessGrantStatus.REVOKED) {
                "Status harus APPROVED atau REVOKED."
            }

            val docRef = db.collection(COLLECTION_ALLOWED_USERS).document(email)
            val existingSnap = docRef.get().await()
            val cleanName = displayName.trim().take(120)
            val cleanNote = note.trim().take(240)

            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "status" to status.name,
                    "grantedBy" to OWNER_ADMIN_EMAIL,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanName.isNotEmpty()) {
                    updates["displayName"] = cleanName
                }
                if (cleanNote.isNotEmpty()) {
                    updates["note"] = cleanNote
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "email" to email,
                    "displayName" to cleanName,
                    "uid" to "",
                    "status" to status.name,
                    "note" to cleanNote,
                    "grantedBy" to OWNER_ADMIN_EMAIL,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Ensures the owner record `/allowed_users/saputragadel@gmail.com` exists whenever the
     * super admin signs in. If the Firestore database contents were cleared to start fresh,
     * this automatically recreates the `allowed_users` collection with the exact same schema.
     */
    suspend fun ensureOwnerRegistryBootstrapped(
        uid: String,
        displayName: String
    ): Result<Boolean> {
        val path = "$COLLECTION_ALLOWED_USERS/$OWNER_ADMIN_EMAIL"
        return try {
            require(uid.isNotBlank() && uid.length <= 128) { "UID admin tidak valid." }
            val docRef = db.collection(COLLECTION_ALLOWED_USERS).document(OWNER_ADMIN_EMAIL)
            val snap = docRef.get(Source.SERVER).await()
            if (snap.exists()) {
                return Result.success(false)
            }
            val payload = mapOf(
                "email" to OWNER_ADMIN_EMAIL,
                "displayName" to displayName.trim().ifBlank { "Pemilik Utama" }.take(120),
                "uid" to uid.trim().take(128),
                "status" to AccessGrantStatus.APPROVED.name,
                "note" to "Pemilik Utama (Admin Tetap)",
                "grantedBy" to OWNER_ADMIN_EMAIL,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGrant(targetRawEmail: String): Result<Unit> {
        val email = normalizeEmail(targetRawEmail)
        val path = "$COLLECTION_ALLOWED_USERS/$email"
        return try {
            require(isValidEmail(email)) { "Email tidak valid." }
            require(!isOwnerAdmin(email)) { "Pemilik utama tidak dapat dihapus." }
            db.collection(COLLECTION_ALLOWED_USERS).document(email).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
