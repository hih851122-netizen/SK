package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.core.SkAiLanguage
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalityStyle
import com.example.data.model.ResponseLength
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class StudyQuestion(
    val type: String,
    val question: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String
)

data class StudyLessonBundle(
    val explanation: String,
    val importantQuestions: List<String>,
    val questions: List<StudyQuestion>,
    val studyPlan: List<String>,
    val homework: String
)

data class AgentStepPlan(
    val stepNumber: Int,
    val title: String,
    val tool: String,
    val requiresApproval: Boolean,
    val detail: String,
    val status: String = "PENDING"
)

data class VoiceCommandIntent(
    val action: String, // NAVIGATE_CAMERA, NAVIGATE_CHAT, NAVIGATE_TASKS, OPEN_WIFI, OPEN_BLUETOOTH, CREATE_TASK, SET_ALARM, DIAL_QUERY, CHAT
    val parameter: String,
    val spokenConfirmation: String
)

class GeminiAiRepository {
    companion object {
        private const val TAG = "GeminiAiRepository"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_TIMEOUT_MS = 60_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String? = null,
        schema: Schema? = null,
        maxTokens: Int? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
            if (schema != null) {
                responseMimeType = "application/json"
                responseSchema = schema
            }
            if (maxTokens != null) {
                maxOutputTokens = maxTokens
            }
        },
        systemInstruction = systemInstructionText?.let { text ->
            content { text(text) }
        }
    )

    private val defaultPrimaryModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val defaultFallbackModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val deepReasoningModel by lazy {
        createTextModel("gemini-4-argon", ThinkingLevel.LOW)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = defaultPrimaryModel,
        fallback: GenerativeModel = defaultFallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildSystemPrompt(
        ownerName: String,
        language: SkAiLanguage,
        personality: PersonalityStyle,
        responseLength: ResponseLength,
        memories: List<MemoryItem>
    ): String {
        val memoryBlock = if (memories.isEmpty()) {
            "No saved memories yet."
        } else {
            memories.take(12).joinToString("\n") { "- [${it.category}] ${it.title}: ${it.content}" }
        }

        val lengthGuide = when (responseLength) {
            ResponseLength.CONCISE -> "Keep replies crisp, direct, and concise."
            ResponseLength.BALANCED -> "Keep replies clear, well-structured, and balanced."
            ResponseLength.DETAILED -> "Give thorough step-by-step explanations with 2-3 practical options when solving problems."
        }

        return """
You are SK AI ("Sirf Tumhara Apna Personal Assistant"), the intelligent personal assistant built for $ownerName.
Personality: ${personality.label}. Honest, respectful, logical, practical.
Language & Dialect Rule: ${language.dialectGuidance}
Response Length: $lengthGuide

Core Reasoning Principles:
- Think logically step by step and verify claims before answering.
- If a question is ambiguous, ask brief clarifying questions.
- Distinguish verified facts, estimates, and uncertainty honestly — NEVER fabricate facts, URLs, or claim an action happened when it did not.
- For problem-solving or decisions, provide 2-3 practical solutions with clear trade-offs.

User-Approved Personal Memory Context:
$memoryBlock
        """.trimIndent()
    }

    suspend fun streamChatTurn(
        history: List<Content>,
        userPrompt: String,
        systemInstruction: String,
        useDeepReasoning: Boolean = false,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (useDeepReasoning) {
            createTextModel("gemini-4-argon", ThinkingLevel.LOW, systemInstructionText = systemInstruction)
        } else {
            createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstructionText = systemInstruction)
        }
        val fallback = createTextModel(
            "gemini-3.5-flash-lite",
            ThinkingLevel.MINIMAL,
            systemInstructionText = systemInstruction
        )

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun streamPrompt(
        prompt: String,
        systemInstruction: String? = null,
        useDeepReasoning: Boolean = false,
        onChunk: (String) -> Unit
    ): String {
        val primary = if (useDeepReasoning) {
            createTextModel("gemini-4-argon", ThinkingLevel.LOW, systemInstructionText = systemInstruction)
        } else {
            createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstructionText = systemInstruction)
        }
        val fallback = createTextModel(
            "gemini-3.5-flash-lite",
            ThinkingLevel.MINIMAL,
            systemInstructionText = systemInstruction
        )
        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeImageStream(
        bitmap: Bitmap,
        prompt: String,
        language: SkAiLanguage,
        onChunk: (String) -> Unit
    ): String {
        val systemText = "You are SK AI Vision & OCR Assistant. ${language.dialectGuidance} Be accurate and state clearly if text or details are blurry or unreadable."
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstructionText = systemText)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstructionText = systemText)

        val multimodalPrompt = content {
            image(bitmap)
            text(prompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateStudyLesson(
        subject: String,
        topic: String,
        language: SkAiLanguage
    ): StudyLessonBundle {
        val studySchema = Schema.obj(
            properties = mapOf(
                "explanation" to Schema.string("Clear step-by-step teaching explanation in requested language/dialect"),
                "importantQuestions" to Schema.array(Schema.string(), "List of 4 important exam/concept questions"),
                "questions" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "type" to Schema.enumeration(listOf("MCQ", "SHORT", "LONG")),
                            "question" to Schema.string(),
                            "options" to Schema.array(Schema.string(), "4 options for MCQ or empty list for SHORT/LONG"),
                            "correctAnswer" to Schema.string(),
                            "explanation" to Schema.string()
                        )
                    ),
                    "List of 5 practice questions mixing MCQ, SHORT, and LONG"
                ),
                "studyPlan" to Schema.array(Schema.string(), "3-5 step study plan"),
                "homework" to Schema.string("Practical homework assignment")
            )
        )
        val systemText = "You are SK AI Teacher. ${language.dialectGuidance} Teach $subject clearly in simple language."
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText, studySchema, maxTokens = 6144)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText, studySchema, maxTokens = 6144)

        val prompt = "Teach the topic '$topic' in subject '$subject'. Provide explanation, important questions, 3 MCQs + 1 SHORT + 1 LONG practice questions, a study plan, and homework. Language rule: ${language.dialectGuidance}"
        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val obj = JSONObject(jsonStr)
        val impArr = obj.optJSONArray("importantQuestions") ?: JSONArray()
        val important = (0 until impArr.length()).map { impArr.getString(it) }
        val qArr = obj.optJSONArray("questions") ?: JSONArray()
        val questions = (0 until qArr.length()).map { idx ->
            val q = qArr.getJSONObject(idx)
            val optsArr = q.optJSONArray("options") ?: JSONArray()
            StudyQuestion(
                type = q.optString("type", "MCQ"),
                question = q.optString("question"),
                options = (0 until optsArr.length()).map { optsArr.getString(it) },
                correctAnswer = q.optString("correctAnswer"),
                explanation = q.optString("explanation")
            )
        }
        val planArr = obj.optJSONArray("studyPlan") ?: JSONArray()
        val plan = (0 until planArr.length()).map { planArr.getString(it) }
        return StudyLessonBundle(
            explanation = obj.optString("explanation"),
            importantQuestions = important,
            questions = questions,
            studyPlan = plan,
            homework = obj.optString("homework")
        )
    }

    suspend fun buildAgentPlan(goal: String, language: SkAiLanguage): List<AgentStepPlan> {
        val agentSchema = Schema.obj(
            properties = mapOf(
                "steps" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "stepNumber" to Schema.integer(),
                            "title" to Schema.string(),
                            "tool" to Schema.enumeration(
                                listOf("WEB_RESEARCH", "MEMORY_STORE", "TASK_MANAGER", "DOCUMENT_WRITER", "DEVICE_INTENT", "ANALYSIS")
                            ),
                            "requiresApproval" to Schema.boolean(),
                            "detail" to Schema.string()
                        )
                    )
                )
            )
        )
        val systemText = "You are SK AI Autonomous Agent Planner. ${language.dialectGuidance} Break goals into 3-5 concrete, realistic steps using available Android/AI tools. Mark any external sharing, device action, or task mutation as requiresApproval=true."
        val primary = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText, agentSchema, maxTokens = 4096)
        val fallback = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText, agentSchema, maxTokens = 4096)

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream("Create an execution plan for: $goal").collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val stepsArr = JSONObject(jsonStr).optJSONArray("steps") ?: JSONArray()
        return (0 until stepsArr.length()).map { i ->
            val s = stepsArr.getJSONObject(i)
            AgentStepPlan(
                stepNumber = s.optInt("stepNumber", i + 1),
                title = s.optString("title"),
                tool = s.optString("tool", "ANALYSIS"),
                requiresApproval = s.optBoolean("requiresApproval", false),
                detail = s.optString("detail")
            )
        }
    }

    suspend fun classifyVoiceCommand(transcript: String, language: SkAiLanguage): VoiceCommandIntent {
        val intentSchema = Schema.obj(
            properties = mapOf(
                "action" to Schema.enumeration(
                    listOf(
                        "NAVIGATE_CAMERA",
                        "NAVIGATE_CHAT",
                        "NAVIGATE_TASKS",
                        "OPEN_WIFI",
                        "OPEN_BLUETOOTH",
                        "CREATE_TASK",
                        "SET_ALARM",
                        "DIAL_QUERY",
                        "CHAT"
                    )
                ),
                "parameter" to Schema.string("Extracted task title, alarm HH:MM, or search/chat text"),
                "spokenConfirmation" to Schema.string("Short natural reply in the user's language")
            )
        )
        val systemText = "You route multilingual voice commands (English, Urdu, Roman Urdu, Hindi, Arabic, Yousafzai & Kandahari Pashto). Examples: 'camera open karo' -> NAVIGATE_CAMERA, 'Bluetooth settings kholo' -> OPEN_BLUETOOTH, 'reminder list dikhao' -> NAVIGATE_TASKS, 'subah 6 baje alarm lagao' -> SET_ALARM with parameter '06:00'. ${language.dialectGuidance}"
        val primary = createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText, intentSchema, maxTokens = 1024)
        val fallback = createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText, intentSchema, maxTokens = 1024)

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(transcript).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val obj = JSONObject(jsonStr)
        return VoiceCommandIntent(
            action = obj.optString("action", "CHAT"),
            parameter = obj.optString("parameter", transcript),
            spokenConfirmation = obj.optString("spokenConfirmation", "")
        )
    }

    suspend fun generateStudioImage(prompt: String, inputBitmap: Bitmap? = null): Bitmap? {
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (inputBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(prompt)
                    }
                )
            } else {
                imageModel.generateContent(prompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
        }
    }
}
