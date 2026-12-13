package com.example.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SecurityCryptoHelper
import com.example.data.model.FeatureCatalog
import com.example.data.model.FeatureStatus
import com.example.data.model.UserProfile
import com.example.system.DeviceControlManager
import com.example.system.DocumentManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel
import java.io.File

@Composable
fun SecurityScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val activityLogsState by viewModel.activityLogsState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data ?: UserProfile()
    val biometricSupported = remember { SecurityCryptoHelper.canUseBiometric(context) }
    val keystoreReady = remember { SecurityCryptoHelper.isKeystoreReady() }

    var pinInput by remember { mutableStateOf("") }
    var vaultNote by remember { mutableStateOf("") }
    var securityFeedback by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var matrixFilter by remember { mutableStateOf<FeatureStatus?>(null) }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val exactAlarmAllowed = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        } else true
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        result[Manifest.permission.RECORD_AUDIO]?.let { micGranted = it }
        result[Manifest.permission.CAMERA]?.let { cameraGranted = it }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            result[Manifest.permission.POST_NOTIFICATIONS]?.let { notifGranted = it }
        }
    }

    LaunchedEffect(Unit) {
        SecurityCryptoHelper.readEncryptedVaultNote(context).onSuccess { loaded ->
            vaultNote = loaded
        }
    }

    val filteredMatrix = FeatureCatalog.trackingMatrix.filter {
        matrixFilter == null || it.status == matrixFilter
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Security, Vault & Transparency", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Biometric lock, PIN, AES-256 Keystore vault, runtime permissions, privacy wipe & feature matrix",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (statusMessage != null) {
            item { StatusNoticeBanner(statusMessage!!, isError = false) }
        }
        if (securityFeedback != null) {
            item { StatusNoticeBanner(securityFeedback!!, isError = false) }
        }

        // 1. PIN & Biometric Lock
        item {
            GlassCard(borderColor = NeonViolet.copy(alpha = 0.5f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = NeonViolet)
                    Text("App Lock & Biometrics", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 8) pinInput = it },
                    label = { Text("Set 4–8 digit Security PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("security_pin_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (pinInput.length >= 4) {
                                viewModel.setPinProtection(pinInput, true)
                                pinInput = ""
                            } else {
                                securityFeedback = "PIN must be at least 4 digits."
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("security_enable_pin_button")
                    ) {
                        Text(if (profile.pinEnabled) "Update PIN" else "Enable PIN")
                    }
                    if (profile.pinEnabled) {
                        OutlinedButton(
                            onClick = { viewModel.setPinProtection("", false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Disable PIN")
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = HoloCyan)
                            Text("Biometric Unlock", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            if (biometricSupported) "Fingerprint / face unlock supported on this device"
                            else "No enrolled biometric hardware detected on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.biometricEnabled,
                        enabled = biometricSupported,
                        onCheckedChange = { enabled ->
                            viewModel.updateProfile(
                                mapOf("biometricEnabled" to enabled),
                                feedback = if (enabled) "Biometric lock enabled." else "Biometric lock disabled."
                            )
                        },
                        modifier = Modifier.testTag("security_biometric_switch")
                    )
                }

                if (profile.pinEnabled || profile.biometricEnabled) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.lockAppNow() },
                        modifier = Modifier.fillMaxWidth().testTag("lock_now_button")
                    ) {
                        Text("Lock SK AI Now")
                    }
                }
            }
        }

        // 2. Android Keystore AES-256 Encrypted Private Vault
        item {
            GlassCard(borderColor = EmeraldGlow.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VpnKey, contentDescription = null, tint = EmeraldGlow)
                    Text("Hardware Keystore Encrypted Vault", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "AES-256-GCM hardware-backed status: ${if (keystoreReady) "Active & Ready" else "Unavailable"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (keystoreReady) EmeraldGlow else CrimsonAlert
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = vaultNote,
                    onValueChange = { vaultNote = it },
                    label = { Text("Private AES-256 Encrypted Local Vault Note") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("keystore_vault_input")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        securityFeedback = SecurityCryptoHelper.saveEncryptedVaultNote(context, vaultNote)
                            .fold(
                                onSuccess = {
                                    viewModel.logCustomActivity("VAULT_ENCRYPTED", "Updated Keystore AES-256 vault note")
                                    "Saved & encrypted with Android Keystore AES-256-GCM."
                                },
                                onFailure = { it.localizedMessage ?: "Encryption failed." }
                            )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("keystore_save_button")
                ) {
                    Text("Encrypt & Save Locally")
                }
            }
        }

        // 3. Runtime Permissions Center
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = HoloCyan)
                    Text("Permissions & Privacy Controls", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                PermissionRow("Microphone (RECORD_AUDIO)", micGranted) {
                    permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                }
                PermissionRow("Camera (CAMERA)", cameraGranted) {
                    permLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow("Notifications (POST_NOTIFICATIONS)", notifGranted) {
                        permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Exact Alarms (SCHEDULE_EXACT_ALARM)", style = MaterialTheme.typography.bodySmall)
                        Text(
                            if (exactAlarmAllowed) "Granted" else "Tap to configure",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (exactAlarmAllowed) EmeraldGlow else AmberPulse
                        )
                    }
                    if (!exactAlarmAllowed) {
                        TextButton(onClick = { DeviceControlManager.openExactAlarmSettings(context) }) {
                            Text("Grant")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.exportAllData { json ->
                                val outFile = File(context.cacheDir, "sk_ai_export_${System.currentTimeMillis()}.json")
                                outFile.writeText(json, Charsets.UTF_8)
                                DocumentManager.shareFile(context, outFile, "application/json")
                                securityFeedback = "Exported all personal SK AI data to JSON."
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("export_all_data_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                        modifier = Modifier.weight(1f).testTag("delete_all_data_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Wipe Data")
                    }
                }
            }
        }

        // 4. Activity Audit Log
        item {
            Text("RECENT SECURITY & ACTIVITY LOG", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
        when (val logs = activityLogsState) {
            is DataState.Success -> {
                items(logs.data.take(10), key = { it.id }) { log ->
                    GlassCard(cornerRadius = 14.dp) {
                        Text(log.actionType, style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                        Text(log.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            is DataState.Error -> item { StatusNoticeBanner(logs.message, isError = true) }
            is DataState.Loading -> item { Text("Loading audit logs…") }
        }

        // 5. Complete Feature Tracking Matrix (Honest Transparency)
        item {
            Spacer(Modifier.height(4.dp))
            Text("FEATURE TRACKING MATRIX", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Text(
                "Honest capability status across all SK AI modules",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = matrixFilter == null, onClick = { matrixFilter = null }, label = { Text("All (${FeatureCatalog.trackingMatrix.size})") })
                FeatureStatus.entries.forEach { st ->
                    FilterChip(
                        selected = matrixFilter == st,
                        onClick = { matrixFilter = st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        items(filteredMatrix) { entry ->
            val accent = when (entry.status) {
                FeatureStatus.AVAILABLE -> EmeraldGlow
                FeatureStatus.DEVICE_DEPENDENT -> AmberPulse
                FeatureStatus.FUTURE -> NeonViolet
            }
            GlassCard(borderColor = accent.copy(alpha = 0.45f), cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = entry.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Implementation: ${entry.implementation}", style = MaterialTheme.typography.bodySmall)
                Text("APIs: ${entry.apis} • Permissions: ${entry.permissions}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(2.dp))
                Text("Limitations: ${entry.limitations}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete All SK AI Data?") },
            text = { Text("This permanently deletes your conversations, messages, personal memories, tasks, study sessions, finance entries, agent runs, and activity logs from Firestore.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAllData()
                    }
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(
                if (granted) "Granted" else "Not granted",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldGlow else AmberPulse
            )
        }
        if (!granted) {
            TextButton(onClick = onRequest) {
                Text("Allow")
            }
        }
    }
}
