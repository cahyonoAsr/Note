package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.VaultUserProfile
import com.example.data.ai.OfflineAiEngine
import com.example.security.VaultSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    user: VaultUserProfile,
    settings: VaultSettings,
    downloadedLangCodes: Set<String>,
    isDownloadingLangPack: Boolean,
    externalTxtPath: String,
    onBack: () -> Unit,
    onUpdatePassphrase: (String) -> Unit,
    onToggleOfflineAiOnly: (Boolean) -> Unit,
    onDownloadLanguagePack: (String) -> Unit,
    onToggleHybridTxt: (Boolean) -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSelectThemeMode: (Int) -> Unit,
    onConnectGoogleAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showPassphraseDialog by remember { mutableStateOf(false) }
    var passphraseDraft by remember { mutableStateOf("") }
    var passphraseConfirm by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Setelan, AI Offline & Keamanan") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Account / Device Mode Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            val photo = user.photoUrl
                            if (!photo.isNullOrBlank()) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = "Foto pengguna",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = user.displayName.firstOrNull()?.uppercase() ?: "N",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (user.isCloudSignedIn) {
                                    user.email.ifBlank { "Akun Google Cloud Sync Aktif" }
                                } else {
                                    "Mode Brankas Offline Lokal (Semua Perangkat)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!user.isCloudSignedIn) {
                        Button(
                            onClick = onConnectGoogleAccount,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("connect_google_cloud_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hubungkan Google untuk Cloud Sync")
                        }
                    }
                }
            }

            // AI Offline & Multi-Device Engine Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (settings.offlineAiOnly) Icons.Filled.WifiOff else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mode AI Offline Penuh (Semua Perangkat)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (settings.offlineAiOnly) {
                                    "Aktif: Pembaca AI, TTS Suara, OCR Scan ML Kit, Ringkasan, Pencarian Pintar & Terjemahan berjalan 100% lokal tanpa internet."
                                } else {
                                    "Mode Hibrida: Menggunakan Gemini Cloud AI saat online dan otomatis beralih ke AI Offline jika tidak ada sinyal."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.offlineAiOnly,
                            onCheckedChange = onToggleOfflineAiOnly,
                            modifier = Modifier.testTag("toggle_offline_ai_switch")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Paket Bahasa Terjemahan Offline (Unduh 1x)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        if (isDownloadingLangPack) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TranslationLanguages.forEach { lang ->
                            val code = OfflineAiEngine.mapLanguageToMlKitCode(lang)
                            val installed = code in downloadedLangCodes
                            FilterChip(
                                selected = installed,
                                onClick = {
                                    if (!isDownloadingLangPack) {
                                        onDownloadLanguagePack(lang)
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (installed) Icons.Filled.Check else Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = if (installed) "$lang (Siap)" else lang,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // E2EE Passphrase Section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enkripsi End-to-End (AES-256-GCM)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (settings.hasCustomPassphrase) {
                                    "Frasa sandi kustom aktif untuk privasi zero-knowledge."
                                } else {
                                    "Kunci E2EE aktif. Anda dapat menambahkan frasa sandi kustom tambahan."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showPassphraseDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("change_passphrase_button")
                    ) {
                        Text(if (settings.hasCustomPassphrase) "Ubah Frasa Sandi E2EE" else "Atur Frasa Sandi E2EE Kustom")
                    }
                }
            }

            // External TXT Storage & Cloud Sync
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("File .TXT Terbaca di File Manager", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Tampilkan teks UTF-8 di atas blok enkripsi internal agar bisa dibuka di File Manager biasa. Lokasi: $externalTxtPath",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.hybridReadableTxt,
                            onCheckedChange = onToggleHybridTxt
                        )
                    }

                    if (user.isCloudSignedIn) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sinkronisasi Cloud Real-Time", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Otomatis sinkronkan catatan terenkripsi antar perangkat saat online.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoSyncCloud,
                                onCheckedChange = onToggleAutoSync
                            )
                        }
                    }
                }
            }

            // Theme Picker
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Tema Tampilan", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Sistem", 1 to "Terang", 2 to "Gelap").forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (user.isCloudSignedIn) "Keluar dari Akun" else "Kembali ke Layar Masuk")
            }
        }
    }

    if (showPassphraseDialog) {
        val mismatch = passphraseDraft.isNotEmpty() && passphraseConfirm.isNotEmpty() && passphraseDraft != passphraseConfirm
        AlertDialog(
            onDismissRequest = {
                showPassphraseDialog = false
                passphraseDraft = ""
                passphraseConfirm = ""
            },
            title = { Text("Frasa Sandi E2EE") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Semua catatan akan dienkripsi ulang dengan AES-256-GCM menggunakan frasa sandi ini. Kosongkan untuk kembali ke kunci default.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = passphraseDraft,
                        onValueChange = { passphraseDraft = it },
                        label = { Text("Frasa sandi baru") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passphraseConfirm,
                        onValueChange = { passphraseConfirm = it },
                        label = { Text("Konfirmasi frasa sandi") },
                        visualTransformation = PasswordVisualTransformation(),
                        isError = mismatch,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdatePassphrase(passphraseDraft)
                        passphraseDraft = ""
                        passphraseConfirm = ""
                        showPassphraseDialog = false
                    },
                    enabled = !mismatch && passphraseDraft == passphraseConfirm
                ) {
                    Text("Simpan & Enkripsi Ulang")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPassphraseDialog = false
                    passphraseDraft = ""
                    passphraseConfirm = ""
                }) {
                    Text("Batal")
                }
            }
        )
    }
}
