package com.gabai.domain.repository

import com.gabai.domain.model.ChatHandoffUpdate
import com.gabai.domain.model.ChatMessage
import com.gabai.domain.model.CrisisAssessment
import com.gabai.domain.model.Emotion

interface ChatRepository {
    // Network-free SEVERE keyword check, so the caller can show the crisis reply
    // and hotlines before sendMessage's backend call returns. Null when nothing matched.
    fun localCrisisAssessment(userInput: String): CrisisAssessment?
    suspend fun sendMessage(userInput: String): CrisisAssessment
    // Loads a past session's messages and makes it the one sendMessage continues.
    suspend fun resumeSession(sessionId: String): List<ChatMessage>
    // Whether a staff member has taken the session over, and their messages.
    suspend fun handoffUpdate(sessionId: String): ChatHandoffUpdate
    // The next sendMessage opens a new session.
    suspend fun startNewSession()
    // Emotions tagged in the patient's recent messages, most frequent first.
    suspend fun recentEmotions(): List<Emotion>
    suspend fun transcribeAudio(audioBytes: ByteArray, mimeType: String): String
    // A short-lived link to the text's speech, which a player can start
    // playing while it's still arriving (no auth header needed).
    suspend fun speechUrl(text: String): String
}
