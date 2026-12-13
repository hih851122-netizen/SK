package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FinanceType
import com.example.system.DeviceControlManager
import com.example.system.DocumentManager
import com.example.system.ImportedDocument
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.AiStreamState
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun ToolsHubScreen(
    viewModel: SkAiViewModel,
    initialTab: Int = 0
) {
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("Files, Finance & Calls Hub", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Files") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Finance") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Calls & Msg") })
        }
        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> FileManagerTab(viewModel)
            1 -> BusinessFinanceTab(viewModel)
            else -> CallMessageTab(viewModel)
        }
    }
}

@Composable
private fun FileManagerTab(viewModel: SkAiViewModel) {
    val context = LocalContext.current
    val studioState by viewModel.studioOutputState.collectAsStateWithLifecycle()
    var importedDoc by remember { mutableStateOf<ImportedDocument?>(null) }
    var docTitle by remember { mutableStateOf("SK AI Report") }
    var docBody by remember { mutableStateOf("") }
    var fileMessage by remember { mutableStateOf<String?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            DocumentManager.readDocumentText(context, uri)
                .onSuccess { doc ->
                    importedDoc = doc
                    docTitle = doc.displayName
                    docBody = doc.textPreview
                    fileMessage = "Loaded ${doc.displayName} (${doc.byteSize} bytes)."
                    viewModel.logCustomActivity("FILE_OPENED", "Opened ${doc.displayName}")
                }
                .onFailure { err -> fileMessage = err.localizedMessage }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("Zero-Permission Storage Access Framework", style = MaterialTheme.typography.titleMedium, color = HoloCyan)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { openDocLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().testTag("open_saf_file_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Select File (PDF, CSV, TXT, Doc)")
                }
                if (importedDoc != null) {
                    Spacer(Modifier.height(8.dp))
                    Text("Loaded: ${importedDoc!!.displayName}", style = MaterialTheme.typography.labelLarge)
                    Button(
                        onClick = {
                            viewModel.runStudioPrompt("Summarize and extract key action items from this document (${importedDoc!!.displayName}):\n\n${importedDoc!!.textPreview}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Summarize Selected File with AI") }
                }
            }
        }

        if (fileMessage != null) {
            item { StatusNoticeBanner(fileMessage!!, isError = false) }
        }

        item {
            GlassCard {
                Text("Create & Export Documents", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = docTitle,
                    onValueChange = { docTitle = it },
                    label = { Text("Document Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = docBody,
                    onValueChange = { docBody = it },
                    label = { Text("Document Content / CSV Rows") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            DocumentManager.createPdfFile(context, docTitle, docBody)
                                .onSuccess { file -> DocumentManager.shareFile(context, file, "application/pdf") }
                                .onFailure { fileMessage = it.localizedMessage }
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            DocumentManager.createTextOrOfficeCompatibleFile(context, docTitle, docBody, "csv")
                                .onSuccess { file -> DocumentManager.shareFile(context, file, "text/csv") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("CSV") }
                    OutlinedButton(
                        onClick = {
                            DocumentManager.createTextOrOfficeCompatibleFile(context, docTitle, docBody, "rtf")
                                .onSuccess { file -> DocumentManager.shareFile(context, file, "application/rtf") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Word") }
                    OutlinedButton(
                        onClick = {
                            DocumentManager.createTextOrOfficeCompatibleFile(context, docTitle, docBody, "html")
                                .onSuccess { file -> DocumentManager.shareFile(context, file, "text/html") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Slides") }
                }
            }
        }

        if (studioState is AiStreamState.Success || studioState is AiStreamState.Streaming) {
            item {
                val txt = (studioState as? AiStreamState.Success)?.text ?: (studioState as? AiStreamState.Streaming)?.text.orEmpty()
                if (txt.isNotBlank()) {
                    GlassCard(borderColor = HoloCyan) { Text(txt, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun BusinessFinanceTab(viewModel: SkAiViewModel) {
    val entriesState by viewModel.financeEntriesState.collectAsStateWithLifecycle()
    val studioState by viewModel.studioOutputState.collectAsStateWithLifecycle()

    var title by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("EXPENSE") }
    var currency by remember { mutableStateOf("PKR") }
    var notes by remember { mutableStateOf("") }

    val entries = (entriesState as? DataState.Success)?.data.orEmpty()
    val totalIncome = entries.filter { it.entryType == "INCOME" }.sumOf { it.amount }
    val totalExpense = entries.filter { it.entryType == "EXPENSE" }.sumOf { it.amount }
    val totalSavings = entries.filter { it.entryType == "SAVINGS" }.sumOf { it.amount }
    val netProfit = totalIncome - totalExpense

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(borderColor = EmeraldGlow.copy(alpha = 0.5f)) {
                Text("Profit & Loss Overview", style = MaterialTheme.typography.titleMedium, color = EmeraldGlow)
                Spacer(Modifier.height(6.dp))
                Text("Income: $currency ${"%.0f".format(totalIncome)}  •  Expenses: $currency ${"%.0f".format(totalExpense)}")
                Text("Savings: $currency ${"%.0f".format(totalSavings)}  •  Net P&L: $currency ${"%.0f".format(netProfit)}", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        viewModel.runStudioPrompt(
                            "Analyze this personal/business ledger and provide practical financial & freelancing guidance, explicitly stating assumptions and never executing trades/payments:\nIncome=$totalIncome, Expenses=$totalExpense, Savings=$totalSavings, Net=$netProfit"
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("AI Financial & Business Report") }
            }
        }

        item {
            GlassCard {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Entry Title (e.g., Freelance Project, Office Rent)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.uppercase().take(6) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FinanceType.entries.forEach { ft ->
                        FilterChip(
                            selected = type == ft.code,
                            onClick = { type = ft.code },
                            label = { Text(ft.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Assumptions / Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val amt = amountStr.toDoubleOrNull() ?: 0.0
                        if (title.isNotBlank() && amt > 0.0) {
                            viewModel.addFinanceEntry(title, type, amt, currency, notes)
                            title = ""
                            amountStr = ""
                            notes = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("add_finance_entry_button")
                ) { Text("Save Ledger Entry") }
            }
        }

        if (studioState is AiStreamState.Success) {
            item {
                GlassCard(borderColor = HoloCyan) {
                    Text((studioState as AiStreamState.Success).text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        items(entries, key = { it.id }) { e ->
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(e.title, style = MaterialTheme.typography.titleMedium)
                        Text("${e.entryType} • ${e.currency} ${"%.2f".format(e.amount)}", style = MaterialTheme.typography.bodySmall, color = HoloCyan)
                    }
                    IconButton(onClick = { viewModel.deleteFinanceEntry(e.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete entry", tint = CrimsonAlert)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallMessageTab(viewModel: SkAiViewModel) {
    val context = LocalContext.current
    val studioState by viewModel.studioOutputState.collectAsStateWithLifecycle()

    var phoneNumber by remember { mutableStateOf("") }
    var callerNotes by remember { mutableStateOf("") }
    var transcriptInput by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("") }
    var confirmSend by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StatusNoticeBanner(
                message = "Privacy & Android Compliance: SK AI never secretly records calls or accesses unauthorized call/SMS logs. Dialing uses zero-permission ACTION_DIAL and messaging confirms before ACTION_SEND.",
                isError = false
            )
        }

        item {
            GlassCard {
                Text("Call Assistant & Follow-ups", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("Phone Number or Contact Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            DeviceControlManager.openDialer(context, phoneNumber)
                            viewModel.logCustomActivity("CALL_DIALER", "Opened dialer for ${phoneNumber.ifBlank { "manual entry" }}")
                        },
                        modifier = Modifier.weight(1f).testTag("open_dialer_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text("Open Dialer")
                    }
                    OutlinedButton(
                        onClick = {
                            if (phoneNumber.isNotBlank() || callerNotes.isNotBlank()) {
                                viewModel.addTask(
                                    context = context,
                                    title = "Call follow-up: ${phoneNumber.ifBlank { "Contact" }}",
                                    description = callerNotes,
                                    category = "REMINDER",
                                    priority = "MEDIUM",
                                    dueLabel = "Follow-up"
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Call Reminder") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = callerNotes,
                    onValueChange = { callerNotes = it },
                    label = { Text("Authorized Call Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            GlassCard {
                Text("Authorized Call Transcript Summarizer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = transcriptInput,
                    onValueChange = { transcriptInput = it },
                    label = { Text("Paste authorized call transcript or meeting notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (transcriptInput.isNotBlank()) {
                            viewModel.runStudioPrompt("Summarize this authorized call transcript, extract decisions, deadlines, and follow-up actions:\n\n$transcriptInput")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Summarize Authorized Call") }
            }
        }

        item {
            GlassCard {
                Text("Compose & Send External Message", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = draftMessage,
                    onValueChange = { draftMessage = it },
                    label = { Text("Message text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (draftMessage.isNotBlank()) confirmSend = true },
                    modifier = Modifier.fillMaxWidth().testTag("compose_external_message_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text("Send via Messaging App (Confirm)")
                }
            }
        }

        if (studioState is AiStreamState.Success) {
            item {
                GlassCard(borderColor = HoloCyan) {
                    Text((studioState as AiStreamState.Success).text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (confirmSend) {
        AlertDialog(
            onDismissRequest = { confirmSend = false },
            title = { Text("Confirm Message Delivery") },
            text = { Text("Open Android Share / Messaging chooser for:\n\n\"$draftMessage\"") },
            confirmButton = {
                Button(onClick = {
                    DeviceControlManager.shareTextMessage(context, draftMessage)
                    viewModel.logCustomActivity("MESSAGE_SENT", "Confirmed external message share")
                    confirmSend = false
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSend = false }) { Text("Cancel") }
            }
        )
    }
}
