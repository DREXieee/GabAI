package com.gabai.data.remote.models

data class GuestSignInRequest(
    val displayName: String
)

// The details a patient gives before their first consultation. birthDate is
// YYYY-MM-DD; sexAtBirth is "MALE" or "FEMALE".
data class PatientInfoRequest(
    val lastName: String,
    val firstName: String,
    val middleName: String?,
    val birthDate: String,
    val sexAtBirth: String,
    val address: String,
    val province: String,
    val city: String,
    val contactNumber: String,
    val emergencyContactName: String,
    val emergencyContactRelationship: String,
    val emergencyContactNumber: String,
    val medicalConditions: String? = null,
    // Only sent when editing the profile; the nickname stays as is otherwise.
    val displayName: String? = null,
    // True when they tick the privacy consent; only needed until they have once.
    val privacyConsent: Boolean? = null
)

// A guest registering to book a consultation: the patient details plus an
// email and password. Their nickname is kept.
data class UpgradeGuestRequest(
    val email: String,
    val password: String,
    val lastName: String,
    val firstName: String,
    val middleName: String?,
    val birthDate: String,
    val sexAtBirth: String,
    val address: String,
    val province: String,
    val city: String,
    val contactNumber: String,
    val emergencyContactName: String,
    val emergencyContactRelationship: String,
    val emergencyContactNumber: String,
    val medicalConditions: String? = null,
    val privacyConsent: Boolean? = null
)

data class PatientInfoDto(
    val displayName: String? = null,
    // False for guests and Google-only accounts: no password to change.
    val hasPassword: Boolean = false,
    // Whether they've agreed to the privacy notice; the form hides it after.
    val hasPrivacyConsent: Boolean = false,
    val email: String? = null,
    val lastName: String? = null,
    val firstName: String? = null,
    val middleName: String? = null,
    val birthDate: String? = null,
    val sexAtBirth: String? = null,
    val address: String? = null,
    val province: String? = null,
    val city: String? = null,
    val contactNumber: String? = null,
    val emergencyContactName: String? = null,
    val emergencyContactRelationship: String? = null,
    val emergencyContactNumber: String? = null,
    val medicalConditions: String? = null,
    val needsPatientInfo: Boolean = true
)

data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

data class PatientInfoResponse(
    val info: PatientInfoDto
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class RefreshRequest(
    val refreshToken: String
)

data class ForgotPasswordRequest(
    val email: String
)

data class GoogleSignInRequest(
    val idToken: String
)

data class UpdateLocationRequest(
    val province: String,
    val city: String
)

data class ForgotPasswordResponse(
    val message: String
)

data class UserDto(
    val id: String,
    val email: String,
    val displayName: String,
    val province: String? = null,
    val city: String? = null,
    // True until a patient answers the pre-evaluation. Null when the backend
    // didn't send it (older backend), which the app treats as "check".
    val needsPreEvaluation: Boolean? = null,
    // A guest has only a nickname (no email or password) and must register
    // before booking a consultation.
    val isGuest: Boolean = false,
    // True while a patient hasn't given the details asked for before their
    // first consultation. Null when the backend didn't send it (older backend).
    val needsPatientInfo: Boolean? = null
)

data class UpdateLocationResponse(
    val user: UserDto
)

data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long?,
    val user: UserDto
)

data class ChatMessageRequest(
    val sessionId: String?,
    val message: String
)

data class ChatMessageResponse(
    val sessionId: String,
    val reply: String,
    val crisisLevel: String,
    // Null when the backend answered without the AI (keyword fail-safe or fallback).
    val emotion: String?,
    val escalationId: String?,
    // True when a staff member has taken the chat over: the AI didn't answer,
    // and `reply` is only a notice for older app versions.
    val handledByStaff: Boolean = false
)

data class EmotionSummaryDto(
    val days: Int,
    val latest: String?,
    // Most frequent first; NONE left out.
    val ranked: List<String>
)

data class TranscribeVoiceRequest(
    val audioBase64: String,
    val mimeType: String
)

data class TranscribeVoiceResponse(
    val text: String
)

data class SynthesizeSpeechRequest(
    val text: String
)

// A path like "/api/voice/stream/<token>", relative to API_BASE_URL.
data class SpeechLinkResponse(
    val url: String
)
