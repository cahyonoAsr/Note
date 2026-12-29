package com.example.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.UUID

data class VoiceReaderState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val speechRate: Float = 1.0f,
    val languageLabel: String = "Indonesia",
    val activeSectionLabel: String = "",
    val progressFraction: Float = 0f,
    val errorMessage: String? = null
)

/**
 * 100% Offline Multi-Device Voice Reader powered by Android TextToSpeech.
 * Supports unlimited-length notes by splitting into natural sentence chunks below the TTS buffer limit.
 */
class GeminiVoiceReaderController(context: Context) {

    companion object {
        private const val TAG = "GeminiVoiceReader"
        private const val CHUNK_LIMIT = 2800

        fun languageLabelToLocale(label: String): Locale = when (label.trim().lowercase(Locale.ROOT)) {
            "indonesia", "indonesian" -> Locale.forLanguageTag("id-ID")
            "inggris", "english" -> Locale.US
            "arab", "arabic" -> Locale.forLanguageTag("ar")
            "jepang", "japanese" -> Locale.JAPAN
            "korea", "korean" -> Locale.KOREA
            "mandarin", "chinese" -> Locale.SIMPLIFIED_CHINESE
            "prancis", "french" -> Locale.FRANCE
            "jerman", "german" -> Locale.GERMANY
            "spanyol", "spanish" -> Locale.forLanguageTag("es-ES")
            "melayu", "malay" -> Locale.forLanguageTag("ms-MY")
            else -> Locale.forLanguageTag("id-ID")
        }
    }

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(VoiceReaderState())
    val state: StateFlow<VoiceReaderState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var isInitializingTts = false
    private var pendingSpeakAction: (() -> Unit)? = null
    private var totalChunks = 1
    private var completedChunks = 0

    fun warmUp() {
        ensureTtsInitialized()
    }

    private fun ensureTtsInitialized() {
        if (tts != null || isInitializingTts) return
        isInitializingTts = true
        try {
            tts = TextToSpeech(appContext) { status ->
                isInitializingTts = false
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    engine?.setLanguage(Locale.forLanguageTag("id-ID"))
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.update { it.copy(isSpeaking = true, errorMessage = null) }
                        }

                        override fun onDone(utteranceId: String?) {
                            completedChunks++
                            val frac = (completedChunks.toFloat() / totalChunks.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val finishedAll = completedChunks >= totalChunks
                            _state.update {
                                it.copy(
                                    isSpeaking = !finishedAll,
                                    progressFraction = if (finishedAll) 0f else frac
                                )
                            }
                        }

                        @Deprecated("Deprecated in Android API")
                        override fun onError(utteranceId: String?) {
                            _state.update {
                                it.copy(
                                    isSpeaking = false,
                                    errorMessage = "Suara TTS perangkat terhenti."
                                )
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _state.update {
                                it.copy(
                                    isSpeaking = false,
                                    errorMessage = "Gagal membacakan suara (kode $errorCode)."
                                )
                            }
                        }
                    })
                    _state.update { it.copy(isReady = true, errorMessage = null) }
                    val pending = pendingSpeakAction
                    pendingSpeakAction = null
                    pending?.invoke()
                } else {
                    pendingSpeakAction = null
                    _state.update {
                        it.copy(
                            isReady = false,
                            errorMessage = "Mesin Text-to-Speech belum aktif di perangkat ini."
                        )
                    }
                }
            }
        } catch (e: Exception) {
            isInitializingTts = false
            pendingSpeakAction = null
            Log.e(TAG, "Failed to initialize TextToSpeech", e)
            _state.update {
                it.copy(
                    isReady = false,
                    errorMessage = "Text-to-Speech tidak tersedia: ${e.localizedMessage}"
                )
            }
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.6f, 2.0f)
        tts?.setSpeechRate(clamped)
        _state.update { it.copy(speechRate = clamped) }
    }

    fun speak(
        text: String,
        sectionLabel: String,
        languageLabel: String = _state.value.languageLabel,
        rate: Float = _state.value.speechRate
    ) {
        val clean = text.trim()
        if (clean.isBlank()) {
            _state.update { it.copy(errorMessage = "Tidak ada teks untuk dibacakan.") }
            return
        }
        val engine = tts
        if (engine == null || !_state.value.isReady) {
            pendingSpeakAction = {
                speak(clean, sectionLabel, languageLabel, rate)
            }
            ensureTtsInitialized()
            return
        }

        val targetLocale = languageLabelToLocale(languageLabel)
        val langResult = engine.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.getDefault())
        }
        engine.setSpeechRate(rate.coerceIn(0.6f, 2.0f))

        val chunks = splitForTts(clean)
        totalChunks = chunks.size.coerceAtLeast(1)
        completedChunks = 0

        _state.update {
            it.copy(
                isSpeaking = true,
                languageLabel = languageLabel,
                activeSectionLabel = sectionLabel,
                progressFraction = 0.05f,
                errorMessage = null
            )
        }

        chunks.forEachIndexed { index, chunk ->
            val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val uttId = "nv_tts_${UUID.randomUUID()}_$index"
            engine.speak(chunk, mode, null, uttId)
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        completedChunks = 0
        _state.update { it.copy(isSpeaking = false, progressFraction = 0f) }
    }

    fun release() {
        pendingSpeakAction = null
        val engine = tts
        tts = null
        if (engine != null) {
            try {
                engine.stop()
                engine.shutdown()
            } catch (_: Exception) {
            }
        }
    }

    private fun splitForTts(text: String): List<String> {
        if (text.length <= CHUNK_LIMIT) return listOf(text)
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.length > CHUNK_LIMIT) {
            val cut = remaining.lastIndexOf('.', CHUNK_LIMIT)
                .takeIf { it > CHUNK_LIMIT / 2 }
                ?: remaining.lastIndexOf(' ', CHUNK_LIMIT).takeIf { it > 0 }
                ?: CHUNK_LIMIT
            result.add(remaining.substring(0, cut + 1).trim())
            remaining = remaining.substring(cut + 1).trim()
        }
        if (remaining.isNotBlank()) result.add(remaining)
        return result
    }
}

