package com.gabai.data.remote.models

data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String,
    val province: String?,
    val city: String?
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
    val needsPreEvaluation: Boolean? = null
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
