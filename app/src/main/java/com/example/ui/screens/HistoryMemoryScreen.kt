package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun HistoryMemoryScreen(
    viewModel: SkAiViewModel,
    onOpenConversation: (String) -> Unit
) {
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<MemoryItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("History & Personal Memory", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Conversations") },
                modifier = Modifier.testTag("tab_conversations")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Personal Memory") },
                modifier = Modifier.testTag("tab_memories")
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(if (selectedTab == 0) "Search conversations…" else "Search memories…") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("history_search_input")
            )
            if (selectedTab == 1) {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.height(52.dp).testTag("add_memory_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add memory")
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (selectedTab == 0) {
            when (val state = conversationsState) {
                is DataState.Loading -> Text("Loading conversations…", color = MaterialTheme.colorScheme.secondary)
                is DataState.Error -> StatusNoticeBanner(state.message, isError = true)
                is DataState.Success -> {
                    val filtered = state.data.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.lastMessagePreview.orEmpty().contains(searchQuery, ignoreCase = true)
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                GlassCard {
                                    Text(
                                        "No saved conversations yet. Start chatting with SK AI to build searchable history.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        items(filtered, key = { it.id }) { conv ->
                            GlassCard(
                                onClick = {
                                    viewModel.selectConversation(conv.id)
                                    onOpenConversation(conv.id)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(conv.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${conv.mode} • ${conv.language}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HoloCyan
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { viewModel.toggleConversationStar(conv) }) {
                                            Icon(
                                                imageVector = if (conv.starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                                contentDescription = "Bookmark conversation",
                                                tint = AmberPulse
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete conversation", tint = CrimsonAlert)
                                        }
                                    }
                                }
                                if (!conv.summary.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text("Summary: ${conv.summary}", style = MaterialTheme.typography.bodySmall, color = NeonViolet)
                                } else if (!conv.lastMessagePreview.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        conv.lastMessagePreview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (val state = memoriesState) {
                is DataState.Loading -> Text("Loading personal memories…", color = MaterialTheme.colorScheme.secondary)
                is DataState.Error -> StatusNoticeBanner(state.message, isError = true)
                is DataState.Success -> {
                    val filtered = state.data.filter {
                        searchQuery.isBlank() ||
                            it.title.contains(searchQuery, ignoreCase = true) ||
                            it.content.contains(searchQuery, ignoreCase = true) ||
                            it.category.contains(searchQuery, ignoreCase = true)
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            item {
                                GlassCard {
                                    Text(
                                        "No personal memories stored yet. Tap + to add goals, study plans, preferences, or notes that SK AI should remember.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        items(filtered, key = { it.id }) { mem ->
                            GlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mem.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${mem.category} • Importance: ${mem.importance}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HoloCyan
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = { editingMemory = mem }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit memory")
                                        }
                                        IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete memory", tint = CrimsonAlert)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(mem.content, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingMemory != null) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = {
                showAddDialog = false
                editingMemory = null
            },
            onSave = { title, content, category, importance ->
                val target = editingMemory
                if (target == null) {
                    viewModel.addMemory(category, title, content, importance)
                } else {
                    viewModel.updateMemory(target.id, title, content, category, importance)
                }
                showAddDialog = false
                editingMemory = null
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, category: String, importance: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: MemoryCategory.NOTE.code) }
    var importance by remember { mutableStateOf(initial?.importance ?: "MEDIUM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Personal Memory" else "Edit Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Details to remember") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PREFERENCE", "GOAL", "STUDY_PLAN", "NOTE").forEach { cat ->
                        TextButton(onClick = { category = cat }) {
                            Text(
                                text = cat.take(6),
                                color = if (category == cat) NeonViolet else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LOW", "MEDIUM", "HIGH").forEach { imp ->
                        TextButton(onClick = { importance = imp }) {
                            Text(
                                text = imp,
                                color = if (importance == imp) HoloCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank() && content.isNotBlank()) onSave(title, content, category, importance) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
