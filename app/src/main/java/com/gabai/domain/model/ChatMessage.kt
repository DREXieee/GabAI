package com.gabai.domain.model

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val crisisLevel: CrisisLevel = CrisisLevel.NONE,
    // GabAI replies only: the emotion read in the message it answered, which
    // picks the "Suggested for you" exercise shown under it.
    val emotion: Emotion? = null,
    // A staff member who took the chat over wrote this (staffName says who;
    // null if that account was removed).
    val isStaff: Boolean = false,
    val staffName: String? = null,
    // A line in the conversation saying a staff member joined or left it --
    // shown in the app only, never sent or saved.
    val isNotice: Boolean = false
)

// Who is answering in a chat that's in an escalation.
data class ChatHandoff(
    val escalationId: String,
    val status: String,
    // A staff member is replying, not the AI.
    val staffHandling: Boolean,
    val staffName: String?
) {
    val inCall: Boolean get() = status == "IN_CALL"
}

data class ChatHandoffUpdate(
    val handoff: ChatHandoff?,
    val staffMessages: List<ChatMessage>
)
