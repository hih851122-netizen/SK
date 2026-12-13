package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkAiLanguage
import com.example.data.model.FeatureCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun WritingCodingScreen(
    viewModel: SkAiViewModel,
    initialTab: Int = 0
) {
    val studioState by viewModel.studioOutputState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    // Writing state
    var writingMode by remember { mutableStateOf("Translate") }
    var targetLanguage by remember { mutableStateOf(viewModel.currentLanguage()) }
    var writingInput by remember { mutableStateOf("") }

    // Coding state
    var codingStack by remember { mutableStateOf(FeatureCatalog.codingLanguages.first()) }
    var codingAction by remember { mutableStateOf("Write Code") }
    var codingInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = if (selectedTab == 0) "Writing & Translation Studio" else "Coding & Programming Pro",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = if (selectedTab == 0) "Reports, emails, summaries & Pashto/Urdu/English/Arabic translation"
                else "Write, debug, explain, test & architect software",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Writing Studio") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Coding Assistant") })
            }
        }

        if (selectedTab == 0) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Translate", "Formal Email", "Executive Report", "Simplify Text", "Rewrite & Polish").forEach { mode ->
                        FilterChip(
                            selected = writingMode == mode,
                            onClick = { writingMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }
            }

            item {
                Text("Target Output Language / Dialect", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkAiLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = targetLanguage == lang,
                            onClick = { targetLanguage = lang },
                            label = { Text(lang.displayName) }
                        )
                    }
                }
            }

            item {
                GlassCard {
                    OutlinedTextField(
                        value = writingInput,
                        onValueChange = { writingInput = it },
                        label = { Text("Text, topic, or source passage") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("writing_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (writingInput.isNotBlank()) {
                                val prompt = "Task: $writingMode.\nTarget language rule: ${targetLanguage.dialectGuidance}\nInput:\n$writingInput"
                                viewModel.runStudioPrompt(prompt)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("writing_generate_button")
                    ) { Text("Generate / Translate") }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeatureCatalog.codingLanguages.forEach { stack ->
                        FilterChip(
                            selected = codingStack == stack,
                            onClick = { codingStack = stack },
                            label = { Text(stack) }
                        )
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Write Code", "Find & Fix Bugs", "Explain Code", "Project Structure", "Unit Tests").forEach { act ->
                        FilterChip(
                            selected = codingAction == act,
                            onClick = { codingAction = act },
                            label = { Text(act) }
                        )
                    }
                }
            }
            item {
                GlassCard {
                    OutlinedTextField(
                        value = codingInput,
                        onValueChange = { codingInput = it },
                        label = { Text("Paste code, error stacktrace, or feature spec") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("coding_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (codingInput.isNotBlank()) {
                                val prompt = "Role: Senior Software Architect ($codingStack).\nAction: $codingAction.\nProvide clean, production-grade code, explain assumptions and edge cases:\n\n$codingInput"
                                viewModel.runStudioPrompt(prompt, deepReasoning = true)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("coding_run_button")
                    ) { Text("Run Coding Pro (Argon)") }
                }
            }
        }

        item {
            when (val s = studioState) {
                is AiStreamState.Loading -> CircularProgressIndicator()
                is AiStreamState.Streaming -> GlassCard { Text(s.text) }
                is AiStreamState.Success -> GlassCard(borderColor = HoloCyan) { Text(s.text) }
                is AiStreamState.Error -> StatusNoticeBanner(s.message, isError = true)
                AiStreamState.Idle -> {}
            }
        }
    }
}
