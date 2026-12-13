package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun AgentScreen(
    viewModel: SkAiViewModel
) {
    val context = LocalContext.current
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val runsState by viewModel.agentRunsState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var goalInput by remember { mutableStateOf("") }
    val latestRunId = (runsState as? DataState.Success)?.data?.firstOrNull()?.id

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Autonomous AI Agent", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Breaks complex goals into steps, selects tools, requests approval for sensitive actions, and runs background WorkManager schedules",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (statusMessage != null) {
            item { StatusNoticeBanner(statusMessage!!, isError = false) }
        }

        item {
            GlassCard {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it },
                    label = { Text("Describe multi-step goal (e.g., Research Python jobs & create study tasks)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("agent_goal_input")
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.planAutonomousTask(goalInput) },
                        enabled = !agentState.isPlanning && goalInput.isNotBlank(),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("agent_plan_button")
                    ) {
                        if (agentState.isPlanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.SmartToy, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Create Plan")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (goalInput.isNotBlank()) {
                                viewModel.scheduleAgentInBackground(context, goalInput, delayMinutes = 15L)
                            }
                        },
                        enabled = goalInput.isNotBlank(),
                        modifier = Modifier.height(50.dp).testTag("agent_schedule_button")
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null)
                        Spacer(Modifier.size(4.dp))
                        Text("15m Worker")
                    }
                }
            }
        }

        if (agentState.error != null) {
            item { StatusNoticeBanner(agentState.error!!, isError = true) }
        }

        if (agentState.steps.isNotEmpty()) {
            item {
                GlassCard(borderColor = HoloCyan) {
                    Text("Planned Workflow (${agentState.steps.size} steps)", style = MaterialTheme.typography.titleMedium, color = HoloCyan)
                    Spacer(Modifier.height(8.dp))
                    agentState.steps.forEach { step ->
                        Text(
                            text = "${step.stepNumber}. [${step.status}] ${step.title} (${step.tool})" +
                                if (step.requiresApproval) " • Approval Required" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = when (step.status) {
                                "COMPLETED" -> EmeraldGlow
                                "RUNNING" -> HoloCyan
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Text(step.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { viewModel.executeAgentPlan(context, latestRunId) },
                        enabled = !agentState.isExecuting,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("agent_execute_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(if (agentState.awaitingApproval) "Approve & Execute Plan" else "Execute Plan")
                    }
                }
            }
        }

        if (agentState.executionLog.isNotBlank()) {
            item {
                GlassCard(borderColor = EmeraldGlow) {
                    Text("Execution Report", style = MaterialTheme.typography.titleMedium, color = EmeraldGlow)
                    Spacer(Modifier.height(4.dp))
                    Text(agentState.executionLog, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            Text("Saved Agent Runs", style = MaterialTheme.typography.titleMedium)
        }

        when (val s = runsState) {
            is DataState.Success -> {
                items(s.data, key = { it.id }) { run ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(run.goal, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Status: ${run.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (run.status == "COMPLETED") EmeraldGlow else AmberPulse
                                )
                            }
                            IconButton(onClick = { viewModel.deleteAgentRun(run.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete run", tint = CrimsonAlert)
                            }
                        }
                        if (!run.resultSummary.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(run.resultSummary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            is DataState.Error -> item { StatusNoticeBanner(s.message, isError = true) }
            DataState.Loading -> item { Text("Loading agent runs…") }
        }
    }
}
