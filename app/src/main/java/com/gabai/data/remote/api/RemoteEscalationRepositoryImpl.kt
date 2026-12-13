package com.gabai.data.remote.api

import com.gabai.data.remote.models.CallRequestDto
import com.gabai.data.remote.models.CreateCallRequestBody
import com.gabai.data.remote.models.CreateEscalationRequest
import com.gabai.domain.model.CallRequest
import com.gabai.domain.repository.CallRequestException
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import com.gabai.domain.model.CrisisLevel
import com.gabai.domain.repository.EscalationRepository
import com.gabai.domain.repository.EscalationStatusUpdate
import com.gabai.domain.repository.RemoteEscalationStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val POLL_INTERVAL_MS = 3000L
private val TERMINAL_STATUSES = setOf(RemoteEscalationStatus.RESOLVED, RemoteEscalationStatus.ABANDONED)

class RemoteEscalationRepositoryImpl(private val apiService: ApiService) : EscalationRepository {

    override suspend fun requestCall(escalationId: String, audioOnly: Boolean) = withServerReason {
        apiService.requestCall(escalationId, CreateCallRequestBody(if (audioOnly) "AUDIO" else "VIDEO"))
        Unit
    }

    override suspend fun acceptCallRequest(requestId: String) = withServerReason { apiService.acceptCallRequest(requestId) }

    override suspend fun declineCallRequest(requestId: String) = withServerReason { apiService.declineCallRequest(requestId) }

    override suspend fun cancelCallRequest(requestId: String) = withServerReason { apiService.cancelCallRequest(requestId) }

    // A refused request (e.g. it already expired) carries {"error": "..."},
    // which is worth showing as is; anything else gets a generic message.
    private suspend fun withServerReason(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HttpException) {
            val reason = runCatching {
                JSONObject(e.response()?.errorBody()?.string().orEmpty()).getString("error")
            }.getOrNull()
            throw CallRequestException(reason ?: "Couldn't reach GabAI. Please try again.")
        } catch (e: IOException) {
            throw CallRequestException("Couldn't reach GabAI. Please try again.")
        }
    }

    override suspend fun requestHumanSupport(sessionId: String?, crisisLevel: CrisisLevel): String {
        val response = apiService.createEscalation(CreateEscalationRequest(sessionId, crisisLevel.name))
        return response.id
    }

    override fun observeEscalationStatus(escalationId: String): Flow<EscalationStatusUpdate> = flow {
        while (true) {
            // A dropped request (network change, a server restart mid-deploy)
            // is skipped and retried on the next tick. Ending the poll instead
            // froze the screen on its last status -- e.g. "Staff connected"
            // after the case had been resolved or returned to the queue.
            val response = try {
                apiService.getEscalationStatus(escalationId)
            } catch (e: IOException) {
                delay(POLL_INTERVAL_MS)
                continue
            } catch (e: HttpException) {
                if (e.code() < 500) throw e
                delay(POLL_INTERVAL_MS)
                continue
            }
            val status = runCatching { RemoteEscalationStatus.valueOf(response.status) }
                .getOrDefault(RemoteEscalationStatus.PENDING)
            val crisisLevel = runCatching { CrisisLevel.valueOf(response.crisisLevel) }
                .getOrDefault(CrisisLevel.NONE)

            emit(
                EscalationStatusUpdate(
                    id = response.id,
                    chatSessionId = response.chatSessionId,
                    status = status,
                    crisisLevel = crisisLevel,
                    claimedByStaffName = response.claimedByStaffName,
                    dailyRoomUrl = response.dailyRoomUrl,
                    patientMeetingToken = response.patientMeetingToken,
                    transferredDoctorClinic = response.transferredDoctorClinic?.toDomain(),
                    doctorName = response.doctorName,
                    callRequest = response.callRequest?.toDomain()
                )
            )

            if (status in TERMINAL_STATUSES) break
            delay(POLL_INTERVAL_MS)
        }
    }
}

fun CallRequestDto.toDomain() = CallRequest(
    id = id,
    fromStaff = requestedBy == "STAFF",
    audioOnly = mode == "AUDIO",
    fallback = fallback
)
