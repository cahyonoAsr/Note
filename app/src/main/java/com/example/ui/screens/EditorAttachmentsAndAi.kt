package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.NoteItem
import com.example.media.ImageAssetHelper
import com.example.ui.viewmodel.AiTaskState
import java.io.File

val TranslationLanguages = listOf(
    "Indonesia",
    "Inggris",
    "Arab",
    "Jepang",
    "Korea",
    "Mandarin",
    "Prancis",
    "Jerman",
    "Spanyol",
    "Melayu"
)

@Composable
fun AudioAiStudioCard(
    note: NoteItem,
    isRecording: Boolean,
    recordingSeconds: Int,
    amplitudes: List<Float>,
    isDictatingOffline: Boolean,
    dictationPartialText: String,
    isPlaying: Boolean,
    selectedTargetLang: String,
    offlineAiOnly: Boolean,
    aiBusy: Boolean,
    onSelectTargetLang: (String) -> Unit,
    onToggleOfflineDictation: () -> Unit,
    onToggleRecord: () -> Unit,
    onTogglePlay: () -> Unit,
    onTranslateTranscript: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_ai_studio_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (offlineAiOnly) "Audio AI Offline • Dikte, Ringkas & Terjemah"
                            else "Audio AI • Transkrip, Ringkas & Terjemah",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = when {
                                isDictatingOffline -> "Mendengarkan dikte suara langsung..."
                                isRecording -> "Merekam suara... %02d:%02d".format(recordingSeconds / 60, recordingSeconds % 60)
                                else -> "Dikte suara offline instan atau rekam audio + terjemahan otomatis"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live dictation preview box
            if (isDictatingOffline || dictationPartialText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = dictationPartialText.ifBlank { "Silakan berbicara sekarang..." },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Live waveform visualizer during recording
            if (isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    amplitudes.takeLast(28).forEach { amp ->
                        val animH by animateFloatAsState(targetValue = (amp * 32f).coerceIn(5f, 34f), label = "amp")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(animH.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            // Target translation language chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Translate,
                    contentDescription = "Bahasa terjemahan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                TranslationLanguages.forEach { lang ->
                    FilterChip(
                        selected = selectedTargetLang == lang,
                        onClick = { onSelectTargetLang(lang) },
                        label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            // Action buttons: Offline Live Dictation + Record File + Play
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onToggleOfflineDictation,
                    enabled = isDictatingOffline || (!aiBusy && !isRecording),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDictatingOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_offline_dictation_button")
                ) {
                    Icon(
                        imageVector = if (isDictatingOffline) Icons.Filled.Stop else Icons.Filled.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isDictatingOffline) "Stop Dikte" else "Dikte Offline")
                }

                OutlinedButton(
                    onClick = onToggleRecord,
                    enabled = !aiBusy && !isDictatingOffline,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("audio_record_button")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = null,
                        tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRecording) "Stop Rekam" else "Rekam File")
                }

                if (note.audioLocalPath.isNotBlank() && File(note.audioLocalPath).exists()) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Hentikan audio" else "Putar rekaman",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Audio Transcript + Key Points + Translation cards
            if (note.audioTranscript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Transkripsi Audio Akurat", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(note.audioTranscript, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (note.audioKeyPoints.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Poin-Poin Penting Audio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text(note.audioKeyPoints, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }

            if (note.audioTranslation.isNotBlank() || note.audioTranscript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Terjemahan (${note.audioTranslationLang.ifBlank { selectedTargetLang }})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            TextButton(
                                onClick = { onTranslateTranscript(selectedTargetLang) },
                                enabled = !aiBusy
                            ) {
                                Text("Terjemahkan ke $selectedTargetLang")
                            }
                        }
                        if (note.audioTranslation.isNotBlank()) {
                            Text(
                                text = note.audioTranslation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageAndOcrCard(
    note: NoteItem,
    onAppendOcrToBody: (String) -> Unit
) {
    if (!note.hasImage && note.ocrText.isBlank()) return
    var showFullscreenPreview by remember(note.id, note.imageLocalPath, note.imageThumbBase64) {
        mutableStateOf(false)
    }

    if (showFullscreenPreview && note.hasImage) {
        FullscreenImagePreviewDialog(
            title = note.title.ifBlank { "Lampiran Gambar" },
            localPath = note.imageLocalPath,
            thumbBase64 = note.imageThumbBase64,
            onDismiss = { showFullscreenPreview = false }
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val hasLocalFile = note.imageLocalPath.isNotBlank() && File(note.imageLocalPath).exists()
            val decodedFallback = remember(note.imageThumbBase64, hasLocalFile) {
                if (!hasLocalFile && note.imageThumbBase64.isNotBlank()) {
                    ImageAssetHelper.decodeThumbnailBase64(note.imageThumbBase64)
                } else null
            }

            if (hasLocalFile || decodedFallback != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clickable(
                            onClickLabel = "Buka pratinjau dan perbesar gambar",
                            onClick = { showFullscreenPreview = true }
                        )
                        .testTag("note_image_preview_trigger")
                ) {
                    if (hasLocalFile) {
                        AsyncImage(
                            model = File(note.imageLocalPath),
                            contentDescription = "Lampiran gambar catatan, ketuk untuk memperbesar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        )
                    } else if (decodedFallback != null) {
                        Image(
                            bitmap = decodedFallback.asImageBitmap(),
                            contentDescription = "Lampiran gambar terenkripsi, ketuk untuk memperbesar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Perbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            if (note.ocrText.isNotBlank()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DocumentScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Hasil Scan & OCR AI", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = { onAppendOcrToBody(note.ocrText) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salin ke Catatan")
                        }
                    }
                    Text(
                        text = note.ocrText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CanvasPreviewCard(
    note: NoteItem,
    onOpenCanvas: () -> Unit
) {
    if (!note.hasCanvas) return
    var showFullscreenCanvas by remember(note.id, note.canvasLocalPath, note.canvasThumbBase64) {
        mutableStateOf(false)
    }

    if (showFullscreenCanvas) {
        FullscreenImagePreviewDialog(
            title = note.title.ifBlank { "Sketsa Kanvas" },
            localPath = note.canvasLocalPath,
            thumbBase64 = note.canvasThumbBase64,
            onDismiss = { showFullscreenCanvas = false }
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val hasLocalCanvas = note.canvasLocalPath.isNotBlank() && File(note.canvasLocalPath).exists()
            val decodedCanvas = remember(note.canvasThumbBase64, hasLocalCanvas) {
                if (!hasLocalCanvas && note.canvasThumbBase64.isNotBlank()) {
                    ImageAssetHelper.decodeThumbnailBase64(note.canvasThumbBase64)
                } else null
            }

            if (hasLocalCanvas || decodedCanvas != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clickable(
                            onClickLabel = "Buka pratinjau dan perbesar sketsa",
                            onClick = { showFullscreenCanvas = true }
                        )
                        .testTag("note_canvas_preview_trigger")
                ) {
                    if (hasLocalCanvas) {
                        AsyncImage(
                            model = File(note.canvasLocalPath),
                            contentDescription = "Sketsa kanvas catatan, ketuk untuk memperbesar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                    } else if (decodedCanvas != null) {
                        Image(
                            bitmap = decodedCanvas.asImageBitmap(),
                            contentDescription = "Sketsa terenkripsi, ketuk untuk memperbesar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Perbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sketsa / Diagram Kanvas", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = onOpenCanvas) {
                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gambar Ulang")
                }
            }
        }
    }
}

@Composable
fun AiSummaryCard(
    summaryText: String,
    offlineAiOnly: Boolean,
    aiTaskState: AiTaskState,
    onSummarizeClick: () -> Unit,
    onOpenReaderClick: () -> Unit,
    onDismissError: () -> Unit,
    onHideSummary: () -> Unit
) {
    if (summaryText.isBlank() && aiTaskState is AiTaskState.Idle) {
        return
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (offlineAiOnly) "Ringkasan AI (Offline)" else "Ringkasan Gemini AI",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenReaderClick,
                        modifier = Modifier.testTag("summary_open_reader_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Buka Pembaca Gemini AI",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onSummarizeClick,
                        enabled = aiTaskState !is AiTaskState.Loading && aiTaskState !is AiTaskState.Streaming,
                        modifier = Modifier.testTag("ai_summarize_button")
                    ) {
                        Text(if (summaryText.isBlank()) "Ringkas AI" else "Perbarui")
                    }
                    IconButton(
                        onClick = onHideSummary,
                        modifier = Modifier.testTag("ai_summary_hide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Sembunyikan ringkasan AI",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            when (aiTaskState) {
                is AiTaskState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(aiTaskState.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                is AiTaskState.Streaming -> {
                    Text(aiTaskState.text, style = MaterialTheme.typography.bodySmall)
                }
                is AiTaskState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = aiTaskState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissError) { Text("Tutup") }
                        }
                    }
                }
                AiTaskState.Idle -> {
                    if (summaryText.isNotBlank()) {
                        Text(summaryText, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            text = "Pahami poin-poin utama catatan panjang secara instan dengan sekali ketuk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
