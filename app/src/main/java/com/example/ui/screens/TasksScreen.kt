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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.TaskCategory
import com.example.system.DeviceControlManager
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun TasksScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val studioState by viewModel.studioOutputState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var filterCategory by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val tasks = (tasksState as? DataState.Success)?.data.orEmpty()
    val completedCount = tasks.count { it.status == "COMPLETED" }
    val progress = if (tasks.isEmpty()) 0f else completedCount.toFloat() / tasks.size.toFloat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Secretary & Productivity", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Tasks, reminders, meetings, alarms, habits & daily diary",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("add_task_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add task")
                }
            }
        }

        item {
            GlassCard(borderColor = EmeraldGlow.copy(alpha = 0.5f)) {
                Text("Progress Report: $completedCount / ${tasks.size} completed", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val summary = tasks.joinToString("\n") { "- [${it.category}] ${it.title} (${it.status}, ${it.dueLabel ?: "No due"})" }
                            viewModel.runStudioPrompt(
                                "As SK AI Personal Secretary, build a structured daily plan & weekly productivity summary based on these items:\n$summary"
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("generate_daily_plan_button")
                    ) { Text("AI Daily Plan") }
                    OutlinedButton(
                        onClick = { DeviceControlManager.openExactAlarmSettings(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Alarm, contentDescription = null)
                        Spacer(Modifier.padding(2.dp))
                        Text("Alarm Perms")
                    }
                }
            }
        }

        if (statusMessage != null) {
            item { StatusNoticeBanner(statusMessage!!, isError = false) }
        }

        if (studioState is AiStreamState.Success || studioState is AiStreamState.Streaming) {
            item {
                val txt = (studioState as? AiStreamState.Success)?.text ?: (studioState as? AiStreamState.Streaming)?.text.orEmpty()
                if (txt.isNotBlank()) {
                    GlassCard(borderColor = NeonViolet) {
                        Text("Secretary Briefing", style = MaterialTheme.typography.titleMedium, color = NeonViolet)
                        Spacer(Modifier.height(4.dp))
                        Text(txt, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterCategory == "ALL", onClick = { filterCategory = "ALL" }, label = { Text("All") })
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filterCategory == cat.code,
                        onClick = { filterCategory = cat.code },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        when (val s = tasksState) {
            is DataState.Loading -> item { Text("Loading tasks…") }
            is DataState.Error -> item { StatusNoticeBanner(s.message, isError = true) }
            is DataState.Success -> {
                val visible = s.data.filter { filterCategory == "ALL" || it.category == filterCategory }
                if (visible.isEmpty()) {
                    item {
                        GlassCard {
                            Text("No items in this category yet. Tap + to create a task, reminder, meeting, alarm, or diary note.")
                        }
                    }
                }
                items(visible, key = { it.id }) { task ->
                    val done = task.status == "COMPLETED"
                    GlassCard(
                        borderColor = if (done) EmeraldGlow.copy(alpha = 0.4f) else HoloCyan.copy(alpha = 0.4f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.toggleTask(task) }) {
                                Icon(
                                    imageVector = if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = "Toggle completion",
                                    tint = if (done) EmeraldGlow else HoloCyan
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${task.category} • ${task.priority}" +
                                        (if (!task.dueLabel.isNullOrBlank()) " • ${task.dueLabel}" else "") +
                                        (if (task.alarmHour != null && task.alarmMinute != null) " • ⏰ ${String.format("%02d:%02d", task.alarmHour, task.alarmMinute)}" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (task.priority == "HIGH") AmberPulse else MaterialTheme.colorScheme.secondary
                                )
                                if (!task.description.isNullOrBlank()) {
                                    Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, cat, prio, due, hour, min ->
                viewModel.addTask(context, title, desc, cat, prio, due, hour, min)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun CreateTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String?, String, String, String?, Int?, Int?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("TASK") }
    var priority by remember { mutableStateOf("MEDIUM") }
    var dueLabel by remember { mutableStateOf("Today") }
    var alarmHourStr by remember { mutableStateOf("07") }
    var alarmMinStr by remember { mutableStateOf("00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Secretary Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("task_dialog_title")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes / Details") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat.code,
                            onClick = { category = cat.code },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LOW", "MEDIUM", "HIGH").forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p) }
                        )
                    }
                }
                if (category == "ALARM") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = alarmHourStr,
                            onValueChange = { if (it.length <= 2) alarmHourStr = it },
                            label = { Text("Hour (0-23)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = alarmMinStr,
                            onValueChange = { if (it.length <= 2) alarmMinStr = it },
                            label = { Text("Minute (0-59)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = dueLabel,
                        onValueChange = { dueLabel = it },
                        label = { Text("When / Schedule (e.g., Today 5 PM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isNotBlank()) {
                    val h = if (category == "ALARM") alarmHourStr.toIntOrNull()?.coerceIn(0, 23) else null
                    val m = if (category == "ALARM") alarmMinStr.toIntOrNull()?.coerceIn(0, 59) else null
                    onSave(title, description, category, priority, dueLabel, h, m)
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
