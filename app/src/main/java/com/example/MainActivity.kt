package com.example

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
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
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.NotaAiService
import com.example.data.export.NoteExportManager
import com.example.data.local.ExternalTxtStorageManager
import com.example.data.local.NotaVaultDatabase
import com.example.data.remote.AccessControlRepository
import com.example.data.remote.AccessGrantStatus
import com.example.data.remote.NotaVaultRepository
import com.example.data.remote.UserAccessState
import com.example.media.PendingSharedImages
import com.example.media.SharedImageIntentHelper
import com.example.security.VaultPreferences
import com.example.security.configureAppCheck
import com.example.ui.auth.AccessGateScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutVault
import com.example.ui.screens.AdminAccessScreen
import com.example.ui.screens.CanvasEditorScreen
import com.example.ui.screens.FrostCoverOverlay
import com.example.ui.screens.FrostCoverTheme
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.RecoveryExportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.NotaVaultTheme
import com.example.ui.theme.NoteCardColors
import com.example.ui.viewmodel.ActiveScreen
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.NotaVaultViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class VaultUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val isCloudSignedIn: Boolean
)

private data class MorphRoundedClipShape(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerPx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = Outline.Rounded(
        RoundRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )
    )
}

class UserActivityTracker {
    private val lastActivityElapsedMs = AtomicLong(SystemClock.elapsedRealtime())
    private val pointerDown = AtomicBoolean(false)

    private val _isResumed = MutableStateFlow(true)
    val isResumed: StateFlow<Boolean> = _isResumed.asStateFlow()

    private val _hasWindowFocus = MutableStateFlow(true)
    val hasWindowFocus: StateFlow<Boolean> = _hasWindowFocus.asStateFlow()

    fun markActive() {
        lastActivityElapsedMs.set(SystemClock.elapsedRealtime())
    }

    fun onTouchEvent(ev: MotionEvent?) {
        markActive()
        when (ev?.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_MOVE -> pointerDown.set(true)
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> pointerDown.set(false)
        }
    }

    fun setPointerPressed(pressed: Boolean) {
        markActive()
        pointerDown.set(pressed)
    }

    fun onResumedChanged(resumed: Boolean) {
        _isResumed.value = resumed
        pointerDown.set(false)
        markActive()
    }

    fun onWindowFocusChanged(focused: Boolean) {
        _hasWindowFocus.value = focused
        if (!focused) {
            pointerDown.set(false)
        }
        markActive()
    }

    fun isPointerCurrentlyDown(): Boolean = pointerDown.get()

    fun idleDurationMillis(): Long =
        (SystemClock.elapsedRealtime() - lastActivityElapsedMs.get()).coerceAtLeast(0L)
}

class MainActivity : ComponentActivity() {
    val activityTracker = UserActivityTracker()

    private val _pendingSharedImages = MutableStateFlow<PendingSharedImages?>(null)
    val pendingSharedImages: StateFlow<PendingSharedImages?> = _pendingSharedImages.asStateFlow()

    private val _sharedImportError = MutableStateFlow<String?>(null)
    val sharedImportError: StateFlow<String?> = _sharedImportError.asStateFlow()

    fun resetInteractionTimer() {
        activityTracker.markActive()
    }

    fun consumePendingSharedImages(requestId: String) {
        if (_pendingSharedImages.value?.requestId == requestId) {
            _pendingSharedImages.value = null
        }
    }

    fun consumeSharedImportError() {
        _sharedImportError.value = null
    }

