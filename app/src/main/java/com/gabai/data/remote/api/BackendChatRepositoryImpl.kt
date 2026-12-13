package com.gabai.data.remote.api

import android.util.Base64
import android.util.Log
import com.gabai.BuildConfig
import com.gabai.domain.model.AssessmentSource
import com.gabai.domain.model.ChatHandoff
import com.gabai.domain.model.ChatHandoffUpdate
import com.gabai.domain.model.ChatMessage
import com.gabai.domain.model.CrisisAssessment
import com.gabai.domain.model.CrisisLevel
import com.gabai.domain.model.Emotion
import com.gabai.domain.repository.ChatRepository
import com.gabai.data.remote.models.ChatMessageRequest
import com.gabai.data.remote.models.SynthesizeSpeechRequest
import com.gabai.data.remote.models.TranscribeVoiceRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "BackendChatRepository"

/**
 * Replaces GeminiChatRepositoryImpl: the Claude call and its structured
 * crisis-classification now live server-side (see gabai-backend), so the API
 * key never ships in the APK. [LocalCrisisKeywordDetector] is the fail-safe for
 * when this backend is unreachable -- it never stops a flagged message from
 * being sent, since the backend is what saves it and auto-escalates to staff.
 */
class BackendChatRepositoryImpl(private val apiService: ApiService) : ChatRepository {

    private var sessionId: String? = null

    // One backend call at a time, so a message typed while an earlier one is
    // still in flight (Render's free tier can take 30-60s to wake) reuses that
    // call's session instead of opening a second one.
    private val sendLock = Mutex()

    override fun localCrisisAssessment(userInput: String): CrisisAssessment? {
        if (!LocalCrisisKeywordDetector.detect(userInput)) return null
        return CrisisAssessment(
            ReplyLanguage.inLanguageOf(userInput, ReplyLanguage.severeFallbackReply),
            CrisisLevel.SEVERE,
            AssessmentSource.LOCAL_KEYWORD
        )
    }

    override suspend fun sendMessage(userInput: String): CrisisAssessment = sendLock.withLock {
        try {
            val response = apiService.sendChatMessage(ChatMessageRequest(sessionId, userInput))
            sessionId = response.sessionId
            val level = runCatching { CrisisLevel.valueOf(response.crisisLevel) }.getOrDefault(CrisisLevel.NONE)
            CrisisAssessment(
                replyText = response.reply,
                crisisLevel = level,
                source = AssessmentSource.REMOTE_MODEL,
                sessionId = response.sessionId,
                escalationId = response.escalationId,
                emotion = Emotion.fromWire(response.emotion),
                handledByStaff = response.handledByStaff
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backend chat call failed, falling back to canned response", e)
            // Offline, a flagged message still gets its SEVERE reply and hotlines.
            localCrisisAssessment(userInput) ?: CrisisAssessment(
                ReplyLanguage.inLanguageOf(userInput, ReplyLanguage.networkFallbackReply),
                CrisisLevel.NONE,
                AssessmentSource.FALLBACK
            )
        }
    }

    // Under the same lock as sendMessage, so a reply still in flight for the
    // old session can't overwrite the one being switched to.
    override suspend fun resumeSession(sessionId: String): List<ChatMessage> = sendLock.withLock {
        val detail = apiService.getChatSessionDetail(sessionId)
        this.sessionId = detail.id
        detail.messages.map { message ->
            ChatMessage(
                id = message.id,
                text = message.text,
                isUser = message.sender == "USER",
                crisisLevel = runCatching { CrisisLevel.valueOf(message.crisisLevel) }.getOrDefault(CrisisLevel.NONE),
                isStaff = message.sender == "STAFF",
                staffName = message.senderStaff?.displayName,
                isDoctor = message.senderStaff?.role == "DOCTOR"
            )
        }
    }

    override suspend fun handoffUpdate(sessionId: String): ChatHandoffUpdate {
        val update = apiService.getChatHandoff(sessionId)
        return ChatHandoffUpdate(
            handoff = update.handoff?.let {
                ChatHandoff(it.escalationId, it.status, it.staffHandling, it.staffName, it.staffRole == "DOCTOR")
            },
            callRequest = update.callRequest?.toDomain(),
            staffMessages = update.staffMessages.map {
                ChatMessage(
                    id = it.id,
                    text = it.text,
                    isUser = false,
                    isStaff = true,
                    staffName = it.staffName,
                    isDoctor = it.staffRole == "DOCTOR"
                )
            }
        )
    }

    override suspend fun startNewSession() = sendLock.withLock {
        sessionId = null
    }

    override suspend fun recentEmotions(): List<Emotion> =
        apiService.getEmotionSummary().ranked.mapNotNull(Emotion::fromWire)

    override suspend fun transcribeAudio(audioBytes: ByteArray, mimeType: String): String {
        val audioBase64 = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
        return apiService.transcribeVoice(TranscribeVoiceRequest(audioBase64, mimeType)).text
    }

    override suspend fun speechUrl(text: String): String {
        val path = apiService.createSpeechLink(SynthesizeSpeechRequest(text)).url
        return BuildConfig.API_BASE_URL.trimEnd('/') + path
    }
}
