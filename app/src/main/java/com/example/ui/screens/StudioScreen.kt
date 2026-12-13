package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.DocumentManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.ImageStudioState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun StudioScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val imageState by viewModel.imageStudioState.collectAsStateWithLifecycle()
    val studioTextState by viewModel.studioOutputState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var imagePrompt by remember { mutableStateOf("") }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var contentTopic by remember { mutableStateOf("") }
    var selectedFormat by remember { mutableStateOf("YouTube Video + SEO") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            referenceBitmap = DocumentManager.loadBitmapUnderLimit(context, uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("AI Content & Image Studio", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Gemini Nano Banana image creation/editing + Social Media & Video Script Studio",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Image Studio") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Video & Social SEO") })
            }
        }

        if (selectedTab == 0) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Logo", "Banner", "YouTube Thumbnail", "Neon Wallpaper", "Edit Uploaded Photo").forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                imagePrompt = when (preset) {
                                    "Logo" -> "Minimalist modern vector logo for a tech brand, dark navy background, neon violet glow"
                                    "Banner" -> "Sleek futuristic 16:9 channel banner with glowing holographic waves"
                                    "YouTube Thumbnail" -> "High-contrast eye-catching tech tutorial thumbnail background, vibrant purple and cyan"
                                    "Neon Wallpaper" -> "Futuristic dark obsidian and violet cyberpunk smartphone wallpaper, ultra detailed"
                                    else -> "Enhance lighting, replace background with sleek dark studio, crisp quality"
                                }
                            },
                            label = { Text(preset) }
                        )
                    }
                }
            }

            item {
                GlassCard {
                    OutlinedTextField(
                        value = imagePrompt,
                        onValueChange = { imagePrompt = it },
                        label = { Text("Image Generation / Editing Prompt") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("image_studio_prompt")
                    )
                    Spacer(Modifier.height(8.dp))

                    if (referenceBitmap != null) {
                        Image(
                            bitmap = referenceBitmap!!.asImageBitmap(),
                            contentDescription = "Reference photo to edit",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).testTag("studio_pick_reference")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text(if (referenceBitmap == null) "Upload to Edit" else "Change Photo")
                        }
                        if (referenceBitmap != null) {
                            OutlinedButton(onClick = { referenceBitmap = null }) { Text("Clear") }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (imagePrompt.isNotBlank()) {
                                viewModel.generateImage(imagePrompt, referenceBitmap)
                            }
                        },
                        enabled = imageState !is ImageStudioState.Loading,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_generate_image_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(if (referenceBitmap == null) "Generate Image" else "Edit Photo with AI")
                    }
                }
            }

            item {
                when (val s = imageState) {
                    is ImageStudioState.Loading -> {
                        GlassCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Text("Synthesizing image via Gemini Nano Banana (30-60s)…", color = HoloCyan)
                            }
                        }
                    }
                    is ImageStudioState.Success -> {
                        GlassCard(borderColor = HoloCyan) {
                            Image(
                                bitmap = s.bitmap.asImageBitmap(),
                                contentDescription = "Generated AI image",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    DocumentManager.saveBitmapToCache(context, s.bitmap)
                                        .onSuccess { file -> DocumentManager.shareFile(context, file, "image/png") }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("Export / Share PNG")
                            }
                        }
                    }
                    is ImageStudioState.Error -> StatusNoticeBanner(message = s.message, isError = true)
                    ImageStudioState.Idle -> {}
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "YouTube Video + SEO",
                        "Shorts / Reels Script",
                        "TikTok Captions & Tags",
                        "Facebook Post",
                        "30-Day Content Calendar"
                    ).forEach { fmt ->
                        FilterChip(
                            selected = selectedFormat == fmt,
                            onClick = { selectedFormat = fmt },
                            label = { Text(fmt) }
                        )
                    }
                }
            }

            item {
                GlassCard {
                    OutlinedTextField(
                        value = contentTopic,
                        onValueChange = { contentTopic = it },
                        label = { Text("Topic / Channel Niche / Video Idea") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("studio_content_topic")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (contentTopic.isNotBlank()) {
                                val prompt = "Create complete $selectedFormat content for topic: '$contentTopic'. Include viral hooks, titles, description, voice-over script, editing plan, hashtags, and SEO keywords. Be honest that direct AI video rendering requires an external video service."
                                viewModel.runStudioPrompt(prompt)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("studio_generate_copy_button")
                    ) {
                        Text("Generate Content & Script")
                    }
                }
            }

            item {
                when (val s = studioTextState) {
                    is AiStreamState.Loading -> CircularProgressIndicator()
                    is AiStreamState.Streaming -> GlassCard { Text(s.text) }
                    is AiStreamState.Success -> GlassCard(borderColor = HoloCyan) { Text(s.text) }
                    is AiStreamState.Error -> StatusNoticeBanner(s.message, isError = true)
                    AiStreamState.Idle -> {}
                }
            }
        }
    }
}
