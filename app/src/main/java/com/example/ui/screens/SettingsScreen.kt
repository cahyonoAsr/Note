package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.VaultUserProfile
import com.example.data.ai.OfflineAiEngine
import com.example.security.VaultSettings
import com.example.ui.theme.AppColorTheme
import kotlin.math.roundToInt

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
    onSelectAppColorTheme: (Int) -> Unit,
    onToggleFrostCoverEnabled: (Boolean) -> Unit,
    onSelectFrostCoverTheme: (Int) -> Unit,
    onSetFrostTimeoutSeconds: (Int) -> Unit,
    onSetFrostAnimSpeedMs: (Int) -> Unit,
    onSetFrostIntensity: (Float) -> Unit,
    onToggleFrostShowClock: (Boolean) -> Unit,
    onToggleFrostShowSeconds: (Boolean) -> Unit,
    onToggleFrostKeepScreenOn: (Boolean) -> Unit,
    onPreviewFrostCover: () -> Unit,
    onTogglePrivacyScreenLock: (Boolean) -> Unit,
    onSetTtsSpeechRate: (Float) -> Unit,
    onConnectGoogleAccount: () -> Unit,
    onSignOut: () -> Unit,
    isOwnerAdmin: Boolean = false,
    pendingAccessRequestsCount: Int = 0,
    approvedUsersCount: Int = 0,
    onOpenAdminAccess: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var showPassphraseDialog by remember { mutableStateOf(false) }
    var passphraseDraft by remember { mutableStateOf("") }
    var passphraseConfirm by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Setelan, Tema & Layar Frost") },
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
                                    text = user.displayName.firstOrNull()?.uppercase() ?: "C",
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

            // Owner-Only Admin Access Control Card (visible exclusively to saputragadel@gmail.com)
            if (isOwnerAdmin) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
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
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kontrol Izin Akses (Admin Utama)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "$approvedUsersCount akun diizinkan • $pendingAccessRequestsCount permintaan menunggu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (pendingAccessRequestsCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.error
                                ) {
                                    Text(
                                        text = "$pendingAccessRequestsCount Baru",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = onOpenAdminAccess,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_admin_access_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Kelola Akun Google yang Diizinkan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Full-Screen Frost Screen Cover & Black Clock Theme Settings Card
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
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Penutup Layar Frost & Jam Layar Hitam", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Animasi jaring frost kaca beku ala CapLensa yang hanya aktif saat layar benar-benar diam, lengkap dengan tema Jam Layar Hitam AMOLED.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.frostCoverEnabled,
                            onCheckedChange = onToggleFrostCoverEnabled,
                            modifier = Modifier.testTag("toggle_frost_cover_switch")
                        )
                    }

                    // 10 Frost Visual Themes + 1 Pure Black AMOLED Clock Theme
                    Text(
                        text = "Tema Penutup Layar (10 Tema Frost + Jam Layar Hitam AMOLED)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FrostCoverTheme.entries.forEach { coverTheme ->
                            val selected = settings.frostCoverTheme == coverTheme.id
                            Surface(
                                onClick = { onSelectFrostCoverTheme(coverTheme.id) },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(126.dp)
                                    .testTag("frost_theme_card_${coverTheme.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(
                                                if (coverTheme.isBlackClock) {
                                                    Brush.verticalGradient(listOf(Color.Black, Color.Black))
                                                } else {
                                                    Brush.linearGradient(
                                                        listOf(coverTheme.baseTop, coverTheme.baseBottom)
                                                    )
                                                }
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = coverTheme.crystalAccent.copy(alpha = 0.45f),
                                                shape = RoundedCornerShape(11.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (coverTheme.isBlackClock) "09:41" else "12:00",
                                            fontSize = if (coverTheme.isBlackClock) 22.sp else 18.sp,
                                            fontWeight = FontWeight.Light,
                                            color = coverTheme.textColor
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = "Terpilih",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = coverTheme.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = coverTheme.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // Configurable Display Timeout ("Waktu tampil bisa di atur")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Waktu Tampil Otomatis",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = formatFrostTimeoutLabel(settings.frostTimeoutSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "Manual",
                            5 to "5 dtk",
                            15 to "15 dtk",
                            30 to "30 dtk",
                            60 to "1 mnt",
                            120 to "2 mnt",
                            300 to "5 mnt"
                        ).forEach { (sec, label) ->
                            FilterChip(
                                selected = settings.frostTimeoutSeconds == sec,
                                onClick = { onSetFrostTimeoutSeconds(sec) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("frost_timeout_chip_$sec")
                            )
                        }
                    }

                    // Fine-grained timer slider (5s - 300s)
                    Column {
                        Slider(
                            value = settings.frostTimeoutSeconds.toFloat(),
                            onValueChange = { raw ->
                                val snapped = if (raw < 5f) 0 else ((raw / 5f).roundToInt() * 5).coerceIn(5, 300)
                                onSetFrostTimeoutSeconds(snapped)
                            },
                            valueRange = 0f..300f,
                            enabled = settings.frostCoverEnabled,
                            modifier = Modifier.testTag("frost_timeout_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Manual", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Geser untuk atur waktu (5 dtk – 5 mnt)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Frost Animation Speed
                    Text(
                        text = "Kecepatan Animasi Frost",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            600 to "Cepat",
                            1100 to "Normal",
                            2000 to "Lambat"
                        ).forEach { (ms, label) ->
                            FilterChip(
                                selected = settings.frostAnimSpeedMs == ms,
                                onClick = { onSetFrostAnimSpeedMs(ms) },
                                label = { Text(label) }
                            )
                        }
                    }

                    // Frost Crystal Intensity Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Intensitas Kristal & Embun Frost",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${(settings.frostIntensity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = settings.frostIntensity,
                        onValueChange = onSetFrostIntensity,
                        valueRange = 0.35f..1.0f
                    )

                    // Clock & Screen Options
                    val isBlackClockSelected = settings.frostCoverTheme == FrostCoverTheme.BLACK_CLOCK.id
                    if (!isBlackClockSelected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tampilkan Jam & Tanggal", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Tampilkan jam besar di atas lapisan frost.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.frostShowClock,
                                onCheckedChange = onToggleFrostShowClock
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tampilkan Detik pada Jam", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Format jam lengkap dengan penunjuk detik (:ss).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.frostShowSeconds,
                            onCheckedChange = onToggleFrostShowSeconds
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Jaga Layar Menyala saat Jam Tampil", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Cocok untuk mode Jam Latar Hitam di meja agar layar tidak mati otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.frostKeepScreenOn,
                            onCheckedChange = onToggleFrostKeepScreenOn
                        )
                    }

                    Button(
                        onClick = onPreviewFrostCover,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("preview_frost_cover_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pratinjau Penutup Layar Sekarang")
                    }
                }
            }

            // App Theme Picker: Light/Dark + 5 New Color Palettes (6 Total)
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
                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Tema Tampilan & Warna Aplikasi", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Pilih mode terang/gelap serta 12 palet warna aplikasi termasuk Layar Hitam AMOLED.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppColorTheme.entries.forEach { palette ->
                            val selected = settings.appColorTheme == palette.id
                            Surface(
                                onClick = { onSelectAppColorTheme(palette.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .width(114.dp)
                                    .testTag("app_theme_card_${palette.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.previewSwatch)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.previewAccent)
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Tema terpilih",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = palette.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = palette.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AI Offline, TTS Speed & Multi-Device Engine Card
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Kecepatan Suara Pembaca AI", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = "${((settings.ttsSpeechRate * 10).roundToInt() / 10f)}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = settings.ttsSpeechRate,
                        onValueChange = onSetTtsSpeechRate,
                        valueRange = 0.6f..2.0f
                    )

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

            // Security, Privacy Screen & E2EE Passphrase Section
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
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Layar Privasi (Blokir Screenshot & Recent Apps)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Sembunyikan isi catatan dari cuplikan Recent Apps dan cegah tangkapan layar tidak diinginkan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.privacyScreenLock,
                            onCheckedChange = onTogglePrivacyScreenLock,
                            modifier = Modifier.testTag("toggle_privacy_screen_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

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

private fun formatFrostTimeoutLabel(seconds: Int): String {
    if (seconds <= 0) return "Manual saja"
    val mins = seconds / 60
    val remSec = seconds % 60
    return when {
        mins == 0 -> "$remSec detik"
        remSec == 0 -> "$mins menit"
        else -> "$mins menit $remSec detik"
    }
}
