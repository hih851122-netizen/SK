package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface SkAiRoute {
    @Serializable data object Home : SkAiRoute
    @Serializable data class Chat(val conversationId: String? = null) : SkAiRoute
    @Serializable data object Vision : SkAiRoute
    @Serializable data object HistoryMemory : SkAiRoute
    @Serializable data object Settings : SkAiRoute
    @Serializable data object Studio : SkAiRoute
    @Serializable data class WritingCoding(val initialTab: Int = 0) : SkAiRoute
    @Serializable data object Study : SkAiRoute
    @Serializable data object Tasks : SkAiRoute
    @Serializable data object Research : SkAiRoute
    @Serializable data object Agent : SkAiRoute
    @Serializable data class ToolsHub(val initialTab: Int = 0) : SkAiRoute
    @Serializable data object Security : SkAiRoute
}