    private fun handleIncomingShareIntent(incomingIntent: Intent?) {
        val shareData = SharedImageIntentHelper.extractSharedImageIntent(incomingIntent) ?: return
        // Clear share action immediately so configuration changes or relaunches never duplicate the note
        incomingIntent?.action = Intent.ACTION_MAIN
        incomingIntent?.removeExtra(Intent.EXTRA_STREAM)
        incomingIntent?.clipData = null
        lifecycleScope.launch {
            SharedImageIntentHelper.importSharedImages(this@MainActivity, shareData)
                .onSuccess { imported ->
                    _pendingSharedImages.value = imported
                }
                .onFailure { err ->
                    _sharedImportError.value = err.localizedMessage ?: "Gagal menyalin gambar yang dibagikan."
                }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        activityTracker.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        activityTracker.markActive()
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent?): Boolean {
        activityTracker.markActive()
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        activityTracker.markActive()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        activityTracker.onWindowFocusChanged(hasFocus)
    }

    override fun onResume() {
        super.onResume()
        activityTracker.onResumedChanged(true)
    }

    override fun onPause() {
        activityTracker.onResumedChanged(false)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        activityTracker.markActive()
        handleIncomingShareIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Immediately copy any shared image(s) while temporary URI read permission is active
        handleIncomingShareIntent(intent)

        // STEP 3: Enable Edge-to-Edge layout
        enableEdgeToEdge()

        setContent {
            NotaVaultAppRoot(
                activityTracker = activityTracker,
                pendingSharedImagesFlow = pendingSharedImages,
                sharedImportErrorFlow = sharedImportError,
                onConsumePendingSharedImages = ::consumePendingSharedImages,
                onConsumeSharedImportError = ::consumeSharedImportError
            )
        }
    }
}

@Composable
private fun NotaVaultAppRoot(
    activityTracker: UserActivityTracker,
    pendingSharedImagesFlow: StateFlow<PendingSharedImages?>,
    sharedImportErrorFlow: StateFlow<String?>,
    onConsumePendingSharedImages: (String) -> Unit,
    onConsumeSharedImportError: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { VaultPreferences(context.applicationContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val accessRepo = remember(context) { runCatching { AccessControlRepository(context.applicationContext) }.getOrNull() }

    val firebaseAuth = remember { runCatching { Firebase.auth }.getOrNull() }
    var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        NotaVaultTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = firebaseAuth?.currentUser
                        scope.launch { preferences.setOfflineLocalSession(false) }
                    }
                )
            }
        }
        return
    }

    key(signedInUser.uid) {
        var retryKey by remember { mutableIntStateOf(0) }
        var isSubmittingRequest by remember { mutableStateOf(false) }
        var requestFeedback by remember { mutableStateOf<String?>(null) }

        val userEmail = signedInUser.email.orEmpty()
        val userDisplayName = signedInUser.displayName ?: userEmail.ifBlank { "Pengguna CatatanAI" }

        val accessFlow = remember(signedInUser.uid, userEmail, retryKey, accessRepo) {
            when {
                AccessControlRepository.isOwnerAdmin(userEmail) ->
                    kotlinx.coroutines.flow.flowOf<UserAccessState>(
                        UserAccessState.Granted(
                            isOwnerAdmin = true,
                            email = AccessControlRepository.normalizeEmail(userEmail)
                        )
                    )
                accessRepo == null ->
                    kotlinx.coroutines.flow.flowOf<UserAccessState>(
                        UserAccessState.Error(
                            email = userEmail,
                            message = "Layanan verifikasi Firebase belum tersedia pada build ini."
                        )
                    )
                else -> accessRepo.observeMyAccessState(userEmail)
            }
        }
        val accessState by accessFlow.collectAsStateWithLifecycle(initialValue = UserAccessState.Checking)

        val grantedState = accessState as? UserAccessState.Granted
        if (grantedState == null) {
            NotaVaultTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AccessGateScreen(
                        accessState = accessState,
                        userEmail = userEmail,
                        userDisplayName = userDisplayName,
                        isSubmittingRequest = isSubmittingRequest,
                        requestFeedback = requestFeedback,
                        onRequestAccess = { note ->
                            val repo = accessRepo ?: return@AccessGateScreen
                            isSubmittingRequest = true
                            requestFeedback = null
                            scope.launch {
                                val res = repo.requestAccess(
                                    rawEmail = userEmail,
                                    displayName = userDisplayName,
                                    uid = signedInUser.uid,
                                    note = note
                                )
                                isSubmittingRequest = false
                                res.onSuccess {
                                    requestFeedback = "Permintaan izin terkirim ke ${AccessControlRepository.OWNER_ADMIN_EMAIL}."
                                }.onFailure { err ->
                                    requestFeedback = err.localizedMessage ?: "Gagal mengirim permintaan izin."
                                }
                            }
                        },
                        onRetryCheck = {
                            requestFeedback = null
                            retryKey++
                        },
                        onSignOut = {
                            NotaVaultRepository.clearAllStaticCaches()
                            signOutVault(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = { currentUser = null }
                            )
                        }
                    )
                }
            }
        } else {
            val profile = VaultUserProfile(
                uid = signedInUser.uid,
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = signedInUser.photoUrl?.toString(),
                isCloudSignedIn = true
            )
            NotaVaultSessionHost(
                profile = profile,
                isOwnerAdmin = grantedState.isOwnerAdmin,
                accessRepo = accessRepo,
                activityTracker = activityTracker,
                pendingSharedImagesFlow = pendingSharedImagesFlow,
                sharedImportErrorFlow = sharedImportErrorFlow,
                onConsumePendingSharedImages = onConsumePendingSharedImages,
                onConsumeSharedImportError = onConsumeSharedImportError,
                onSwitchToAuthScreen = {
                    NotaVaultRepository.clearAllStaticCaches()
                    signOutVault(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                },
                onSignedOut = {
                    NotaVaultRepository.clearAllStaticCaches()
                    scope.launch { preferences.setOfflineLocalSession(false) }
                    currentUser = null
                }
            )
        }
    }
}

