package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ConversationMode(val code: String, val label: String) {
    CHAT("CHAT", "AI Chat"),
    VOICE("VOICE", "Voice"),
    RESEARCH("RESEARCH", "Research"),
    CODING("CODING", "Coding"),
    WRITING("WRITING", "Writing"),
    STUDY("STUDY", "Study Mode"),
    AGENT("AGENT", "AI Agent"),
    FINANCE("FINANCE", "Finance");

    companion object {
        fun fromCode(code: String?): ConversationMode =
            entries.firstOrNull { it.code == code } ?: CHAT
    }
}

enum class ResponseLength(val code: String, val label: String) {
    CONCISE("CONCISE", "Concise"),
    BALANCED("BALANCED", "Balanced"),
    DETAILED("DETAILED", "Detailed");

    companion object {
        fun fromCode(code: String?): ResponseLength =
            entries.firstOrNull { it.code == code } ?: BALANCED
    }
}

enum class PersonalityStyle(val code: String, val label: String) {
    PROFESSIONAL("PROFESSIONAL", "Professional"),
    FRIENDLY("FRIENDLY", "Friendly"),
    TEACHER("TEACHER", "Patient Teacher"),
    EXECUTIVE("EXECUTIVE", "Executive Secretary");

    companion object {
        fun fromCode(code: String?): PersonalityStyle =
            entries.firstOrNull { it.code == code } ?: PROFESSIONAL
    }
}

enum class MemoryCategory(val code: String, val label: String) {
    PREFERENCE("PREFERENCE", "Preference"),
    GOAL("GOAL", "Personal Goal"),
    STUDY_PLAN("STUDY_PLAN", "Study Plan"),
    PROJECT("PROJECT", "Project"),
    IMPORTANT_DATE("IMPORTANT_DATE", "Important Date"),
    NOTE("NOTE", "Saved Note"),
    INSTRUCTION("INSTRUCTION", "Frequent Instruction"),
    CONVERSATION("CONVERSATION", "Conversation Memory");

    companion object {
        fun fromCode(code: String?): MemoryCategory =
            entries.firstOrNull { it.code == code } ?: NOTE
    }
}

enum class TaskCategory(val code: String, val label: String) {
    TASK("TASK", "Task"),
    REMINDER("REMINDER", "Reminder"),
    MEETING("MEETING", "Meeting"),
    ALARM("ALARM", "Alarm"),
    HABIT("HABIT", "Habit"),
    DIARY("DIARY", "Diary"),
    GOAL("GOAL", "Goal");

    companion object {
        fun fromCode(code: String?): TaskCategory =
            entries.firstOrNull { it.code == code } ?: TASK
    }
}

enum class PriorityLevel(val code: String, val label: String) {
    LOW("LOW", "Low"),
    MEDIUM("MEDIUM", "Medium"),
    HIGH("HIGH", "High");

    companion object {
        fun fromCode(code: String?): PriorityLevel =
            entries.firstOrNull { it.code == code } ?: MEDIUM
    }
}

enum class FinanceType(val code: String, val label: String) {
    INCOME("INCOME", "Income"),
    EXPENSE("EXPENSE", "Expense"),
    SAVINGS("SAVINGS", "Savings"),
    GOAL("GOAL", "Financial Goal");

    companion object {
        fun fromCode(code: String?): FinanceType =
            entries.firstOrNull { it.code == code } ?: EXPENSE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerName: String = "Salman",
    val preferredLanguage: String = "EN",
    val pashtoDialect: String = "YOUSAFZAI",
    val speechSpeed: Double = 1.0,
    val voiceName: String = "Default",
    val responseLength: String = "BALANCED",
    val personalityStyle: String = "PROFESSIONAL",
    val pinEnabled: Boolean = false,
    val pinHash: String? = null,
    val biometricEnabled: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val voiceIdEnrolled: Boolean = false,
    val voiceSignatureHint: String? = null,
    val avatarStyle: String = "NEON_ORB",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val mode: String = "CHAT",
    val language: String = "EN",
    val starred: Boolean = false,
    val summary: String? = null,
    val lastMessagePreview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val language: String = "EN",
    val mode: String = "CHAT",
    val sourcesJson: String? = null,
    val confidenceNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "NOTE",
    val title: String = "",
    val content: String = "",
    val importance: String = "MEDIUM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String? = null,
    val category: String = "TASK",
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val dueLabel: String? = null,
    val alarmHour: Int? = null,
    val alarmMinute: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudySessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Mathematics",
    val topic: String = "",
    val language: String = "EN",
    val explanation: String = "",
    val quizJson: String? = null,
    val scorePercent: Int = 0,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinanceEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val entryType: String = "EXPENSE",
    val amount: Double = 0.0,
    val currency: String = "PKR",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentRunRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val goal: String = "",
    val status: String = "PLANNED",
    val stepsJson: String = "[]",
    val resultSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val actionType: String = "",
    val detail: String = "",
    val authorized: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
