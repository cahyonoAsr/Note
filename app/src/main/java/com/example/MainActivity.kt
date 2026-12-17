package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.NotaAiService
import com.example.data.export.NoteExportManager
import com.example.data.local.ExternalTxtStorageManager
import com.example.data.local.NotaVaultDatabase
import com.example.data.remote.NotaVaultRepository
import com.example.security.VaultPreferences
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutVault
import com.example.ui.screens.CanvasEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.RecoveryExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NotaVaultTheme
import com.example.ui.theme.NoteCardColors
import com.example.ui.viewmodel.ActiveScreen
import com.example.ui.viewmodel.NotaVaultViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

data class VaultUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val isCloudSignedIn: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge layout
        enableEdgeToEdge()

        setContent {
            NotaVaultAppRoot()
        }
    }
}

@Composable
private fun NotaVaultAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { VaultPreferences(context.applicationContext) }
    val offlineLocalSession by preferences.observeOfflineLocalSession()
        .collectAsStateWithLifecycle(initialValue = false)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val activeProfile: VaultUserProfile? = when {
        currentUser != null -> {
            val u = currentUser!!
            VaultUserProfile(
                uid = u.uid,
                displayName = u.displayName ?: u.email ?: "Pengguna NotaVault",
                email = u.email.orEmpty(),
                photoUrl = u.photoUrl?.toString(),
                isCloudSignedIn = true
            )
        }
        offlineLocalSession -> {
            VaultUserProfile(
                uid = NotaVaultRepository.LOCAL_OFFLINE_USER_ID,
                displayName = "Brankas Offline",
                email = "Semua Perangkat • AI Offline",
                photoUrl = null,
                isCloudSignedIn = false
            )
        }
        else -> null
    }

    AnimatedContent(
        targetState = activeProfile,
        contentKey = { it?.let { "${it.uid}_${it.isCloudSignedIn}" } ?: "auth" },
        transitionSpec = {
            (fadeIn(tween(240, easing = LinearOutSlowInEasing)) +
                scaleIn(initialScale = 0.98f, animationSpec = tween(240)))
                .togetherWith(fadeOut(tween(180)))
                .using(SizeTransform(clip = false))
        },
        label = "auth_session_transition"
    ) { profileState ->
        if (profileState == null) {
            NotaVaultTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                            scope.launch { preferences.setOfflineLocalSession(false) }
                        },
                        onContinueOffline = {
                            scope.launch { preferences.setOfflineLocalSession(true) }
                        }
                    )
                }
            }
        } else {
            key("${profileState.uid}_${profileState.isCloudSignedIn}") {
                NotaVaultSessionHost(
                    profile = profileState,
                    onSwitchToAuthScreen = {
                        scope.launch { preferences.setOfflineLocalSession(false) }
                        currentUser = Firebase.auth.currentUser
                    },
                    onSignedOut = {
                        scope.launch { preferences.setOfflineLocalSession(false) }
                        currentUser = null
                    }
                )
            }
        }
    }
}

