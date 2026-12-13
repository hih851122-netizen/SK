package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.SkAiLanguage
import com.example.core.SecurityCryptoHelper
import com.example.data.model.ActivityLogRecord
import com.example.data.model.AgentRunRecord
import com.example.data.model.ChatMessageRecord
import com.example.data.model.Conversation
import com.example.data.model.FinanceEntry
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalityStyle
import com.example.data.model.ResponseLength
import com.example.data.model.StudySessionRecord
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.data.repository.AgentStepPlan
import com.example.data.repository.GeminiAiRepository
import com.example.data.repository.LiveWebResearchClient
import com.example.data.repository.SkAiDataRepository
import com.example.data.repository.VoiceCommandIntent
import com.example.system.DeviceControlManager
import com.example.system.SkAiAgentWorker
import com.example.system.VoiceController
import com.example.system.VoicePhase
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class SkAiViewModel(
    private val dataRepo: SkAiDataRepository,
    private val aiRepo: GeminiAiRepository,
    private val webClient: LiveWebResearchClient,
    val voiceController: VoiceController,
    private val currentUserId: String
) : ViewModel() {

    companion object {
        private const val TAG = "SkAiViewModel"
        private const val STOP_TIMEOUT_MS = 5000L

        fun provideFactory(
            context: Context,
            userId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val dbId = appContext.getString(com.example.R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                SkAiViewModel(
                    dataRepo = SkAiDataRepository(db),
                    aiRepo = GeminiAiRepository(),
                    webClient = LiveWebResearchClient(),
                    voiceController = VoiceController(appContext),
                    currentUserId = userId
                )
            }
        }
    }

    private fun <T> Flow<T>.toDataStateFlow(label: String): StateFlow<DataState<T>> =
        this.map<T, DataState<T>> { DataState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(DataState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataState.Loading
            )

    val userProfileState: StateFlow<DataState<UserProfile?>> =
        dataRepo.observeUserProfile(currentUserId).toDataStateFlow("profile")

    val conversationsState: StateFlow<DataState<List<Conversation>>> =
        dataRepo.observeConversations(currentUserId).toDataStateFlow("conversations")

    val memoriesState: StateFlow<DataState<List<MemoryItem>>> =
        dataRepo.observeMemories(currentUserId).toDataStateFlow("memories")

    val tasksState: StateFlow<DataState<List<TaskItem>>> =
        dataRepo.observeTasks(currentUserId).toDataStateFlow("tasks")

    val studySessionsState: StateFlow<DataState<List<StudySessionRecord>>> =
        dataRepo.observeStudySessions(currentUserId).toDataStateFlow("study sessions")

    val financeEntriesState: StateFlow<DataState<List<FinanceEntry>>> =
        dataRepo.observeFinanceEntries(currentUserId).toDataStateFlow("finance entries")

    val agentRunsState: StateFlow<DataState<List<AgentRunRecord>>> =
        dataRepo.observeAgentRuns(currentUserId).toDataStateFlow("agent runs")

    val activityLogsState: StateFlow<DataState<List<ActivityLogRecord>>> =
        dataRepo.observeActivityLogs(currentUserId).toDataStateFlow("activity logs")

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<DataState<List<ChatMessageRecord>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) flowOf(emptyList())
                else dataRepo.observeMessages(currentUserId, convId)
            }
            .toDataStateFlow("messages")

    private val _chatStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val chatStreamState: StateFlow<AiStreamState> = _chatStreamState.asStateFlow()

    private val _visionStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val visionStreamState: StateFlow<AiStreamState> = _visionStreamState.asStateFlow()

    private val _studioOutputState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val studioOutputState: StateFlow<AiStreamState> = _studioOutputState.asStateFlow()

    private val _imageStudioState = MutableStateFlow<ImageStudioState>(ImageStudioState.Idle)
    val imageStudioState: StateFlow<ImageStudioState> = _imageStudioState.asStateFlow()

    private val _researchState = MutableStateFlow(ResearchState())
    val researchState: StateFlow<ResearchState> = _researchState.asStateFlow()

    private val _studyState = MutableStateFlow(StudyWorkspaceState())
    val studyState: StateFlow<StudyWorkspaceState> = _studyState.asStateFlow()

    private val _agentState = MutableStateFlow(AgentWorkspaceState())
    val agentState: StateFlow<AgentWorkspaceState> = _agentState.asStateFlow()

    private val _languageTests = MutableStateFlow(LanguageTestMatrixState())
    val languageTests: StateFlow<LanguageTestMatrixState> = _languageTests.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _pendingVoiceAction = MutableStateFlow<VoiceCommandIntent?>(null)
    val pendingVoiceAction: StateFlow<VoiceCommandIntent?> = _pendingVoiceAction.asStateFlow()

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var lockEvaluatedForSession = false

    val voicePhase: StateFlow<VoicePhase> = voiceController.phase
    val rmsLevel: StateFlow<Float> = voiceController.rmsLevel
    val partialTranscript: StateFlow<String> = voiceController.partialTranscript
    val availableVoices: StateFlow<List<String>> = voiceController.availableVoices

    init {
        viewModelScope.launch {
            dataRepo.ensureUserProfile(currentUserId, "Salman")
            dataRepo.logActivity("SESSION_START", "Authorized session opened for UID $currentUserId")
        }
        viewModelScope.launch {
            userProfileState.collect { state ->
                if (state is DataState.Success && state.data != null) {
                    val profile = state.data
                    voiceController.updateSettings(
                        speed = profile.speechSpeed.toFloat(),
                        voiceName = profile.voiceName
                    )
                    if (!lockEvaluatedForSession && (profile.pinEnabled || profile.biometricEnabled)) {
                        _isLocked.value = true
                    }
                    lockEvaluatedForSession = true
                }
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun consumePendingVoiceAction() {
        _pendingVoiceAction.value = null
    }

    fun unlockApp() {
        _isLocked.value = false
    }

    fun lockAppNow() {
        _isLocked.value = true
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val profile = (userProfileState.value as? DataState.Success)?.data
        val hash = profile?.pinHash.orEmpty()
        return if (SecurityCryptoHelper.verifyPin(pin, currentUserId, hash)) {
            _isLocked.value = false
            true
        } else {
            false
        }
    }

    fun currentProfile(): UserProfile {
        return (userProfileState.value as? DataState.Success)?.data ?: UserProfile(userId = currentUserId)
    }

    fun currentLanguage(): SkAiLanguage = SkAiLanguage.fromCode(currentProfile().preferredLanguage)

    fun currentMemories(): List<MemoryItem> =
        (memoriesState.value as? DataState.Success)?.data.orEmpty()

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun startNewConversation() {
        _activeConversationId.value = null
        _chatStreamState.value = AiStreamState.Idle
    }

    // --- Profile & Preferences ---
    fun updateProfile(updates: Map<String, Any?>, feedback: String? = null) {
        viewModelScope.launch {
            val res = dataRepo.updateUserProfile(currentUserId, updates)
            if (res.isSuccess && feedback != null) {
                _statusMessage.value = feedback
            } else if (res.isFailure) {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to update settings."
            }
        }
    }

    fun setPinProtection(pin: String, enabled: Boolean) {
        viewModelScope.launch {
            val updates = if (enabled && pin.length >= 4) {
                mapOf(
                    "pinEnabled" to true,
                    "pinHash" to SecurityCryptoHelper.hashPin(pin, currentUserId)
                )
            } else {
                mapOf("pinEnabled" to false)
            }
            dataRepo.updateUserProfile(currentUserId, updates)
            dataRepo.logActivity("SECURITY_PIN", if (enabled) "PIN lock enabled" else "PIN lock disabled")
            _statusMessage.value = if (enabled) "PIN protection enabled." else "PIN protection disabled."
        }
    }

    // --- Chat & Reasoning ---
    fun sendChatMessage(
        text: String,
        useDeepReasoning: Boolean = false,
        speakResponse: Boolean = false,
        mode: String = "CHAT"
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return

        viewModelScope.launch {
            _chatStreamState.value = AiStreamState.Loading
            voiceController.setThinking(true)
            try {
                val profile = currentProfile()
                val lang = currentLanguage()
                var convId = _activeConversationId.value
                if (convId.isNullOrBlank()) {
                    val created = dataRepo.createConversation(
                        title = clean.take(48),
                        mode = mode,
                        language = lang.code
                    )
                    if (created.isFailure) {
                        _chatStreamState.value = AiStreamState.Error(
                            created.exceptionOrNull()?.localizedMessage ?: "Failed to create conversation."
                        )
                        voiceController.setThinking(false)
                        return@launch
                    }
                    convId = created.getOrThrow()
                    _activeConversationId.value = convId
                }

                dataRepo.addMessage(convId, "user", clean, lang.code, mode)

                val existingMessages = (activeMessagesState.value as? DataState.Success)?.data.orEmpty()
                val history = existingMessages.takeLast(14).map { msg ->
                    content(if (msg.role == "model") "model" else "user") { text(msg.text) }
                }

                val systemPrompt = aiRepo.buildSystemPrompt(
                    ownerName = profile.ownerName,
                    language = lang,
                    personality = PersonalityStyle.fromCode(profile.personalityStyle),
                    responseLength = ResponseLength.fromCode(profile.responseLength),
                    memories = currentMemories()
                )

                val reply = aiRepo.streamChatTurn(
                    history = history,
                    userPrompt = clean,
                    systemInstruction = systemPrompt,
                    useDeepReasoning = useDeepReasoning,
                    onChunk = { partial ->
                        _chatStreamState.value = AiStreamState.Streaming(partial)
                    }
                )

                if (reply.isBlank()) {
                    _chatStreamState.value = AiStreamState.Error("Model returned an empty response.")
                    voiceController.setThinking(false)
                    return@launch
                }

                dataRepo.addMessage(convId, "model", reply, lang.code, mode)
                _chatStreamState.value = AiStreamState.Success(reply)
                voiceController.setThinking(false)

                if (speakResponse) {
                    voiceController.speak(reply, lang)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                voiceController.setThinking(false)
                _chatStreamState.value = AiStreamState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                voiceController.setThinking(false)
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                voiceController.setThinking(false)
                _chatStreamState.value = AiStreamState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun handleVoiceTranscript(transcript: String, continuousSpeakReply: Boolean = true) {
        viewModelScope.launch {
            voiceController.setThinking(true)
            val lang = currentLanguage()
            try {
                val intent = aiRepo.classifyVoiceCommand(transcript, lang)
                when (intent.action) {
                    "CREATE_TASK" -> {
                        dataRepo.addTask(
                            title = intent.parameter.ifBlank { transcript },
                            description = "Created via voice command",
                            category = "TASK",
                            priority = "MEDIUM",
                            dueLabel = "Today"
                        )
                        dataRepo.logActivity("VOICE_TASK", "Added task: ${intent.parameter}")
                        val reply = intent.spokenConfirmation.ifBlank { "Task added: ${intent.parameter}" }
                        _statusMessage.value = reply
                        voiceController.setThinking(false)
                        if (continuousSpeakReply) voiceController.speak(reply, lang)
                    }
                    "SET_ALARM" -> {
                        val parts = intent.parameter.split(":")
                        val hour = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 7
                        val min = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
                        dataRepo.addTask(
                            title = "Voice Alarm ${String.format("%02d:%02d", hour, min)}",
                            description = transcript,
                            category = "ALARM",
                            priority = "HIGH",
                            dueLabel = String.format("%02d:%02d", hour, min),
                            alarmHour = hour,
                            alarmMinute = min
                        )
                        _pendingVoiceAction.value = intent
                        voiceController.setThinking(false)
                        val reply = intent.spokenConfirmation.ifBlank { "Setting alarm for ${String.format("%02d:%02d", hour, min)}." }
                        if (continuousSpeakReply) voiceController.speak(reply, lang)
                    }
                    "NAVIGATE_CAMERA", "NAVIGATE_CHAT", "NAVIGATE_TASKS", "OPEN_WIFI", "OPEN_BLUETOOTH", "DIAL_QUERY" -> {
                        _pendingVoiceAction.value = intent
                        voiceController.setThinking(false)
                        if (continuousSpeakReply && intent.spokenConfirmation.isNotBlank()) {
                            voiceController.speak(intent.spokenConfirmation, lang)
                        }
                    }
                    else -> {
                        sendChatMessage(transcript, speakResponse = continuousSpeakReply, mode = "VOICE")
                    }
                }
            } catch (e: CancellationException) {
                voiceController.setThinking(false)
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Voice router fallback to chat", e)
                sendChatMessage(transcript, speakResponse = continuousSpeakReply, mode = "VOICE")
            }
        }
    }

    fun summarizeConversation(convId: String) {
        viewModelScope.launch {
            _statusMessage.value = "Summarizing conversation..."
            try {
                val msgs = (activeMessagesState.value as? DataState.Success)?.data.orEmpty()
                if (msgs.isEmpty()) {
                    _statusMessage.value = "Select a conversation with messages first."
                    return@launch
                }
                val transcript = msgs.joinToString("\n") { "${it.role}: ${it.text}" }.take(8000)
                val summary = aiRepo.streamPrompt(
                    prompt = "Summarize this conversation concisely in ${currentLanguage().displayName}:\n\n$transcript",
                    onChunk = {}
                )
                dataRepo.updateConversationMeta(convId, summary = summary)
                _statusMessage.value = "Conversation summary saved."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Summary failed."
            }
        }
    }

    fun toggleConversationStar(conv: Conversation) {
        viewModelScope.launch {
            dataRepo.updateConversationMeta(conv.id, starred = !conv.starred)
        }
    }

    fun deleteConversation(convId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == convId) _activeConversationId.value = null
            dataRepo.deleteConversation(convId)
        }
    }

    // --- Vision & OCR ---
    fun analyzeBitmap(bitmap: Bitmap, prompt: String) {
        viewModelScope.launch {
            _visionStreamState.value = AiStreamState.Loading
            try {
                val lang = currentLanguage()
                val result = aiRepo.analyzeImageStream(bitmap, prompt, lang) { partial ->
                    _visionStreamState.value = AiStreamState.Streaming(partial)
                }
                if (result.isBlank()) {
                    _visionStreamState.value = AiStreamState.Error("No visual analysis returned.")
                } else {
                    _visionStreamState.value = AiStreamState.Success(result)
                    dataRepo.logActivity("VISION_SCAN", "Analyzed image: ${prompt.take(80)}")
                }
            } catch (e: TimeoutCancellationException) {
                _visionStreamState.value = AiStreamState.Error("Vision analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision failed", e)
                _visionStreamState.value = AiStreamState.Error(e.localizedMessage ?: "Vision failed.")
            }
        }
    }

    // --- Image & Content Studio ---
    fun generateImage(prompt: String, inputBitmap: Bitmap? = null) {
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioState.Loading
            try {
                val bmp = aiRepo.generateStudioImage(prompt, inputBitmap)
                if (bmp != null) {
                    _imageStudioState.value = ImageStudioState.Success(bmp, prompt)
                    dataRepo.logActivity("IMAGE_STUDIO", "Generated image for prompt: ${prompt.take(80)}")
                } else {
                    _imageStudioState.value = ImageStudioState.Error("No image was returned by Gemini.")
                }
            } catch (e: TimeoutCancellationException) {
                _imageStudioState.value = ImageStudioState.Error("Image generation timed out after 60 seconds.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageStudioState.value = ImageStudioState.Error(
                    e.localizedMessage ?: "Image generation failed (ensure Firebase Blaze plan is enabled for Nano Banana)."
                )
            }
        }
    }

    fun runStudioPrompt(prompt: String, deepReasoning: Boolean = false) {
        viewModelScope.launch {
            _studioOutputState.value = AiStreamState.Loading
            try {
                val sys = aiRepo.buildSystemPrompt(
                    ownerName = currentProfile().ownerName,
                    language = currentLanguage(),
                    personality = PersonalityStyle.fromCode(currentProfile().personalityStyle),
                    responseLength = ResponseLength.DETAILED,
                    memories = currentMemories()
                )
                val out = aiRepo.streamPrompt(prompt, sys, deepReasoning) { partial ->
                    _studioOutputState.value = AiStreamState.Streaming(partial)
                }
                if (out.isBlank()) {
                    _studioOutputState.value = AiStreamState.Error("Empty response from model.")
                } else {
                    _studioOutputState.value = AiStreamState.Success(out)
                }
            } catch (e: TimeoutCancellationException) {
                _studioOutputState.value = AiStreamState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioOutputState.value = AiStreamState.Error(e.localizedMessage ?: "Generation failed.")
            }
        }
    }

    // --- Live Internet Research ---
    fun runWebResearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _researchState.value = ResearchState(isLoading = true)
            try {
                val fetchResult = webClient.searchWebSources(clean)
                val sources = fetchResult.getOrDefault(emptyList())
                val sourceBlock = if (sources.isEmpty()) {
                    "No live HTTP snippets matched this exact query. Clearly state what is uncertain or requires direct browser inspection."
                } else {
                    sources.mapIndexed { idx, s ->
                        "[${idx + 1}] ${s.title}\nURL: ${s.url}\nFetched: ${s.fetchedAt}\nExcerpt: ${s.snippet}"
                    }.joinToString("\n\n")
                }

                val prompt = """
Perform structured research on: "$clean"
Language rule: ${currentLanguage().dialectGuidance}

Retrieved live web sources:
$sourceBlock

Formatting rules:
1. Clearly separate **Verified Facts (from retrieved sources)**, **Reasoned Estimates / Analysis**, and **Uncertain / Unverified Points**.
2. Cite source numbers [1], [2] with URLs and fetch dates where available.
3. Never invent URLs or pretend a source said something it did not.
                """.trimIndent()

                val report = aiRepo.streamPrompt(prompt) { partial ->
                    _researchState.value = _researchState.value.copy(
                        isLoading = true,
                        sources = sources,
                        report = partial
                    )
                }
                _researchState.value = ResearchState(
                    isLoading = false,
                    sources = sources,
                    report = report,
                    error = if (report.isBlank()) "Empty research report." else null
                )
                dataRepo.logActivity("WEB_RESEARCH", "Researched: ${clean.take(80)}")
            } catch (e: TimeoutCancellationException) {
                _researchState.value = ResearchState(isLoading = false, error = "Research timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchState.value = ResearchState(isLoading = false, error = e.localizedMessage ?: "Research failed.")
            }
        }
    }

    // --- Study Mode ---
    fun generateStudyLesson(subject: String, topic: String, language: SkAiLanguage) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return
        viewModelScope.launch {
            _studyState.value = StudyWorkspaceState(isLoading = true, subject = subject, topic = cleanTopic)
            try {
                val bundle = aiRepo.generateStudyLesson(subject, cleanTopic, language)
                val quizJson = JSONArray().apply {
                    bundle.questions.forEach { q ->
                        put(JSONObject().apply {
                            put("type", q.type)
                            put("question", q.question)
                            put("correctAnswer", q.correctAnswer)
                        })
                    }
                }.toString()
                dataRepo.saveStudySession(subject, cleanTopic, language.code, bundle.explanation, quizJson)
                _studyState.value = StudyWorkspaceState(
                    isLoading = false,
                    subject = subject,
                    topic = cleanTopic,
                    lesson = bundle
                )
                dataRepo.logActivity("STUDY_LESSON", "$subject: $cleanTopic (${language.displayName})")
            } catch (e: TimeoutCancellationException) {
                _studyState.value = StudyWorkspaceState(isLoading = false, subject = subject, topic = cleanTopic, error = "Study generation timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studyState.value = StudyWorkspaceState(isLoading = false, subject = subject, topic = cleanTopic, error = e.localizedMessage ?: "Failed to generate lesson.")
            }
        }
    }

    fun selectQuizAnswer(questionIndex: Int, answer: String) {
        val updated = _studyState.value.selectedAnswers.toMutableMap()
        updated[questionIndex] = answer
        _studyState.value = _studyState.value.copy(selectedAnswers = updated)
    }

    fun gradePracticeTest(latestSessionId: String?) {
        val lesson = _studyState.value.lesson ?: return
        val answers = _studyState.value.selectedAnswers
        viewModelScope.launch {
            val mcqs = lesson.questions.withIndex().filter { it.value.type == "MCQ" }
            val correctCount = mcqs.count { (idx, q) ->
                answers[idx]?.trim()?.equals(q.correctAnswer.trim(), ignoreCase = true) == true
            }
            val score = if (mcqs.isEmpty()) 100 else ((correctCount * 100) / mcqs.size)
            val feedbackPrompt = buildString {
                appendLine("Grade and explain the student's answers concisely in ${currentLanguage().displayName}:")
                lesson.questions.forEachIndexed { idx, q ->
                    appendLine("Q${idx + 1} (${q.type}): ${q.question}")
                    appendLine("Student Answer: ${answers[idx] ?: "(unanswered)"}")
                    appendLine("Reference Answer: ${q.correctAnswer}")
                }
            }
            val feedback = runCatching {
                aiRepo.streamPrompt(feedbackPrompt, onChunk = {})
            }.getOrElse { "MCQ Score: $correctCount/${mcqs.size} ($score%). Review each explanation below." }

            _studyState.value = _studyState.value.copy(
                gradedFeedback = feedback,
                scorePercent = score
            )
            if (!latestSessionId.isNullOrBlank()) {
                dataRepo.updateStudyProgress(latestSessionId, score, true)
            }
        }
    }

    fun deleteStudySession(id: String) {
        viewModelScope.launch { dataRepo.deleteStudySession(id) }
    }

    // --- Autonomous AI Agent ---
    fun planAutonomousTask(goal: String) {
        val cleanGoal = goal.trim()
        if (cleanGoal.isEmpty()) return
        viewModelScope.launch {
            _agentState.value = AgentWorkspaceState(isPlanning = true, currentGoal = cleanGoal)
            try {
                val steps = aiRepo.buildAgentPlan(cleanGoal, currentLanguage())
                val needsApproval = steps.any { it.requiresApproval }
                val stepsJson = stepsToJson(steps)
                dataRepo.createAgentRun(
                    goal = cleanGoal,
                    status = if (needsApproval) "AWAITING_APPROVAL" else "PLANNED",
                    stepsJson = stepsJson
                )
                _agentState.value = AgentWorkspaceState(
                    isPlanning = false,
                    currentGoal = cleanGoal,
                    steps = steps,
                    awaitingApproval = needsApproval,
                    executionLog = "Plan ready with ${steps.size} steps. Review and tap Execute Approved Plan."
                )
            } catch (e: TimeoutCancellationException) {
                _agentState.value = AgentWorkspaceState(isPlanning = false, error = "Planning timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _agentState.value = AgentWorkspaceState(isPlanning = false, error = e.localizedMessage ?: "Agent planning failed.")
            }
        }
    }

    fun executeAgentPlan(context: Context, latestRunId: String?) {
        val current = _agentState.value
        if (current.steps.isEmpty()) return
        viewModelScope.launch {
            _agentState.value = current.copy(isExecuting = true, awaitingApproval = false, error = null)
            val logBuilder = StringBuilder()
            val updatedSteps = current.steps.toMutableList()
            try {
                for (i in updatedSteps.indices) {
                    val step = updatedSteps[i]
                    updatedSteps[i] = step.copy(status = "RUNNING")
                    _agentState.value = _agentState.value.copy(steps = updatedSteps.toList())

                    val stepOutcome = when (step.tool) {
                        "WEB_RESEARCH" -> {
                            val srcs = webClient.searchWebSources(current.currentGoal).getOrDefault(emptyList())
                            "Fetched ${srcs.size} live web references."
                        }
                        "TASK_MANAGER" -> {
                            dataRepo.addTask(
                                title = "Agent: ${step.title}",
                                description = step.detail,
                                category = "TASK",
                                priority = "MEDIUM",
                                dueLabel = "Today"
                            )
                            "Saved action item to Tasks & Reminders."
                        }
                        "MEMORY_STORE" -> {
                            dataRepo.saveMemory(
                                category = "PROJECT",
                                title = current.currentGoal.take(80),
                                content = step.detail,
                                importance = "MEDIUM"
                            )
                            "Stored plan note in Personal Memory."
                        }
                        else -> {
                            aiRepo.streamPrompt(
                                "Execute this step concisely in ${currentLanguage().displayName}: ${step.title} — ${step.detail} (for goal: ${current.currentGoal})",
                                onChunk = {}
                            ).take(500)
                        }
                    }

                    updatedSteps[i] = step.copy(status = "COMPLETED")
                    logBuilder.appendLine("✓ Step ${step.stepNumber} (${step.tool}): $stepOutcome")
                    _agentState.value = _agentState.value.copy(
                        steps = updatedSteps.toList(),
                        executionLog = logBuilder.toString()
                    )
                }

                if (!latestRunId.isNullOrBlank()) {
                    dataRepo.updateAgentRun(
                        latestRunId,
                        status = "COMPLETED",
                        stepsJson = stepsToJson(updatedSteps),
                        resultSummary = logBuilder.toString()
                    )
                }
                dataRepo.logActivity("AGENT_EXECUTED", "Completed goal: ${current.currentGoal.take(80)}")
                DeviceControlManager.showNotification(
                    context = context,
                    channelId = DeviceControlManager.CHANNEL_AGENT,
                    notificationId = 4102,
                    title = "SK AI Agent Completed",
                    body = current.currentGoal
                )
                _agentState.value = _agentState.value.copy(isExecuting = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _agentState.value = _agentState.value.copy(
                    isExecuting = false,
                    error = e.localizedMessage ?: "Agent execution stopped on error."
                )
            }
        }
    }

    fun scheduleAgentInBackground(context: Context, goal: String, delayMinutes: Long) {
        SkAiAgentWorker.scheduleGoalReminder(context, goal, delayMinutes)
        viewModelScope.launch {
            dataRepo.logActivity("AGENT_SCHEDULED", "Scheduled background worker ($delayMinutes min): ${goal.take(80)}")
        }
        _statusMessage.value = "Background WorkManager task scheduled in $delayMinutes min."
    }

    fun deleteAgentRun(id: String) {
        viewModelScope.launch { dataRepo.deleteAgentRun(id) }
    }

    private fun stepsToJson(steps: List<AgentStepPlan>): String {
        val arr = JSONArray()
        steps.forEach { s ->
            arr.put(JSONObject().apply {
                put("stepNumber", s.stepNumber)
                put("title", s.title)
                put("tool", s.tool)
                put("requiresApproval", s.requiresApproval)
                put("detail", s.detail)
                put("status", s.status)
            })
        }
        return arr.toString()
    }

    // --- Memory, Tasks & Finance CRUD ---
    fun addMemory(category: String, title: String, content: String, importance: String) {
        viewModelScope.launch {
            val res = dataRepo.saveMemory(category, title, content, importance)
            _statusMessage.value = if (res.isSuccess) "Saved to Personal Memory." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateMemory(id: String, title: String, content: String, category: String, importance: String) {
        viewModelScope.launch {
            dataRepo.updateMemory(id, title, content, category, importance)
            _statusMessage.value = "Memory updated."
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch { dataRepo.deleteMemory(id) }
    }

    fun addTask(
        context: Context,
        title: String,
        description: String?,
        category: String,
        priority: String,
        dueLabel: String?,
        alarmHour: Int? = null,
        alarmMinute: Int? = null
    ) {
        viewModelScope.launch {
            val res = dataRepo.addTask(title, description, category, priority, dueLabel, alarmHour, alarmMinute)
            if (res.isSuccess) {
                if (category == "ALARM" && alarmHour != null && alarmMinute != null) {
                    val alarmRes = DeviceControlManager.scheduleAlarm(context, alarmHour, alarmMinute, title)
                    _statusMessage.value = alarmRes.getOrElse { it.localizedMessage ?: "Alarm saved." }
                } else {
                    _statusMessage.value = "$category saved."
                }
                dataRepo.logActivity("TASK_CREATED", "$category: $title")
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Failed to save."
            }
        }
    }

    fun toggleTask(task: TaskItem) {
        viewModelScope.launch {
            dataRepo.toggleTaskStatus(task.id, task.status == "COMPLETED")
        }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch { dataRepo.deleteTask(id) }
    }

    fun addFinanceEntry(title: String, type: String, amount: Double, currency: String, notes: String?) {
        viewModelScope.launch {
            val res = dataRepo.addFinanceEntry(title, type, amount, currency, notes)
            _statusMessage.value = if (res.isSuccess) "Finance entry added." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteFinanceEntry(id: String) {
        viewModelScope.launch { dataRepo.deleteFinanceEntry(id) }
    }

    fun logCustomActivity(actionType: String, detail: String) {
        viewModelScope.launch {
            dataRepo.logActivity(actionType, detail)
        }
    }

    // --- Multilingual & Pashto Dialect Tester ---
    fun runAllLanguageSpeechTests() {
        val results = SkAiLanguage.entries.map { lang ->
            voiceController.testLanguageCapabilities(lang)
        }
        _languageTests.value = LanguageTestMatrixState(results)
    }

    // --- Privacy Export & Wipe ---
    fun exportAllData(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val res = dataRepo.exportUserDataJson()
            if (res.isSuccess) {
                dataRepo.logActivity("DATA_EXPORT", "User exported personal SK AI archive")
                onReady(res.getOrThrow())
            } else {
                _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Export failed."
            }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            val res = dataRepo.deleteAllUserData()
            _statusMessage.value = if (res.isSuccess) {
                _activeConversationId.value = null
                "All conversations, memories, tasks, study sessions, and logs deleted."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to delete data."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }
}
