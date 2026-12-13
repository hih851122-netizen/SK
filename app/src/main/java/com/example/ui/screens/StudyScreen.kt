package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.SkAiLanguage
import com.example.data.model.FeatureCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusNoticeBanner
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.HoloCyan
import com.example.ui.viewmodel.DataState
import com.example.ui.viewmodel.SkAiViewModel

@Composable
fun StudyScreen(
    viewModel: SkAiViewModel
) {
    val studyState by viewModel.studyState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.studySessionsState.collectAsStateWithLifecycle()

    var selectedSubject by remember { mutableStateOf(FeatureCatalog.studySubjects.first()) }
    var topicInput by remember { mutableStateOf("") }
    var studyLang by remember { mutableStateOf(viewModel.currentLanguage()) }

    val studyLanguages = listOf(
        SkAiLanguage.EN,
        SkAiLanguage.UR,
        SkAiLanguage.ROMAN_URDU,
        SkAiLanguage.PS_YOUSAFZAI,
        SkAiLanguage.PS_KANDAHARI
    )
    val latestSessionId = (sessionsState as? DataState.Success)?.data?.firstOrNull()?.id

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Education & Study Mode", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "10 subjects • Explain in English, Urdu, Roman Urdu & both Pashto dialects • Practice tests & homework",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeatureCatalog.studySubjects.forEach { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                studyLanguages.forEach { lang ->
                    FilterChip(
                        selected = studyLang == lang,
                        onClick = { studyLang = lang },
                        label = { Text(lang.displayName) }
                    )
                }
            }
        }

        item {
            GlassCard {
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { topicInput = it },
                    label = { Text("Enter topic (e.g., Newton's Laws, VLOOKUP, Pashto Grammar)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("study_topic_input")
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (topicInput.isNotBlank()) {
                            viewModel.generateStudyLesson(selectedSubject, topicInput, studyLang)
                        }
                    },
                    enabled = !studyState.isLoading,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("study_start_button")
                ) {
                    if (studyState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Teach Topic & Create Quiz")
                    }
                }
            }
        }

        if (studyState.error != null) {
            item { StatusNoticeBanner(studyState.error!!, isError = true) }
        }

        val lesson = studyState.lesson
        if (lesson != null) {
            item {
                GlassCard(borderColor = HoloCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${studyState.subject}: ${studyState.topic}", style = MaterialTheme.typography.titleLarge, color = HoloCyan)
                        IconButton(onClick = { viewModel.voiceController.speak(lesson.explanation, studyLang) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen to explanation")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(lesson.explanation, style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                GlassCard {
                    Text("Important Questions & Study Plan", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    lesson.importantQuestions.forEachIndexed { idx, q ->
                        Text("${idx + 1}. $q", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Study Plan:", style = MaterialTheme.typography.labelLarge, color = HoloCyan)
                    lesson.studyPlan.forEach { step ->
                        Text("• $step", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Homework: ${lesson.homework}", style = MaterialTheme.typography.bodySmall, color = EmeraldGlow)
                }
            }

            item {
                Text("Practice Test (MCQs, Short & Long Questions)", style = MaterialTheme.typography.titleMedium)
            }

            lesson.questions.forEachIndexed { index, q ->
                item {
                    GlassCard {
                        Text("Q${index + 1} [${q.type}]: ${q.question}", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        if (q.type == "MCQ" && q.options.isNotEmpty()) {
                            q.options.forEach { opt ->
                                val selected = studyState.selectedAnswers[index] == opt
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.selectQuizAnswer(index, opt) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { viewModel.selectQuizAnswer(index, opt) }
                                    )
                                    Text(opt, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = studyState.selectedAnswers[index].orEmpty(),
                                onValueChange = { viewModel.selectQuizAnswer(index, it) },
                                label = { Text("Write your answer") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { viewModel.gradePracticeTest(latestSessionId) },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("study_check_answers_button")
                ) {
                    Text("Check Answers & Explain Mistakes")
                }
            }

            if (studyState.gradedFeedback.isNotBlank()) {
                item {
                    GlassCard(borderColor = EmeraldGlow) {
                        Text(
                            text = "Test Score: ${studyState.scorePercent ?: 0}%",
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldGlow
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(studyState.gradedFeedback, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Completed & Saved Lessons Progress
        item {
            Text("Saved Lessons & Progress", style = MaterialTheme.typography.titleMedium)
        }

        when (val s = sessionsState) {
            is DataState.Success -> {
                items(s.data, key = { it.id }) { session ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${session.subject} — ${session.topic}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Language: ${session.language} • Score: ${session.scorePercent}% • ${if (session.completed) "Completed" else "In Progress"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (session.completed) EmeraldGlow else HoloCyan
                                )
                            }
                            Row {
                                if (session.completed) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = EmeraldGlow)
                                }
                                IconButton(onClick = { viewModel.deleteStudySession(session.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete lesson", tint = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }
            is DataState.Error -> item { StatusNoticeBanner(s.message, isError = true) }
            DataState.Loading -> item { Text("Loading progress…") }
        }
    }
}
