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
    // A doctor the survivor was endorsed to, rather than GabAI staff.
    val isDoctor: Boolean = false,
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
    val staffName: String?,
    // Endorsed: a doctor has taken the chat over from the staff member.
    val isDoctor: Boolean = false
) {
    val inCall: Boolean get() = status == "IN_CALL"
}

// A call asked for and not answered yet: by the patient (staff can't decline
// it) or by staff (waiting on the patient to accept).
data class CallRequest(
    val id: String,
    val fromStaff: Boolean,
    val audioOnly: Boolean,
    // The patient's own request has waited long enough to show the hotlines
    // and say someone will call back.
    val fallback: Boolean
)

data class ChatHandoffUpdate(
    val handoff: ChatHandoff?,
    val callRequest: CallRequest? = null,
    val staffMessages: List<ChatMessage>
)
