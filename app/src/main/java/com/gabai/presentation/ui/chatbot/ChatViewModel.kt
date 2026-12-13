package com.gabai.presentation.ui.chatbot

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.gabai.domain.model.CallRequest
import com.gabai.domain.model.ChatHandoff
import com.gabai.domain.model.ChatMessage
import com.gabai.domain.model.CrisisAssessment
import com.gabai.domain.model.CrisisLevel
import com.gabai.domain.repository.CallRequestException
import com.gabai.domain.repository.ChatRepository
import com.gabai.domain.repository.EscalationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val escalationRepository: EscalationRepository
) : ViewModel() {

    private val _messages = mutableStateListOf(WELCOME_MESSAGE)
    val messages: List<ChatMessage> get() = _messages

    private val _crisisLevel = MutableStateFlow(CrisisLevel.NONE)
    val crisisLevel: StateFlow<CrisisLevel> = _crisisLevel.asStateFlow()

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    // Sends still waiting on a reply -- the repository queues them one at a
    // time, so the first one finishing mustn't hide the indicator for the next.
    private var awaitingReplies = 0

    // Null until the first message reaches the backend (unset for a purely
    // local LOCAL_KEYWORD/FALLBACK response, which never got a real session).
    private val _sessionId = MutableStateFlow<String?>(null)
    val sessionId: StateFlow<String?> = _sessionId.asStateFlow()

    // Set only when a message auto-escalates (SEVERE); tracks the most recent
    // such escalation so "Speak to a Professional" can jump straight to its
    // real status instead of creating a duplicate one.
    private val _escalationId = MutableStateFlow<String?>(null)
    val escalationId: StateFlow<String?> = _escalationId.asStateFlow()

    private val _isTranscribing = MutableStateFlow(false)
    val isTranscribing: StateFlow<Boolean> = _isTranscribing.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    // One-shot events rather than a StateFlow -- a StateFlow would replay the
    // last clip and re-trigger playback on every collector restart (e.g. a
    // config change), which a SharedFlow with no replay avoids.
    private val _speechEvents = MutableSharedFlow<SpeechClip>(extraBufferCapacity = 1)
    val speechEvents: SharedFlow<SpeechClip> = _speechEvents.asSharedFlow()

    // The reply whose Listen button is fetching its audio link, if any.
    private val _speechLoadingId = MutableStateFlow<String?>(null)
    val speechLoadingId: StateFlow<String?> = _speechLoadingId.asStateFlow()

    private val _isLoadingSession = MutableStateFlow(false)
    val isLoadingSession: StateFlow<Boolean> = _isLoadingSession.asStateFlow()

    private val _sessionError = MutableStateFlow<String?>(null)
    val sessionError: StateFlow<String?> = _sessionError.asStateFlow()

    // Bumped whenever the conversation is swapped out (New chat or resuming
    // one from History), so a reply still in flight for the old one is dropped
    // instead of landing in the new one.
    private var conversation = 0

    // The latest History tap wins if several are still loading.
    private var resumeRequest = 0

    // Who is answering in this chat, from the handoff poll: null when it isn't
    // in an escalation.
    private val _handoff = MutableStateFlow<ChatHandoff?>(null)
    val handoff: StateFlow<ChatHandoff?> = _handoff.asStateFlow()

    // False until the first poll for this conversation, so a chat that was
    // already taken over when it opened doesn't announce it as a new join.
    private var handoffLoaded = false

    private var noticeCount = 0

    // A call asked for in this chat's escalation and not answered yet.
    private val _callRequest = MutableStateFlow<CallRequest?>(null)
    val callRequest: StateFlow<CallRequest?> = _callRequest.asStateFlow()

    private val _callActionBusy = MutableStateFlow(false)
    val callActionBusy: StateFlow<Boolean> = _callActionBusy.asStateFlow()

    private val _callActionError = MutableStateFlow<String?>(null)
    val callActionError: StateFlow<String?> = _callActionError.asStateFlow()

    // One-shot: a call the person agreed to has started (escalation id), so
    // the screen opens the request screen, which joins it.
    private val _callStarted = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val callStarted: SharedFlow<String> = _callStarted.asSharedFlow()

    fun sendMessage(text: String) {
        if (text.isBlank()) return

        _messages.add(ChatMessage(id = System.currentTimeMillis().toString(), text = text, isUser = true))

        // A SEVERE keyword match is answered (and raises the banner + hotlines)
        // right away instead of after the backend call, which can take 30-60s to
        // wake on Render's free tier. The message is still sent below: the
        // backend is what saves it to History and auto-escalates it to staff.
        val localAssessment = chatRepository.localCrisisAssessment(text)
        localAssessment?.let {
            addReply(it)
            raiseCrisisLevel(it.crisisLevel)
        }

        val sentIn = conversation
        viewModelScope.launch {
            if (localAssessment == null) _isTyping.value = ++awaitingReplies > 0
            val assessment = chatRepository.sendMessage(text)
            if (sentIn != conversation) return@launch
            if (localAssessment == null) _isTyping.value = --awaitingReplies > 0

            // The backend runs the same keyword check and returns this same
            // reply, so only add one that says something the local reply didn't.
            // A staff member who has the chat answers through the handoff poll.
            if (!assessment.handledByStaff && assessment.replyText != localAssessment?.replyText) addReply(assessment)

            assessment.sessionId?.let { _sessionId.value = it }
            assessment.escalationId?.let { _escalationId.value = it }
            raiseCrisisLevel(assessment.crisisLevel)
        }
    }

    private fun addReply(assessment: CrisisAssessment) {
        _messages.add(
            ChatMessage(
                id = (System.currentTimeMillis() + 1).toString(),
                text = assessment.replyText,
                isUser = false,
                crisisLevel = assessment.crisisLevel,
                emotion = assessment.emotion
            )
        )
    }

    // One handoff poll, called on a loop by ChatbotScreen while it's on screen:
    // adds staff messages not shown yet, plus a line when a staff member
    // joins or leaves, so the person always knows whether they're reading
    // GabAI or a person. Failures are skipped; the next poll tries again.
    suspend fun refreshHandoff() {
        val sessionId = _sessionId.value ?: return
        val polledIn = conversation
        val update = try {
            chatRepository.handoffUpdate(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return
        }
        if (polledIn != conversation || sessionId != _sessionId.value) return

        val previous = _handoff.value
        val next = update.handoff
        val wasStaff = previous?.staffHandling == true
        val isStaff = next?.staffHandling == true
        _handoff.value = next
        _callRequest.value = update.callRequest
        next?.let { if (_escalationId.value == null) _escalationId.value = it.escalationId }
        if (handoffLoaded && previous?.inCall != true && next?.inCall == true) _callStarted.tryEmit(next.escalationId)

        if (handoffLoaded && !wasStaff && isStaff) {
            addNotice("${staffLabel(next?.staffName)} from the GabAI team joined the chat.")
        }
        // Endorsed: the doctor takes over from the staff member.
        if (handoffLoaded && wasStaff && isStaff && next?.isDoctor == true && previous?.isDoctor != true) {
            addNotice(
                "${staffLabel(previous?.staffName)} endorsed you to ${next.staffName ?: "a doctor"}, " +
                    "a doctor working with GabAI. They'll reply here."
            )
        }
        val known = _messages.mapTo(HashSet()) { it.id }
        _messages.addAll(update.staffMessages.filter { it.id !in known })
        if (wasStaff && !isStaff) {
            addNotice(
                if (next?.status == "PENDING")
                    "${staffLabel(previous?.staffName)} stepped away. GabAI will reply until another staff member joins."
                else
                    "${staffLabel(previous?.staffName)} ended the chat. GabAI will reply from here."
            )
        }
        handoffLoaded = true
    }

    fun requestCall(audioOnly: Boolean) {
        val escalationId = _handoff.value?.escalationId ?: return
        callAction { escalationRepository.requestCall(escalationId, audioOnly) }
    }

    fun cancelCallRequest() {
        val id = _callRequest.value?.id ?: return
        callAction { escalationRepository.cancelCallRequest(id) }
    }

    fun acceptCallRequest() {
        val id = _callRequest.value?.id ?: return
        callAction { escalationRepository.acceptCallRequest(id) }
    }

    fun declineCallRequest() {
        val id = _callRequest.value?.id ?: return
        callAction { escalationRepository.declineCallRequest(id) }
    }

    // Runs one call-request action, then re-polls so the panel (or the call)
    // updates right away instead of on the next tick.
    private fun callAction(block: suspend () -> Unit) {
        if (_callActionBusy.value) return
        viewModelScope.launch {
            _callActionBusy.value = true
            _callActionError.value = null
            try {
                block()
            } catch (e: CallRequestException) {
                _callActionError.value = e.message
            } finally {
                _callActionBusy.value = false
            }
            refreshHandoff()
        }
    }

    private fun addNotice(text: String) {
        _messages.add(ChatMessage(id = "notice-${noticeCount++}", text = text, isUser = false, isNotice = true))
    }

    private fun staffLabel(name: String?) = name ?: "A GabAI staff member"

    // Crisis level only escalates for the rest of this session - never silently
    // downgraded by a later, calmer message.
    private fun raiseCrisisLevel(level: CrisisLevel) {
        if (level.ordinal > _crisisLevel.value.ordinal) {
            _crisisLevel.value = level
        }
    }

    // Reads one reply aloud when its Listen button is tapped. Not automatic:
    // replies used to play as soon as they arrived, which surprised people
    // reading in public or with others around.
    fun listen(message: ChatMessage) {
        if (_speechLoadingId.value == message.id) return
        _speechLoadingId.value = message.id
        _voiceError.value = null
        viewModelScope.launch {
            try {
                _speechEvents.emit(SpeechClip(message.id, chatRepository.speechUrl(message.text)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _voiceError.value = "Couldn't play this reply. Please try again."
            } finally {
                if (_speechLoadingId.value == message.id) _speechLoadingId.value = null
            }
        }
    }

    // Picks a past conversation back up from History: its messages are shown
    // and the next message continues the same session.
    fun resumeSession(sessionId: String) {
        if (sessionId == _sessionId.value) return
        val resumeIn = ++resumeRequest
        _isLoadingSession.value = true
        _sessionError.value = null
        viewModelScope.launch {
            try {
                val history = chatRepository.resumeSession(sessionId)
                if (resumeIn != resumeRequest) return@launch
                conversation++
                resetConversation()
                _messages.addAll(history)
                _sessionId.value = sessionId
                // The crisis banner comes back at the most serious level this
                // conversation reached, same as if it had never been left.
                history.maxByOrNull { it.crisisLevel.ordinal }?.let { raiseCrisisLevel(it.crisisLevel) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (resumeIn == resumeRequest) _sessionError.value = "Couldn't open that conversation. Please try again."
            } finally {
                if (resumeIn == resumeRequest) _isLoadingSession.value = false
            }
        }
    }

    fun startNewChat() {
        conversation++
        resumeRequest++
        resetConversation()
        _isLoadingSession.value = false
        _sessionError.value = null
        viewModelScope.launch { chatRepository.startNewSession() }
    }

    private fun resetConversation() {
        _messages.clear()
        _messages.add(WELCOME_MESSAGE)
        _sessionId.value = null
        _escalationId.value = null
        _crisisLevel.value = CrisisLevel.NONE
        _voiceError.value = null
        awaitingReplies = 0
        _isTyping.value = false
        _handoff.value = null
        handoffLoaded = false
        _callRequest.value = null
        _callActionError.value = null
    }

    // Push-to-talk voice input: the caller (ChatbotScreen) owns the actual
    // recording (MediaRecorder needs a Context/lifecycle the ViewModel
    // shouldn't hold); this just transcribes and, on success, sends the
    // result through the exact same path as a typed message.
    fun sendVoiceMessage(audioBytes: ByteArray, mimeType: String) {
        viewModelScope.launch {
            _isTranscribing.value = true
            _voiceError.value = null
            try {
                val text = chatRepository.transcribeAudio(audioBytes, mimeType)
                _isTranscribing.value = false
                if (text.isNotBlank()) sendMessage(text)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isTranscribing.value = false
                _voiceError.value = "Couldn't hear that clearly. Please try again or type your message."
            }
        }
    }
}

data class SpeechClip(val messageId: String, val url: String)

private val WELCOME_MESSAGE = ChatMessage(
    id = "welcome",
    text = "Hello! I'm GabAI, your mental wellness assistant. How are you feeling today?",
    isUser = false
)

class ChatViewModelFactory(
    private val chatRepository: ChatRepository,
    private val escalationRepository: EscalationRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return ChatViewModel(chatRepository, escalationRepository) as T
    }
}
