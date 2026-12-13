package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.SkAiLanguage
import com.example.data.model.UserProfile
import com.example.system.VoicePhase
import com.example.ui.components.GlassCard
import com.example.ui.components.HolographicAvatar
import com.example.ui.components.QuickShortcutTile
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.components.VoiceStatusBadge
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.SoftLavender
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun HomeScreen(
    viewModel: SkAiViewModel,
    onOpenChat: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenWritingCoding: (Int) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenResearch: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenTools: (Int) -> Unit,
    onOpenSecurity: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val voicePhase by viewModel.voicePhase.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? DataState.Success)?.data ?: UserProfile()
    val activeLang = SkAiLanguage.fromCode(profile.preferredLanguage)
    val pendingTasksCount = (tasksState as? DataState.Success)?.data?.count { it.status == "PENDING" } ?: 0

    var messageInput by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val startVoiceCapture: () -> Unit = {
        micNotice = null
        viewModel.voiceController.startListening(
            language = activeLang,
            onResult = { spoken ->
                viewModel.handleVoiceTranscript(spoken, continuousSpeakReply = true)
            },
            onError = { err ->
                micNotice = err
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            micNotice = "Microphone permission is required for voice commands."
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Header: SK AI Logo/Name, Notification Indicator, History Shortcut
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NeonViolet.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, NeonViolet)
                        ) {
                            Text(
                                text = "SK",
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftLavender,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "${stringResource(R.string.app_tagline)} • ${profile.ownerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onOpenTasks,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (pendingTasksCount > 0) {
                                    Badge(containerColor = CrimsonAlert) {
                                        Text("$pendingTasksCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Pending tasks & reminders",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("home_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Conversation history & memory",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. Multilingual & Equal-Priority Pashto Dialect Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SkAiLanguage.entries.forEach { lang ->
                    val selected = lang == activeLang
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val dialectUpdate = when (lang) {
                                SkAiLanguage.PS_KANDAHARI -> "KANDAHARI"
                                SkAiLanguage.PS_YOUSAFZAI -> "YOUSAFZAI"
                                else -> profile.pashtoDialect
                            }
                            viewModel.updateProfile(
                                mapOf(
                                    "preferredLanguage" to lang.code,
                                    "pashtoDialect" to dialectUpdate
                                ),
                                feedback = "Language set to ${lang.displayName}"
                            )
                        },
                        label = { Text(lang.nativeLabel, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonViolet.copy(alpha = 0.28f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("lang_chip_${lang.code.lowercase()}")
                    )
                }
            }
        }

        // 3. Holographic AI Avatar + Voice Waveform + Large Mic + Status
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = HoloCyan.copy(alpha = 0.38f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VoiceStatusBadge(phase = voicePhase)

                    HolographicAvatar(
                        phase = voicePhase,
                        rmsLevel = rmsLevel,
                        size = 156.dp
                    )

                    VoiceWaveformVisualizer(
                        phase = voicePhase,
                        rmsLevel = rmsLevel
                    )

                    if (partialTranscript.isNotBlank()) {
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = HoloCyan
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Large Circular Microphone Button
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = if (voicePhase == VoicePhase.LISTENING) {
                                            listOf(HoloCyan, ElectricPurple)
                                        } else {
                                            listOf(NeonViolet, ElectricPurple)
                                        }
                                    )
                                )
                                .clickable {
                                    when (voicePhase) {
                                        VoicePhase.LISTENING -> viewModel.voiceController.stopListening()
                                        VoicePhase.SPEAKING -> viewModel.voiceController.stopSpeaking()
                                        else -> {
                                            val granted = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (granted) startVoiceCapture()
                                            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                }
                                .testTag("home_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (voicePhase == VoicePhase.LISTENING || voicePhase == VoicePhase.SPEAKING) {
                                    Icons.Filled.Stop
                                } else {
                                    Icons.Filled.Mic
                                },
                                contentDescription = "Voice Assistant Microphone",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Text(
                        text = when (voicePhase) {
                            VoicePhase.IDLE -> "Tap mic to speak (${activeLang.displayName}) • Say 'camera open karo' or ask anything"
                            VoicePhase.LISTENING -> "Listening in ${activeLang.displayName}… Tap to stop"
                            VoicePhase.THINKING -> "SK AI is reasoning…"
                            VoicePhase.SPEAKING -> "Speaking… Tap to interrupt"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (micNotice != null) {
            item { StatusNoticeBanner(message = micNotice!!, isError = true) }
        }
        if (statusMessage != null) {
            item { StatusNoticeBanner(message = statusMessage!!, isError = false) }
        }

        // 4. Text Message Input
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    placeholder = { Text("Ask SK AI anything in ${activeLang.displayName}…") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonViolet,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MidnightNavy.copy(alpha = 0.7f),
                        unfocusedContainerColor = MidnightNavy.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_text_input")
                )
                Surface(
                    shape = CircleShape,
                    color = NeonViolet,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (messageInput.isNotBlank()) {
                                val text = messageInput
                                messageInput = ""
                                viewModel.sendChatMessage(text)
                                onOpenChat()
                            }
                        }
                        .testTag("home_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message to SK AI",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        }

        // 5. Primary Shortcuts (Camera, Chat, Image Creation, Writing, Tasks)
        item {
            Text(
                text = "CORE WORKSPACES",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "AI Chat",
                        subtitle = "Deep reasoning",
                        icon = Icons.AutoMirrored.Filled.Chat,
                        accent = NeonViolet,
                        testTag = "shortcut_chat",
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "Camera Vision",
                        subtitle = "OCR & live eye",
                        icon = Icons.Filled.CameraAlt,
                        accent = HoloCyan,
                        testTag = "shortcut_camera",
                        onClick = onOpenVision,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "Image Studio",
                        subtitle = "Art & social SEO",
                        icon = Icons.Filled.Image,
                        accent = SoftLavender,
                        testTag = "shortcut_image_studio",
                        onClick = onOpenStudio,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "Writing Studio",
                        subtitle = "Docs & translate",
                        icon = Icons.Filled.Create,
                        accent = EmeraldGlow,
                        testTag = "shortcut_writing",
                        onClick = { onOpenWritingCoding(0) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "Tasks & Alarms",
                        subtitle = "$pendingTasksCount pending",
                        icon = Icons.Filled.CheckCircle,
                        accent = AmberPulse,
                        testTag = "shortcut_tasks",
                        onClick = onOpenTasks,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "Study Mode",
                        subtitle = "10 subjects + quiz",
                        icon = Icons.Filled.School,
                        accent = HoloCyan,
                        testTag = "shortcut_study",
                        onClick = onOpenStudy,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "Web Research",
                        subtitle = "Live verified facts",
                        icon = Icons.Filled.Public,
                        accent = EmeraldGlow,
                        testTag = "shortcut_research",
                        onClick = onOpenResearch,
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "AI Agent",
                        subtitle = "Multi-step plans",
                        icon = Icons.Filled.SmartToy,
                        accent = NeonViolet,
                        testTag = "shortcut_agent",
                        onClick = onOpenAgent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "Coding Pro",
                        subtitle = "Python, Kotlin, SQL",
                        icon = Icons.Filled.Code,
                        accent = HoloCyan,
                        testTag = "shortcut_coding",
                        onClick = { onOpenWritingCoding(1) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "Files & Docs",
                        subtitle = "PDF, CSV, Word",
                        icon = Icons.Filled.FolderOpen,
                        accent = SoftLavender,
                        testTag = "shortcut_files",
                        onClick = { onOpenTools(0) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickShortcutTile(
                        title = "Business & Calls",
                        subtitle = "Finance & dialer",
                        icon = Icons.Filled.Call,
                        accent = AmberPulse,
                        testTag = "shortcut_tools",
                        onClick = { onOpenTools(1) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickShortcutTile(
                        title = "Security & Vault",
                        subtitle = "PIN, Bio, Matrix",
                        icon = Icons.Filled.Security,
                        accent = CrimsonAlert,
                        testTag = "shortcut_security",
                        onClick = onOpenSecurity,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}
