package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.AccessControlRepository
import com.example.data.remote.AccessGrantDoc
import com.example.data.remote.AccessGrantStatus
import kotlinx.coroutines.launch

private enum class AdminFilterTab(val label: String) {
    ALL("Semua"),
    PENDING("Menunggu"),
    APPROVED("Diizinkan"),
    REVOKED("Dicabut")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAccessScreen(
    grants: List<AccessGrantDoc>,
    onBack: () -> Unit,
    onGrantOrUpdate: suspend (email: String, status: AccessGrantStatus, displayName: String, note: String) -> Result<Unit>,
    onDeleteGrant: suspend (email: String) -> Result<Unit>
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var emailInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(AdminFilterTab.ALL) }

    val pendingCount = remember(grants) { grants.count { it.resolvedStatus() == AccessGrantStatus.PENDING } }
    val approvedCount = remember(grants) { grants.count { it.resolvedStatus() == AccessGrantStatus.APPROVED } }
    val revokedCount = remember(grants) { grants.count { it.resolvedStatus() == AccessGrantStatus.REVOKED } }

    val filteredGrants = remember(grants, activeTab) {
        when (activeTab) {
            AdminFilterTab.ALL -> grants
            AdminFilterTab.PENDING -> grants.filter { it.resolvedStatus() == AccessGrantStatus.PENDING }
            AdminFilterTab.APPROVED -> grants.filter { it.resolvedStatus() == AccessGrantStatus.APPROVED }
            AdminFilterTab.REVOKED -> grants.filter { it.resolvedStatus() == AccessGrantStatus.REVOKED }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Kelola Izin Akses Admin") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_access_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // Permanent Owner Banner
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pemilik Utama (Admin Tetap)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = AccessControlRepository.OWNER_ADMIN_EMAIL,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Hanya akun ini yang dapat menyetujui, menambahkan, atau mencabut izin akun Google lain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Direct Add & Approve Email Card
            item {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Izinkan Akun Google Baru",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it },
                            label = { Text("Email Google (contoh@gmail.com)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_email_input")
                        )

                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { if (it.length <= 200) noteInput = it },
                            label = { Text("Catatan / Nama (opsional)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_add_note_input")
                        )

                        Button(
                            onClick = {
                                val normalized = AccessControlRepository.normalizeEmail(emailInput)
                                if (!AccessControlRepository.isValidEmail(normalized)) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Format email Google tidak valid.")
                                    }
                                    return@Button
                                }
                                if (AccessControlRepository.isOwnerAdmin(normalized)) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Akun pemilik utama sudah otomatis diizinkan.")
                                    }
                                    return@Button
                                }
                                isSaving = true
                                scope.launch {
                                    val result = onGrantOrUpdate(
                                        normalized,
                                        AccessGrantStatus.APPROVED,
                                        "",
                                        noteInput.trim()
                                    )
                                    isSaving = false
                                    result.onSuccess {
                                        emailInput = ""
                                        noteInput = ""
                                        snackbarHostState.showSnackbar("Izin diberikan untuk $normalized")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            err.localizedMessage ?: "Gagal menyimpan izin."
                                        )
                                    }
                                }
                            },
                            enabled = !isSaving && emailInput.isNotBlank(),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_grant_access_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menyimpan...")
                            } else {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Izinkan Akses", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Status filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminFilterTab.entries.forEach { tab ->
                        val count = when (tab) {
                            AdminFilterTab.ALL -> grants.size
                            AdminFilterTab.PENDING -> pendingCount
                            AdminFilterTab.APPROVED -> approvedCount
                            AdminFilterTab.REVOKED -> revokedCount
                        }
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text("${tab.label} ($count)") },
                            modifier = Modifier.testTag("admin_filter_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredGrants.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Belum ada akun di daftar ini",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tambahkan email Google di atas atau tunggu permintaan akses dari pengguna lain.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredGrants, key = { it.email }) { grant ->
                    AccessGrantCard(
                        grant = grant,
                        onApprove = {
                            scope.launch {
                                onGrantOrUpdate(
                                    grant.email,
                                    AccessGrantStatus.APPROVED,
                                    grant.displayName,
                                    grant.note
                                ).onSuccess {
                                    snackbarHostState.showSnackbar("Akses disetujui untuk ${grant.email}")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal menyetujui.")
                                }
                            }
                        },
                        onRevoke = {
                            scope.launch {
                                onGrantOrUpdate(
                                    grant.email,
                                    AccessGrantStatus.REVOKED,
                                    grant.displayName,
                                    grant.note
                                ).onSuccess {
                                    snackbarHostState.showSnackbar("Akses dicabut untuk ${grant.email}")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal mencabut akses.")
                                }
                            }
                        },
                        onDelete = {
                            scope.launch {
                                onDeleteGrant(grant.email).onSuccess {
                                    snackbarHostState.showSnackbar("Data ${grant.email} dihapus")
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal menghapus data.")
                                }
                            }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun AccessGrantCard(
    grant: AccessGrantDoc,
    onApprove: () -> Unit,
    onRevoke: () -> Unit,
    onDelete: () -> Unit
) {
    val status = grant.resolvedStatus()
    val (statusLabel, badgeBg, badgeFg) = when (status) {
        AccessGrantStatus.APPROVED -> Triple(
            "DIIZINKAN",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        AccessGrantStatus.PENDING -> Triple(
            "MENUNGGU",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        AccessGrantStatus.REVOKED -> Triple(
            "DICABUT",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = grant.email,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (grant.displayName.isNotBlank()) {
                        Text(
                            text = grant.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (grant.note.isNotBlank()) {
                        Text(
                            text = "Catatan: ${grant.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (status) {
                    AccessGrantStatus.PENDING -> {
                        Button(
                            onClick = onApprove,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Izinkan")
                        }
                        OutlinedButton(
                            onClick = onRevoke,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tolak")
                        }
                    }

                    AccessGrantStatus.APPROVED -> {
                        OutlinedButton(
                            onClick = onRevoke,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cabut Akses")
                        }
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(onClick = onDelete) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Hapus akun dari daftar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AccessGrantStatus.REVOKED -> {
                        FilledTonalButton(
                            onClick = onApprove,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Izinkan Lagi")
                        }
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(onClick = onDelete) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Hapus akun dari daftar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
