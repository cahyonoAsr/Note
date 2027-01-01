package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NotaAiService
import com.example.data.ai.ReaderSection
import com.example.data.export.ExportResult
import com.example.data.export.NoteExportManager
import com.example.data.model.ChecklistItem
import com.example.data.model.ExportFormat
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import com.example.data.model.NoteSection
import com.example.data.model.NoteType
import com.example.data.model.RecoveryReport
import com.example.data.model.SyncState
import com.example.data.remote.NotaVaultRepository
import com.example.media.PendingSharedImages
import com.example.security.VaultPreferences
import com.example.security.VaultSettings
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface ActiveScreen {
    data object Home : ActiveScreen
    data object Editor : ActiveScreen
    data object Canvas : ActiveScreen
    data object RecoveryExport : ActiveScreen
    data object Settings : ActiveScreen
    data object AdminAccess : ActiveScreen
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val label: String) : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class ReaderChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val engineLabel: String = ""
)

data class NotaVaultUiState(
    val activeScreen: ActiveScreen = ActiveScreen.Home,
    val selectedSection: NoteSection = NoteSection.NOTES,
    val selectedFolderId: String? = null,
    val searchQuery: String = "",
    val smartSearchMatchedIds: List<String>? = null,
    val smartSearchReasoning: String = "",
    val isSmartSearching: Boolean = false,
    val syncState: SyncState = SyncState.IDLE,
    val syncErrorMessage: String? = null,
    val needsPassphraseUnlock: Boolean = false,
    val editingNote: NoteItem? = null,
    val aiTaskState: AiTaskState = AiTaskState.Idle,
    val readerMessages: List<ReaderChatMessage> = emptyList(),
    val isReaderThinking: Boolean = false,
    val downloadedLangCodes: Set<String> = emptySet(),
    val isDownloadingLangPack: Boolean = false,
    val lastRecoveryReport: RecoveryReport? = null,
    val isRecovering: Boolean = false,
    val pendingExportResult: ExportResult? = null,
    val snackbarMessage: String? = null,
    val storedTxtCount: Int = 0,
    val hasLoadedLocalNotes: Boolean = false
)

/**
 * Slim UI slice consumed exclusively by HomeScreen so keystrokes inside NoteEditorScreen
 * never recompose the permanently mounted HomeScreen behind the editor.
 */
data class HomeUiSlice(
    val selectedSection: NoteSection = NoteSection.NOTES,
    val selectedFolderId: String? = null,
    val searchQuery: String = "",
    val smartSearchMatchedIds: List<String>? = null,
    val smartSearchReasoning: String = "",
    val isSmartSearching: Boolean = false,
    val syncState: SyncState = SyncState.IDLE,
    val needsPassphraseUnlock: Boolean = false,
    val readerMessages: List<ReaderChatMessage> = emptyList(),
    val isReaderThinking: Boolean = false,
    val snackbarMessage: String? = null,
    val storedTxtCount: Int = 0,
    val hasLoadedLocalNotes: Boolean = false
)

