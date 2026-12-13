package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PashtoDialect
import com.example.core.SkAiLanguage
import com.example.data.model.PersonalityStyle
import com.example.data.model.ResponseLength
import com.example.data.model.UserProfile
import com.example.data.repository.AuthRepository
import com.example.system.DeviceControlManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun SettingsScreen(
    viewModel: SkAiViewModel,
    onOpenSecurity: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val languageTests by viewModel.languageTests.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data ?: UserProfile()
    val activeLang = SkAiLanguage.fromCode(profile.preferredLanguage)
    val activeDialect = PashtoDialect.fromCode(profile.pashtoDialect)

    var ownerNameInput by remember(profile.ownerName) { mutableStateOf(profile.ownerName) }
    var voiceHintInput by remember(profile.voiceSignatureHint) {
        mutableStateOf(profile.voiceSignatureHint.orEmpty())
    }
    var speechSpeedSlider by remember(profile.speechSpeed) {
        mutableFloatStateOf(profile.speechSpeed.toFloat().coerceIn(0.5f, 2.0f))
    }
    var deviceControlFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (languageTests.results.isEmpty()) {
            viewModel.runAllLanguageSpeechTests()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings & Language Matrix", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Owner profile, dual Pashto dialects, voice engine, device panels & account",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (statusMessage != null) {
            item { StatusNoticeBanner(statusMessage!!, isError = false) }
        }
        if (deviceControlFeedback != null) {
            item { StatusNoticeBanner(deviceControlFeedback!!, isError = false) }
        }

        // 1. Owner Profile & Personality
        item {
            GlassCard(borderColor = NeonViolet.copy(alpha = 0.5f)) {
                Text("Owner Profile & AI Persona", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ownerNameInput,
                    onValueChange = { ownerNameInput = it },
                    label = { Text("Owner Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_owner_name_input")
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (ownerNameInput.isNotBlank()) {
                            viewModel.updateProfile(
                                mapOf("ownerName" to ownerNameInput.trim()),
                                feedback = "Owner profile updated."
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_save_owner_button")
                ) {
                    Text("Save Owner Name")
                }

                Spacer(Modifier.height(12.dp))
                Text("Personality Style", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonalityStyle.entries.forEach { style ->
                        FilterChip(
                            selected = profile.personalityStyle == style.code,
                            onClick = {
                                viewModel.updateProfile(
                                    mapOf("personalityStyle" to style.code),
                                    feedback = "Personality set to ${style.label}"
                                )
                            },
                            label = { Text(style.label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("Response Length", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResponseLength.entries.forEach { length ->
                        FilterChip(
                            selected = profile.responseLength == length.code,
                            onClick = {
                                viewModel.updateProfile(
                                    mapOf("responseLength" to length.code),
                                    feedback = "Response length set to ${length.label}"
                                )
                            },
                            label = { Text(length.label) }
                        )
                    }
                }
            }
        }

        // 2. Multilingual & Equal-Priority Dual Pashto Dialects
        item {
            GlassCard(borderColor = HoloCyan.copy(alpha = 0.5f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = HoloCyan)
                    Text("Multilingual & Pashto Dialects", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Active language: ${activeLang.displayName} (${activeLang.nativeLabel})",
                    style = MaterialTheme.typography.bodySmall,
                    color = HoloCyan
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkAiLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = activeLang == lang,
                            onClick = {
                                val dialect = when (lang) {
                                    SkAiLanguage.PS_KANDAHARI -> PashtoDialect.KANDAHARI.code
                                    SkAiLanguage.PS_YOUSAFZAI -> PashtoDialect.YOUSAFZAI.code
                                    else -> profile.pashtoDialect
                                }
                                viewModel.updateProfile(
                                    mapOf(
                                        "preferredLanguage" to lang.code,
                                        "pashtoDialect" to dialect
                                    ),
                                    feedback = "Language switched to ${lang.displayName}"
                                )
                            },
                            label = { Text(lang.displayName) },
                            modifier = Modifier.testTag("settings_lang_${lang.code.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "Equal-Priority Pashto Dialect Selector",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PashtoDialect.entries.forEach { dialect ->
                        val isSelected = activeDialect == dialect
                        OutlinedButton(
                            onClick = {
                                viewModel.updateProfile(
                                    mapOf(
                                        "pashtoDialect" to dialect.code,
                                        "preferredLanguage" to dialect.language.code
                                    ),
                                    feedback = "Pashto dialect set to ${dialect.label}"
                                )
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) EmeraldGlow else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pashto_dialect_${dialect.code.lowercase()}")
                        ) {
                            Text(
                                text = dialect.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) EmeraldGlow else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 3. Dedicated 7-Language & Dual Pashto Speech Diagnostic Tester
        item {
            GlassCard(borderColor = EmeraldGlow.copy(alpha = 0.45f)) {
                Text("Speech Recognition & Voice Dialect Tester", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tests all 7 languages and both Pashto dialects separately against the device's Android SpeechRecognizer and TextToSpeech engine, with honest capability reporting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runAllLanguageSpeechTests() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("run_language_tests_button")
                ) {
                    Text("Test All 7 Languages & Both Pashto Dialects")
                }

                Spacer(Modifier.height(10.dp))
                languageTests.results.forEach { result ->
                    val sampleLine = when (result.language) {
                        SkAiLanguage.EN -> "Hello Salman, SK AI is ready."
                        SkAiLanguage.UR -> "السلام علیکم سلمان، ایس کے اے آئی تیار ہے۔"
                        SkAiLanguage.ROMAN_URDU -> "Assalam o Alaikum Salman, SK AI tayyar hai."
                        SkAiLanguage.HI -> "नमस्ते सलमान, एसके एआई तैयार है।"
                        SkAiLanguage.AR -> "مرحباً سلمان، المساعد الشخصي جاهز."
                        SkAiLanguage.PS_YOUSAFZAI -> "ستړی مه شې سلمانه، څنګه یې؟ زه ستا مرستې ته تیار یم."
                        SkAiLanguage.PS_KANDAHARI -> "ستړی مه سئ سلمانه، څنګه یاست؟ کندهارۍ پښتو چمتو ده."
                    }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        cornerRadius = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${result.language.displayName} (${result.language.speechLocaleTag})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "STT: ${if (result.sttSupported) "Service Present" else "Unavailable"} • TTS: ${result.ttsStatusLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (result.ttsAvailabilityCode >= 0) EmeraldGlow else MaterialTheme.colorScheme.secondary
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.voiceController.speak(sampleLine, result.language) },
                                modifier = Modifier.testTag("speak_sample_${result.language.code.lowercase()}")
                            ) {
                                Text("Speak")
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = result.honestDisclosure,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 4. Voice Engine, Speed, Wake-Word & Voice Profile
        item {
            GlassCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = NeonViolet)
                    Text("Voice Controls & Owner Voice Profile", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Speaking Speed: ${String.format("%.2fx", speechSpeedSlider)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = speechSpeedSlider,
                    onValueChange = { speechSpeedSlider = it },
                    onValueChangeFinished = {
                        viewModel.updateProfile(
                            mapOf("speechSpeed" to speechSpeedSlider.toDouble()),
                            feedback = "Speech speed saved (${String.format("%.2fx", speechSpeedSlider)})"
                        )
                    },
                    valueRange = 0.5f..2.0f,
                    modifier = Modifier.testTag("settings_speed_slider")
                )

                Text("Voice Selection", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableVoices.take(10).forEach { vName ->
                        FilterChip(
                            selected = profile.voiceName == vName,
                            onClick = {
                                viewModel.updateProfile(
                                    mapOf("voiceName" to vName),
                                    feedback = "Voice selected: $vName"
                                )
                            },
                            label = { Text(vName.take(22)) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Optional Wake-Word Mode", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "In-app hands-free prompt cue (active while SK AI is open)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.wakeWordEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateProfile(mapOf("wakeWordEnabled" to enabled))
                        },
                        modifier = Modifier.testTag("settings_wake_word_switch")
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Owner Voice Signal Enrolled", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Additional identity signal only — sensitive actions still require PIN or Biometric confirmation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = profile.voiceIdEnrolled,
                        onCheckedChange = { enabled ->
                            viewModel.updateProfile(mapOf("voiceIdEnrolled" to enabled))
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = voiceHintInput,
                    onValueChange = { voiceHintInput = it },
                    label = { Text("Owner Voice / Passphrase Hint (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.updateProfile(
                            mapOf(
                                "voiceSignatureHint" to voiceHintInput.trim().ifBlank { null }
                            ),
                            feedback = "Voice profile hint updated."
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Voice Profile Hint")
                }
            }
        }

        // 5. Device & Smart Home Controls (Android Policy-Compliant)
        item {
            GlassCard {
                Text("Device & Smart Home Controls", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Opens official Android system panels and supported smart-home assistants (Android API 29+ restricts background radio toggles).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            deviceControlFeedback = DeviceControlManager.openWifiSettings(context)
                                .getOrElse { it.localizedMessage ?: "Failed to open Wi-Fi" }
                        },
                        modifier = Modifier.weight(1f).testTag("device_wifi_button")
                    ) {
                        Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Wi-Fi Panel")
                    }
                    OutlinedButton(
                        onClick = {
                            deviceControlFeedback = DeviceControlManager.openBluetoothSettings(context)
                                .getOrElse { it.localizedMessage ?: "Failed to open Bluetooth" }
                        },
                        modifier = Modifier.weight(1f).testTag("device_bluetooth_button")
                    ) {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bluetooth")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            deviceControlFeedback = DeviceControlManager.openNotificationSettings(context)
                                .getOrElse { it.localizedMessage ?: "Failed" }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Alerts")
                    }
                    OutlinedButton(
                        onClick = {
                            deviceControlFeedback = DeviceControlManager.openSystemCamera(context)
                                .getOrElse { it.localizedMessage ?: "Failed" }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sys Camera")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        deviceControlFeedback = DeviceControlManager.launchSmartHomeAssistant(context)
                            .getOrElse { it.localizedMessage ?: "No smart-home handler installed on device" }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Launch Smart Home / Google Home")
                }
            }
        }

        // 6. Security Screen & Sign Out
        item {
            GlassCard {
                Button(
                    onClick = onOpenSecurity,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_open_security_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Security, Permissions, Vault & Feature Matrix")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        AuthRepository.signOut(credentialManager, scope)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out of SK AI")
                }
            }
        }
    }
}
