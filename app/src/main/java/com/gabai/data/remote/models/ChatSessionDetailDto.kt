package com.gabai.data.remote.models

data class ChatMessageDto(
    val id: String,
    val sessionId: String,
    val sender: String,
    // STAFF messages only: who wrote it (null if that account was removed).
    val senderStaff: StaffNameDto? = null,
    val text: String,
    val crisisLevel: String,
    val source: String?,
    val createdAt: String
)

data class StaffNameDto(val displayName: String)

data class ChatSessionDetailDto(
    val id: String,
    val patientId: String,
    val startedAt: String,
    val endedAt: String?,
    val messages: List<ChatMessageDto>
)

// GET api/chat/sessions/{id}/handoff: whether a staff member has taken the
// chat over (null when it isn't in an escalation), plus their messages.
data class ChatHandoffUpdateDto(
    val handoff: ChatHandoffDto?,
    val callRequest: CallRequestDto? = null,
    val staffMessages: List<StaffChatMessageDto>
)

data class ChatHandoffDto(
    val escalationId: String,
    val status: String,
    // CLAIMED, IN_CALL or TRANSFERRED: a staff member is replying, not the AI.
    val staffHandling: Boolean,
    val staffName: String?
)

data class StaffChatMessageDto(
    val id: String,
    val text: String,
    val createdAt: String,
    val staffName: String?
)