class NotaVaultViewModel(
    private val repository: NotaVaultRepository,
    private val aiService: NotaAiService,
    private val exportManager: NoteExportManager,
    private val preferences: VaultPreferences,
    private val currentUserId: String,
    private val displayName: String,
    val isCloudMode: Boolean = true
) : ViewModel() {

    companion object {
        private const val TAG = "NotaVaultVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    private val _uiState = MutableStateFlow(NotaVaultUiState())
    val uiState: StateFlow<NotaVaultUiState> = _uiState.asStateFlow()

    val homeUiState: StateFlow<HomeUiSlice> = _uiState
        .map { state ->
            HomeUiSlice(
                selectedSection = state.selectedSection,
                selectedFolderId = state.selectedFolderId,
                searchQuery = state.searchQuery,
                smartSearchMatchedIds = state.smartSearchMatchedIds,
                smartSearchReasoning = state.smartSearchReasoning,
                isSmartSearching = state.isSmartSearching,
                syncState = state.syncState,
                needsPassphraseUnlock = state.needsPassphraseUnlock,
                readerMessages = state.readerMessages,
                isReaderThinking = state.isReaderThinking,
                snackbarMessage = state.snackbarMessage,
                storedTxtCount = state.storedTxtCount,
                hasLoadedLocalNotes = state.hasLoadedLocalNotes
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = HomeUiSlice()
        )

    /**
     * Locks each existing note's visual sort timestamp the first time it is seen in this app session.
     * Edited notes stay in their exact position while the app is open or merely in the background,
     * and move to the very top only when the app is closed and reopened.
     */
    private val sessionSortTimestamps = HashMap<String, Long>()
    private val sessionSortResetTick = MutableStateFlow(0)
    @Volatile
    private var pendingReorderOnClose = false

    val settings: StateFlow<VaultSettings> = preferences.observeSettings(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = VaultSettings()
        )

    val folders: StateFlow<List<FolderItem>> = repository.observeLocalFolders(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val allNotes: StateFlow<List<NoteItem>> = repository.observeLocalNotes(currentUserId)
        .onEach {
            if (!_uiState.value.hasLoadedLocalNotes) {
                _uiState.update { state -> state.copy(hasLoadedLocalNotes = true) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private data class NoteFilterState(
        val selectedSection: NoteSection,
        val selectedFolderId: String?,
        val searchQuery: String,
        val smartSearchMatchedIds: List<String>?
    )

    private val filterStateFlow = _uiState
        .map {
            NoteFilterState(
                selectedSection = it.selectedSection,
                selectedFolderId = it.selectedFolderId,
                searchQuery = it.searchQuery,
                smartSearchMatchedIds = it.smartSearchMatchedIds
            )
        }
        .distinctUntilChanged()

    /**
     * Filtered & sorted list of notes for the active drawer section, folder, and search/smart-search query.
     * Computed on Dispatchers.Default and isolated from editingNote keystrokes for 60/120fps typing & animations.
     */
    val visibleNotes: StateFlow<List<NoteItem>> = combine(
        allNotes,
        filterStateFlow,
        settings,
        sessionSortResetTick
    ) { notes, filter, prefs, _ ->
        val lockedTimestamps = synchronized(sessionSortTimestamps) {
            notes.forEach { note ->
                sessionSortTimestamps.putIfAbsent(note.id, note.updatedAtMillis)
            }
            HashMap(sessionSortTimestamps)
        }

        val base = when (filter.selectedSection) {
            NoteSection.NOTES -> notes.filter { !it.archived && !it.trashed }
            NoteSection.REMINDERS -> notes.filter { !it.trashed && (it.reminderAtMillis > 0L || it.pinned) }
            NoteSection.FOLDER -> notes.filter { !it.trashed && it.folderId == filter.selectedFolderId }
            NoteSection.ARCHIVE -> notes.filter { it.archived && !it.trashed }
            NoteSection.TRASH -> notes.filter { it.trashed }
        }

        val searched = when {
            filter.smartSearchMatchedIds != null -> {
                val orderMap = filter.smartSearchMatchedIds.withIndex().associate { it.value to it.index }
                base.filter { it.id in orderMap }.sortedBy { orderMap[it.id] ?: Int.MAX_VALUE }
            }
            filter.searchQuery.isNotBlank() -> {
                val q = filter.searchQuery.trim().lowercase()
                base.filter { note ->
                    note.searchablePlaintext.lowercase().contains(q)
                }
            }
            else -> base
        }

        if (filter.smartSearchMatchedIds != null) {
            searched
        } else {
            searched.sortedWith(
                compareByDescending<NoteItem> { it.pinned }
                    .thenComparator { a, b ->
                        val effectiveA = lockedTimestamps[a.id] ?: a.updatedAtMillis
                        val effectiveB = lockedTimestamps[b.id] ?: b.updatedAtMillis
                        val cmp = if (prefs.sortByNewest) {
                            effectiveB.compareTo(effectiveA)
                        } else {
                            effectiveA.compareTo(effectiveB)
                        }
                        if (cmp != 0) cmp else a.id.compareTo(b.id)
                    }
            )
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private var cloudNotesJob: Job? = null
    private var cloudFoldersJob: Job? = null
    private var aiJob: Job? = null
    private var debouncedLocalTxtJob: Job? = null
    private var debouncedFullSyncJob: Job? = null
    private var hasNotifiedQuotaLimit = false
    private var openedNoteSnapshot: NoteItem? = null
    private val instantSaveChannel = Channel<NoteItem>(Channel.CONFLATED)

    init {
        startInstantKeystrokeSaver()
        bootstrapVault()
    }

    private fun startInstantKeystrokeSaver() {
        viewModelScope.launch(Dispatchers.IO) {
            for (draft in instantSaveChannel) {
                withContext(NonCancellable) {
                    runCatching {
                        repository.saveNoteInstantLocal(currentUserId, draft)
                    }.onFailure { err ->
                        Log.w(TAG, "Instant local autosave warning", err)
                    }
                }
            }
        }
    }

    private fun bootstrapVault() {
        // Prioritize instant vault key derivation on Dispatchers.Default while Room streams local notes immediately
        viewModelScope.launch {
            if (!isCloudMode) {
                repository.initializeVaultKey(currentUserId, displayName)
                if (folders.value.isEmpty()) {
                    seedDefaultFolders()
                }
                _uiState.update {
                    it.copy(
                        syncState = SyncState.OFFLINE_LOCAL,
                        syncErrorMessage = null
                    )
                }
            } else {
                _uiState.update { it.copy(syncState = SyncState.SYNCING) }
                val keyResult = repository.initializeVaultKey(currentUserId, displayName)
                keyResult.onSuccess { matched ->
                    if (!matched) {
                        _uiState.update {
                            it.copy(
                                needsPassphraseUnlock = true,
                                syncState = SyncState.IDLE
                            )
                        }
                    } else {
                        if (repository.consumeCloudProfileAutoCreatedFlag()) {
                            _uiState.update {
                                it.copy(
                                    snackbarMessage = "Struktur database cloud baru telah dibuat otomatis."
                                )
                            }
                        }
                        startCloudRealtimeSync()
                    }
                }.onFailure { err ->
                    val isQuota = repository.isQuotaExhaustedError(err) || repository.isCloudQuotaExhausted()
                    val isDbMissing = repository.isDatabaseMissingError(err)
                    Log.w(TAG, "Vault init cloud fallback to offline encrypted mode", err)
                    _uiState.update {
                        it.copy(
                            syncState = SyncState.OFFLINE_LOCAL,
                            syncErrorMessage = when {
                                isDbMissing ->
                                    "Instance database Firebase belum dibuat. Buat ulang database di Firebase Console dengan ID yang sama agar aplikasi otomatis mengisi strukturnya."
                                isQuota ->
                                    "Kuota harian database cloud habis. Mode offline terenkripsi aktif hingga kuota direset besok."
                                else ->
                                    "Mode offline terenkripsi aktif (${err.localizedMessage ?: "cek koneksi"})."
                            },
                            snackbarMessage = when {
                                isDbMissing ->
                                    "Database Firebase belum tersedia; mode lokal terenkripsi aktif sementara."
                                isQuota && !hasNotifiedQuotaLimit -> {
                                    hasNotifiedQuotaLimit = true
                                    "Kuota harian cloud penuh; catatan tetap tersimpan aman secara lokal & .txt."
                                }
                                else -> it.snackbarMessage
                            }
                        )
                    }
                }
            }
        }

        // Defer non-critical maintenance (disk scan, ML Kit model check, stale temp cleanup) after first frames render
        viewModelScope.launch(Dispatchers.IO) {
            delay(650L)
            refreshTxtCounter()
            refreshDownloadedLangPacks()
            runCatching { repository.performBackgroundHealthMaintenance() }
        }
    }

    private fun startCloudRealtimeSync() {
        if (repository.isCloudQuotaExhausted()) {
            _uiState.update {
                it.copy(
                    syncState = SyncState.OFFLINE_LOCAL,
                    syncErrorMessage = "Kuota harian database cloud habis. Mode offline terenkripsi aktif hingga kuota direset besok."
                )
            }
            return
        }
        cloudFoldersJob?.cancel()
        cloudNotesJob?.cancel()

        cloudFoldersJob = viewModelScope.launch {
            repository.observeCloudFolders(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    val isQuota = repository.isQuotaExhaustedError(rootError) || repository.isCloudQuotaExhausted()
                    Log.w(TAG, "Cloud folders sync error", rootError)
                    _uiState.update {
                        it.copy(
                            syncState = if (isQuota) SyncState.OFFLINE_LOCAL else SyncState.ERROR,
                            syncErrorMessage = if (isQuota) {
                                "Kuota harian database cloud habis. Mode offline terenkripsi aktif."
                            } else {
                                rootError.message ?: "Gagal menyinkronkan folder."
                            }
                        )
                    }
                }
                .collect { remoteFolders ->
                    if (remoteFolders.isEmpty() && folders.value.isEmpty()) {
                        seedDefaultFolders()
                    } else {
                        repository.mergeCloudFoldersToLocal(currentUserId, remoteFolders)
                    }
                }
        }

        cloudNotesJob = viewModelScope.launch {
            repository.observeCloudNotes(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    val isQuota = repository.isQuotaExhaustedError(rootError) || repository.isCloudQuotaExhausted()
                    Log.w(TAG, "Cloud notes sync error", rootError)
                    _uiState.update {
                        it.copy(
                            syncState = if (isQuota) SyncState.OFFLINE_LOCAL else SyncState.ERROR,
                            syncErrorMessage = if (isQuota) {
                                "Kuota harian database cloud habis. Mode offline terenkripsi aktif."
                            } else {
                                rootError.message ?: "Gagal menyinkronkan catatan."
                            },
                            snackbarMessage = if (isQuota && !hasNotifiedQuotaLimit) {
                                hasNotifiedQuotaLimit = true
                                "Kuota harian cloud penuh; catatan tetap tersimpan aman secara lokal & .txt."
                            } else it.snackbarMessage
                        )
                    }
                }
                .collect { remoteNotes ->
                    val folderMap = folders.value.associateBy { it.id }
                    repository.mergeCloudNotesToLocal(
                        userId = currentUserId,
                        cloudNotes = remoteNotes,
                        folders = folderMap,
                        hybridReadableTxt = settings.value.hybridReadableTxt
                    )
                    val txtCount = repository.countLocalTxtFilesAsync()
                    _uiState.update {
                        it.copy(
                            syncState = SyncState.SYNCED,
                            syncErrorMessage = null,
                            storedTxtCount = txtCount
                        )
                    }
                }
        }
    }

    private suspend fun seedDefaultFolders() {
        val defaults = listOf(
            FolderItem(id = "fld_inspirasi", name = "Inspirasi", colorIndex = 2, sortOrder = 0),
            FolderItem(id = "fld_kantor", name = "Kantor", colorIndex = 6, sortOrder = 1),
            FolderItem(id = "fld_pribadi", name = "Pribadi", colorIndex = 4, sortOrder = 2)
        )
        defaults.forEach { repository.saveFolder(currentUserId, it) }
    }

    fun unlockWithPassphrase(passphrase: String) {
        viewModelScope.launch {
            val res = repository.unlockVaultWithPassphrase(currentUserId, passphrase)
            res.onSuccess { valid ->
                if (valid) {
                    _uiState.update {
                        it.copy(
                            needsPassphraseUnlock = false,
                            snackbarMessage = "Brankas E2EE berhasil dibuka."
                        )
                    }
                    startCloudRealtimeSync()
                } else {
                    _uiState.update {
                        it.copy(snackbarMessage = "Frasa sandi E2EE tidak cocok. Coba lagi.")
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = err.localizedMessage ?: "Gagal memverifikasi frasa sandi.")
                }
            }
        }
    }

    fun updateVaultPassphrase(newPassphrase: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(syncState = SyncState.SYNCING) }
            val res = repository.updateVaultPassphrase(currentUserId, newPassphrase)
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        syncState = SyncState.SYNCED,
                        snackbarMessage = if (newPassphrase.isBlank()) {
                            "Frasa sandi kustom dihapus (kunci E2EE akun aktif)."
                        } else {
                            "Frasa sandi E2EE diperbarui & semua catatan dienkripsi ulang."
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        syncState = SyncState.ERROR,
                        snackbarMessage = "Gagal memperbarui frasa sandi: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    // --- NAVIGATION ---

    fun selectSection(section: NoteSection, folderId: String? = null) {
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.Home,
                selectedSection = section,
                selectedFolderId = folderId,
                smartSearchMatchedIds = null,
                smartSearchReasoning = ""
            )
        }
    }

    fun openScreen(screen: ActiveScreen) {
        _uiState.update {
            it.copy(activeScreen = screen)
        }
        refreshTxtCounter()
    }

    fun navigateBackToHome() {
        aiJob?.cancel()
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        openedNoteSnapshot = null
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.Home,
                editingNote = null,
                aiTaskState = AiTaskState.Idle
            )
        }
    }

    fun openNoteForEditing(note: NoteItem) {
        openedNoteSnapshot = note
        // Guarantee the note's original session timestamp stays locked so editing never shifts its card slot
        synchronized(sessionSortTimestamps) {
            sessionSortTimestamps.putIfAbsent(note.id, note.updatedAtMillis)
        }
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.Editor,
                editingNote = note,
                aiTaskState = AiTaskState.Idle,
                readerMessages = emptyList()
            )
        }
    }

    /**
     * Marks that the user is explicitly closing the app (e.g. pressing Back on Home).
     * The locked session order resets only once the Activity stops/destroys so edited notes
     * never jump while visible and appear at the top on the next app launch.
     */
    fun onAppClosing() {
        pendingReorderOnClose = true
    }

    /**
     * Called on ON_STOP: flushes any active draft to disk.
     * Does NOT reorder notes when merely going to background — only resets the session sort lock
     * when the app is actually closing (isFinishing or explicit Back exit from Home).
     */
    fun onActivityStopped(isFinishing: Boolean) {
        flushEditingNoteOnBackground()
        if (isFinishing || pendingReorderOnClose) {
            pendingReorderOnClose = false
            synchronized(sessionSortTimestamps) {
                sessionSortTimestamps.clear()
            }
            sessionSortResetTick.update { it + 1 }
        }
    }

    fun createNewNote(type: NoteType) {
        openedNoteSnapshot = null
        val currentFolder = if (_uiState.value.selectedSection == NoteSection.FOLDER) {
            _uiState.value.selectedFolderId.orEmpty()
        } else ""

        val initialChecklist = if (type == NoteType.CHECKLIST) {
            listOf(ChecklistItem(text = "", checked = false))
        } else emptyList()

        val fresh = NoteItem(
            id = "nv_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            noteType = type,
            folderId = currentFolder,
            checklist = initialChecklist,
            createdAtMillis = System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )
        _uiState.update {
            it.copy(
                activeScreen = if (type == NoteType.CANVAS) ActiveScreen.Canvas else ActiveScreen.Editor,
                editingNote = fresh,
                aiTaskState = AiTaskState.Idle
            )
        }
    }

    private fun NoteItem.hasPersistableContent(): Boolean =
        title.isNotBlank() ||
            content.isNotBlank() ||
            checklist.any { it.text.isNotBlank() } ||
            hasAudio ||
            hasImage ||
            hasCanvas

    fun updateEditingNoteDraft(transform: (NoteItem) -> NoteItem) {
        var latestDraft: NoteItem? = null
        _uiState.update { state ->
            val current = state.editingNote ?: return@update state
            val updated = transform(current)
            latestDraft = updated
            state.copy(editingNote = updated)
        }
        val draftToSave = latestDraft ?: return
        if (draftToSave.hasPersistableContent()) {
            // Tier 1: Zero-debounce instant SQLite WAL persistence from the 1st typed character to the very last
            instantSaveChannel.trySend(draftToSave)
            // Tier 2: Background .txt + recovery journal + cloud sync after brief typing pause
            scheduleDebouncedFullSync(draftToSave)
        }
    }

    private fun scheduleDebouncedFullSync(draft: NoteItem) {
        debouncedLocalTxtJob?.cancel()
        debouncedLocalTxtJob = viewModelScope.launch {
            delay(1500L)
            persistNoteInBackground(draft, allowCloudSync = false)
        }
        if (isCloudMode && settings.value.autoSyncCloud && !repository.isCloudQuotaExhausted()) {
            debouncedFullSyncJob?.cancel()
            debouncedFullSyncJob = viewModelScope.launch {
                delay(10_000L)
                persistNoteInBackground(draft, allowCloudSync = true)
            }
        }
    }

    /**
     * Immediately flushes any in-progress draft when the app is paused, minimized, or about to be closed,
     * ensuring even the very last typed character is persisted to Room, .txt, and cloud.
     */
    fun flushEditingNoteOnBackground() {
        val draft = _uiState.value.editingNote ?: return
        if (!draft.hasPersistableContent()) return
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        instantSaveChannel.trySend(draft)
        val cleaned = draft.copy(checklist = draft.checklist.filter { it.text.isNotBlank() })
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            runCatching {
                repository.saveNoteInstantLocal(currentUserId, cleaned)
            }
            persistNoteInBackground(cleaned)
        }
    }

    fun saveEditingNoteAndClose() {
        aiJob?.cancel()
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        val draft = _uiState.value.editingNote ?: run {
            navigateBackToHome()
            return
        }
        if (!draft.hasPersistableContent()) {
            navigateBackToHome()
            return
        }

        val cleaned = draft.copy(
            checklist = draft.checklist.filter { it.text.isNotBlank() }
        )

        if (openedNoteSnapshot != null && cleaned == openedNoteSnapshot) {
            navigateBackToHome()
            return
        }
        openedNoteSnapshot = null

        // Immediately transition UI back to Home on frame 0 so back navigation never stutters or waits for I/O
        _uiState.update {
            it.copy(
                activeScreen = ActiveScreen.Home,
                editingNote = null,
                aiTaskState = AiTaskState.Idle,
                syncState = if (isCloudMode && settings.value.autoSyncCloud && !repository.isCloudQuotaExhausted()) {
                    SyncState.SYNCING
                } else {
                    SyncState.OFFLINE_LOCAL
                }
            )
        }

        // Persist Room + .txt + Recovery Journal + Cloud asynchronously with NonCancellable guarantee
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            persistNoteInBackground(cleaned)
        }
    }

    fun saveEditingNoteInPlace() {
        val draft = _uiState.value.editingNote ?: return
        if (!draft.hasPersistableContent()) return
        instantSaveChannel.trySend(draft)
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            persistNoteInBackground(draft)
        }
    }

    private suspend fun persistNoteInBackground(
        note: NoteItem,
        allowCloudSync: Boolean = true
    ) {
        val folderName = folders.value.firstOrNull { it.id == note.folderId }?.name.orEmpty()
        val prefs = settings.value
        val shouldCloudSync = allowCloudSync &&
            isCloudMode &&
            prefs.autoSyncCloud &&
            !repository.isCloudQuotaExhausted()
        val result = repository.saveNote(
            userId = currentUserId,
            note = note,
            folderName = folderName,
            hybridReadableTxt = prefs.hybridReadableTxt,
            syncToCloud = shouldCloudSync
        )
        result.onSuccess { saved ->
            val txtCount = repository.countLocalTxtFilesAsync()
            _uiState.update { state ->
                state.copy(
                    syncState = if (shouldCloudSync && saved.syncedToCloud) SyncState.SYNCED else SyncState.OFFLINE_LOCAL,
                    storedTxtCount = txtCount
                )
            }
        }.onFailure { err ->
            val isQuota = repository.isQuotaExhaustedError(err) || repository.isCloudQuotaExhausted()
            val txtCount = repository.countLocalTxtFilesAsync()
            _uiState.update { state ->
                state.copy(
                    syncState = SyncState.OFFLINE_LOCAL,
                    syncErrorMessage = if (isQuota) {
                        "Kuota harian database cloud habis. Mode offline terenkripsi aktif hingga kuota direset besok."
                    } else state.syncErrorMessage,
                    storedTxtCount = txtCount,
                    snackbarMessage = if (isQuota && !hasNotifiedQuotaLimit) {
                        hasNotifiedQuotaLimit = true
                        "Kuota harian cloud penuh; catatan disimpan terenkripsi lokal & .txt."
                    } else state.snackbarMessage
                )
            }
        }
    }

    private fun persistNote(note: NoteItem, closeEditorAfter: Boolean) {
        val nextSyncState = if (isCloudMode && settings.value.autoSyncCloud && !repository.isCloudQuotaExhausted()) {
            SyncState.SYNCING
        } else {
            SyncState.OFFLINE_LOCAL
        }
        if (closeEditorAfter) {
            _uiState.update {
                it.copy(
                    activeScreen = ActiveScreen.Home,
                    editingNote = null,
                    aiTaskState = AiTaskState.Idle,
                    syncState = nextSyncState
                )
            }
        } else {
            _uiState.update { it.copy(syncState = nextSyncState) }
        }
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            persistNoteInBackground(note)
        }
    }

    fun quickTogglePin(note: NoteItem) {
        persistNote(note.copy(pinned = !note.pinned), closeEditorAfter = false)
    }

    fun quickToggleArchive(note: NoteItem) {
        persistNote(note.copy(archived = !note.archived, pinned = false), closeEditorAfter = false)
    }

    fun moveNoteToTrash(note: NoteItem) {
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        persistNote(note.copy(trashed = true, pinned = false), closeEditorAfter = true)
    }

    fun restoreNoteFromTrash(note: NoteItem) {
        persistNote(note.copy(trashed = false), closeEditorAfter = false)
    }

    fun deleteNotePermanently(noteId: String) {
        viewModelScope.launch {
            repository.deleteNotePermanently(currentUserId, noteId)
            _uiState.update {
                it.copy(
                    editingNote = if (it.editingNote?.id == noteId) null else it.editingNote,
                    activeScreen = if (it.editingNote?.id == noteId) ActiveScreen.Home else it.activeScreen,
                    snackbarMessage = "Catatan dihapus permanen."
                )
            }
        }
    }

    // --- FOLDERS ---

    fun createFolder(name: String, colorIndex: Int = 1) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val newFolder = FolderItem(
                id = "fld_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                name = trimmed,
                colorIndex = colorIndex,
                sortOrder = folders.value.size
            )
            repository.saveFolder(currentUserId, newFolder)
                .onSuccess {
                    _uiState.update { it.copy(snackbarMessage = "Folder \"$trimmed\" dibuat.") }
                }
                .onFailure {
                    _uiState.update { it.copy(snackbarMessage = "Folder disimpan lokal; sync cloud tertunda.") }
                }
        }
    }

    fun renameFolder(folder: FolderItem, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            repository.saveFolder(currentUserId, folder.copy(name = trimmed))
            _uiState.update { it.copy(snackbarMessage = "Nama folder diperbarui.") }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(currentUserId, folderId)
            if (_uiState.value.selectedFolderId == folderId) {
                selectSection(NoteSection.NOTES)
            }
            _uiState.update { it.copy(snackbarMessage = "Folder dihapus.") }
        }
    }

    // --- SEARCH & SMART DOCUMENT VISUAL SEARCH ---

    fun updateSearchQuery(query: String) {
        _uiState.update {
            it.copy(
                searchQuery = query,
                smartSearchMatchedIds = if (query.isBlank()) null else it.smartSearchMatchedIds,
                smartSearchReasoning = if (query.isBlank()) "" else it.smartSearchReasoning
            )
        }
    }

    fun clearSmartSearch() {
        _uiState.update {
            it.copy(
                smartSearchMatchedIds = null,
                smartSearchReasoning = "",
                isSmartSearching = false
            )
        }
    }

    fun runSmartVisualSearch(queryText: String, queryBitmap: Bitmap?) {
        val pool = allNotes.value.filter { !it.trashed }
        if (pool.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada catatan untuk dicari.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSmartSearching = true) }
            try {
                val offlineOnly = settings.value.offlineAiOnly
                val result = aiService.smartVisualSearch(queryText, queryBitmap, pool, offlineOnly)
                _uiState.update {
                    it.copy(
                        isSmartSearching = false,
                        smartSearchMatchedIds = result.matchingNoteIds,
                        smartSearchReasoning = result.reasoning.ifBlank {
                            "Ditemukan ${result.matchingNoteIds.size} catatan/dokumen scan relevan (${result.engineLabel})."
                        }
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart search timed out", e)
                _uiState.update {
                    it.copy(
                        isSmartSearching = false,
                        snackbarMessage = "Pencarian pintar melebihi batas waktu. Coba lagi."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart search failed", e)
                _uiState.update {
                    it.copy(
                        isSmartSearching = false,
                        snackbarMessage = "Pencarian AI gagal: ${e.localizedMessage ?: "cek koneksi"}"
                    )
                }
            }
        }
    }

    // --- AI FEATURES (OFFLINE ON-DEVICE + HYBRID GEMINI) ---

    fun summarizeEditingNote() {
        val note = _uiState.value.editingNote ?: return
        val checklistFlat = note.checklist.joinToString("\n") {
            "${if (it.checked) "[x]" else "[ ]"} ${it.text}"
        }
        if (note.title.isBlank() && note.content.isBlank() && checklistFlat.isBlank() && note.ocrText.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "Tambahkan isi catatan terlebih dahulu sebelum meringkas.") }
            return
        }

        val offlineOnly = settings.value.offlineAiOnly
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiTaskState = AiTaskState.Loading(
                        if (offlineOnly) "AI Offline sedang meringkas catatan..." else "Gemini AI sedang meringkas catatan..."
                    )
                )
            }
            try {
                var latest = ""
                aiService.summarizeNoteStream(
                    title = note.title,
                    body = note.content,
                    checklistText = checklistFlat,
                    ocrText = note.ocrText,
                    offlineOnly = offlineOnly
                ).collect { streamed ->
                    latest = streamed
                    _uiState.update { state ->
                        state.copy(
                            aiTaskState = AiTaskState.Streaming(streamed),
                            editingNote = state.editingNote?.copy(aiSummary = streamed)
                        )
                    }
                }
                if (latest.isNotBlank()) {
                    _uiState.update { state ->
                        state.copy(
                            aiTaskState = AiTaskState.Idle,
                            editingNote = state.editingNote?.copy(aiSummary = latest),
                            snackbarMessage = if (offlineOnly) "Ringkasan AI Offline selesai." else "Ringkasan AI selesai."
                        )
                    }
                    saveEditingNoteInPlace()
                } else {
                    _uiState.update {
                        it.copy(aiTaskState = AiTaskState.Error("AI tidak menghasilkan ringkasan."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summarize timed out", e)
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error("Ringkasan melebihi batas waktu. Coba lagi."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summarize failed", e)
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error(e.localizedMessage ?: "Gagal meringkas catatan."))
                }
            }
        }
    }

    fun extractActionItemsAndAddToChecklist() {
        val note = _uiState.value.editingNote ?: return
        viewModelScope.launch {
            val items = aiService.extractActionItems(note)
            if (items.isNotEmpty()) {
                val newChecklistItems = items.map { ChecklistItem(text = it, checked = false) }
                updateEditingNoteDraft { cur ->
                    cur.copy(checklist = cur.checklist + newChecklistItems)
                }
                _uiState.update { it.copy(snackbarMessage = "${items.count()} tugas/action item berhasil diekstrak ke checklist!") }
                saveEditingNoteInPlace()
            } else {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada tugas atau action item terdeteksi dalam catatan.") }
            }
        }
    }

    fun polishEditingNoteContent(tone: String) {
        val note = _uiState.value.editingNote ?: return
        val text = note.content.ifBlank { note.title }
        if (text.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "Tulis isi catatan terlebih dahulu untuk dipoles.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading("AI sedang memoles nada & tata bahasa ($tone)...")) }
            try {
                val polished = aiService.polishGrammarAndTone(text, tone)
                updateEditingNoteDraft { cur ->
                    cur.copy(content = polished)
                }
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Idle,
                        snackbarMessage = "Catatan berhasil dipoles ($tone)!"
                    )
                }
                saveEditingNoteInPlace()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Idle,
                        snackbarMessage = "Gagal memoles catatan: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun suggestNoteCategory() {
        val note = _uiState.value.editingNote ?: return
        val text = "${note.title} ${note.content}"
        viewModelScope.launch {
            val suggestedCategory = aiService.suggestCategoryOrTag(text)
            val existingFolder = folders.value.firstOrNull { it.name.equals(suggestedCategory, ignoreCase = true) }
            if (existingFolder != null) {
                updateEditingNoteDraft { it.copy(folderId = existingFolder.id) }
                _uiState.update { it.copy(snackbarMessage = "AI menyarankan kategori: $suggestedCategory (Folder diset)") }
            } else {
                _uiState.update { it.copy(snackbarMessage = "Saran kategori AI: $suggestedCategory") }
            }
            saveEditingNoteInPlace()
        }
    }

    fun continueEditingNote() {
        val note = _uiState.value.editingNote ?: return
        val text = note.content.ifBlank { note.title }
        if (text.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "Tulis beberapa kata terlebih dahulu agar AI dapat melanjutkan.") }
            return
        }
        val offlineOnly = settings.value.offlineAiOnly
        viewModelScope.launch {
            _uiState.update { it.copy(aiTaskState = AiTaskState.Loading("AI sedang menyusun kelanjutan teks...")) }
            try {
                val continuation = aiService.continueWriting(text, offlineOnly)
                updateEditingNoteDraft { cur ->
                    val nextContent = if (cur.content.isBlank()) continuation else "${cur.content} $continuation"
                    cur.copy(content = nextContent)
                }
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Idle,
                        snackbarMessage = "Kelanjutan teks AI berhasil ditambahkan!"
                    )
                }
                saveEditingNoteInPlace()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Idle,
                        snackbarMessage = "Gagal melanjutkan teks: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun appendLiveDictationChunk(segment: String) {
        val clean = segment.trim()
        if (clean.isBlank()) return
        var latestDraft: NoteItem? = null
        _uiState.update { state ->
            val current = state.editingNote ?: return@update state
            val nextBody = when {
                current.content.isBlank() -> clean
                current.content.endsWith("\n") || current.content.endsWith(" ") -> "${current.content}$clean"
                else -> "${current.content} $clean"
            }
            val nextTranscript = when {
                current.audioTranscript.isBlank() -> clean
                current.audioTranscript.endsWith("\n") || current.audioTranscript.endsWith(" ") -> "${current.audioTranscript}$clean"
                else -> "${current.audioTranscript} $clean"
            }
            val updated = current.copy(
                content = nextBody,
                noteType = NoteType.AUDIO,
                audioTranscript = nextTranscript
            )
            latestDraft = updated
            state.copy(editingNote = updated)
        }
        latestDraft?.let {
            instantSaveChannel.trySend(it)
            scheduleDebouncedFullSync(it)
        }
    }

    fun finalizeOfflineDictation(targetLanguage: String) {
        val currentNote = _uiState.value.editingNote ?: return
        val fullTranscript = currentNote.audioTranscript.trim()
        if (fullTranscript.isBlank()) return
        val offlineOnly = settings.value.offlineAiOnly
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                val result = aiService.analyzeLiveDictationOffline(
                    transcript = fullTranscript,
                    targetLanguage = targetLanguage,
                    offlineOnly = offlineOnly
                )
                val keyPointsFormatted = result.keyPoints.joinToString("\n") { "• $it" }
                _uiState.update { state ->
                    val current = state.editingNote ?: return@update state
                    state.copy(
                        aiTaskState = AiTaskState.Idle,
                        editingNote = current.copy(
                            noteType = NoteType.AUDIO,
                            audioTranscript = result.transcript,
                            audioKeyPoints = keyPointsFormatted,
                            aiSummary = result.summary,
                            audioTranslation = result.translation,
                            audioTranslationLang = targetLanguage
                        )
                    )
                }
                saveEditingNoteInPlace()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Finalize dictation analysis warning", e)
                saveEditingNoteInPlace()
            }
        }
    }

    fun processOfflineDictation(transcript: String, targetLanguage: String) {
        appendLiveDictationChunk(transcript)
        finalizeOfflineDictation(targetLanguage)
    }

    fun analyzeRecordedAudio(audioFile: File, targetLanguage: String) {
        val offlineOnly = settings.value.offlineAiOnly
        // Always attach the recorded audio file locally first so it is never lost
        _uiState.update { state ->
            val current = state.editingNote ?: return@update state
            state.copy(
                editingNote = current.copy(
                    noteType = NoteType.AUDIO,
                    audioLocalPath = audioFile.absolutePath
                )
            )
        }
        saveEditingNoteInPlace()

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiTaskState = AiTaskState.Loading(
                        if (offlineOnly) "Menyimpan rekaman lokal..."
                        else "Gemini AI mentranskripsi, meringkas & menerjemahkan audio..."
                    )
                )
            }
            try {
                val bytes = audioFile.readBytes()
                val result = aiService.transcribeAndAnalyzeAudio(
                    audioBytes = bytes,
                    mimeType = "audio/mp4",
                    targetLanguage = targetLanguage,
                    offlineOnly = offlineOnly
                )
                val keyPointsFormatted = result.keyPoints.joinToString("\n") { "• $it" }
                _uiState.update { state ->
                    val current = state.editingNote ?: return@update state
                    val mergedTitle = current.title.ifBlank { "Rekaman Audio AI" }
                    val mergedBody = if (current.content.isBlank()) result.transcript else "${current.content}\n\n${result.transcript}"
                    state.copy(
                        aiTaskState = AiTaskState.Idle,
                        editingNote = current.copy(
                            title = mergedTitle,
                            content = mergedBody,
                            noteType = NoteType.AUDIO,
                            audioLocalPath = audioFile.absolutePath,
                            audioTranscript = result.transcript,
                            audioKeyPoints = keyPointsFormatted,
                            aiSummary = result.summary,
                            audioTranslation = result.translation,
                            audioTranslationLang = targetLanguage
                        ),
                        snackbarMessage = "Transkripsi, poin penting & terjemahan ($targetLanguage) selesai!"
                    )
                }
                saveEditingNoteInPlace()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio AI timed out", e)
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error("Analisis audio melebihi batas waktu. Gunakan Dikte Suara Offline untuk hasil instan."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio AI failed", e)
                _uiState.update {
                    it.copy(
                        aiTaskState = AiTaskState.Idle,
                        snackbarMessage = e.localizedMessage ?: "Rekaman tersimpan. Gunakan Dikte Suara Offline untuk transkrip tanpa internet."
                    )
                }
            }
        }
    }

    fun translateEditingTranscript(targetLanguage: String) {
        val note = _uiState.value.editingNote ?: return
        val sourceText = note.audioTranscript.ifBlank { note.content }
        if (sourceText.isBlank()) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada transkrip atau teks untuk diterjemahkan.") }
            return
        }
        val offlineOnly = settings.value.offlineAiOnly
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiTaskState = AiTaskState.Loading(
                        if (offlineOnly) "Menerjemahkan offline ke $targetLanguage..."
                        else "Menerjemahkan ke $targetLanguage..."
                    )
                )
            }
            try {
                val translated = aiService.translateText(sourceText, targetLanguage, offlineOnly)
                _uiState.update { state ->
                    state.copy(
                        aiTaskState = AiTaskState.Idle,
                        editingNote = state.editingNote?.copy(
                            audioTranslation = translated,
                            audioTranslationLang = targetLanguage
                        ),
                        snackbarMessage = "Terjemahan ($targetLanguage) selesai."
                    )
                }
                saveEditingNoteInPlace()
                refreshDownloadedLangPacks()
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error("Terjemahan melebihi batas waktu. Coba lagi."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Error(e.localizedMessage ?: "Gagal menerjemahkan."))
                }
            }
        }
    }

    fun createNoteFromSharedImages(payload: PendingSharedImages) {
        if (payload.images.isEmpty()) return

        // Persist any previously open draft so no unsaved edits are lost when receiving a share
        flushEditingNoteOnBackground()
        aiJob?.cancel()
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()

        val currentFolder = if (_uiState.value.selectedSection == NoteSection.FOLDER) {
            _uiState.value.selectedFolderId.orEmpty()
        } else ""

        val totalImages = payload.images.size
        val now = System.currentTimeMillis()

        // If user shared multiple images at once, save the preceding ones as separate notes first
        if (totalImages > 1) {
            val extraImages = payload.images.dropLast(1)
            extraImages.forEachIndexed { idx, img ->
                val extraTitle = if (payload.subject.isNotBlank()) {
                    "${payload.subject} (${idx + 1})"
                } else ""
                val extraNote = NoteItem(
                    id = "nv_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                    title = extraTitle,
                    content = payload.text,
                    noteType = NoteType.IMAGE,
                    folderId = currentFolder,
                    imageLocalPath = img.localPath,
                    imageThumbBase64 = img.thumbBase64,
                    createdAtMillis = now + idx,
                    updatedAtMillis = now + idx
                )
                instantSaveChannel.trySend(extraNote)
                viewModelScope.launch(NonCancellable + Dispatchers.IO) {
                    persistNoteInBackground(extraNote)
                }
            }
        }

        val primaryImage = payload.images.last()
        val primaryTitle = if (totalImages > 1 && payload.subject.isNotBlank()) {
            "${payload.subject} ($totalImages)"
        } else {
            payload.subject
        }
        val freshNote = NoteItem(
            id = "nv_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            title = primaryTitle,
            content = payload.text,
            noteType = NoteType.IMAGE,
            folderId = currentFolder,
            imageLocalPath = primaryImage.localPath,
            imageThumbBase64 = primaryImage.thumbBase64,
            createdAtMillis = now + totalImages,
            updatedAtMillis = now + totalImages
        )

        openedNoteSnapshot = null
        synchronized(sessionSortTimestamps) {
            sessionSortTimestamps[freshNote.id] = freshNote.updatedAtMillis
        }

        _uiState.update { state ->
            state.copy(
                activeScreen = ActiveScreen.Editor,
                editingNote = freshNote,
                aiTaskState = AiTaskState.Idle,
                readerMessages = emptyList(),
                snackbarMessage = if (totalImages == 1) {
                    "Gambar tersalin & catatan baru dibuat."
                } else {
                    "$totalImages gambar tersalin ke $totalImages catatan baru."
                }
            )
        }

        // Persist immediately so the new image note is guaranteed saved even if user exits right away
        instantSaveChannel.trySend(freshNote)
        viewModelScope.launch(NonCancellable + Dispatchers.IO) {
            persistNoteInBackground(freshNote)
        }

        // Run automatic OCR / document recognition on the newly shared image
        runOcrForNote(noteId = freshNote.id, bitmap = primaryImage.bitmap, isSharedImport = true)
    }

    fun attachImageAndRunOcr(localPath: String, bitmap: Bitmap, thumbBase64: String) {
        var targetNoteId: String? = null
        _uiState.update { state ->
            val current = state.editingNote ?: return@update state
            val updated = current.copy(
                noteType = if (current.noteType == NoteType.TEXT) NoteType.IMAGE else current.noteType,
                imageLocalPath = localPath,
                imageThumbBase64 = thumbBase64
            )
            targetNoteId = updated.id
            state.copy(editingNote = updated)
        }
        val noteId = targetNoteId ?: return
        saveEditingNoteInPlace()
        runOcrForNote(noteId = noteId, bitmap = bitmap, isSharedImport = false)
    }

    private fun runOcrForNote(noteId: String, bitmap: Bitmap, isSharedImport: Boolean) {
        val offlineOnly = settings.value.offlineAiOnly
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    aiTaskState = AiTaskState.Loading(
                        if (offlineOnly) "ML Kit OCR Offline memindai teks dokumen..."
                        else "AI memindai teks dokumen & mengenali gambar..."
                    )
                )
            }
            try {
                val scan = aiService.analyzeDocumentImage(bitmap, offlineOnly)
                val ocrComposite = buildString {
                    appendLine("[${scan.documentType}]")
                    if (scan.extractedText.isNotBlank()) appendLine(scan.extractedText)
                    if (scan.keywords.isNotEmpty()) {
                        append("Kata kunci: ${scan.keywords.joinToString(", ")}")
                    }
                }.trim()
                var updatedActive = false
                _uiState.update { state ->
                    val current = state.editingNote
                    if (current == null || current.id != noteId) {
                        return@update state.copy(aiTaskState = AiTaskState.Idle)
                    }
                    updatedActive = true
                    state.copy(
                        aiTaskState = AiTaskState.Idle,
                        editingNote = current.copy(
                            title = current.title.ifBlank { scan.suggestedTitle },
                            ocrText = ocrComposite
                        ),
                        snackbarMessage = "Scan OCR selesai (${scan.engineLabel})."
                    )
                }
                if (updatedActive) {
                    saveEditingNoteInPlace()
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(
                        aiTaskState = if (isSharedImport) AiTaskState.Idle
                        else AiTaskState.Error("Pemindaian gambar melebihi batas waktu.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image OCR failed", e)
                _uiState.update {
                    it.copy(
                        aiTaskState = if (isSharedImport) AiTaskState.Idle
                        else AiTaskState.Error(e.localizedMessage ?: "Gagal memindai gambar.")
                    )
                }
            }
        }
    }

    fun attachCanvasDrawing(localPath: String, bitmap: Bitmap, thumbBase64: String, runAiDiagramScan: Boolean) {
        _uiState.update { state ->
            val current = state.editingNote ?: NoteItem(noteType = NoteType.CANVAS)
            state.copy(
                activeScreen = ActiveScreen.Editor,
                editingNote = current.copy(
                    noteType = if (current.noteType == NoteType.TEXT) NoteType.CANVAS else current.noteType,
                    canvasLocalPath = localPath,
                    canvasThumbBase64 = thumbBase64
                )
            )
        }
        if (runAiDiagramScan) {
            val offlineOnly = settings.value.offlineAiOnly
            aiJob?.cancel()
            aiJob = viewModelScope.launch {
                _uiState.update {
                    it.copy(aiTaskState = AiTaskState.Loading("AI membaca sketsa & diagram kanvas..."))
                }
                try {
                    val scan = aiService.analyzeDocumentImage(bitmap, offlineOnly)
                    _uiState.update { state ->
                        val current = state.editingNote ?: return@update state
                        state.copy(
                            aiTaskState = AiTaskState.Idle,
                            editingNote = current.copy(
                                title = current.title.ifBlank { scan.suggestedTitle },
                                ocrText = scan.extractedText
                            ),
                            snackbarMessage = "Sketsa disimpan & dianalisis (${scan.engineLabel})."
                        )
                    }
                    saveEditingNoteInPlace()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            aiTaskState = AiTaskState.Idle,
                            snackbarMessage = "Sketsa disimpan."
                        )
                    }
                    saveEditingNoteInPlace()
                }
            }
        } else {
            saveEditingNoteInPlace()
        }
    }

    // --- PEMBACA GEMINI AI (INTERACTIVE READER Q&A & VOICE NARRATION) ---

    fun askGeminiReader(question: String, targetNote: NoteItem? = null) {
        val note = targetNote ?: _uiState.value.editingNote ?: return
        val q = question.trim()
        if (q.isBlank()) return

        val offlineOnly = settings.value.offlineAiOnly
        _uiState.update {
            it.copy(
                readerMessages = it.readerMessages + ReaderChatMessage(isUser = true, text = q),
                isReaderThinking = true
            )
        }
        viewModelScope.launch {
            try {
                val res = aiService.askGeminiReader(q, note, offlineOnly)
                _uiState.update {
                    it.copy(
                        isReaderThinking = false,
                        readerMessages = it.readerMessages + ReaderChatMessage(
                            isUser = false,
                            text = res.answer,
                            engineLabel = res.engineLabel
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isReaderThinking = false,
                        readerMessages = it.readerMessages + ReaderChatMessage(
                            isUser = false,
                            text = "Gagal memproses pertanyaan: ${e.localizedMessage}",
                            engineLabel = "Sistem"
                        )
                    )
                }
            }
        }
    }

    fun clearReaderMessages() {
        _uiState.update { it.copy(readerMessages = emptyList()) }
    }

    fun buildNarrationText(note: NoteItem, section: ReaderSection): String =
        aiService.buildNarrationText(note, section)

    fun downloadOfflineLanguagePack(languageName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingLangPack = true) }
            aiService.downloadOfflineLanguagePack(languageName)
                .onSuccess { msg ->
                    val codes = aiService.getDownloadedTranslationLanguageCodes()
                    _uiState.update {
                        it.copy(
                            isDownloadingLangPack = false,
                            downloadedLangCodes = codes,
                            snackbarMessage = msg
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isDownloadingLangPack = false,
                            snackbarMessage = "Gagal mengunduh paket $languageName (butuh internet sekali): ${err.localizedMessage}"
                        )
                    }
                }
        }
    }

    private fun refreshDownloadedLangPacks() {
        viewModelScope.launch {
            val codes = aiService.getDownloadedTranslationLanguageCodes()
            _uiState.update { it.copy(downloadedLangCodes = codes) }
        }
    }

    // --- EXPORT & AUTO-RECOVERY ---

    fun exportSingleNote(note: NoteItem, format: ExportFormat) {
        viewModelScope.launch {
            val folderMap = folders.value.associateBy { it.id }
            val baseName = note.title.ifBlank { "Catatan_${note.id.take(6)}" }
            exportManager.exportNotes(listOf(note), folderMap, format, baseName)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingExportResult = res,
                            snackbarMessage = "Berhasil ekspor ${res.fileName}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(snackbarMessage = "Gagal ekspor: ${err.localizedMessage}")
                    }
                }
        }
    }

    fun exportAllNotes(format: ExportFormat) {
        val active = allNotes.value.filter { !it.trashed }
        if (active.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada catatan untuk diekspor.") }
            return
        }
        viewModelScope.launch {
            val folderMap = folders.value.associateBy { it.id }
            exportManager.exportNotes(active, folderMap, format, "CatatanAI_Semua_Catatan")
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            pendingExportResult = res,
                            snackbarMessage = "Berhasil ekspor ${active.size} catatan ke ${format.extension.uppercase()}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(snackbarMessage = "Gagal ekspor massal: ${err.localizedMessage}")
                    }
                }
        }
    }

    fun consumeExportResult() {
        _uiState.update { it.copy(pendingExportResult = null) }
    }

    fun runAutoRecovery() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRecovering = true) }
            val folderMap = folders.value.associateBy { it.id }
            val prefs = settings.value
            val report = repository.runAutoRecovery(
                userId = currentUserId,
                folders = folderMap,
                hybridReadableTxt = prefs.hybridReadableTxt,
                syncToCloud = prefs.autoSyncCloud
            )
            val totalRestored = report.recoveredFromTxt + report.recoveredFromJournal
            val txtCount = repository.countLocalTxtFilesAsync()
            _uiState.update {
                it.copy(
                    isRecovering = false,
                    lastRecoveryReport = report,
                    storedTxtCount = txtCount,
                    snackbarMessage = if (totalRestored > 0) {
                        "Pemulihan otomatis berhasil mengembalikan $totalRestored catatan!"
                    } else {
                        "Semua catatan utuh (${report.alreadyPresent} terverifikasi di .txt & jurnal)."
                    }
                )
            }
        }
    }

    // --- PREFERENCES ---

    fun toggleGridView() = viewModelScope.launch { preferences.toggleGridView() }
    fun toggleSortOrder() = viewModelScope.launch {
        val nextNewest = !settings.value.sortByNewest
        preferences.toggleSortOrder()
        _uiState.update {
            it.copy(
                snackbarMessage = if (nextNewest) "Urutan: Terbaru di atas" else "Urutan: Terlama di atas"
            )
        }
    }
    fun setThemeMode(mode: Int) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun setAppColorTheme(themeId: Int) = viewModelScope.launch { preferences.setAppColorTheme(themeId) }
    fun setFrostCoverEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setFrostCoverEnabled(enabled) }
    fun setFrostCoverTheme(themeId: Int) = viewModelScope.launch { preferences.setFrostCoverTheme(themeId) }
    fun setFrostTimeoutSeconds(seconds: Int) = viewModelScope.launch { preferences.setFrostTimeoutSeconds(seconds) }
    fun setFrostAnimSpeedMs(durationMs: Int) = viewModelScope.launch { preferences.setFrostAnimSpeedMs(durationMs) }
    fun setFrostIntensity(intensity: Float) = viewModelScope.launch { preferences.setFrostIntensity(intensity) }
    fun setFrostShowClock(show: Boolean) = viewModelScope.launch { preferences.setFrostShowClock(show) }
    fun setFrostShowSeconds(show: Boolean) = viewModelScope.launch { preferences.setFrostShowSeconds(show) }
    fun setFrostKeepScreenOn(keepOn: Boolean) = viewModelScope.launch { preferences.setFrostKeepScreenOn(keepOn) }
    fun setPrivacyScreenLock(enabled: Boolean) = viewModelScope.launch { preferences.setPrivacyScreenLock(enabled) }
    fun setHybridReadableTxt(enabled: Boolean) = viewModelScope.launch { preferences.setHybridReadableTxt(enabled) }
    fun setAutoSyncCloud(enabled: Boolean) = viewModelScope.launch { preferences.setAutoSyncCloud(enabled) }
    fun setOfflineAiOnly(enabled: Boolean) = viewModelScope.launch { preferences.setOfflineAiOnly(enabled) }
    fun setTtsSpeechRate(rate: Float) = viewModelScope.launch { preferences.setTtsSpeechRate(rate) }

    fun getExternalTxtPath(): String = repository.getExternalTxtFolderPath()

    fun showMessage(message: String) {
        if (message.isBlank()) return
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun dismissSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun dismissAiError() {
        _uiState.update { it.copy(aiTaskState = AiTaskState.Idle) }
    }

    private fun refreshTxtCounter() {
        viewModelScope.launch {
            val count = repository.countLocalTxtFilesAsync()
            _uiState.update { it.copy(storedTxtCount = count) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        cloudNotesJob?.cancel()
        cloudFoldersJob?.cancel()
        aiJob?.cancel()
        debouncedLocalTxtJob?.cancel()
        debouncedFullSyncJob?.cancel()
        instantSaveChannel.close()
    }
}
