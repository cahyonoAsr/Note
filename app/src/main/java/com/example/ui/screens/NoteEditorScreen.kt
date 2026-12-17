package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import java.io.File
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChecklistItem
import com.example.data.model.ExportFormat
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import com.example.data.model.NoteType
import com.example.media.AudioMediaController
import com.example.media.GeminiVoiceReaderController
import com.example.media.ImageAssetHelper
import com.example.media.OfflineSpeechDictationController
import com.example.security.VaultSettings
import com.example.ui.theme.NoteCardColors
import com.example.ui.viewmodel.ActiveScreen
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.NotaVaultUiState
import com.example.ui.viewmodel.NotaVaultViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    note: NoteItem,
    folders: List<FolderItem>,
    settings: VaultSettings,
    uiState: NotaVaultUiState,
    viewModel: NotaVaultViewModel,
    onPredictiveBackProgress: (progress: Float, swipeEdge: Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val audioController = remember(context) { AudioMediaController(context) }
    val voiceReader = remember(context) { GeminiVoiceReaderController(context) }
    val offlineDictation = remember(context) { OfflineSpeechDictationController(context) }
    val voiceState by voiceReader.state.collectAsStateWithLifecycle()
    val dictationState by offlineDictation.state.collectAsStateWithLifecycle()

    var showColorSheet by remember { mutableStateOf(false) }
    var showFolderSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showGeminiReaderSheet by remember { mutableStateOf(false) }
    var showAiToolsSheet by remember { mutableStateOf(false) }
    var showSummaryCard by remember(note.id) { mutableStateOf(false) }
    var showAudioStudio by remember(note.id) {
        mutableStateOf(note.noteType == NoteType.AUDIO || note.hasAudio)
    }

    var isRecording by remember { mutableStateOf(false) }
    var pendingMicAction by remember { mutableStateOf("record") }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var isPlayingAudio by remember { mutableStateOf(false) }
    val amplitudes = remember { mutableStateListOf<Float>() }
    var selectedTargetLang by remember {
        mutableStateOf(note.audioTranslationLang.ifBlank { "Inggris" })
    }

    LaunchedEffect(settings.ttsSpeechRate) {
        voiceReader.setSpeechRate(settings.ttsSpeechRate)
    }

    LaunchedEffect(dictationState.errorMessage) {
        val err = dictationState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            audioController.releaseAll()
            voiceReader.release()
            offlineDictation.release()
        }
    }

    fun handleBackAndSave() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        if (isRecording) {
            audioController.stopRecording()
            isRecording = false
        }
        if (dictationState.isListening) {
            offlineDictation.stopListening()
        }
        voiceReader.stop()
        viewModel.saveEditingNoteAndClose()
    }

    PredictiveBackHandler(enabled = uiState.activeScreen == ActiveScreen.Editor) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                onPredictiveBackProgress(backEvent.progress, backEvent.swipeEdge)
            }
            handleBackAndSave()
        } catch (cancel: CancellationException) {
            onPredictiveBackProgress(0f, 0)
            throw cancel
        }
    }

    // Photo Picker (zero-permission Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageAssetHelper.importImageFromUri(context, uri)
                    .onSuccess { (path, bitmap, thumb) ->
                        viewModel.attachImageAndRunOcr(path, bitmap, thumb)
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal memuat gambar.")
                    }
            }
        }
    }



    // Launch Photo Picker automatically if user chose "Gambar" from Speed-Dial FAB on a brand-new note
    LaunchedEffect(note.id, note.noteType) {
        if (note.noteType == NoteType.IMAGE && !note.hasImage && note.title.isBlank() && note.content.isBlank()) {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    fun startRecordingInternal() {
        audioController.startRecording()
            .onSuccess {
                isRecording = true
                recordingSeconds = 0
                amplitudes.clear()
            }
            .onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar("Gagal memulai rekaman: ${err.localizedMessage}")
                }
            }
    }

    fun startDictationInternal() {
        offlineDictation.startListening("id-ID") { recognizedText ->
            viewModel.appendLiveDictationChunk(recognizedText)
        }
    }

    // Runtime RECORD_AUDIO permission request
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingMicAction == "dictate") {
                startDictationInternal()
            } else {
                startRecordingInternal()
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Izin mikrofon diperlukan untuk Dikte/Rekam Audio AI.")
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            var tick = 0
            while (isRecording) {
                delay(120L)
                amplitudes.add(audioController.getNormalizedAmplitude())
                if (amplitudes.size > 40) amplitudes.removeAt(0)
                tick++
                if (tick % 8 == 0) recordingSeconds++
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    val isDark = isSystemInDarkTheme()
    val notePalette = NoteCardColors.getOrElse(note.colorIndex) { NoteCardColors.first() }
    val rawBgColor = if (isDark) notePalette.darkBg else notePalette.lightBg
    val bgColor by animateColorAsState(
        targetValue = rawBgColor,
        animationSpec = tween(durationMillis = 220),
        label = "editor_bg_color"
    )
    val currentFolderName = folders.firstOrNull { it.id == note.folderId }?.name.orEmpty()
    val aiBusy = uiState.aiTaskState is AiTaskState.Loading || uiState.aiTaskState is AiTaskState.Streaming

    Scaffold(
        containerColor = bgColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {},
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = { handleBackAndSave() },
                        modifier = Modifier.testTag("editor_back_save_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Simpan dan kembali")
                    }
                },
                actions = {
                    if (note.trashed) {
                        IconButton(onClick = { viewModel.restoreNoteFromTrash(note) }) {
                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Pulihkan dari sampah")
                        }
                        IconButton(onClick = { viewModel.deleteNotePermanently(note.id) }) {
                            Icon(
                                Icons.Filled.DeleteForever,
                                contentDescription = "Hapus permanen",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { viewModel.updateEditingNoteDraft { it.copy(pinned = !it.pinned) } },
                            modifier = Modifier.testTag("editor_pin_button")
                        ) {
                            Icon(
                                imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Sematkan catatan",
                                tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                val nextReminder = if (note.reminderAtMillis > 0L) 0L else System.currentTimeMillis() + 3_600_000L
                                viewModel.updateEditingNoteDraft { it.copy(reminderAtMillis = nextReminder) }
                            }
                        ) {
                            Icon(
                                imageVector = if (note.reminderAtMillis > 0L) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications,
                                contentDescription = "Pengingat catatan",
                                tint = if (note.reminderAtMillis > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.updateEditingNoteDraft { it.copy(archived = !it.archived) } }
                        ) {
                            Icon(
                                imageVector = if (note.archived) Icons.Filled.Archive else Icons.Outlined.Archive,
                                contentDescription = "Arsipkan catatan"
                            )
                        }
                        IconButton(
                            onClick = { showGeminiReaderSheet = true },
                            modifier = Modifier.testTag("editor_gemini_reader_button")
                        ) {
                            Icon(
                                Icons.Filled.RecordVoiceOver,
                                contentDescription = "Pembaca Gemini AI",
                                tint = if (voiceState.isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showExportSheet = true },
                            modifier = Modifier.testTag("editor_export_button")
                        ) {
                            Icon(Icons.Filled.IosShare, contentDescription = "Ekspor PDF, CSV, DOCX, TXT")
                        }
                        IconButton(onClick = { viewModel.moveNoteToTrash(note) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Pindahkan ke sampah")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.testTag("editor_attach_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Tambah lampiran")
                        }
                        IconButton(
                            onClick = { showColorSheet = true },
                            modifier = Modifier.testTag("editor_color_button")
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = "Warna catatan")
                        }
                        IconButton(
                            onClick = { showAudioStudio = !showAudioStudio },
                            modifier = Modifier.testTag("editor_audio_toggle")
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Buka studio Audio AI",
                                tint = if (showAudioStudio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { showGeminiReaderSheet = true },
                            modifier = Modifier.testTag("editor_bottom_reader_button")
                        ) {
                            Icon(
                                Icons.Filled.RecordVoiceOver,
                                contentDescription = "Pembaca Gemini AI",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showAiToolsSheet = true },
                            enabled = !aiBusy,
                            modifier = Modifier.testTag("editor_bottom_summarize")
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = "Asisten AI",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Live unlimited char counter (.txt)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${note.totalCharCount} huruf • .txt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Folder & Metadata chips row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = currentFolderName.isNotBlank(),
                    onClick = { showFolderSheet = true },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(currentFolderName.ifBlank { "Pilih Folder" }) },
                    modifier = Modifier.testTag("editor_folder_chip")
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = "Tanpa batas huruf • E2EE AES-256",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Attached Image & OCR Card
            ImageAndOcrCard(
                note = note,
                onAppendOcrToBody = { ocr ->
                    viewModel.updateEditingNoteDraft { cur ->
                        val nextBody = if (cur.content.isBlank()) ocr else "${cur.content}\n\n$ocr"
                        cur.copy(content = nextBody)
                    }
                }
            )

            // Attached Canvas Sketch Card
            CanvasPreviewCard(
                note = note,
                onOpenCanvas = { viewModel.openScreen(ActiveScreen.Canvas) }
            )

            // Audio AI Studio Card
            AnimatedVisibility(
                visible = showAudioStudio,
                enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
            ) {
                AudioAiStudioCard(
                    note = note,
                    isRecording = isRecording,
                    recordingSeconds = recordingSeconds,
                    amplitudes = amplitudes,
                    isDictatingOffline = dictationState.isListening,
                    dictationPartialText = dictationState.partialText,
                    isPlaying = isPlayingAudio,
                    selectedTargetLang = selectedTargetLang,
                    offlineAiOnly = settings.offlineAiOnly,
                    aiBusy = aiBusy,
                    onSelectTargetLang = { selectedTargetLang = it },
                    onToggleOfflineDictation = {
                        if (dictationState.isListening) {
                            offlineDictation.stopListening {
                                viewModel.finalizeOfflineDictation(selectedTargetLang)
                            }
                        } else {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                startDictationInternal()
                            } else {
                                pendingMicAction = "dictate"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onToggleRecord = {
                        if (isRecording) {
                            isRecording = false
                            val recorded = audioController.stopRecording()
                            if (recorded != null) {
                                viewModel.analyzeRecordedAudio(recorded, selectedTargetLang)
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Rekaman terlalu singkat atau kosong.")
                                }
                            }
                        } else {
                            val hasMic = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasMic) {
                                startRecordingInternal()
                            } else {
                                pendingMicAction = "record"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onTogglePlay = {
                        if (isPlayingAudio) {
                            audioController.stopPlayback()
                            isPlayingAudio = false
                        } else {
                            audioController.playAudio(note.audioLocalPath) {
                                isPlayingAudio = false
                            }.onSuccess {
                                isPlayingAudio = true
                            }.onFailure { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal memutar audio.")
                                }
                            }
                        }
                    },
                    onTranslateTranscript = { lang ->
                        viewModel.translateEditingTranscript(lang)
                    }
                )
            }

            // Title input (unlimited)
            Box(modifier = Modifier.fillMaxWidth()) {
                if (note.title.isEmpty()) {
                    Text(
                        text = "Judul",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
                BasicTextField(
                    value = note.title,
                    onValueChange = { next -> viewModel.updateEditingNoteDraft { it.copy(title = next) } },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input")
                )
            }

            // Unlimited-character body input
            Box(modifier = Modifier.fillMaxWidth()) {
                if (note.content.isEmpty()) {
                    Text(
                        text = "Tulis catatan tanpa batas karakter...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                }
                BasicTextField(
                    value = note.content,
                    onValueChange = { next -> viewModel.updateEditingNoteDraft { it.copy(content = next) } },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_body_input")
                )
            }

            // Interactive Checklist section
            if (note.checklist.isNotEmpty() || note.noteType == NoteType.CHECKLIST) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Daftar Periksa", style = MaterialTheme.typography.labelMedium)
                        note.checklist.forEachIndexed { idx, item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Checkbox(
                                    checked = item.checked,
                                    onCheckedChange = { checked ->
                                        viewModel.updateEditingNoteDraft { cur ->
                                            val updated = cur.checklist.toMutableList()
                                            updated[idx] = item.copy(checked = checked)
                                            cur.copy(checklist = updated)
                                        }
                                    }
                                )
                                BasicTextField(
                                    value = item.text,
                                    onValueChange = { text ->
                                        viewModel.updateEditingNoteDraft { cur ->
                                            val updated = cur.checklist.toMutableList()
                                            updated[idx] = item.copy(text = text)
                                            cur.copy(checklist = updated)
                                        }
                                    },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        viewModel.updateEditingNoteDraft { cur ->
                                            cur.copy(checklist = cur.checklist.filterNot { it.id == item.id })
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Hapus item", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        TextButton(
                            onClick = {
                                viewModel.updateEditingNoteDraft { cur ->
                                    cur.copy(checklist = cur.checklist + ChecklistItem(text = ""))
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah item daftar")
                        }
                    }
                }
            }

            // Compact progress bar when running non-summary AI tools (polish, auto-complete, OCR, audio)
            if (!showSummaryCard && uiState.aiTaskState is AiTaskState.Loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // AI Summary Card: hidden by default, ONLY shown when explicitly requested from Asisten AI
            AnimatedVisibility(
                visible = showSummaryCard,
                enter = fadeIn(tween(200)) + expandVertically(tween(220)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
            ) {
                AiSummaryCard(
                    summaryText = note.aiSummary,
                    offlineAiOnly = settings.offlineAiOnly,
                    aiTaskState = uiState.aiTaskState,
                    onSummarizeClick = {
                        showSummaryCard = true
                        viewModel.summarizeEditingNote()
                    },
                    onOpenReaderClick = { showGeminiReaderSheet = true },
                    onDismissError = { viewModel.dismissAiError() },
                    onHideSummary = {
                        showSummaryCard = false
                        viewModel.dismissAiError()
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Bottom Sheet: Pembaca Gemini AI (Voice TTS + Interactive Q&A)
    if (showGeminiReaderSheet) {
        LaunchedEffect(Unit) {
            voiceReader.warmUp()
        }
        GeminiReaderSheet(
            note = note,
            offlineAiOnly = settings.offlineAiOnly,
            voiceState = voiceState,
            readerMessages = uiState.readerMessages,
            isReaderThinking = uiState.isReaderThinking,
            buildNarrationText = { targetNote, section ->
                viewModel.buildNarrationText(targetNote, section)
            },
            onSpeakText = { text, label, lang, rate ->
                voiceReader.speak(text, label, lang, rate)
            },
            onStopSpeaking = { voiceReader.stop() },
            onSpeechRateChange = { rate ->
                voiceReader.setSpeechRate(rate)
                viewModel.setTtsSpeechRate(rate)
            },
            onAskQuestion = { q -> viewModel.askGeminiReader(q, note) },
            onClearMessages = { viewModel.clearReaderMessages() },
            onDismiss = { showGeminiReaderSheet = false }
        )
    }

    // Bottom Sheet: Add Attachment
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tambah ke Catatan", style = MaterialTheme.typography.titleMedium)
                SheetActionRow(Icons.Filled.Image, "Pilih Gambar / Dokumen Scan (AI OCR)") {
                    showAttachSheet = false
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                SheetActionRow(Icons.Filled.Brush, "Buat Sketsa / Diagram Kanvas") {
                    showAttachSheet = false
                    viewModel.openScreen(ActiveScreen.Canvas)
                }
                SheetActionRow(Icons.Filled.Mic, "Rekam Audio AI (Transkrip & Terjemah)") {
                    showAttachSheet = false
                    showAudioStudio = true
                }
                SheetActionRow(Icons.Filled.CheckBox, "Tambah Daftar Periksa") {
                    showAttachSheet = false
                    viewModel.updateEditingNoteDraft { cur ->
                        cur.copy(checklist = cur.checklist + ChecklistItem(text = ""))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Bottom Sheet: Color Picker
    if (showColorSheet) {
        ModalBottomSheet(onDismissRequest = { showColorSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Warna Catatan", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NoteCardColors.forEach { option ->
                        val swatch = if (isDark) option.darkBg else option.lightBg
                        val selected = note.colorIndex == option.index
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        viewModel.updateEditingNoteDraft { it.copy(colorIndex = option.index) }
                                        showColorSheet = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = option.name,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Text(option.name, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Bottom Sheet: Folder Selector
    if (showFolderSheet) {
        ModalBottomSheet(onDismissRequest = { showFolderSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Pilih Folder Catatan", style = MaterialTheme.typography.titleMedium)
                SheetActionRow(Icons.Filled.Close, "Tanpa Folder") {
                    viewModel.updateEditingNoteDraft { it.copy(folderId = "") }
                    showFolderSheet = false
                }
                folders.forEach { folder ->
                    SheetActionRow(
                        icon = if (note.folderId == folder.id) Icons.Filled.Check else Icons.AutoMirrored.Filled.Label,
                        label = folder.name
                    ) {
                        viewModel.updateEditingNoteDraft { it.copy(folderId = folder.id) }
                        showFolderSheet = false
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Bottom Sheet: Multi-Format Export (PDF, CSV, DOCX, TXT)
    if (showExportSheet) {
        ModalBottomSheet(onDismissRequest = { showExportSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Ekspor Catatan Ini", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Disimpan di Documents/NotaVault/Exports/ dan siap dibagikan:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SheetActionRow(Icons.Filled.PictureAsPdf, "Ekspor PDF (.pdf)") {
                    showExportSheet = false
                    viewModel.exportSingleNote(note, ExportFormat.PDF)
                }
                SheetActionRow(Icons.Filled.TableChart, "Ekspor CSV (.csv)") {
                    showExportSheet = false
                    viewModel.exportSingleNote(note, ExportFormat.CSV)
                }
                SheetActionRow(Icons.Filled.Description, "Ekspor Word (.docx)") {
                    showExportSheet = false
                    viewModel.exportSingleNote(note, ExportFormat.DOCX)
                }
                SheetActionRow(Icons.Filled.Lock, "Ekspor Teks (.txt)") {
                    showExportSheet = false
                    viewModel.exportSingleNote(note, ExportFormat.TXT)
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Bottom Sheet: AI Assistant Tools (Features 1, 2, 3, 4)
    if (showAiToolsSheet) {
        ModalBottomSheet(onDismissRequest = { showAiToolsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Asisten AI NotaVault", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Fitur Cerdas untuk Catatan Anda (100% Offline / Cloud Hibrida):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                SheetActionRow(Icons.Filled.Description, "1. Ringkas Catatan Otomatis") {
                    showAiToolsSheet = false
                    showSummaryCard = true
                    viewModel.summarizeEditingNote()
                }
                if (note.aiSummary.isNotBlank()) {
                    SheetActionRow(
                        icon = if (showSummaryCard) Icons.Filled.Close else Icons.Filled.AutoAwesome,
                        label = if (showSummaryCard) "Sembunyikan Ringkasan AI" else "Lihat Ringkasan AI Tersimpan"
                    ) {
                        showAiToolsSheet = false
                        showSummaryCard = !showSummaryCard
                    }
                }
                SheetActionRow(Icons.Filled.CheckBox, "2. Ekstrak Action Items ke Checklist") {
                    showAiToolsSheet = false
                    viewModel.extractActionItemsAndAddToChecklist()
                }
                SheetActionRow(Icons.Filled.AutoAwesome, "3. Polis Nada: Profesional") {
                    showAiToolsSheet = false
                    viewModel.polishEditingNoteContent("Profesional")
                }
                SheetActionRow(Icons.Filled.AutoAwesome, "3. Polis Nada: Ringkas") {
                    showAiToolsSheet = false
                    viewModel.polishEditingNoteContent("Ringkas")
                }
                SheetActionRow(Icons.Filled.AutoAwesome, "3. Polis Nada: Ramah") {
                    showAiToolsSheet = false
                    viewModel.polishEditingNoteContent("Ramah")
                }
                SheetActionRow(Icons.AutoMirrored.Filled.Label, "4. Saran Kategori / Folder AI") {
                    showAiToolsSheet = false
                    viewModel.suggestNoteCategory()
                }
                SheetActionRow(Icons.Filled.AutoAwesome, "5. AI Auto-Complete (Lanjutkan Kalimat)") {
                    showAiToolsSheet = false
                    viewModel.continueEditingNote()
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
