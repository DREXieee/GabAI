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

// role: DOCTOR once the survivor was endorsed to a doctor (older backends omit it).
data class StaffNameDto(val displayName: String, val role: String? = null)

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
    // Whoever is with them: the staff member, or the doctor once endorsed.
    val staffName: String?,
    val staffRole: String? = null
)

data class StaffChatMessageDto(
    val id: String,
    val text: String,
    val createdAt: String,
    val staffName: String?,
    val staffRole: String? = null
)