@Composable
private fun NotaVaultSessionHost(
    profile: VaultUserProfile,
    isOwnerAdmin: Boolean,
    accessRepo: AccessControlRepository?,
    activityTracker: UserActivityTracker,
    pendingSharedImagesFlow: StateFlow<PendingSharedImages?>,
    sharedImportErrorFlow: StateFlow<String?>,
    onConsumePendingSharedImages: (String) -> Unit,
    onConsumeSharedImportError: () -> Unit,
    onSwitchToAuthScreen: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(isOwnerAdmin, profile.uid, accessRepo) {
        if (isOwnerAdmin && accessRepo != null) {
            accessRepo.ensureOwnerRegistryBootstrapped(
                uid = profile.uid,
                displayName = profile.displayName
            )
        }
    }

    val adminGrantsFlow = remember(isOwnerAdmin, accessRepo) {
        if (isOwnerAdmin && accessRepo != null) {
            accessRepo.observeAllGrants()
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }
    val adminGrants by adminGrantsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val managedGrants = remember(adminGrants) {
        adminGrants.filterNot { AccessControlRepository.isOwnerAdmin(it.email) }
    }
    val pendingRequestsCount = remember(managedGrants) {
        managedGrants.count { it.resolvedStatus() == AccessGrantStatus.PENDING }
    }
    val approvedUsersCount = remember(managedGrants) {
        managedGrants.count { it.resolvedStatus() == AccessGrantStatus.APPROVED }
    }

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
    val homeUiState by viewModel.homeUiState.collectAsStateWithLifecycle()
    val visibleNotes by viewModel.visibleNotes.collectAsStateWithLifecycle()
    val allNotes by viewModel.allNotes.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    // Flush unsaved draft on pause/stop; reset session note order ONLY when Activity is actually closing
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.flushEditingNoteOnBackground()
                Lifecycle.Event.ON_STOP -> viewModel.onActivityStopped(
                    isFinishing = (context as? Activity)?.isFinishing == true
                )
                else -> Unit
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

    // Secondary non-editor screens (Settings, RecoveryExport, Canvas, AdminAccess) use crisp horizontal slide
    val secondaryOverlayScreen: ActiveScreen? = when (uiState.activeScreen) {
        ActiveScreen.Canvas,
        ActiveScreen.Settings,
        ActiveScreen.RecoveryExport,
        ActiveScreen.AdminAccess -> uiState.activeScreen
        else -> null
    }
    val secondaryOverlayProgress by animateFloatAsState(
        targetValue = if (secondaryOverlayScreen == ActiveScreen.Settings ||
            secondaryOverlayScreen == ActiveScreen.RecoveryExport ||
            secondaryOverlayScreen == ActiveScreen.AdminAccess
        ) 1f else 0f,
        animationSpec = tween(durationMillis = 230, easing = smoothDecelEasing),
        label = "home_parallax_progress"
    )

    val isResumed by activityTracker.isResumed.collectAsStateWithLifecycle()
    val hasWindowFocus by activityTracker.hasWindowFocus.collectAsStateWithLifecycle()
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val isUserActivelyBusy = isImeVisible ||
        uiState.activeScreen == ActiveScreen.Settings ||
        uiState.activeScreen == ActiveScreen.AdminAccess ||
        uiState.isSmartSearching ||
        uiState.isReaderThinking ||
        uiState.isDownloadingLangPack ||
        uiState.isRecovering ||
        uiState.aiTaskState is AiTaskState.Loading ||
        uiState.aiTaskState is AiTaskState.Streaming

    var isFrostCoverVisible by remember { mutableStateOf(false) }
    var frostRevealFraction by remember { mutableFloatStateOf(0f) }

    val pendingSharedImages by pendingSharedImagesFlow.collectAsStateWithLifecycle()
    val sharedImportError by sharedImportErrorFlow.collectAsStateWithLifecycle()

    LaunchedEffect(pendingSharedImages?.requestId) {
        val payload = pendingSharedImages ?: return@LaunchedEffect
        isFrostCoverVisible = false
        activityTracker.markActive()
        viewModel.createNoteFromSharedImages(payload)
        onConsumePendingSharedImages(payload.requestId)
    }

    LaunchedEffect(sharedImportError) {
        val errorMsg = sharedImportError ?: return@LaunchedEffect
        viewModel.showMessage(errorMsg)
        onConsumeSharedImportError()
    }

    // Any typing, search query update, screen change, or setting adjustment marks user as active immediately
    LaunchedEffect(
        uiState.editingNote,
        homeUiState.searchQuery,
        uiState.activeScreen,
        settings.frostTimeoutSeconds,
        settings.frostCoverEnabled,
        isUserActivelyBusy
    ) {
        activityTracker.markActive()
    }

    // Rock-solid idle watchdog: never triggers while typing, touching, scrolling, using dialogs, or adjusting Settings
    LaunchedEffect(
        settings.frostCoverEnabled,
        settings.frostTimeoutSeconds,
        isFrostCoverVisible,
        isResumed,
        hasWindowFocus,
        isUserActivelyBusy
    ) {
        if (!isResumed || !hasWindowFocus || !settings.frostCoverEnabled || settings.frostTimeoutSeconds <= 0 || isFrostCoverVisible || isUserActivelyBusy) {
            return@LaunchedEffect
        }
        val timeoutMs = settings.frostTimeoutSeconds * 1000L
        while (isActive) {
            if (activityTracker.isPointerCurrentlyDown()) {
                activityTracker.markActive()
                delay(350L)
                continue
            }
            val idleMs = activityTracker.idleDurationMillis()
            if (idleMs >= timeoutMs) {
                isFrostCoverVisible = true
                break
            }
            val remainingMs = (timeoutMs - idleMs).coerceIn(250L, 500L)
            delay(remainingMs)
        }
    }

    // Privacy screen lock (FLAG_SECURE blocks screenshots & recent apps thumbnails)
    DisposableEffect(context, settings.privacyScreenLock) {
        val window = (context as? Activity)?.window
        if (window != null) {
            if (settings.privacyScreenLock) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose { }
    }

    // Keep screen on ONLY while Frost Cover / Black Clock is active and user opted in
    DisposableEffect(context, isFrostCoverVisible, settings.frostKeepScreenOn) {
        val window = (context as? Activity)?.window
        val shouldKeepOn = isFrostCoverVisible && settings.frostKeepScreenOn
        if (window != null) {
            if (shouldKeepOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val frostBlurModifier = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        frostRevealFraction > 0.01f &&
        settings.frostCoverTheme != FrostCoverTheme.BLACK_CLOCK.id
    ) {
        Modifier.blur((10f * frostRevealFraction * settings.frostIntensity).dp)
    } else {
        Modifier
    }

    NotaVaultTheme(
        darkTheme = darkTheme,
        colorThemeId = settings.appColorTheme
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(activityTracker) {
                        awaitEachGesture {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val anyPressed = event.changes.any { it.pressed }
                                activityTracker.setPointerPressed(anyPressed)
                                if (!anyPressed) break
                            }
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(frostBlurModifier)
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
                            homeUi = homeUiState,
                            notes = visibleNotes,
                            folders = folders,
                            settings = settings,
                            viewModel = viewModel,
                            isHomeScreenActive = uiState.activeScreen == ActiveScreen.Home && !isFrostCoverVisible,
                            cardBoundsMap = cardBoundsMap,
                            hiddenMorphNoteId = hiddenMorphNoteId,
                            onActivateFrostCover = { isFrostCoverVisible = true }
                        )
                    }

                // Scrim for non-editor secondary overlays
                if (secondaryOverlayProgress > 0.005f ||
                    secondaryOverlayScreen == ActiveScreen.Settings ||
                    secondaryOverlayScreen == ActiveScreen.RecoveryExport ||
                    secondaryOverlayScreen == ActiveScreen.AdminAccess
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
                    val morphBgColor = if (darkTheme) morphPalette.darkBg else morphPalette.lightBg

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
                                    shape = MorphRoundedClipShape(
                                        left = rect.left,
                                        top = rect.top,
                                        right = rect.right,
                                        bottom = rect.bottom,
                                        cornerPx = cornerPx
                                    )
                                }
                            }
                            .drawBehind {
                                val m = editorMorphAnim.value.coerceIn(0f, 1f)
                                val g = (if (isEditorTarget) predictiveBackProgress else closingSwipeProgress).coerceIn(0f, 1f)
                                if (m >= 0.999f && g <= 0.001f) {
                                    drawRect(color = morphBgColor)
                                } else {
                                    val (rect, cornerPx) = computeMorphRectAndCorner()
                                    drawRoundRect(
                                        color = morphBgColor,
                                        topLeft = Offset(rect.left, rect.top),
                                        size = Size(rect.width.coerceAtLeast(1f), rect.height.coerceAtLeast(1f)),
                                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                                    )
                                }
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
                                        onSelectAppColorTheme = { viewModel.setAppColorTheme(it) },
                                        onToggleFrostCoverEnabled = { viewModel.setFrostCoverEnabled(it) },
                                        onSelectFrostCoverTheme = { viewModel.setFrostCoverTheme(it) },
                                        onSetFrostTimeoutSeconds = { viewModel.setFrostTimeoutSeconds(it) },
                                        onSetFrostAnimSpeedMs = { viewModel.setFrostAnimSpeedMs(it) },
                                        onSetFrostIntensity = { viewModel.setFrostIntensity(it) },
                                        onToggleFrostShowClock = { viewModel.setFrostShowClock(it) },
                                        onToggleFrostShowSeconds = { viewModel.setFrostShowSeconds(it) },
                                        onToggleFrostKeepScreenOn = { viewModel.setFrostKeepScreenOn(it) },
                                        onPreviewFrostCover = { isFrostCoverVisible = true },
                                        onTogglePrivacyScreenLock = { viewModel.setPrivacyScreenLock(it) },
                                        onSetTtsSpeechRate = { viewModel.setTtsSpeechRate(it) },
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
                                        },
                                        isOwnerAdmin = isOwnerAdmin,
                                        pendingAccessRequestsCount = pendingRequestsCount,
                                        approvedUsersCount = approvedUsersCount,
                                        onOpenAdminAccess = {
                                            if (isOwnerAdmin) {
                                                viewModel.openScreen(ActiveScreen.AdminAccess)
                                            }
                                        }
                                    )
                                }

                                ActiveScreen.AdminAccess -> {
                                    if (isOwnerAdmin && accessRepo != null) {
                                        AdminAccessScreen(
                                            grants = managedGrants,
                                            onBack = { viewModel.openScreen(ActiveScreen.Settings) },
                                            onGrantOrUpdate = { email, status, name, note ->
                                                accessRepo.setUserAccessStatus(
                                                    targetRawEmail = email,
                                                    status = status,
                                                    displayName = name,
                                                    note = note
                                                )
                                            },
                                            onDeleteGrant = { email ->
                                                accessRepo.deleteGrant(email)
                                            }
                                        )
                                    } else {
                                        viewModel.navigateBackToHome()
                                    }
                                }

                                ActiveScreen.Home, ActiveScreen.Editor -> Unit
                            }
                        }
                    }
                }
                }

                // Layer 3: CapLensa Full-Screen Frost Cover & AMOLED Black Clock Overlay
                FrostCoverOverlay(
                    visible = isFrostCoverVisible,
                    themeId = settings.frostCoverTheme,
                    timeoutSeconds = settings.frostTimeoutSeconds,
                    animSpeedMs = settings.frostAnimSpeedMs,
                    intensity = settings.frostIntensity,
                    showClock = settings.frostShowClock,
                    showSeconds = settings.frostShowSeconds,
                    onRevealFractionChanged = { frostRevealFraction = it },
                    onDismissComplete = {
                        isFrostCoverVisible = false
                        activityTracker.setPointerPressed(false)
                    }
                )
            }
        }
    }
}
