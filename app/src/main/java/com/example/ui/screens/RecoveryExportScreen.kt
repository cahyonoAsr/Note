package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ExportFormat
import com.example.data.model.RecoveryReport
import com.example.data.model.SyncState
import com.example.ui.viewmodel.NotaVaultUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecoveryExportScreen(
    uiState: NotaVaultUiState,
    totalNotesCount: Int,
    externalTxtPath: String,
    onBack: () -> Unit,
    onRunAutoRecovery: () -> Unit,
    onExportAll: (ExportFormat) -> Unit
) {
    BackHandler(onBack = onBack)
    val dateFmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pemulihan & Ekspor") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("recovery_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 3-Layer Security & Storage Status Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Arsitektur Penyimpanan 3 Lapis",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StorageLayerItem(
                        icon = Icons.Filled.CloudDone,
                        title = "Sinkronisasi Cloud Real-Time (E2EE)",
                        subtitle = when (uiState.syncState) {
                            SyncState.SYNCED -> "Aktif • Data terenkripsi AES-256-GCM sebelum dikirim ke cloud."
                            SyncState.SYNCING -> "Menyinkronkan perubahan terenkripsi..."
                            else -> "Siaga offline • Otomatis sinkron saat perangkat online."
                        }
                    )
                    StorageLayerItem(
                        icon = Icons.Filled.Security,
                        title = "Basis Data Lokal Terenkripsi (Room + Keystore)",
                        subtitle = "$totalNotesCount catatan tersimpan dengan kunci perangkat keras Android Keystore."
                    )
                    StorageLayerItem(
                        icon = Icons.Filled.FolderOpen,
                        title = "Memori Eksternal .TXT (${uiState.storedTxtCount} file)",
                        subtitle = "Lokasi: $externalTxtPath — dapat dibuka di File Manager biasa & membawa blok E2EE internal."
                    )
                }
            }

            // Auto-Recovery Section
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Restore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Pemulihan Otomatis Sistem",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Memindai file .txt eksternal dan jurnal cadangan terenkripsi untuk memulihkan catatan secara otomatis jika terjadi kegagalan sistem atau reset aplikasi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onRunAutoRecovery,
                        enabled = !uiState.isRecovering,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_auto_recovery_button")
                    ) {
                        if (uiState.isRecovering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memindai & Memverifikasi Blok E2EE...")
                        } else {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Jalankan Pemulihan Otomatis")
                        }
                    }

                    val report: RecoveryReport? = uiState.lastRecoveryReport
                    if (report != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Laporan Pemulihan (${dateFmt.format(Date(report.timestampMillis))})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "• Dipulihkan dari file .txt eksternal: ${report.recoveredFromTxt}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "• Dipulihkan dari jurnal cadangan: ${report.recoveredFromJournal}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "• Catatan sudah utuh terverifikasi: ${report.alreadyPresent}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (report.unreadableEncrypted > 0) {
                                    Text(
                                        text = "• Blok terenkripsi kunci lain: ${report.unreadableEncrypted}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Batch Multi-Format Export Section
            Text(
                text = "Ekspor Semua Catatan ($totalNotesCount entri)",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Simpan ke Documents/NotaVault/Exports/ dan bagikan langsung dalam format pilihan Anda:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExportFormatCard(
                    icon = Icons.Filled.PictureAsPdf,
                    title = "Ekspor ke PDF (.pdf)",
                    subtitle = "Dokumen rapi siap cetak dengan gambar, sketsa, dan ringkasan AI.",
                    onClick = { onExportAll(ExportFormat.PDF) },
                    testTag = "export_all_pdf"
                )
                ExportFormatCard(
                    icon = Icons.Filled.TableChart,
                    title = "Ekspor ke CSV (.csv)",
                    subtitle = "Format tabel UTF-8 kompatibel Excel & Google Sheets.",
                    onClick = { onExportAll(ExportFormat.CSV) },
                    testTag = "export_all_csv"
                )
                ExportFormatCard(
                    icon = Icons.Filled.Description,
                    title = "Ekspor ke Word (.docx)",
                    subtitle = "Dokumen Office Open XML siap diedit di Microsoft Word / Google Docs.",
                    onClick = { onExportAll(ExportFormat.DOCX) },
                    testTag = "export_all_docx"
                )
                ExportFormatCard(
                    icon = Icons.Filled.Lock,
                    title = "Ekspor ke Teks (.txt)",
                    subtitle = "Teks polos UTF-8 tanpa batas karakter yang ringan & universal.",
                    onClick = { onExportAll(ExportFormat.TXT) },
                    testTag = "export_all_txt"
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StorageLayerItem(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExportFormatCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = "Ekspor",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
