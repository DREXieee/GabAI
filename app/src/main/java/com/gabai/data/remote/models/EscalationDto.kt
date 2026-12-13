package com.gabai.data.remote.models

data class CreateEscalationRequest(
    // Null when asking from the dashboard before any chat exists; the server
    // then opens a session itself.
    val sessionId: String?,
    val crisisLevel: String
)

data class EscalationStatusDto(
    val id: String,
    // The chat a staff member takes over once they claim the request.
    val chatSessionId: String? = null,
    val status: String,
    val crisisLevel: String,
    val claimedByStaffName: String?,
    val createdAt: String,
    val claimedAt: String?,
    val resolvedAt: String?,
    val dailyRoomUrl: String? = null,
    val patientMeetingToken: String? = null,
    val transferredDoctorClinic: ClinicDto? = null,
    // Set once endorsed to a doctor: who they're with now.
    val doctorName: String? = null,
    val callRequest: CallRequestDto? = null
)

// A call asked for on the escalation and not answered yet. requestedBy USER =
// the patient asked (staff can't decline it); STAFF = staff asked and are
// waiting on the patient.
data class CallRequestDto(
    val id: String,
    val requestedBy: String,
    val mode: String,
    val createdAt: String,
    // Their own request has waited long enough to show the hotlines and say
    // someone will call back.
    val fallback: Boolean = false
)

data class CreateCallRequestBody(val mode: String)
