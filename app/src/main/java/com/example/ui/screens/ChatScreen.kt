package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkAiLanguage
import com.example.data.model.ChatMessageRecord
import com.example.system.DeviceControlManager
import com.example.system.VoicePhase
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.components.VoiceStatusBadge
import com.example.ui.theme.ElevatedNavy
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun ChatScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val streamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val voicePhase by viewModel.voicePhase.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var deepReasoning by remember { mutableStateOf(false) }
    var speakReplies by remember { mutableStateOf(true) }
    var shareConfirmMessage by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? DataState.Success)?.data.orEmpty()
    val activeLang = viewModel.currentLanguage()

    val startMic: () -> Unit = {
        viewModel.voiceController.startListening(
            language = activeLang,
            onResult = { spoken ->
                viewModel.sendChatMessage(spoken, useDeepReasoning = deepReasoning, speakResponse = speakReplies, mode = "VOICE")
            },
            onError = { /* surfaced via status */ }
        )
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startMic() }

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SK AI Brain",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${activeLang.displayName} • ${if (deepReasoning) "Argon Deep" else "Hydrogen Fast"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                VoiceStatusBadge(phase = voicePhase)
                IconButton(
                    onClick = { viewModel.startNewConversation() },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("new_chat_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New conversation")
                }
                if (!activeConvId.isNullOrBlank()) {
                    IconButton(
                        onClick = { viewModel.summarizeConversation(activeConvId!!) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("summarize_chat_button")
                    ) {
                        Icon(Icons.Filled.Summarize, contentDescription = "Summarize conversation")
                    }
                }
            }
        }

        // Mode toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = deepReasoning,
                onClick = { deepReasoning = !deepReasoning },
                label = { Text("Deep Reasoning") },
                leadingIcon = { Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("toggle_deep_reasoning")
            )
            FilterChip(
                selected = speakReplies,
                onClick = {
                    speakReplies = !speakReplies
                    if (!speakReplies) viewModel.voiceController.stopSpeaking()
                },
                label = { Text("Voice Reply") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("toggle_voice_reply")
            )
            if (voicePhase == VoicePhase.SPEAKING) {
                FilterChip(
                    selected = true,
                    onClick = { viewModel.voiceController.stopSpeaking() },
                    label = { Text("Stop Audio") },
                    leadingIcon = { Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (statusMessage != null) {
            Spacer(Modifier.height(6.dp))
            StatusNoticeBanner(message = statusMessage!!, isError = false)
        }

        Spacer(Modifier.height(8.dp))

        // Messages list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Ask SK AI anything — complex reasoning, 2-3 solution options, step-by-step plans, Urdu / Pashto / English / Arabic / Hindi conversations, or voice commands.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubbleItem(
                    message = msg,
                    onSpeak = { viewModel.voiceController.speak(msg.text, SkAiLanguage.fromCode(msg.language)) },
                    onSaveToMemory = {
                        viewModel.addMemory(
                            category = "CONVERSATION",
                            title = msg.text.take(48),
                            content = msg.text,
                            importance = "MEDIUM"
                        )
                    },
                    onShareWithConfirm = { shareConfirmMessage = msg.text }
                )
            }

            when (val s = streamState) {
                is AiStreamState.Loading -> {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Thinking step by step…", style = MaterialTheme.typography.bodySmall, color = HoloCyan)
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item {
                        GlassCard(borderColor = HoloCyan.copy(alpha = 0.5f)) {
                            Text(
                                text = s.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                is AiStreamState.Error -> {
                    item { StatusNoticeBanner(message = s.message, isError = true) }
                }
                else -> {}
            }
        }

        Spacer(Modifier.height(8.dp))

        // Input bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) startMic() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_mic_button")
            ) {
                Icon(
                    imageVector = if (voicePhase == VoicePhase.LISTENING) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = "Speak message",
                    tint = if (voicePhase == VoicePhase.LISTENING) HoloCyan else NeonViolet
                )
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Message SK AI…") },
                maxLines = 4,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )

            IconButton(
                onClick = {
                    if (inputText.isNotBlank()) {
                        val toSend = inputText
                        inputText = ""
                        viewModel.sendChatMessage(toSend, useDeepReasoning = deepReasoning, speakResponse = speakReplies)
                    }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = NeonViolet
                )
            }
        }
    }

    if (shareConfirmMessage != null) {
        AlertDialog(
            onDismissRequest = { shareConfirmMessage = null },
            title = { Text("Confirm External Message") },
            text = { Text("Send this SK AI message to an external app via Android Share?\n\n\"${shareConfirmMessage!!.take(220)}\"") },
            confirmButton = {
                Button(onClick = {
                    DeviceControlManager.shareTextMessage(context, shareConfirmMessage!!)
                    viewModel.logCustomActivity("EXTERNAL_SHARE", "Shared message via Android chooser")
                    shareConfirmMessage = null
                }) { Text("Confirm & Send") }
            },
            dismissButton = {
                TextButton(onClick = { shareConfirmMessage = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageRecord,
    onSpeak: () -> Unit,
    onSaveToMemory: () -> Unit,
    onShareWithConfirm: () -> Unit
) {
    val isUser = message.role == "user"
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 540.dp),
            shape = RoundedCornerShape(18.dp),
            color = if (isUser) NeonViolet.copy(alpha = 0.24f) else MidnightNavy.copy(alpha = 0.92f),
            border = BorderStroke(
                1.dp,
                if (isUser) NeonViolet.copy(alpha = 0.6f) else ElevatedNavy
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = if (isUser) "You" else "SK AI",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) MaterialTheme.colorScheme.primary else HoloCyan
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!isUser) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Read aloud", tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onSaveToMemory, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save to memory", tint = HoloCyan, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onShareWithConfirm, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Share, contentDescription = "Share externally", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
