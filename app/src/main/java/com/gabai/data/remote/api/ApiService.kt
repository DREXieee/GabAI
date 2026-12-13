package com.gabai.data.remote.api

import com.gabai.data.remote.models.AuthResponse
import com.gabai.data.remote.models.BookSlotRequest
import com.gabai.data.remote.models.CancelConsultationRequest
import com.gabai.data.remote.models.ChatMessageRequest
import com.gabai.data.remote.models.ChatMessageResponse
import com.gabai.data.remote.models.EmotionSummaryDto
import com.gabai.data.remote.models.ChangePasswordRequest
import com.gabai.data.remote.models.GuestSignInRequest
import com.gabai.data.remote.models.PatientInfoRequest
import com.gabai.data.remote.models.PatientInfoResponse
import com.gabai.data.remote.models.UpgradeGuestRequest
import com.gabai.data.remote.models.ChatSessionDetailDto
import com.gabai.data.remote.models.ChatHandoffUpdateDto
import com.gabai.data.remote.models.ClinicsResponse
import com.gabai.data.remote.models.ConsultationDto
import com.gabai.data.remote.models.ConsultationStatusDto
import com.gabai.data.remote.models.ConsultationsResponse
import com.gabai.data.remote.models.CreateEscalationRequest
import com.gabai.data.remote.models.CallRequestDto
import com.gabai.data.remote.models.CreateCallRequestBody
import com.gabai.data.remote.models.EscalationStatusDto
import com.gabai.data.remote.models.ForgotPasswordRequest
import com.gabai.data.remote.models.ForgotPasswordResponse
import com.gabai.data.remote.models.GoogleSignInRequest
import com.gabai.data.remote.models.HistoryResponseDto
import com.gabai.data.remote.models.LoginRequest
import com.gabai.data.remote.models.OpenSlotsResponse
import com.gabai.data.remote.models.PreEvaluationResponse
import com.gabai.data.remote.models.RefreshRequest
import com.gabai.data.remote.models.SubmitPreEvaluationRequest
import com.gabai.data.remote.models.SubmitPreEvaluationResponse
import com.gabai.data.remote.models.SpeechLinkResponse
import com.gabai.data.remote.models.SynthesizeSpeechRequest
import com.gabai.data.remote.models.TranscribeVoiceRequest
import com.gabai.data.remote.models.TranscribeVoiceResponse
import com.gabai.data.remote.models.UpdateLocationRequest
import com.gabai.data.remote.models.UpdateLocationResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("api/auth/guest")
    suspend fun guestSignIn(@Body request: GuestSignInRequest): AuthResponse

    @POST("api/auth/upgrade")
    suspend fun upgradeGuest(@Body request: UpgradeGuestRequest): AuthResponse

    @GET("api/auth/patient-info")
    suspend fun getPatientInfo(): PatientInfoResponse

    @PUT("api/auth/patient-info")
    suspend fun savePatientInfo(@Body request: PatientInfoRequest): PatientInfoResponse

    // 204 on success; the caller's own session stays signed in.
    @POST("api/auth/change-password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): retrofit2.Response<Unit>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("api/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): AuthResponse

    @POST("api/auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): ForgotPasswordResponse

    @POST("api/auth/google")
    suspend fun googleSignIn(@Body request: GoogleSignInRequest): AuthResponse

    @PATCH("api/auth/location")
    suspend fun updateLocation(@Body request: UpdateLocationRequest): UpdateLocationResponse

    @GET("api/pre-evaluation")
    suspend fun getPreEvaluation(): PreEvaluationResponse

    @POST("api/pre-evaluation")
    suspend fun submitPreEvaluation(@Body request: SubmitPreEvaluationRequest): SubmitPreEvaluationResponse

    @POST("api/chat/message")
    suspend fun sendChatMessage(@Body request: ChatMessageRequest): ChatMessageResponse

    @GET("api/chat/sessions/{id}")
    suspend fun getChatSessionDetail(@Path("id") id: String): ChatSessionDetailDto

    @GET("api/chat/sessions/{id}/handoff")
    suspend fun getChatHandoff(@Path("id") id: String): ChatHandoffUpdateDto

    @GET("api/chat/emotions")
    suspend fun getEmotionSummary(): EmotionSummaryDto

    @POST("api/voice/transcribe")
    suspend fun transcribeVoice(@Body request: TranscribeVoiceRequest): TranscribeVoiceResponse

    @POST("api/voice/speak/link")
    suspend fun createSpeechLink(@Body request: SynthesizeSpeechRequest): SpeechLinkResponse

    @POST("api/escalations")
    suspend fun createEscalation(@Body request: CreateEscalationRequest): EscalationStatusDto

    @GET("api/escalations/{id}/status")
    suspend fun getEscalationStatus(@Path("id") id: String): EscalationStatusDto

    @POST("api/escalations/{id}/call-requests")
    suspend fun requestCall(@Path("id") escalationId: String, @Body body: CreateCallRequestBody): CallRequestDto

    @POST("api/call-requests/{id}/accept")
    suspend fun acceptCallRequest(@Path("id") id: String)

    @POST("api/call-requests/{id}/decline")
    suspend fun declineCallRequest(@Path("id") id: String)

    @POST("api/call-requests/{id}/cancel")
    suspend fun cancelCallRequest(@Path("id") id: String)

    @GET("api/consultations/slots")
    suspend fun listOpenSlots(@Query("doctorId") doctorId: String? = null): OpenSlotsResponse

    @POST("api/consultations")
    suspend fun bookSlot(@Body request: BookSlotRequest): ConsultationDto

    @GET("api/consultations/mine")
    suspend fun listMyConsultations(): ConsultationsResponse

    @GET("api/consultations/{id}/status")
    suspend fun getConsultationStatus(@Path("id") id: String): ConsultationStatusDto

    @PATCH("api/consultations/{id}/cancel")
    suspend fun cancelConsultation(
        @Path("id") id: String,
        @Body request: CancelConsultationRequest = CancelConsultationRequest()
    ): ConsultationDto

    @GET("api/history")
    suspend fun getHistory(@Query("cursor") cursor: String? = null, @Query("limit") limit: Int? = null): HistoryResponseDto

    @GET("api/clinics")
    suspend fun getClinics(): ClinicsResponse
}
