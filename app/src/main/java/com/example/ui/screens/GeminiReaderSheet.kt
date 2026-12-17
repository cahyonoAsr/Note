package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ai.ReaderSection
import com.example.data.model.NoteItem
import com.example.media.VoiceReaderState
import com.example.ui.viewmodel.ReaderChatMessage
import kotlin.math.roundToInt

private val ReaderLanguages = listOf("Indonesia", "Inggris", "Arab", "Jepang", "Korea", "Melayu")

private val QuickReaderPrompts = listOf(
    "Jelaskan inti catatan ini",
    "Ekstrak daftar tugas",
    "Cari tanggal & angka penting",
    "Ringkas poin utama"
)

/**
 * Pembaca Gemini AI Bottom Sheet:
 * 1. Pembaca Suara Otomatis (100% Offline Android TTS — supports unlimited note lengths, speed & language)
 * 2. Pembaca Interaktif Gemini AI (Tanya & analisis catatan — works 100% offline on all devices + hybrid Gemini)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiReaderSheet(
    note: NoteItem,
    offlineAiOnly: Boolean,
    voiceState: VoiceReaderState,
    readerMessages: List<ReaderChatMessage>,
    isReaderThinking: Boolean,
    buildNarrationText: (NoteItem, ReaderSection) -> String,
    onSpeakText: (text: String, sectionLabel: String, language: String, rate: Float) -> Unit,
    onStopSpeaking: () -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onAskQuestion: (String) -> Unit,
    onClearMessages: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedSection by remember { mutableStateOf(ReaderSection.FULL_NOTE) }
    var selectedVoiceLang by remember { mutableStateOf(voiceState.languageLabel) }
    var questionDraft by remember { mutableStateOf("") }

    val availableSections = remember(note) {
        buildList {
            add(ReaderSection.FULL_NOTE)
            add(ReaderSection.AI_SUMMARY)
            if (note.audioTranscript.isNotBlank()) add(ReaderSection.AUDIO_TRANSCRIPT)
            if (note.audioTranslation.isNotBlank()) add(ReaderSection.TRANSLATION)
            if (note.ocrText.isNotBlank()) add(ReaderSection.OCR_SCAN)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = "Pembaca Gemini AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = note.title.ifBlank { "Catatan Tanpa Judul" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (offlineAiOnly) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (offlineAiOnly) Icons.Filled.WifiOff else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (offlineAiOnly) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                        Text(
                            text = if (offlineAiOnly) "Offline" else "Hibrida",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (offlineAiOnly) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            // SECTION 1: VOICE READER (100% OFFLINE TTS)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Pembaca Suara Otomatis (Offline)",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    // Section selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableSections.forEach { sec ->
                            FilterChip(
                                selected = selectedSection == sec,
                                onClick = { selectedSection = sec },
                                label = { Text(sec.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Voice Language selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Suara:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ReaderLanguages.forEach { lang ->
                            FilterChip(
                                selected = selectedVoiceLang == lang,
                                onClick = { selectedVoiceLang = lang },
                                label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    // Speed slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val rateText = "${((voiceState.speechRate * 100).roundToInt() / 100f)}x"
                        Text(
                            text = "Kecepatan $rateText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = voiceState.speechRate,
                            onValueChange = onSpeechRateChange,
                            valueRange = 0.7f..1.75f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (voiceState.isSpeaking) {
                        LinearProgressIndicator(
                            progress = { voiceState.progressFraction.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Sedang membacakan: ${voiceState.activeSectionLabel} ($selectedVoiceLang)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!voiceState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = voiceState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            if (voiceState.isSpeaking) {
                                onStopSpeaking()
                            } else {
                                val narration = buildNarrationText(note, selectedSection)
                                val langToUse = if (selectedSection == ReaderSection.TRANSLATION && note.audioTranslationLang.isNotBlank()) {
                                    note.audioTranslationLang
                                } else {
                                    selectedVoiceLang
                                }
                                onSpeakText(narration, selectedSection.label, langToUse, voiceState.speechRate)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (voiceState.isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("gemini_reader_speak_button")
                    ) {
                        Icon(
                            imageVector = if (voiceState.isSpeaking) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (voiceState.isSpeaking) "Hentikan Pembaca Suara" else "Bacakan ${selectedSection.label}"
                        )
                    }
                }
            }

            HorizontalDivider()

            // SECTION 2: INTERACTIVE GEMINI AI READER Q&A
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Tanya Pembaca Gemini AI",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (readerMessages.isNotEmpty()) {
                    TextButton(onClick = onClearMessages) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan")
                    }
                }
            }

            // Quick prompts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickReaderPrompts.forEach { prompt ->
                    AssistChip(
                        onClick = { if (!isReaderThinking) onAskQuestion(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Q&A message history
            if (readerMessages.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Tanyakan apa saja tentang catatan, transkrip audio, atau teks dokumen scan ini. Berfungsi 100% offline di semua perangkat maupun mode Hibrida Gemini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    readerMessages.forEach { msg ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (msg.isUser) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (msg.isUser) "Anda" else msg.engineLabel.ifBlank { "Pembaca Gemini AI" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (!msg.isUser) {
                                        IconButton(
                                            onClick = {
                                                onSpeakText(
                                                    msg.text,
                                                    "Jawaban Pembaca AI",
                                                    selectedVoiceLang,
                                                    voiceState.speechRate
                                                )
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Bacakan jawaban AI",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (isReaderThinking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Pembaca AI sedang menganalisis catatan...", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Ask question input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = questionDraft,
                    onValueChange = { questionDraft = it },
                    placeholder = { Text("Tanya isi catatan ini...") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gemini_reader_ask_input")
                )
                IconButton(
                    onClick = {
                        val q = questionDraft.trim()
                        if (q.isNotBlank() && !isReaderThinking) {
                            onAskQuestion(q)
                            questionDraft = ""
                        }
                    },
                    enabled = questionDraft.isNotBlank() && !isReaderThinking,
                    modifier = Modifier.testTag("gemini_reader_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim pertanyaan ke Pembaca Gemini AI",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
