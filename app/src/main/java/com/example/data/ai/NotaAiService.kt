package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.NoteItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AudioAiAnalysis(
    val transcript: String,
    val summary: String,
    val keyPoints: List<String>,
    val translation: String,
    val detectedLanguage: String,
    val engineLabel: String = "AI Offline"
)

data class DocumentScanResult(
    val extractedText: String,
    val documentType: String,
    val keywords: List<String>,
    val suggestedTitle: String,
    val engineLabel: String = "ML Kit OCR Offline"
)

data class SmartSearchResult(
    val matchingNoteIds: List<String>,
    val reasoning: String,
    val engineLabel: String = "AI Offline"
)

data class GeminiReaderResponse(
    val answer: String,
    val engineLabel: String
)

/**
 * Unified NotaVault AI Service supporting TWO seamless execution modes on EVERY Android device:
 * 1. Offline Penuh (default): 100% On-Device AI (ML Kit OCR, ML Kit Offline Translate,
 *    Extractive NLP Summarizer, Offline Smart Search, Offline Gemini AI Reader Q&A & TTS).
 *    Works on ALL Android phones (API 24+) with ZERO internet and ZERO login required!
 * 2. Hibrida (Gemini Cloud + Auto Offline Fallback): Uses Firebase AI Logic
 *    (`gemini-4-hydrogen` + `gemini-3.5-flash-lite`) when online, and automatically falls back
 *    to the On-Device Offline AI Engine whenever offline, timed out, or on another device!
 */