data class DictationState(
    val isAvailable: Boolean = true,
    val isListening: Boolean = false,
    val partialText: String = "",
    val errorMessage: String? = null
)

/**
 * Stable Continuous Offline Speech Dictation controller using Android SpeechRecognizer.
 * - Reuses a single SpeechRecognizer instance across pauses (no rapid destroy/recreate gaps).
 * - Uses extended silence thresholds so natural pauses while speaking do not cut off dictation.
 * - Never destroys the recognizer inside onEndOfSpeech(); waits for onResults()/onError() with a watchdog.
 * - Streams partial words smoothly into UI preview and commits clean final segments without duplication.
 * - Flushes any uncommitted partial text if an error occurs or when the user taps Stop.
 */
class OfflineSpeechDictationController(context: Context) {

    companion object {
        private const val TAG = "OfflineSpeechDictation"
        private const val WATCHDOG_TIMEOUT_MS = 4500L
        private const val SEAMLESS_RESTART_DELAY_MS = 60L
        private const val RECOVERY_RESTART_DELAY_MS = 350L
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null
    private var onTextSegmentCallback: ((String) -> Unit)? = null
    private var currentLanguageTag: String = "id-ID"
    private var useOfflinePreference: Boolean = true
    private var lastPartialText: String = ""
    private var lastCommittedText: String = ""
    private var lastCommittedAtMs: Long = 0L

    @Volatile
    private var isUserExplicitlyStopping: Boolean = true

    private var pendingRestartRunnable: Runnable? = null
    private var endOfSpeechWatchdog: Runnable? = null

    fun startListening(languageTag: String = "id-ID", onTextSegment: (String) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.update {
                    it.copy(
                        isAvailable = false,
                        isListening = false,
                        errorMessage = "Layanan Dikte Suara tidak terpasang di perangkat ini."
                    )
                }
                return@post
            }
            cancelPendingCallbacks()
            currentLanguageTag = languageTag
            onTextSegmentCallback = onTextSegment
            useOfflinePreference = true
            lastPartialText = ""
            lastCommittedText = ""
            lastCommittedAtMs = 0L
            isUserExplicitlyStopping = false
            startListeningSession(recreateRecognizer = recognizer == null)
        }
    }

    private fun buildRecognizerIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguageTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguageTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, useOfflinePreference)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        // Extended silence thresholds so pauses while breathing/thinking do not cut off speech
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15_000L)
    }

    private fun ensureRecognizer(recreate: Boolean): SpeechRecognizer {
        if (recreate) {
            destroyRecognizerQuietly()
        }
        val existing = recognizer
        if (existing != null) return existing

        val sr = SpeechRecognizer.createSpeechRecognizer(appContext)
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                cancelWatchdog()
                if (!isUserExplicitlyStopping) {
                    _state.update { it.copy(isListening = true, errorMessage = null) }
                }
            }

            override fun onBeginningOfSpeech() {
                cancelWatchdog()
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                // Do NOT destroy or restart here! Wait for onResults() or onError() so speech is never cut off.
                // Arm a safety watchdog only in case an OEM speech engine hangs without delivering callbacks.
                if (!isUserExplicitlyStopping) {
                    armEndOfSpeechWatchdog()
                }
            }

            override fun onError(error: Int) {
                cancelWatchdog()
                if (isUserExplicitlyStopping) return

                // Preserve any spoken partial words before restarting
                flushPartialIfNeeded()

                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        isUserExplicitlyStopping = true
                        destroyRecognizerQuietly()
                        _state.update {
                            it.copy(
                                isListening = false,
                                partialText = "",
                                errorMessage = "Izin mikrofon diperlukan untuk Dikte Suara."
                            )
                        }
                    }

                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // Normal silence/pause: seamlessly reuse the existing recognizer without destroy/recreate
                        scheduleRestart(SEAMLESS_RESTART_DELAY_MS, recreateRecognizer = false)
                    }

                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                        // Offline pack for this language may not be downloaded; relax offline-only flag and retry
                        if (useOfflinePreference) {
                            useOfflinePreference = false
                            scheduleRestart(180L, recreateRecognizer = false)
                        } else {
                            scheduleRestart(RECOVERY_RESTART_DELAY_MS, recreateRecognizer = true)
                        }
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                    SpeechRecognizer.ERROR_AUDIO,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                        // Recover cleanly with a fresh binder connection after a short backoff
                        scheduleRestart(RECOVERY_RESTART_DELAY_MS, recreateRecognizer = true)
                    }

                    else -> {
                        scheduleRestart(250L, recreateRecognizer = false)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                cancelWatchdog()
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalText = matches?.firstOrNull().orEmpty().trim()
                val toCommit = finalText.ifBlank { lastPartialText.trim() }
                lastPartialText = ""
                _state.update { it.copy(partialText = "") }

                if (toCommit.isNotBlank()) {
                    commitSegmentSafely(toCommit)
                }

                if (!isUserExplicitlyStopping) {
                    // Seamlessly keep listening on the SAME recognizer instance
                    scheduleRestart(SEAMLESS_RESTART_DELAY_MS, recreateRecognizer = false)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isUserExplicitlyStopping) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (partial.isNotBlank()) {
                    lastPartialText = partial
                    _state.update { it.copy(partialText = partial) }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer = sr
        return sr
    }

    private fun startListeningSession(recreateRecognizer: Boolean) {
        if (isUserExplicitlyStopping) return
        cancelPendingCallbacks()
        try {
            val sr = ensureRecognizer(recreate = recreateRecognizer)
            sr.startListening(buildRecognizerIntent())
            _state.update { it.copy(isListening = true, errorMessage = null) }
        } catch (e: Exception) {
            Log.w(TAG, "Recognition start warning: ${e.message}")
            if (!isUserExplicitlyStopping) {
                scheduleRestart(RECOVERY_RESTART_DELAY_MS, recreateRecognizer = true)
            }
        }
    }

    private fun scheduleRestart(delayMs: Long, recreateRecognizer: Boolean) {
        if (isUserExplicitlyStopping) return
        cancelPendingCallbacks()
        val task = Runnable {
            pendingRestartRunnable = null
            if (!isUserExplicitlyStopping) {
                startListeningSession(recreateRecognizer = recreateRecognizer)
            }
        }
        pendingRestartRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun armEndOfSpeechWatchdog() {
        cancelWatchdog()
        val watchdog = Runnable {
            endOfSpeechWatchdog = null
            if (!isUserExplicitlyStopping) {
                flushPartialIfNeeded()
                startListeningSession(recreateRecognizer = true)
            }
        }
        endOfSpeechWatchdog = watchdog
        mainHandler.postDelayed(watchdog, WATCHDOG_TIMEOUT_MS)
    }

    private fun cancelWatchdog() {
        endOfSpeechWatchdog?.let { mainHandler.removeCallbacks(it) }
        endOfSpeechWatchdog = null
    }

    private fun cancelPendingCallbacks() {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
        cancelWatchdog()
    }

    private fun flushPartialIfNeeded() {
        val pending = lastPartialText.trim()
        lastPartialText = ""
        _state.update { it.copy(partialText = "") }
        if (pending.isNotBlank()) {
            commitSegmentSafely(pending)
        }
    }

    private fun commitSegmentSafely(text: String) {
        val now = System.currentTimeMillis()
        // Prevent duplicate commit if OEM engine emits the same phrase twice within 1.2s
        if (text.equals(lastCommittedText, ignoreCase = true) && (now - lastCommittedAtMs) < 1200L) {
            return
        }
        lastCommittedText = text
        lastCommittedAtMs = now
        onTextSegmentCallback?.invoke(text)
    }

    private fun destroyRecognizerQuietly() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            recognizer = null
        }
    }

    fun stopListening(onStopped: (() -> Unit)? = null) {
        mainHandler.post {
            isUserExplicitlyStopping = true
            cancelPendingCallbacks()
            flushPartialIfNeeded()
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
            destroyRecognizerQuietly()
            _state.update { it.copy(isListening = false, partialText = "") }
            onStopped?.invoke()
        }
    }

    fun release() {
        stopListening()
    }
}