@Composable
private fun NotaVaultSessionHost(
    profile: VaultUserProfile,
    onSwitchToAuthScreen: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NotaVaultViewModel = viewModel(
        key = "${profile.uid}_${profile.isCloudSignedIn}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val localDb = NotaVaultDatabase.getInstance(app)
                val txtStorage = ExternalTxtStorageManager(app)
                val prefs = VaultPreferences(app)
                val repo = NotaVaultRepository(
                    db = firestore,
                    localDb = localDb,
                    txtStorage = txtStorage,
                    preferences = prefs
                )
                NotaVaultViewModel(
                    repository = repo,
                    aiService = NotaAiService(),
                    exportManager = NoteExportManager(app),
                    preferences = prefs,
                    currentUserId = profile.uid,
                    displayName = profile.displayName,
                    isCloudMode = profile.isCloudSignedIn
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val visibleNotes by viewModel.visibleNotes.collectAsStateWithLifecycle()
    val allNotes by viewModel.allNotes.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    // Guarantee instant persistence flush whenever user minimizes, switches apps, or pauses the Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.flushEditingNoteOnBackground()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Retain last rendered editor note so collapsing Editor animates smoothly into its card slot
    var retainedEditorNote by remember { mutableStateOf(uiState.editingNote) }
    if (uiState.editingNote != null && uiState.editingNote != retainedEditorNote) {
        retainedEditorNote = uiState.editingNote
    }

    // Trigger Android Share Sheet whenever a PDF/CSV/DOCX/TXT export completes
    LaunchedEffect(uiState.pendingExportResult) {
        val exportResult = uiState.pendingExportResult ?: return@LaunchedEffect
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = exportResult.format.mimeType
            putExtra(Intent.EXTRA_STREAM, exportResult.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, exportResult.fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan / Buka ${exportResult.fileName}")
        context.startActivity(chooser)
        viewModel.consumeExportResult()
    }

    val darkTheme = when (settings.themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val systemDark = isSystemInDarkTheme()
    val density = LocalDensity.current

    val smoothDecelEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val keepEmphasizedEasing = remember { CubicBezierEasing(0.2f, 0f, 0f, 1f) }

    // Bounds of each note card & FAB inside HomeScreen (plain HashMap avoids recomposition on scroll)
    val cardBoundsMap = remember { HashMap<String, Rect>() }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    // Google Keep shared-container morph state for NoteEditorScreen
    val isEditorTarget = uiState.activeScreen == ActiveScreen.Editor ||
        (uiState.activeScreen == ActiveScreen.Canvas && retainedEditorNote != null)
    val editorMorphAnim = remember { Animatable(0f) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    var predictiveSwipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_RIGHT) }
    var closingSwipeProgress by remember { mutableFloatStateOf(0f) }
    var isMorphTransitionRunning by remember { mutableStateOf(false) }

    var lastMorphedNoteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isEditorTarget, uiState.editingNote?.id) {
        if (isEditorTarget) {
            val targetId = uiState.editingNote?.id
            if (targetId != null && targetId != lastMorphedNoteId) {
                editorMorphAnim.snapTo(0f)
                lastMorphedNoteId = targetId
            }
            predictiveBackProgress = 0f
            closingSwipeProgress = 0f
            isMorphTransitionRunning = true
            editorMorphAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 270, easing = keepEmphasizedEasing)
            )
            isMorphTransitionRunning = false
        } else if (editorMorphAnim.value > 0.001f) {
            closingSwipeProgress = predictiveBackProgress
            predictiveBackProgress = 0f
            isMorphTransitionRunning = true
            editorMorphAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 250, easing = keepEmphasizedEasing)
            )
            closingSwipeProgress = 0f
            isMorphTransitionRunning = false
            lastMorphedNoteId = null
            retainedEditorNote = null
        } else {
            predictiveBackProgress = 0f
            closingSwipeProgress = 0f
            isMorphTransitionRunning = false
            lastMorphedNoteId = null
            retainedEditorNote = null
        }
    }

    val showEditorMorph = (isEditorTarget || editorMorphAnim.value > 0.005f || isMorphTransitionRunning) &&
        retainedEditorNote != null
    val hiddenMorphNoteId by remember {
        derivedStateOf {
            if (showEditorMorph && editorMorphAnim.value > 0.16f) retainedEditorNote?.id else null
        }
    }

    // Secondary non-editor screens (Settings, RecoveryExport, Canvas) use crisp horizontal slide
    val secondaryOverlayScreen: ActiveScreen? = when (uiState.activeScreen) {
        ActiveScreen.Canvas, ActiveScreen.Settings, ActiveScreen.RecoveryExport -> uiState.activeScreen
        else -> null
    }
    val secondaryOverlayProgress by animateFloatAsState(
        targetValue = if (secondaryOverlayScreen == ActiveScreen.Settings || secondaryOverlayScreen == ActiveScreen.RecoveryExport) 1f else 0f,
        animationSpec = tween(durationMillis = 230, easing = smoothDecelEasing),
        label = "home_parallax_progress"
    )

    NotaVaultTheme(darkTheme = darkTheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { rootSize = it }
            ) {
                // Layer 0: HomeScreen remains permanently mounted and stationary during Keep card morphs
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -size.width * 0.10f * secondaryOverlayProgress
                        }
                ) {
                    HomeScreen(
                        user = profile,
                        uiState = uiState,
                        notes = visibleNotes,
                        folders = folders,
                        settings = settings,
                        viewModel = viewModel,
                        cardBoundsMap = cardBoundsMap,
                        hiddenMorphNoteId = hiddenMorphNoteId
                    )
                }

                // Scrim for non-editor secondary overlays
                if (secondaryOverlayProgress > 0.005f ||
                    secondaryOverlayScreen == ActiveScreen.Settings ||
                    secondaryOverlayScreen == ActiveScreen.RecoveryExport
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.15f * secondaryOverlayProgress))
                            .clickable(
                                enabled = secondaryOverlayScreen != null,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    )
                }

                // Layer 1: Google Keep Container Morph for NoteEditorScreen (100% GPU transform + clip)
                val morphNote = retainedEditorNote
                if (showEditorMorph && morphNote != null) {
                    val fullW = rootSize.width.toFloat().coerceAtLeast(1f)
                    val fullH = rootSize.height.toFloat().coerceAtLeast(1f)
                    val cardCornerPx = with(density) { 14.dp.toPx() }
                    val backCornerMaxPx = with(density) { 28.dp.toPx() }
                    val backEdgeMaxPx = with(density) { 18.dp.toPx() }
                    val morphElevationPx = with(density) { 12.dp.toPx() }
                    val fallbackFabRect = Rect(
                        left = fullW - with(density) { 80.dp.toPx() },
                        top = fullH - with(density) { 96.dp.toPx() },
                        right = fullW - with(density) { 20.dp.toPx() },
                        bottom = fullH - with(density) { 36.dp.toPx() }
                    )
                    val sourceRect = cardBoundsMap[morphNote.id]
                        ?: cardBoundsMap["__fab__"]
                        ?: fallbackFabRect

                    val morphPalette = NoteCardColors.getOrElse(morphNote.colorIndex) { NoteCardColors.first() }
                    val morphBgColor = if (systemDark) morphPalette.darkBg else morphPalette.lightBg

                    fun computeMorphRectAndCorner(): Pair<Rect, Float> {
                        val m = editorMorphAnim.value.coerceIn(0f, 1f)
                        val g = (if (isEditorTarget) predictiveBackProgress else closingSwipeProgress).coerceIn(0f, 1f)
                        val pullScale = 1f - 0.13f * g
                        val pulledW = fullW * pullScale
                        val pulledH = fullH * pullScale
                        val edgeShift = (if (predictiveSwipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f) * backEdgeMaxPx * g
                        val pulledLeft = ((fullW - pulledW) / 2f + edgeShift).coerceIn(0f, (fullW - pulledW).coerceAtLeast(0f))
                        val pulledTop = (fullH - pulledH) / 2f
                        val pulledRect = Rect(pulledLeft, pulledTop, pulledLeft + pulledW, pulledTop + pulledH)

                        val curLeft = lerp(sourceRect.left, pulledRect.left, m)
                        val curTop = lerp(sourceRect.top, pulledRect.top, m)
                        val curRight = lerp(sourceRect.right, pulledRect.right, m)
                        val curBottom = lerp(sourceRect.bottom, pulledRect.bottom, m)
                        val curCorner = lerp(cardCornerPx, backCornerMaxPx * g, m)
                        return Rect(curLeft, curTop, curRight, curBottom) to curCorner
                    }

                    // Dim scrim under morphing / predictive-back editor card
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val m = editorMorphAnim.value.coerceIn(0f, 1f)
                                val g = (if (isEditorTarget) predictiveBackProgress else closingSwipeProgress).coerceIn(0f, 1f)
                                val scrimAlpha = (0.18f * m * (1f - 0.35f * g)).coerceIn(0f, 0.2f)
                                if (scrimAlpha > 0.002f) {
                                    drawRect(Color.Black.copy(alpha = scrimAlpha))
                                }
                            }
                            .clickable(
                                enabled = isEditorTarget,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    )

                    // Morphing rounded container wrapping full-size NoteEditorScreen (0 relayouts per frame)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val m = editorMorphAnim.value.coerceIn(0f, 1f)
                                val g = (if (isEditorTarget) predictiveBackProgress else closingSwipeProgress).coerceIn(0f, 1f)
                                val isRestingFull = m >= 0.999f && g <= 0.001f
                                if (isRestingFull) {
                                    clip = false
                                    shadowElevation = 0f
                                } else {
                                    val (rect, cornerPx) = computeMorphRectAndCorner()
                                    clip = true
                                    shadowElevation = morphElevationPx * m
                                    shape = object : Shape {
                                        override fun createOutline(
                                            size: Size,
                                            layoutDirection: LayoutDirection,
                                            density: Density
                                        ): Outline = Outline.Rounded(
                                            RoundRect(
                                                left = rect.left,
                                                top = rect.top,
                                                right = rect.right,
                                                bottom = rect.bottom,
                                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                                            )
                                        )
                                    }
                                }
                            }
                            .drawBehind {
                                val (rect, cornerPx) = computeMorphRectAndCorner()
                                drawRoundRect(
                                    color = morphBgColor,
                                    topLeft = Offset(rect.left, rect.top),
                                    size = Size(rect.width.coerceAtLeast(1f), rect.height.coerceAtLeast(1f)),
                                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val m = editorMorphAnim.value.coerceIn(0f, 1f)
                                    val g = (if (isEditorTarget) predictiveBackProgress else closingSwipeProgress).coerceIn(0f, 1f)
                                    if (m >= 0.999f && g <= 0.001f) {
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        translationY = 0f
                                        alpha = 1f
                                    } else {
                                        val (rect, _) = computeMorphRectAndCorner()
                                        val scale = (rect.width / fullW).coerceIn(0.45f, 1f)
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = rect.left
                                        translationY = rect.top
                                        alpha = ((m - 0.14f) / 0.36f).coerceIn(0f, 1f)
                                    }
                                }
                        ) {
                            NoteEditorScreen(
                                note = morphNote,
                                folders = folders,
                                settings = settings,
                                uiState = uiState,
                                viewModel = viewModel,
                                onPredictiveBackProgress = { progress, swipeEdge ->
                                    predictiveBackProgress = progress
                                    predictiveSwipeEdge = swipeEdge
                                }
                            )
                        }
                    }
                }

                // Layer 2: Secondary overlays (Canvas over Editor, Settings & RecoveryExport over Home)
                AnimatedContent(
                    targetState = secondaryOverlayScreen,
                    transitionSpec = {
                        when {
                            initialState == null && targetState != null -> {
                                (slideInHorizontally(
                                    animationSpec = tween(230, easing = smoothDecelEasing)
                                ) { it } togetherWith ExitTransition.None)
                                    .apply { targetContentZIndex = 1f }
                                    .using(SizeTransform(clip = false))
                            }
                            initialState != null && targetState == null -> {
                                (EnterTransition.None togetherWith slideOutHorizontally(
                                    animationSpec = tween(220, easing = smoothDecelEasing)
                                ) { it })
                                    .apply { targetContentZIndex = 0f }
                                    .using(SizeTransform(clip = false))
                            }
                            else -> {
                                (fadeIn(tween(180)) togetherWith fadeOut(tween(160)))
                                    .using(SizeTransform(clip = false))
                            }
                        }
                    },
                    label = "secondary_overlay_transition"
                ) { screen ->
                    if (screen != null) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shadowElevation = 12.dp
                        ) {
                            when (screen) {
                                ActiveScreen.Canvas -> {
                                    CanvasEditorScreen(
                                        onBack = {
                                            if (uiState.editingNote != null) {
                                                viewModel.openScreen(ActiveScreen.Editor)
                                            } else {
                                                viewModel.navigateBackToHome()
                                            }
                                        },
                                        onSaveCanvas = { localPath, bitmap, thumb, runAi ->
                                            viewModel.attachCanvasDrawing(localPath, bitmap, thumb, runAi)
                                        }
                                    )
                                }

                                ActiveScreen.RecoveryExport -> {
                                    RecoveryExportScreen(
                                        uiState = uiState,
                                        totalNotesCount = allNotes.count { !it.trashed },
                                        externalTxtPath = viewModel.getExternalTxtPath(),
                                        onBack = { viewModel.navigateBackToHome() },
                                        onRunAutoRecovery = { viewModel.runAutoRecovery() },
                                        onExportAll = { format -> viewModel.exportAllNotes(format) }
                                    )
                                }

                                ActiveScreen.Settings -> {
                                    SettingsScreen(
                                        user = profile,
                                        settings = settings,
                                        downloadedLangCodes = uiState.downloadedLangCodes,
                                        isDownloadingLangPack = uiState.isDownloadingLangPack,
                                        externalTxtPath = viewModel.getExternalTxtPath(),
                                        onBack = { viewModel.navigateBackToHome() },
                                        onUpdatePassphrase = { viewModel.updateVaultPassphrase(it) },
                                        onToggleOfflineAiOnly = { viewModel.setOfflineAiOnly(it) },
                                        onDownloadLanguagePack = { viewModel.downloadOfflineLanguagePack(it) },
                                        onToggleHybridTxt = { viewModel.setHybridReadableTxt(it) },
                                        onToggleAutoSync = { viewModel.setAutoSyncCloud(it) },
                                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                                        onConnectGoogleAccount = onSwitchToAuthScreen,
                                        onSignOut = {
                                            if (profile.isCloudSignedIn) {
                                                signOutVault(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = onSignedOut
                                                )
                                            } else {
                                                onSwitchToAuthScreen()
                                            }
                                        }
                                    )
                                }

                                ActiveScreen.Home, ActiveScreen.Editor -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
