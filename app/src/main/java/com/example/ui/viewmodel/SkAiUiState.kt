package com.example.ui.viewmodel

import android.graphics.Bitmap
import com.example.core.LanguageSpeechTestResult
import com.example.data.repository.AgentStepPlan
import com.example.data.repository.StudyLessonBundle
import com.example.data.repository.WebSourceSnippet

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val text: String) : AiStreamState
    data class Success(val text: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

sealed interface ImageStudioState {
    data object Idle : ImageStudioState
    data object Loading : ImageStudioState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageStudioState
    data class Error(val message: String) : ImageStudioState
}

data class ResearchState(
    val isLoading: Boolean = false,
    val sources: List<WebSourceSnippet> = emptyList(),
    val report: String = "",
    val error: String? = null
)

data class StudyWorkspaceState(
    val isLoading: Boolean = false,
    val subject: String = "Mathematics",
    val topic: String = "",
    val lesson: StudyLessonBundle? = null,
    val selectedAnswers: Map<Int, String> = emptyMap(),
    val gradedFeedback: String = "",
    val scorePercent: Int? = null,
    val error: String? = null
)

data class AgentWorkspaceState(
    val isPlanning: Boolean = false,
    val isExecuting: Boolean = false,
    val currentGoal: String = "",
    val steps: List<AgentStepPlan> = emptyList(),
    val executionLog: String = "",
    val awaitingApproval: Boolean = false,
    val error: String? = null
)

data class LanguageTestMatrixState(
    val results: List<LanguageSpeechTestResult> = emptyList()
)