class NotaAiService(
    private val offlineEngine: OfflineAiEngine = OfflineAiEngine()
) {

    companion object {
        private const val TAG = "NotaAiService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 22_000L
        private const val FALLBACK_TIMEOUT_MS = 30_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    // --- GENERAL TEXT & MULTIMODAL MODELS (LAZY) ---

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryGeneralModel by lazy {
        createGeneralModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackGeneralModel by lazy {
        createGeneralModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    // --- STRUCTURED JSON SCHEMAS ---

    private val audioSchema = Schema.obj(
        properties = mapOf(
            "transcript" to Schema.string(description = "Transkripsi akurat kata per kata dari rekaman audio"),
            "summary" to Schema.string(description = "Ringkasan singkat isi rekaman audio dalam Bahasa Indonesia"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "Daftar poin-poin penting dari rekaman audio"
            ),
            "translation" to Schema.string(description = "Hasil terjemahan transkrip ke bahasa target yang diminta"),
            "detectedLanguage" to Schema.string(description = "Bahasa asli yang terdeteksi dari rekaman audio")
        )
    )

    private val docScanSchema = Schema.obj(
        properties = mapOf(
            "extractedText" to Schema.string(description = "Seluruh teks yang terbaca dari gambar atau dokumen hasil scan"),
            "documentType" to Schema.string(description = "Jenis dokumen, misal: Nota/Struk, Catatan Tulis Tangan, Dokumen Kantor, Diagram, Foto"),
            "keywords" to Schema.array(
                items = Schema.string(),
                description = "Kata kunci penting untuk pencarian pintar"
            ),
            "suggestedTitle" to Schema.string(description = "Usulan judul ringkas untuk catatan ini")
        )
    )

    private val searchSchema = Schema.obj(
        properties = mapOf(
            "matchingNoteIds" to Schema.array(
                items = Schema.string(),
                description = "Daftar ID catatan yang paling relevan secara berurutan dari yang paling cocok"
            ),
            "reasoning" to Schema.string(description = "Penjelasan singkat dalam Bahasa Indonesia mengapa catatan tersebut cocok")
        )
    )

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryAudioModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, audioSchema, 8192)
    }
    private val fallbackAudioModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, audioSchema, 8192)
    }

    private val primaryScanModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, docScanSchema, 4096)
    }
    private val fallbackScanModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, docScanSchema, 4096)
    }

    private val primarySearchModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, searchSchema, 4096)
    }
    private val fallbackSearchModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, searchSchema, 4096)
    }

    // --- SPLIT-TIMEOUT FAILOVER ENGINE ---

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runCloudWithFallback(
        primary: GenerativeModel = primaryGeneralModel,
        fallback: GenerativeModel = fallbackGeneralModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // --- 1. AI AUTO-SUMMARIZE LONG NOTES (OFFLINE OR STREAMING HYBRID) ---

    fun summarizeNoteStream(
        title: String,
        body: String,
        checklistText: String,
        ocrText: String,
        offlineOnly: Boolean = true
    ): Flow<String> = flow {
        if (offlineOnly) {
            emit(offlineEngine.summarizeNoteOffline(title, body, checklistText, ocrText))
            return@flow
        }

        val combined = buildString {
            if (title.isNotBlank()) appendLine("Judul: $title")
            if (body.isNotBlank()) appendLine("Isi:\n$body")
            if (checklistText.isNotBlank()) appendLine("Daftar Periksa:\n$checklistText")
            if (ocrText.isNotBlank()) appendLine("Teks Dokumen Scan:\n$ocrText")
        }.take(60_000)

        val prompt = """
            Ringkas catatan berikut dalam Bahasa Indonesia yang jelas, padat, dan mudah dipahami.
            Format hasil:
            1. Ringkasan singkat (2-3 kalimat inti)
            2. Poin Penting (gunakan simbol bullet • untuk tiap poin)
            3. Tindak Lanjut (jika ada tugas/aksi di catatan)

            Catatan:
            $combined
        """.trimIndent()

        var emittedAny = false
        val accumulated = StringBuilder()
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryGeneralModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (!emittedAny) {
                try {
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        fallbackGeneralModel.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                emittedAny = true
                                accumulated.append(delta)
                                emit(accumulated.toString())
                            }
                        }
                    }
                } catch (fallbackErr: Exception) {
                    if (fallbackErr is CancellationException && fallbackErr !is TimeoutCancellationException) throw fallbackErr
                    Log.w(TAG, "Cloud summarize unavailable; falling back to Offline AI", fallbackErr)
                    emit(offlineEngine.summarizeNoteOffline(title, body, checklistText, ocrText))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!emittedAny) {
                Log.w(TAG, "Cloud summarize failed; falling back seamlessly to Offline AI", e)
                emit(offlineEngine.summarizeNoteOffline(title, body, checklistText, ocrText))
            }
        }
    }

    // --- 2. AUDIO AI: TRANSCRIBE, SUMMARIZE KEY POINTS, AND TRANSLATE ---

    suspend fun analyzeLiveDictationOffline(
        transcript: String,
        targetLanguage: String = "Inggris",
        offlineOnly: Boolean = true
    ): AudioAiAnalysis {
        if (offlineOnly) {
            return offlineEngine.analyzeTranscriptOffline(transcript, targetLanguage)
        }
        return try {
            val summaryText = runCloudWithFallback { model ->
                val prompt = """
                    Ringkas transkrip suara ini dalam 2 kalimat Bahasa Indonesia, lalu berikan 3-5 poin penting dengan awalan "• ":
                    $transcript
                """.trimIndent()
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
                buf.toString().trim()
            }
            val translated = translateText(transcript, targetLanguage, offlineOnly = false)
            val bullets = summaryText.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("•") || it.startsWith("-") }
                .map { it.trimStart('•', '-', ' ') }
                .toList()
            AudioAiAnalysis(
                transcript = transcript,
                summary = summaryText.lineSequence().firstOrNull { !it.trim().startsWith("•") } ?: summaryText,
                keyPoints = bullets.ifEmpty { listOf(summaryText) },
                translation = translated,
                detectedLanguage = "Indonesia",
                engineLabel = "Gemini AI + Dikte"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Hybrid dictation analysis failed; falling back to Offline AI", e)
            offlineEngine.analyzeTranscriptOffline(transcript, targetLanguage)
        }
    }

    suspend fun transcribeAndAnalyzeAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        sourceLanguage: String = "Indonesia",
        targetLanguage: String = "Indonesia",
        offlineOnly: Boolean = true
    ): AudioAiAnalysis {
        require(audioBytes.isNotEmpty()) { "Rekaman audio kosong." }
        require(audioBytes.size < 18 * 1024 * 1024) { "Ukuran audio melebihi batas 18MB." }

        if (offlineOnly) {
            return offlineEngine.analyzeTranscriptOffline(
                "Rekaman audio tersimpan di Documents/NotaVault/Audio/. Gunakan tombol Dikte Offline untuk transkripsi langsung.",
                targetLanguage
            )
        }

        val prompt = content {
            inlineData(audioBytes, mimeType)
            text(
                """
                Lakukan analisis menyeluruh pada rekaman audio ini (bahasa utama pembicara: $sourceLanguage):
                1. Transkripsikan seluruh ucapan secara akurat dalam bahasa $sourceLanguage dengan tanda baca yang rapi.
                2. Buat ringkasan singkat dalam Bahasa Indonesia.
                3. Ekstrak poin-poin penting (keyPoints) yang mudah dibaca dalam Bahasa Indonesia.
                4. Terjemahkan hasil transkripsi ke bahasa $targetLanguage secara akurat dan natural.
                5. Identifikasi bahasa asli pembicara (detectedLanguage).
                """.trimIndent()
            )
        }

        val jsonString = try {
            runCloudWithFallback(primaryAudioModel, fallbackAudioModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud audio transcription unavailable on this device", e)
            throw IllegalStateException(
                "Rekaman tersimpan di Documents/NotaVault/Audio/. Gunakan tombol Dikte Offline untuk transkrip instan tanpa server."
            )
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Rekaman tersimpan. Gunakan Dikte Offline untuk transkrip instan.")
        }

        val json = JSONObject(jsonString)
        val kpArray = json.optJSONArray("keyPoints")
        val keyPoints = mutableListOf<String>()
        if (kpArray != null) {
            for (i in 0 until kpArray.length()) {
                val pt = kpArray.optString(i, "").trim()
                if (pt.isNotBlank()) keyPoints.add(pt)
            }
        }
        return AudioAiAnalysis(
            transcript = json.optString("transcript", "").trim(),
            summary = json.optString("summary", "").trim(),
            keyPoints = keyPoints,
            translation = json.optString("translation", "").trim(),
            detectedLanguage = json.optString("detectedLanguage", sourceLanguage).trim(),
            engineLabel = "Gemini Cloud Audio AI"
        )
    }

    // --- 3. TRANSLATE TEXT (OFFLINE ML KIT OR HYBRID GEMINI) ---

    suspend fun translateText(
        text: String,
        targetLanguage: String,
        offlineOnly: Boolean = true
    ): String {
        if (offlineOnly) {
            return offlineEngine.translateOffline(text, targetLanguage)
        }
        return try {
            val prompt = """
                Terjemahkan teks berikut secara akurat dan natural ke bahasa $targetLanguage.
                Kembalikan hanya hasil terjemahannya tanpa penjelasan tambahan.

                Teks:
                ${text.take(30_000)}
            """.trimIndent()

            runCloudWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud translate failed; falling back to ML Kit Offline Translate", e)
            offlineEngine.translateOffline(text, targetLanguage)
        }
    }

    // --- 4. DOCUMENT IMAGE & SKETCH RECOGNITION (OFFLINE ML KIT OCR OR HYBRID GEMINI) ---

    suspend fun analyzeDocumentImage(
        bitmap: Bitmap,
        offlineOnly: Boolean = true
    ): DocumentScanResult {
        if (offlineOnly) {
            return offlineEngine.analyzeDocumentImageOffline(bitmap)
        }
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    """
                    Pindai gambar/dokumen/sketsa ini dengan teknologi pengenalan gambar:
                    1. Ekstrak seluruh teks yang terlihat (termasuk tulisan tangan, angka, struk, label diagram).
                    2. Identifikasi jenis dokumen (documentType).
                    3. Buat daftar 5-8 kata kunci pencarian penting (keywords).
                    4. Berikan usulan judul singkat yang deskriptif dalam Bahasa Indonesia (suggestedTitle).
                    """.trimIndent()
                )
            }

            val jsonString = runCloudWithFallback(primaryScanModel, fallbackScanModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return offlineEngine.analyzeDocumentImageOffline(bitmap)
            }

            val json = JSONObject(jsonString)
            val kwArr = json.optJSONArray("keywords")
            val keywords = mutableListOf<String>()
            if (kwArr != null) {
                for (i in 0 until kwArr.length()) {
                    val kw = kwArr.optString(i, "").trim()
                    if (kw.isNotBlank()) keywords.add(kw)
                }
            }
            DocumentScanResult(
                extractedText = json.optString("extractedText", "").trim(),
                documentType = json.optString("documentType", "Dokumen Scan").trim(),
                keywords = keywords,
                suggestedTitle = json.optString("suggestedTitle", "Dokumen Scan").trim(),
                engineLabel = "Gemini Cloud Vision"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud Vision OCR failed; falling back to bundled ML Kit Offline OCR", e)
            offlineEngine.analyzeDocumentImageOffline(bitmap)
        }
    }

    // --- 5. SMART SEARCH USING IMAGE RECOGNITION FOR SCANNED DOCUMENTS ---

    suspend fun smartVisualSearch(
        queryText: String,
        queryImage: Bitmap?,
        notes: List<NoteItem>,
        offlineOnly: Boolean = true
    ): SmartSearchResult {
        if (notes.isEmpty()) {
            return SmartSearchResult(emptyList(), "Belum ada catatan untuk dicari.")
        }
        if (offlineOnly) {
            return offlineEngine.smartSearchOffline(queryText, queryImage, notes)
        }

        return try {
            val catalog = notes.take(40).joinToString("\n") { note ->
                val snippet = note.searchablePlaintext.replace("\n", " ").take(260)
                "ID=${note.id} | Jenis=${note.noteType.name} | Judul=${note.title} | Ringkas/OCR=$snippet"
            }

            val prompt = content {
                if (queryImage != null) {
                    image(queryImage)
                }
                text(
                    """
                    Anda adalah mesin Pencarian Pintar NotaVault untuk dokumen hasil scan dan catatan.
                    ${if (queryImage != null) "Pengguna mengunggah foto/scan dokumen sebagai referensi pencarian." else ""}
                    ${if (queryText.isNotBlank()) "Kueri pengguna: \"$queryText\"" else "Cocokkan isi gambar scan dengan catatan yang paling relevan."}

                    Katalog Catatan Pengguna:
                    $catalog

                    Kembalikan ID catatan yang paling cocok secara semantik, visual, atau kecocokan teks OCR dalam JSON.
                    """.trimIndent()
                )
            }

            val jsonString = runCloudWithFallback(primarySearchModel, fallbackSearchModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return offlineEngine.smartSearchOffline(queryText, queryImage, notes)
            }

            val json = JSONObject(jsonString)
            val idArr = json.optJSONArray("matchingNoteIds")
            val ids = mutableListOf<String>()
            if (idArr != null) {
                for (i in 0 until idArr.length()) {
                    val id = idArr.optString(i, "").trim()
                    if (id.isNotBlank()) ids.add(id)
                }
            }
            SmartSearchResult(
                matchingNoteIds = ids,
                reasoning = json.optString("reasoning", "").trim(),
                engineLabel = "Gemini Cloud Search"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud Smart Search failed; falling back to Offline ML Kit + TF-IDF Search", e)
            offlineEngine.smartSearchOffline(queryText, queryImage, notes)
        }
    }

    // --- 6. PEMBACA GEMINI AI (INTERACTIVE READER Q&A & VOICE NARRATION PREP) ---

    suspend fun askGeminiReader(
        question: String,
        note: NoteItem,
        offlineOnly: Boolean = true
    ): GeminiReaderResponse {
        if (offlineOnly) {
            return GeminiReaderResponse(
                answer = offlineEngine.answerQuestionOffline(question, note),
                engineLabel = "Pembaca AI Offline (On-Device)"
            )
        }
        return try {
            val fullText = offlineEngine.buildReadablePlainText(note).take(45_000)
            val prompt = """
                Anda adalah Pembaca Gemini AI di aplikasi NotaVault.
                Jawab pertanyaan pengguna secara akurat, jelas, ramah, dan ringkas dalam Bahasa Indonesia berdasarkan isi catatan berikut.
                Jangan mengarang informasi di luar catatan.

                Isi Catatan:
                $fullText

                Pertanyaan Pengguna:
                $question
            """.trimIndent()

            val answer = runCloudWithFallback { model ->
                val buf = StringBuilder()
                model.generateContentStream(prompt).collect { buf.append(it.text.orEmpty()) }
                buf.toString().trim()
            }
            if (answer.isBlank()) {
                GeminiReaderResponse(
                    answer = offlineEngine.answerQuestionOffline(question, note),
                    engineLabel = "Pembaca AI Offline (Fallback)"
                )
            } else {
                GeminiReaderResponse(answer = answer, engineLabel = "Pembaca Gemini AI")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini Reader cloud failed; falling back to Offline Reader AI", e)
            GeminiReaderResponse(
                answer = offlineEngine.answerQuestionOffline(question, note),
                engineLabel = "Pembaca AI Offline (Fallback)"
            )
        }
    }

    fun buildNarrationText(note: NoteItem, section: ReaderSection): String =
        offlineEngine.buildNarrationScriptOffline(note, section)

    suspend fun downloadOfflineLanguagePack(targetLanguage: String): Result<String> =
        offlineEngine.downloadOfflineLanguagePack(targetLanguage)

    suspend fun getDownloadedTranslationLanguageCodes(): Set<String> =
        offlineEngine.getDownloadedTranslationLanguageCodes()

    suspend fun extractActionItems(note: NoteItem): List<String> =
        offlineEngine.extractActionItems(note)

    suspend fun polishGrammarAndTone(text: String, tone: String): String =
        offlineEngine.polishGrammarAndTone(text, tone)

    suspend fun suggestCategoryOrTag(text: String): String =
        offlineEngine.suggestCategoryOrTag(text)

    suspend fun continueWriting(text: String, offlineOnly: Boolean = true): String =
        offlineEngine.continueWritingOffline(text)
}
