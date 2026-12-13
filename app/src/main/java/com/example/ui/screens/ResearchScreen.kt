package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.system.DeviceControlManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun ResearchScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val researchState by viewModel.researchState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Internet Research Engine", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Live HTTP web & Wikipedia search, URL reader, source links & fact-checking",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Latest AI technology updates",
                    "Pakistan government jobs portal FPSC PPSC",
                    "Smartphone camera comparison",
                    "https://en.wikipedia.org/wiki/Pashto"
                ).forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { query = preset },
                        label = { Text(preset.take(28)) }
                    )
                }
            }
        }

        item {
            GlassCard {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search topic or paste https:// website URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("research_query_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.runWebResearch(query) },
                    enabled = !researchState.isLoading && query.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("research_run_button")
                ) {
                    if (researchState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Public, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Research & Verify Sources")
                    }
                }
            }
        }

        if (researchState.error != null) {
            item { StatusNoticeBanner(researchState.error!!, isError = true) }
        }

        if (researchState.report.isNotBlank()) {
            item {
                GlassCard(borderColor = EmeraldGlow) {
                    Text("Verified Research Report", style = MaterialTheme.typography.titleMedium, color = EmeraldGlow)
                    Spacer(Modifier.height(6.dp))
                    Text(researchState.report, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (researchState.sources.isNotEmpty()) {
            item {
                Text("Retrieved Web Sources", style = MaterialTheme.typography.titleMedium, color = HoloCyan)
            }
            items(researchState.sources) { src ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(src.title, style = MaterialTheme.typography.titleMedium)
                            Text("Fetched: ${src.fetchedAt}", style = MaterialTheme.typography.labelSmall, color = HoloCyan)
                            Text(src.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                        }
                        IconButton(onClick = { DeviceControlManager.openWebsite(context, src.url) }) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = "Open source URL")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(src.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                }
            }
        }
    }
}
