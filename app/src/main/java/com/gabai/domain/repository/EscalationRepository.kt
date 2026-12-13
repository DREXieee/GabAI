package com.gabai.domain.repository

import com.gabai.domain.model.CallRequest
import com.gabai.domain.model.Clinic
import com.gabai.domain.model.CrisisLevel
import kotlinx.coroutines.flow.Flow

enum class RemoteEscalationStatus { PENDING, CLAIMED, IN_CALL, TRANSFERRED, RESOLVED, ABANDONED }

data class EscalationStatusUpdate(
    val id: String,
    // The chat a staff member takes over once they claim the request.
    val chatSessionId: String? = null,
    val status: RemoteEscalationStatus,
    val crisisLevel: CrisisLevel,
    val claimedByStaffName: String?,
    val dailyRoomUrl: String? = null,
    val patientMeetingToken: String? = null,
    val transferredDoctorClinic: Clinic? = null,
    val doctorName: String? = null,
    val callRequest: CallRequest? = null
)

interface EscalationRepository {
    /** Patient explicitly asking for a human (no server-side auto-detection involved). */
    suspend fun requestHumanSupport(sessionId: String?, crisisLevel: CrisisLevel): String

    /** Polls the backend until the escalation resolves; emits every status change along the way. */
    fun observeEscalationStatus(escalationId: String): Flow<EscalationStatusUpdate>

    // Calls start only when the patient wants one. Each throws
    // CallRequestException with the server's reason when refused.
    suspend fun requestCall(escalationId: String, audioOnly: Boolean)
    suspend fun acceptCallRequest(requestId: String)
    suspend fun declineCallRequest(requestId: String)
    suspend fun cancelCallRequest(requestId: String)
}

class CallRequestException(message: String) : Exception(message)
