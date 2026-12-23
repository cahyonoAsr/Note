package com.example.ui.screens

import android.app.Activity
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.VaultUserProfile
import com.example.data.model.FolderItem
import com.example.data.model.NoteItem
import com.example.data.model.NoteSection
import com.example.data.model.NoteType
import com.example.data.model.SyncState
import com.example.media.GeminiVoiceReaderController
import com.example.media.ImageAssetHelper
import com.example.security.VaultSettings
import com.example.ui.theme.NoteCardColors
import com.example.ui.theme.VaultEncryptedGreen
import com.example.ui.theme.VaultEncryptedGreenDark
import com.example.ui.viewmodel.ActiveScreen
import com.example.ui.viewmodel.HomeUiSlice
import com.example.ui.viewmodel.NotaVaultViewModel
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun HomeScreen(
    user: VaultUserProfile,
    homeUi: HomeUiSlice,
    notes: List<NoteItem>,
    folders: List<FolderItem>,
    settings: VaultSettings,
    viewModel: NotaVaultViewModel,
    isHomeScreenActive: Boolean = true,
    cardBoundsMap: MutableMap<String, Rect>? = null,
    hiddenMorphNoteId: String? = null,
    onActivateFrostCover: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val homeVoiceReader = remember(context) { GeminiVoiceReaderController(context) }
    val homeVoiceState by homeVoiceReader.state.collectAsStateWithLifecycle()

    var fabExpanded by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showManageFoldersDialog by remember { mutableStateOf(false) }
    var showSmartSearchDialog by remember { mutableStateOf(false) }
    var readerTargetNote by remember { mutableStateOf<NoteItem?>(null) }
    var newFolderName by remember { mutableStateOf("") }
    var unlockPassphraseInput by remember { mutableStateOf("") }

    BackHandler(enabled = isHomeScreenActive && fabExpanded) {
        fabExpanded = false
    }

    BackHandler(enabled = isHomeScreenActive && drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Pressing Back on root Home closes the Activity cleanly so edited notes rise to the top on next launch
    BackHandler(
        enabled = isHomeScreenActive &&
            !drawerState.isOpen &&
            !fabExpanded &&
            readerTargetNote == null &&
            !showCreateFolderDialog &&
            !showManageFoldersDialog &&
            !showSmartSearchDialog &&
            !homeUi.needsPassphraseUnlock
    ) {
        viewModel.onAppClosing()
        (context as? Activity)?.finish()
    }

    DisposableEffect(Unit) {
        onDispose { homeVoiceReader.release() }
    }

    LaunchedEffect(settings.ttsSpeechRate) {
        homeVoiceReader.setSpeechRate(settings.ttsSpeechRate)
    }

    val folderMap = remember(folders) { folders.associateBy { it.id } }

    val scanSearchPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageAssetHelper.loadBitmapForAi(context, uri)
                if (bmp != null) {
                    viewModel.runSmartVisualSearch(homeUi.searchQuery, bmp)
                }
            }
        }
    }

    LaunchedEffect(homeUi.snackbarMessage) {
        val msg = homeUi.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NotaVaultDrawerContent(
                selectedSection = homeUi.selectedSection,
                selectedFolderId = homeUi.selectedFolderId,
                folders = folders,
                storedTxtCount = homeUi.storedTxtCount,
                onSelectSection = { section, folderId ->
                    viewModel.selectSection(section, folderId)
                    scope.launch { drawerState.close() }
                },
                onCreateFolderClick = {
                    showCreateFolderDialog = true
                },
                onManageFoldersClick = {
                    showManageFoldersDialog = true
                },
                onOpenRecoveryExport = {
                    viewModel.openScreen(ActiveScreen.RecoveryExport)
                    scope.launch { drawerState.close() }
                },
                onActivateFrostCover = {
                    scope.launch { drawerState.close() }
                    onActivateFrostCover()
                },
                onOpenSettings = {
                    viewModel.openScreen(ActiveScreen.Settings)
                    scope.launch { drawerState.close() }
                }
            )
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Keep-style pill Search Bar
                    KeepTopSearchBar(
                        query = homeUi.searchQuery,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        gridView = settings.gridView,
                        sortByNewest = settings.sortByNewest,
                        userPhotoUrl = user.photoUrl,
                        userInitial = user.displayName.firstOrNull()?.uppercase() ?: "C",
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onScanSearchClick = { showSmartSearchDialog = true },
                        onToggleGrid = { viewModel.toggleGridView() },
                        onToggleSort = { viewModel.toggleSortOrder() },
                        onProfileClick = { viewModel.openScreen(ActiveScreen.Settings) }
                    )

                    // Compact E2EE + Offline AI + Sync Status Strip
                    VaultStatusStrip(
                        sectionLabel = when (homeUi.selectedSection) {
                            NoteSection.FOLDER -> folderMap[homeUi.selectedFolderId]?.name ?: "Folder"
                            else -> homeUi.selectedSection.label
                        },
                        syncState = homeUi.syncState,
                        offlineAiOnly = settings.offlineAiOnly,
                        noteCount = notes.size,
                        onToggleOfflineAi = { viewModel.setOfflineAiOnly(!settings.offlineAiOnly) },
                        onRecoveryClick = { viewModel.openScreen(ActiveScreen.RecoveryExport) }
                    )

                    if (homeUi.isSmartSearching) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Smart AI Search Result Banner
                    AnimatedVisibility(
                        visible = homeUi.smartSearchMatchedIds != null,
                        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(170))
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = homeUi.smartSearchReasoning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.clearSmartSearch() }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Tutup pencarian pintar",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Note Grid / List or Empty State (avoid cold-start empty flash before Room emits)
                    if (notes.isEmpty()) {
                        if (homeUi.hasLoadedLocalNotes) {
                            EmptyNotesPlaceholder(
                                section = homeUi.selectedSection,
                                hasQuery = homeUi.searchQuery.isNotBlank() || homeUi.smartSearchMatchedIds != null,
                                onCreateClick = { viewModel.createNewNote(NoteType.TEXT) }
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    } else {
                        val pinnedNotes = remember(notes) { notes.filter { it.pinned } }
                        val otherNotes = remember(notes) { notes.filter { !it.pinned } }
                        val columns = if (settings.gridView) 2 else 1

                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 8.dp,
                                bottom = 104.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalItemSpacing = 10.dp,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("notes_grid")
                        ) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        text = "DISEMATKAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                                    )
                                }
                                items(pinnedNotes, key = { "pin_${it.id}" }) { note ->
                                    KeepNoteCard(
                                        note = note,
                                        folderName = folderMap[note.folderId]?.name.orEmpty(),
                                        onClick = { viewModel.openNoteForEditing(note) },
                                        onReadWithAi = {
                                            viewModel.clearReaderMessages()
                                            readerTargetNote = note
                                        },
                                        modifier = Modifier
                                            .onGloballyPositioned { coords ->
                                                if (coords.isAttached) {
                                                    cardBoundsMap?.put(note.id, coords.boundsInRoot())
                                                }
                                            }
                                            .graphicsLayer {
                                                alpha = if (hiddenMorphNoteId == note.id) 0f else 1f
                                            }
                                            .animateItem(
                                                fadeInSpec = null,
                                                placementSpec = spring(
                                                    dampingRatio = 0.85f,
                                                    stiffness = Spring.StiffnessMedium
                                                ),
                                                fadeOutSpec = null
                                            )
                                    )
                                }
                                if (otherNotes.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine) {
                                        Text(
                                            text = "LAINNYA",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                }
                            }
                            items(otherNotes, key = { it.id }) { note ->
                                KeepNoteCard(
                                    note = note,
                                    folderName = folderMap[note.folderId]?.name.orEmpty(),
                                    onClick = { viewModel.openNoteForEditing(note) },
                                    onReadWithAi = {
                                        viewModel.clearReaderMessages()
                                        readerTargetNote = note
                                    },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) {
                                                cardBoundsMap?.put(note.id, coords.boundsInRoot())
                                            }
                                        }
                                        .graphicsLayer {
                                            alpha = if (hiddenMorphNoteId == note.id) 0f else 1f
                                        }
                                        .animateItem(
                                            fadeInSpec = null,
                                            placementSpec = spring(
                                                dampingRatio = 0.85f,
                                                stiffness = Spring.StiffnessMedium
                                            ),
                                            fadeOutSpec = null
                                        )
                                )
                            }
                        }
                    }
                }

                // Scrim overlay when Speed-Dial FAB is expanded
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(160))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable { fabExpanded = false }
                    )
                }

                // Keep-style Speed-Dial FAB (Gambar, Kanvas, Audio, Daftar, Teks)
                KeepSpeedDialFab(
                    expanded = fabExpanded,
                    onToggle = { fabExpanded = !fabExpanded },
                    onCreateNote = { type ->
                        fabExpanded = false
                        viewModel.createNewNote(type)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 20.dp)
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                cardBoundsMap?.put("__fab__", coords.boundsInRoot())
                            }
                        }
                )
            }
        }
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateFolderDialog = false
                newFolderName = ""
            },
            title = { Text("Buat Folder Baru") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Nama folder") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_folder_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createFolder(newFolderName)
                        newFolderName = ""
                        showCreateFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateFolderDialog = false
                    newFolderName = ""
                }) {
                    Text("Batal")
                }
            }
        )
    }

    // Manage / Edit Folders Dialog
    if (showManageFoldersDialog) {
        AlertDialog(
            onDismissRequest = { showManageFoldersDialog = false },
            title = { Text("Kelola Folder") },
            text = {
                if (folders.isEmpty()) {
                    Text("Belum ada folder. Tambahkan folder untuk merapikan catatan Anda.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(240.dp)
                    ) {
                        items(folders, key = { it.id }) { folder ->
                            var editText by remember(folder.id, folder.name) { mutableStateOf(folder.name) }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = editText,
                                    onValueChange = { editText = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.renameFolder(folder, editText) },
                                    enabled = editText.isNotBlank() && editText != folder.name
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Simpan nama folder")
                                }
                                IconButton(onClick = { viewModel.deleteFolder(folder.id) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Hapus folder",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManageFoldersDialog = false }) {
                    Text("Selesai")
                }
            }
        )
    }

    // Smart Document Scan & Visual Search Dialog
    if (showSmartSearchDialog) {
        var smartPrompt by remember { mutableStateOf(homeUi.searchQuery) }
        AlertDialog(
            onDismissRequest = { showSmartSearchDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Pencarian Pintar Dokumen Scan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Cari dokumen hasil scan atau catatan panjang menggunakan kecerdasan AI — ketik kata kunci/topik atau pilih foto dokumen untuk dicocokkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = smartPrompt,
                        onValueChange = { smartPrompt = it },
                        label = { Text("Cari isi dokumen / struk / topik") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            showSmartSearchDialog = false
                            scanSearchPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cocokkan dengan Gambar/Scan")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSmartSearchDialog = false
                        viewModel.runSmartVisualSearch(smartPrompt, null)
                    },
                    enabled = smartPrompt.isNotBlank()
                ) {
                    Text("Cari AI")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSmartSearchDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // E2EE Passphrase Unlock Dialog (if signed in on a second device with custom passphrase)
    if (homeUi.needsPassphraseUnlock) {
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Buka Brankas E2EE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Akun ini dilindungi frasa sandi End-to-End Encryption. Masukkan frasa sandi Anda untuk mendekripsi catatan cloud secara lokal.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = unlockPassphraseInput,
                        onValueChange = { unlockPassphraseInput = it },
                        label = { Text("Frasa Sandi E2EE") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.unlockWithPassphrase(unlockPassphraseInput)
                        unlockPassphraseInput = ""
                    }
                ) {
                    Text("Buka Brankas")
                }
            }
        )
    }

    // Quick Pembaca Gemini AI Sheet directly from Home note cards
    val activeReaderNote = readerTargetNote
    if (activeReaderNote != null) {
        LaunchedEffect(Unit) {
            homeVoiceReader.warmUp()
        }
        GeminiReaderSheet(
            note = activeReaderNote,
            offlineAiOnly = settings.offlineAiOnly,
            voiceState = homeVoiceState,
            readerMessages = homeUi.readerMessages,
            isReaderThinking = homeUi.isReaderThinking,
            buildNarrationText = { targetNote, section ->
                viewModel.buildNarrationText(targetNote, section)
            },
            onSpeakText = { text, label, lang, rate ->
                homeVoiceReader.speak(text, label, lang, rate)
            },
            onStopSpeaking = { homeVoiceReader.stop() },
            onSpeechRateChange = { rate ->
                homeVoiceReader.setSpeechRate(rate)
                viewModel.setTtsSpeechRate(rate)
            },
            onAskQuestion = { q -> viewModel.askGeminiReader(q, activeReaderNote) },
            onClearMessages = { viewModel.clearReaderMessages() },
            onDismiss = {
                homeVoiceReader.stop()
                readerTargetNote = null
            }
        )
    }
}

@Composable
private fun KeepTopSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    gridView: Boolean,
    sortByNewest: Boolean,
    userPhotoUrl: String?,
    userInitial: String,
    onMenuClick: () -> Unit,
    onScanSearchClick: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSort: () -> Unit,
    onProfileClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onMenuClick,
                modifier = Modifier.testTag("drawer_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Menu,
                    contentDescription = "Buka menu navigasi",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_notes_input")
                )
            }

            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hapus pencarian",
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onScanSearchClick,
                    modifier = Modifier.testTag("smart_scan_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DocumentScanner,
                        contentDescription = "Pencarian pintar dokumen scan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleGrid,
                modifier = Modifier.testTag("toggle_layout_button")
            ) {
                Icon(
                    imageVector = if (gridView) Icons.Filled.ViewAgenda else Icons.Filled.GridView,
                    contentDescription = "Ubah tata letak grid atau daftar",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(
                onClick = onToggleSort,
                modifier = Modifier.testTag("toggle_sort_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapVert,
                    contentDescription = if (sortByNewest) {
                        "Urutan terbaru di atas (ketuk untuk ubah)"
                    } else {
                        "Urutan terlama di atas (ketuk untuk ubah)"
                    },
                    tint = if (sortByNewest) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }

            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onProfileClick)
                    .testTag("profile_avatar_button"),
                contentAlignment = Alignment.Center
            ) {
                if (!userPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userPhotoUrl,
                        contentDescription = "Foto akun",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = userInitial,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultStatusStrip(
    sectionLabel: String,
    syncState: SyncState,
    offlineAiOnly: Boolean,
    noteCount: Int,
    onToggleOfflineAi: () -> Unit,
    onRecoveryClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val shieldColor = if (isDark) VaultEncryptedGreenDark else VaultEncryptedGreen

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "• $noteCount",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggleOfflineAi,
                shape = RoundedCornerShape(16.dp),
                color = if (offlineAiOnly) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                },
                modifier = Modifier.testTag("home_ai_mode_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (offlineAiOnly) Icons.Filled.WifiOff else Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (offlineAiOnly) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (offlineAiOnly) "AI Offline" else "Gemini AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (offlineAiOnly) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    )
                }
            }

            Surface(
                onClick = onRecoveryClick,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = shieldColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "E2EE",
                        style = MaterialTheme.typography.labelSmall,
                        color = shieldColor
                    )
                    when (syncState) {
                        SyncState.SYNCING -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        SyncState.SYNCED -> {
                            Icon(
                                imageVector = Icons.Filled.CloudDone,
                                contentDescription = "Tersinkronisasi cloud",
                                tint = shieldColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        SyncState.OFFLINE_LOCAL, SyncState.ERROR -> {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = "Lokal terenkripsi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        SyncState.IDLE -> {
                            Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = "Siap sinkron",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepNoteCard(
    note: NoteItem,
    folderName: String,
    onClick: () -> Unit,
    onReadWithAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val paletteOption = NoteCardColors.getOrElse(note.colorIndex) { NoteCardColors.first() }
    val cardBg = if (isDark) paletteOption.darkBg else paletteOption.lightBg
    val borderColor = if (note.colorIndex == 0) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Optional Image or Canvas Thumbnail preview
            val localPreviewPath = note.canvasLocalPath.ifBlank { note.imageLocalPath }
            val thumbBase64 = note.canvasThumbBase64.ifBlank { note.imageThumbBase64 }
            val localPreviewExists = remember(localPreviewPath) {
                localPreviewPath.isNotBlank() && File(localPreviewPath).exists()
            }
            if (localPreviewExists) {
                AsyncImage(
                    model = File(localPreviewPath),
                    contentDescription = "Pratinjau gambar catatan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                )
            } else if (thumbBase64.isNotBlank()) {
                val bmp = remember(thumbBase64) { ImageAssetHelper.decodeThumbnailBase64(thumbBase64) }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Pratinjau terenkripsi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (note.title.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (note.pinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Disematkan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .size(15.dp)
                            )
                        }
                    }
                }

                // Audio badge like Keep's voice card
                if (note.hasAudio) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Rekaman audio",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (note.audioTranslation.isNotBlank()) {
                                    "Audio AI • ${note.audioTranslationLang}"
                                } else {
                                    "Audio AI"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Body preview
                val previewBody = note.content.ifBlank { note.audioTranscript }.ifBlank { note.ocrText }
                if (previewBody.isNotBlank()) {
                    Text(
                        text = previewBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 7,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Checklist preview
                if (note.checklist.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        note.checklist.take(4).forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (note.checklist.size > 4) {
                            Text(
                                text = "+${note.checklist.size - 4} item lainnya",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Metadata micro-chips + Pembaca AI quick button
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (folderName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f)
                            ) {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (note.aiSummary.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Memiliki ringkasan AI",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (note.ocrText.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Filled.DocumentScanner,
                                contentDescription = "Memiliki teks scan OCR",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onReadWithAi,
                        modifier = Modifier.testTag("card_reader_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = "Bacakan dengan Pembaca Gemini AI",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepSpeedDialFab(
    expanded: Boolean,
    onToggle: () -> Unit,
    onCreateNote: (NoteType) -> Unit,
    modifier: Modifier = Modifier
) {
    val fabRotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fab_rotation"
    )
    val fabCornerRadius by animateDpAsState(
        targetValue = if (expanded) 30.dp else 18.dp,
        animationSpec = tween(durationMillis = 200),
        label = "fab_corner"
    )
    val fabContainerColor by animateColorAsState(
        targetValue = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
        animationSpec = tween(durationMillis = 200),
        label = "fab_bg"
    )
    val fabContentColor by animateColorAsState(
        targetValue = if (expanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.onPrimary,
        animationSpec = tween(durationMillis = 200),
        label = "fab_fg"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val actions = listOf(
            Triple(NoteType.IMAGE, stringResource(R.string.fab_image), Icons.Filled.Image),
            Triple(NoteType.CANVAS, stringResource(R.string.fab_canvas), Icons.Filled.Brush),
            Triple(NoteType.AUDIO, stringResource(R.string.fab_audio), Icons.Filled.Mic),
            Triple(NoteType.CHECKLIST, stringResource(R.string.fab_checklist), Icons.Filled.CheckBox),
            Triple(NoteType.TEXT, stringResource(R.string.fab_text), Icons.Filled.TextFields)
        )

        actions.forEachIndexed { index, (type, label, icon) ->
            val staggerDelay = (actions.size - 1 - index) * 18
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180, delayMillis = staggerDelay)) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        initialOffsetY = { it / 2 }
                    ) +
                    scaleIn(initialScale = 0.9f, animationSpec = tween(180, delayMillis = staggerDelay)),
                exit = fadeOut(tween(130)) +
                    slideOutVertically(
                        animationSpec = tween(140),
                        targetOffsetY = { it / 3 }
                    ) +
                    scaleOut(targetScale = 0.92f, animationSpec = tween(130))
            ) {
                Surface(
                    onClick = { onCreateNote(type) },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("fab_action_${type.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onToggle,
            shape = RoundedCornerShape(fabCornerRadius),
            containerColor = fabContainerColor,
            contentColor = fabContentColor,
            modifier = Modifier
                .size(60.dp)
                .testTag("main_fab")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = if (expanded) "Tutup menu tambah" else "Tambah catatan baru",
                modifier = Modifier
                    .size(28.dp)
                    .rotate(fabRotation)
            )
        }
    }
}

@Composable
private fun NotaVaultDrawerContent(
    selectedSection: NoteSection,
    selectedFolderId: String?,
    folders: List<FolderItem>,
    storedTxtCount: Int,
    onSelectSection: (NoteSection, String?) -> Unit,
    onCreateFolderClick: () -> Unit,
    onManageFoldersClick: () -> Unit,
    onOpenRecoveryExport: () -> Unit,
    onActivateFrostCover: () -> Unit,
    onOpenSettings: () -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Branded Header matching Keep Drawer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_notavault_custom_icon),
                    contentDescription = "Ikon CatatanAI",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(38.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "E2EE • $storedTxtCount file .txt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val navColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                unselectedContainerColor = Color.Transparent
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                item {
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_notes)) },
                        selected = selectedSection == NoteSection.NOTES,
                        onClick = { onSelectSection(NoteSection.NOTES, null) },
                        icon = {
                            Icon(
                                if (selectedSection == NoteSection.NOTES) Icons.Filled.Lightbulb else Icons.Outlined.Lightbulb,
                                contentDescription = null
                            )
                        },
                        colors = navColors,
                        modifier = Modifier.testTag("drawer_notes_item")
                    )
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_reminders)) },
                        selected = selectedSection == NoteSection.REMINDERS,
                        onClick = { onSelectSection(NoteSection.REMINDERS, null) },
                        icon = {
                            Icon(
                                if (selectedSection == NoteSection.REMINDERS) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                contentDescription = null
                            )
                        },
                        colors = navColors
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    // Folder section header + Edit
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.drawer_folders),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onManageFoldersClick) {
                            Text("Edit")
                        }
                    }
                }

                items(folders, key = { it.id }) { folder ->
                    val isSelected = selectedSection == NoteSection.FOLDER && selectedFolderId == folder.id
                    NavigationDrawerItem(
                        label = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        selected = isSelected,
                        onClick = { onSelectSection(NoteSection.FOLDER, folder.id) },
                        icon = {
                            Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null)
                        },
                        colors = navColors
                    )
                }

                item {
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_new_folder)) },
                        selected = false,
                        onClick = onCreateFolderClick,
                        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                        colors = navColors,
                        modifier = Modifier.testTag("drawer_create_folder_item")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_archive)) },
                        selected = selectedSection == NoteSection.ARCHIVE,
                        onClick = { onSelectSection(NoteSection.ARCHIVE, null) },
                        icon = {
                            Icon(
                                if (selectedSection == NoteSection.ARCHIVE) Icons.Filled.Archive else Icons.Outlined.Archive,
                                contentDescription = null
                            )
                        },
                        colors = navColors
                    )
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_trash)) },
                        selected = selectedSection == NoteSection.TRASH,
                        onClick = { onSelectSection(NoteSection.TRASH, null) },
                        icon = {
                            Icon(
                                if (selectedSection == NoteSection.TRASH) Icons.Filled.Delete else Icons.Outlined.Delete,
                                contentDescription = null
                            )
                        },
                        colors = navColors
                    )
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_recovery_export)) },
                        selected = false,
                        onClick = onOpenRecoveryExport,
                        icon = { Icon(Icons.Filled.Restore, contentDescription = null) },
                        colors = navColors,
                        modifier = Modifier.testTag("drawer_recovery_export_item")
                    )
                    NavigationDrawerItem(
                        label = { Text("Layar Frost / Jam Hitam") },
                        selected = false,
                        onClick = onActivateFrostCover,
                        icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
                        colors = navColors,
                        modifier = Modifier.testTag("drawer_frost_cover_item")
                    )
                    NavigationDrawerItem(
                        label = { Text(stringResource(R.string.drawer_settings)) },
                        selected = false,
                        onClick = onOpenSettings,
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        colors = navColors,
                        modifier = Modifier.testTag("drawer_settings_item")
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNotesPlaceholder(
    section: NoteSection,
    hasQuery: Boolean,
    onCreateClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasQuery) Icons.Filled.DocumentScanner else Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = when {
                    hasQuery -> "Tidak ada catatan atau dokumen scan yang cocok"
                    section == NoteSection.ARCHIVE -> "Arsip masih kosong"
                    section == NoteSection.TRASH -> "Sampah kosong"
                    section == NoteSection.REMINDERS -> "Belum ada pengingat atau catatan disematkan"
                    else -> "Catatan terenkripsi Anda muncul di sini"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Setiap catatan disimpan tanpa batas karakter dalam format .txt eksternal, Room terenkripsi, dan cloud E2EE real-time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 300.dp)
            )
            if (!hasQuery && section == NoteSection.NOTES) {
                Button(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat Catatan Pertama")
                }
            }
        }
    }
}
