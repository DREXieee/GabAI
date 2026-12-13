package com.gabai.presentation.ui.chatbot

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.gabai.R
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownAnimations
import com.mikepenz.markdown.model.rememberMarkdownState
import com.gabai.data.remote.api.BackendChatRepositoryImpl
import com.gabai.data.remote.api.RemoteEscalationRepositoryImpl
import com.gabai.presentation.ui.common.CallRequestPanel
import com.gabai.data.remote.api.RetrofitClient
import com.gabai.domain.model.ChatMessage
import com.gabai.domain.model.CrisisLevel
import com.gabai.presentation.navigation.Routes
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.PillShape
import com.gabai.presentation.theme.WindowWidthSize
import com.gabai.presentation.theme.rememberWindowWidthSize
import com.gabai.presentation.theme.screenContentPadding
import com.gabai.presentation.ui.common.CrisisActionBar
import com.gabai.presentation.ui.common.SafetyDisclaimerLine
import com.gabai.presentation.ui.common.SafetyResourcesCard
import com.gabai.presentation.ui.wellness.WellnessSuggestionCard
import com.gabai.presentation.util.rememberReducedMotion
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import java.io.File
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.activity.compose.BackHandler
import androidx.lifecycle.SavedStateHandle
import com.gabai.presentation.navigation.RESUME_SESSION_KEY

// Auto-stop tuning for the mic button's silence detection -- a panic-attack
// user shouldn't have to remember to tap stop. getMaxAmplitude()'s scale
// varies by device/mic gain, so this threshold may need real-device tuning;
// SPEECH_GRACE skips the initial pre-speech beat so it isn't mistaken for
// "already done talking."
private const val SILENCE_AMPLITUDE_THRESHOLD = 2000
private const val SILENCE_DURATION_MS = 1500L
private const val SPEECH_GRACE_MS = 800L
private const val MAX_RECORDING_MS = 60_000L
private const val AMPLITUDE_POLL_INTERVAL_MS = 150L

// How often the chat checks whether a staff member has taken it over (and for
// their messages): often while it's in an escalation, rarely otherwise, since
// a request made from another screen can still land here.
private const val HANDOFF_ACTIVE_POLL_MS = 4_000L
private const val HANDOFF_IDLE_POLL_MS = 15_000L

private enum class SpeechPlaybackState { IDLE, PREPARING, PLAYING, PAUSED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    navController: NavController? = null,
    // This screen's back-stack state, where History leaves a session to resume
    // (see openChatSession in NavGraph.kt).
    savedStateHandle: SavedStateHandle? = null,
    viewModel: ChatViewModel = run {
        val context = LocalContext.current
        viewModel(
            factory = ChatViewModelFactory(
                BackendChatRepositoryImpl(RetrofitClient.getApiService(context)),
                RemoteEscalationRepositoryImpl(RetrofitClient.getApiService(context))
            )
        )
    }
) {
    var messageText by remember { mutableStateOf("") }
    val messages = viewModel.messages
    val crisisLevel by viewModel.crisisLevel.collectAsState()
    val isTyping by viewModel.isTyping.collectAsState()
    val escalationId by viewModel.escalationId.collectAsState()
    val sessionId by viewModel.sessionId.collectAsState()
    val isTranscribing by viewModel.isTranscribing.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val speechLoadingId by viewModel.speechLoadingId.collectAsState()
    val isLoadingSession by viewModel.isLoadingSession.collectAsState()
    val sessionError by viewModel.sessionError.collectAsState()
    val handoff by viewModel.handoff.collectAsState()
    val callRequest by viewModel.callRequest.collectAsState()
    val callActionBusy by viewModel.callActionBusy.collectAsState()
    val callActionError by viewModel.callActionError.collectAsState()
    val listState = rememberLazyListState()

    // A call the person agreed to has started: the request screen joins it.
    LaunchedEffect(Unit) {
        viewModel.callStarted.collect { escalationId ->
            navController?.navigate(Routes.escalationRoute(crisisLevel, escalationId, sessionId))
        }
    }

    // Only while this screen is showing: leaving it ends the loop.
    LaunchedEffect(sessionId) {
        if (sessionId == null) return@LaunchedEffect
        while (true) {
            viewModel.refreshHandoff()
            delay(if (viewModel.handoff.value != null) HANDOFF_ACTIVE_POLL_MS else HANDOFF_IDLE_POLL_MS)
        }
    }
    var showHotlines by rememberSaveable { mutableStateOf(false) }
    // A new chat goes back to the AI, so leaving one a staff member is in is
    // confirmed first rather than happening on a stray tap.
    var confirmLeaveStaffChat by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    var isRecording by remember { mutableStateOf(false) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioFile by remember { mutableStateOf<File?>(null) }

    fun startRecording() {
        val file = File.createTempFile("gabai-voice", ".m4a", context.cacheDir)
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            audioFile = file
            isRecording = true
        } catch (e: Exception) {
            recorder.release()
        }
    }

    fun stopRecordingAndSend() {
        val recorder = mediaRecorder ?: return
        val file = audioFile
        try {
            recorder.stop()
        } catch (e: Exception) {
            // A stop() this soon after start() (e.g. an accidental tap) throws --
            // there's no usable audio either way, so just drop it.
        }
        recorder.release()
        mediaRecorder = null
        isRecording = false
        if (file != null && file.length() > 0) {
            viewModel.sendVoiceMessage(file.readBytes(), "audio/m4a")
            file.delete()
        }
    }

    // Auto-stop once the user has gone quiet for a bit, so they don't have
    // to remember to tap stop themselves. Tap-to-stop (above) still works as
    // an override to cut a recording short.
    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        val startedAt = System.currentTimeMillis()
        var silenceStartedAt: Long? = null
        while (isRecording) {
            delay(AMPLITUDE_POLL_INTERVAL_MS)
            val elapsed = System.currentTimeMillis() - startedAt
            if (elapsed >= MAX_RECORDING_MS) {
                stopRecordingAndSend()
                break
            }
            if (elapsed < SPEECH_GRACE_MS) continue

            val amplitude = try {
                mediaRecorder?.maxAmplitude ?: break
            } catch (e: IllegalStateException) {
                break
            }
            if (amplitude < SILENCE_AMPLITUDE_THRESHOLD) {
                val silenceStart = silenceStartedAt ?: System.currentTimeMillis().also { silenceStartedAt = it }
                if (System.currentTimeMillis() - silenceStart >= SILENCE_DURATION_MS) {
                    stopRecordingAndSend()
                    break
                }
            } else {
                silenceStartedAt = null
            }
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startRecording() }

    var speechPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var speechPlaybackState by remember { mutableStateOf(SpeechPlaybackState.IDLE) }

    fun stopSpeech() {
        speechPlayer?.release()
        speechPlayer = null
        playingMessageId = null
        speechPlaybackState = SpeechPlaybackState.IDLE
    }

    // A reply's Listen button: starts that reply, or pauses/resumes it if it
    // is the one already playing.
    fun onListen(message: ChatMessage) {
        val player = speechPlayer
        if (player != null && playingMessageId == message.id) {
            if (speechPlaybackState == SpeechPlaybackState.PREPARING) return
            if (player.isPlaying) {
                player.pause()
                speechPlaybackState = SpeechPlaybackState.PAUSED
            } else {
                player.start()
                speechPlaybackState = SpeechPlaybackState.PLAYING
            }
        } else {
            viewModel.listen(message)
        }
    }

    // Plays a reply's speech from its link -- streamed, so it starts as soon
    // as the first audio arrives rather than after the whole clip. A
    // SharedFlow (not StateFlow) so a config change doesn't replay the last one.
    LaunchedEffect(Unit) {
        viewModel.speechEvents.collect { clip ->
            // Only one reply plays at a time -- a new one interrupts whatever's still going.
            stopSpeech()
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player.setDataSource(clip.url)
                player.setOnPreparedListener {
                    if (speechPlayer === it) {
                        it.start()
                        speechPlaybackState = SpeechPlaybackState.PLAYING
                    }
                }
                player.setOnCompletionListener {
                    if (speechPlayer === it) stopSpeech() else it.release()
                }
                player.setOnErrorListener { mp, _, _ ->
                    if (speechPlayer === mp) stopSpeech() else mp.release()
                    true
                }
                speechPlayer = player
                playingMessageId = clip.messageId
                speechPlaybackState = SpeechPlaybackState.PREPARING
                player.prepareAsync()
            } catch (e: Exception) {
                // Silent -- read-aloud is a best-effort convenience layer.
                if (speechPlayer === player) stopSpeech() else player.release()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { speechPlayer?.release() }
    }

    // New chat or a resumed one: stop reading a reply that's no longer on screen.
    LaunchedEffect(messages.size) {
        if (playingMessageId != null && messages.none { it.id == playingMessageId }) stopSpeech()
    }

    // History hands over a session to pick back up.
    LaunchedEffect(savedStateHandle) {
        savedStateHandle?.getStateFlow<String?>(RESUME_SESSION_KEY, null)?.collect { id ->
            if (id != null) {
                viewModel.resumeSession(id)
                savedStateHandle[RESUME_SESSION_KEY] = null
            }
        }
    }

    // "Suggested for you" goes under the latest GabAI reply only, so earlier
    // suggestions don't pile up -- and never for SEVERE, where the crisis bar
    // and hotlines are the only next step shown.
    val latestMessage = messages.lastOrNull()
    val suggestedEmotion = latestMessage
        ?.takeIf { !it.isUser && it.crisisLevel != CrisisLevel.SEVERE }
        ?.emotion
        ?.takeIf { it.isSuggestible }

    // Auto-scroll to bottom when new messages arrive (including the suggestion card)
    LaunchedEffect(messages.size, suggestedEmotion) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1 + if (suggestedEmotion != null) 1 else 0)
        }
    }

    // When the chat turns SEVERE, drop the keyboard so the reply and the crisis
    // bar are in view: with it up (and a large font) the reply gets one line.
    // Sending already cleared the input, so nothing typed is lost.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(crisisLevel) {
        if (crisisLevel == CrisisLevel.SEVERE) focusManager.clearFocus()
    }

    // Chat is the root screen, so the system back button opens the menu
    // (like tapping the logo) instead of exiting; the dashboard's own back
    // handler is what leaves the app.
    BackHandler {
        navController?.navigate(Routes.DASHBOARD) { launchSingleTop = true }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // Same logo + name as the dashboard's top bar; tapping it
                    // opens that dashboard (the menu). Chat is the root screen,
                    // so there is deliberately no back arrow here.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(Dimens.SpaceXS))
                            .clickable(
                                onClickLabel = "Open menu",
                                role = Role.Button,
                                onClick = {
                                    navController?.navigate(Routes.DASHBOARD) { launchSingleTop = true }
                                }
                            )
                            .padding(vertical = Dimens.SpaceXXS, horizontal = Dimens.SpaceXXS)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.logo_gabai),
                            contentDescription = null,
                            modifier = Modifier.size(Dimens.IconBadgeSize - Dimens.SpaceM)
                        )
                        Spacer(modifier = Modifier.width(Dimens.SpaceXS))
                        Text(
                            text = "GabAI",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                actions = {
                    // Asking for a person is always one tap away, not only after a
                    // message reads as serious; hidden once the chat is in a case.
                    if (handoff == null) {
                        TextButton(
                            onClick = {
                                navController?.navigate(
                                    Routes.escalationRoute(crisisLevel, escalationId, sessionId)
                                )
                            }
                        ) {
                            Icon(painterResource(R.drawable.ic_lucide_user), contentDescription = null)
                            Text("Talk to a person", modifier = Modifier.padding(start = Dimens.SpaceXXS))
                        }
                    }
                    if (sessionId != null) {
                        IconButton(
                            onClick = {
                                if (handoff?.staffHandling == true) {
                                    confirmLeaveStaffChat = true
                                } else {
                                    stopSpeech()
                                    messageText = ""
                                    viewModel.startNewChat()
                                }
                            },
                            enabled = !isTyping
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lucide_square_pen),
                                contentDescription = "New chat"
                            )
                        }
                    }
                },
                // Surface, not primary: the logo's own teal disappears on a teal bar.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .screenContentPadding(paddingValues)
                // Without this, the keyboard just overlays the screen instead of
                // resizing it (this app draws edge-to-edge, so the system no
                // longer does that automatically) -- the messages list below,
                // being the only weight(1f) child, would end up hidden behind
                // the keyboard instead of shrinking to stay visible above it.
                .imePadding()
        ) {
            handoff?.let { current ->
                HandoffBanner(
                    handoff = current,
                    // The request screen is what joins the call (it holds the join token).
                    onJoinCall = {
                        navController?.navigate(
                            Routes.escalationRoute(crisisLevel, current.escalationId, sessionId)
                        )
                    },
                    modifier = Modifier.padding(top = Dimens.SpaceXS)
                ) {
                    // Before any call: ask for one, or answer a staff member's ask.
                    // Once endorsed, only the doctor's own ask shows.
                    val doctorAsking = current.status == "TRANSFERRED" && callRequest?.fromStaff == true
                    if (current.status == "PENDING" || current.status == "CLAIMED" || doctorAsking) {
                        CallRequestPanel(
                            staffName = current.staffName,
                            callRequest = callRequest,
                            busy = callActionBusy,
                            error = callActionError,
                            onRequest = viewModel::requestCall,
                            onCancel = viewModel::cancelCallRequest,
                            onAccept = viewModel::acceptCallRequest,
                            onDecline = viewModel::declineCallRequest,
                            onShowHotlines = { showHotlines = true }
                        )
                    }
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = Dimens.SpaceM),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)
            ) {
                items(messages, key = { it.id }) { message ->
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(300),
                            placementSpec = tween(300)
                        )
                    ) {
                        if (message.isNotice) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Dimens.SpaceM, vertical = Dimens.SpaceXXS)
                            )
                        } else {
                            ChatBubble(message = message)
                        }
                        if (!message.isUser && !message.isStaff && !message.isNotice) {
                            ListenButton(
                                state = when {
                                    speechLoadingId == message.id -> ListenState.LOADING
                                    playingMessageId != message.id -> ListenState.IDLE
                                    speechPlaybackState == SpeechPlaybackState.PREPARING -> ListenState.LOADING
                                    speechPlaybackState == SpeechPlaybackState.PLAYING -> ListenState.PLAYING
                                    else -> ListenState.PAUSED
                                },
                                onClick = { onListen(message) }
                            )
                        }
                    }
                }
                if (suggestedEmotion != null && latestMessage != null) {
                    item(key = "suggestion-${latestMessage.id}") {
                        WellnessSuggestionCard(
                            emotion = suggestedEmotion,
                            onOpen = { itemId -> navController?.navigate(Routes.wellnessDetailRoute(itemId)) },
                            onBookConsultation = { navController?.navigate(Routes.CONSULTATION_BOOKING) },
                            modifier = Modifier.animateItem(fadeInSpec = tween(300), placementSpec = tween(300))
                        )
                    }
                }
            }

            // Not while a staff member has the chat: GabAI isn't the one replying.
            AnimatedVisibility(
                visible = isTyping && handoff?.staffHandling != true,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150))
            ) {
                TypingIndicator(modifier = Modifier.padding(horizontal = Dimens.SpaceXS))
            }

            // Emergency Warning - only escalates for the rest of this chat session,
            // never silently cleared by a later, calmer message.
            // Once the chat is in an escalation the banner says who's coming, so
            // the MODERATE card would only repeat it; SEVERE keeps its hotlines.
            AnimatedVisibility(
                visible = crisisLevel != CrisisLevel.NONE &&
                    !(crisisLevel == CrisisLevel.MODERATE && handoff != null),
                enter = fadeIn(tween(400, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(400, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(250)) + shrinkVertically(tween(250))
            ) {
                // SEVERE pins only the compact action bar, so the reply above stays
                // readable; the full hotline card opens in a sheet from it.
                if (crisisLevel == CrisisLevel.SEVERE) {
                    CrisisActionBar(
                        onSpeakToProfessional = {
                            navController?.navigate(
                                Routes.escalationRoute(crisisLevel, escalationId, sessionId)
                            )
                        },
                        onShowHotlines = { showHotlines = true },
                        modifier = Modifier.padding(vertical = Dimens.SpaceXS)
                    )
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = Dimens.SpaceXS),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(Dimens.SpaceM),
                            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)
                        ) {
                            Text(
                                text = "⚠️ Emergency Support",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "It sounds like things have been really hard lately. Would you like some support resources?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = {
                                    navController?.navigate(
                                        Routes.escalationRoute(crisisLevel, escalationId, sessionId)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text("Speak to a Professional")
                            }
                        }
                    }
                }
            }

            if (confirmLeaveStaffChat) {
                val staffName = handoff?.staffName ?: "a staff member"
                AlertDialog(
                    onDismissRequest = { confirmLeaveStaffChat = false },
                    title = { Text("Leave your chat with $staffName?") },
                    text = {
                        Text(
                            "$staffName is with you in this chat. A new chat is answered by GabAI's AI " +
                                "instead. Your request stays open: you can come back to $staffName " +
                                "through Talk to a person or History."
                        )
                    },
                    confirmButton = {
                        Button(onClick = { confirmLeaveStaffChat = false }) { Text("Stay") }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                confirmLeaveStaffChat = false
                                stopSpeech()
                                messageText = ""
                                viewModel.startNewChat()
                            }
                        ) { Text("Start new chat") }
                    }
                )
            }

            if (showHotlines) {
                ModalBottomSheet(onDismissRequest = { showHotlines = false }) {
                    SafetyResourcesCard(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Dimens.SpaceM)
                            .padding(bottom = Dimens.SpaceL)
                    )
                }
            }

            if (isLoadingSession) {
                Text(
                    text = "Opening conversation…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Dimens.SpaceXXS)
                )
            }
            sessionError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = Dimens.SpaceXXS)
                )
            }

            if (isTranscribing) {
                Text(
                    text = "Listening…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Dimens.SpaceXXS)
                )
            }
            voiceError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = Dimens.SpaceXXS)
                )
            }

            // Input Field
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.SpaceXS),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = { Text("Type your message...") },
                    modifier = Modifier.weight(1f),
                    enabled = !isRecording && !isTranscribing,
                    maxLines = 4,
                    shape = PillShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )

                IconButton(
                    onClick = {
                        if (messageText.isNotBlank()) {
                            viewModel.sendMessage(messageText)
                            messageText = ""
                        }
                    },
                    enabled = messageText.isNotBlank() && !isRecording && !isTranscribing,
                    modifier = Modifier
                        .size(Dimens.SendButtonSize)
                        .background(
                            color = if (messageText.isNotBlank())
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.surfaceVariant,
                            shape = PillShape
                        )
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lucide_send_horizontal),
                        contentDescription = "Send",
                        tint = if (messageText.isNotBlank())
                            MaterialTheme.colorScheme.onPrimary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Tap-to-toggle rather than press-and-hold -- more reliable across
                // devices than a held gesture, and doesn't require sustained
                // contact with the screen through a panic response.
                IconButton(
                    onClick = {
                        if (isRecording) {
                            stopRecordingAndSend()
                        } else {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                startRecording()
                            } else {
                                recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    enabled = !isTranscribing,
                    modifier = Modifier
                        .size(Dimens.SendButtonSize)
                        .background(
                            color = if (isRecording)
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.surfaceVariant,
                            shape = PillShape
                        )
                ) {
                    Icon(
                        painter = painterResource(if (isRecording) R.drawable.ic_lucide_square else R.drawable.ic_lucide_mic),
                        contentDescription = if (isRecording) "Stop recording" else "Record a voice message",
                        tint = if (isRecording)
                            MaterialTheme.colorScheme.onError
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SafetyDisclaimerLine(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.SpaceXXS)
            )
        }
    }
}

private enum class ListenState { IDLE, LOADING, PLAYING, PAUSED }

// Under each GabAI reply: reads that reply aloud, then pauses/resumes it.
@Composable
private fun ListenButton(state: ListenState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        enabled = state != ListenState.LOADING,
        contentPadding = PaddingValues(horizontal = Dimens.SpaceS, vertical = Dimens.SpaceXXS),
        modifier = modifier
    ) {
        if (state == ListenState.LOADING) {
            CircularProgressIndicator(
                modifier = Modifier.size(Dimens.SpaceM),
                strokeWidth = Dimens.SpaceXXS / 2
            )
        } else {
            Icon(
                painter = painterResource(
                    when (state) {
                        ListenState.PLAYING -> R.drawable.ic_lucide_pause
                        ListenState.PAUSED -> R.drawable.ic_lucide_play
                        else -> R.drawable.ic_lucide_volume_2
                    }
                ),
                contentDescription = null,
                modifier = Modifier.size(Dimens.SpaceM)
            )
        }
        Text(
            text = when (state) {
                ListenState.IDLE -> "Listen"
                ListenState.LOADING -> "Loading…"
                ListenState.PLAYING -> "Pause"
                ListenState.PAUSED -> "Resume"
            },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = Dimens.SpaceXXS)
        )
    }
}

@Composable
fun ChatBubble(message: ChatMessage, modifier: Modifier = Modifier) {
    val windowWidthSize = rememberWindowWidthSize()
    val maxBubbleWidth = if (windowWidthSize == WindowWidthSize.COMPACT)
        Dimens.ChatBubbleMaxWidthCompact
    else
        Dimens.ChatBubbleMaxWidthWide

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        // A staff member's messages are named, so it's always clear a person
        // (not GabAI) wrote them.
        if (message.isStaff) {
            Text(
                text = if (message.isDoctor) "${message.staffName ?: "Doctor"} · Doctor"
                else "${message.staffName ?: "GabAI staff"} · GabAI staff",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = Dimens.SpaceXXS, vertical = Dimens.SpaceXXS)
            )
        }
        Box(
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .background(
                    color = when {
                        message.isUser -> MaterialTheme.colorScheme.primary
                        message.isStaff -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(
                        topStart = if (message.isUser) Dimens.SpaceM else Dimens.SpaceXXS,
                        topEnd = if (message.isUser) Dimens.SpaceXXS else Dimens.SpaceM,
                        bottomStart = Dimens.SpaceM,
                        bottomEnd = Dimens.SpaceM
                    )
                )
                .padding(Dimens.SpaceS)
        ) {
            if (message.isUser) {
                Text(
                    text = message.text,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (message.isStaff) {
                // Plain text: staff type it themselves, it isn't markdown.
                Text(
                    text = message.text,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                ReplyMarkdown(message.text)
            }
        }
    }
}

// GabAI's replies can carry markdown (**bold**, "-" lists). The backend prompt
// now asks for plain text, but replies already saved in History don't follow it.
@Composable
private fun ReplyMarkdown(text: String, modifier: Modifier = Modifier) {
    val body = MaterialTheme.typography.bodyMedium
    Markdown(
        // Parsed synchronously: these are short, and the default background
        // parse would draw an empty bubble for a frame and then jump in size.
        markdownState = rememberMarkdownState(text, immediate = true),
        colors = markdownColor(text = MaterialTheme.colorScheme.onSurface),
        typography = markdownTypography(
            h1 = MaterialTheme.typography.titleMedium,
            h2 = MaterialTheme.typography.titleMedium,
            h3 = MaterialTheme.typography.titleMedium,
            h4 = MaterialTheme.typography.titleSmall,
            h5 = MaterialTheme.typography.titleSmall,
            h6 = MaterialTheme.typography.titleSmall,
            text = body,
            paragraph = body,
            ordered = body,
            bullet = body,
            list = body
        ),
        modifier = modifier,
        // A bubble's text never changes once shown, so skip the size animation.
        animations = markdownAnimations(animateTextSize = { this })
    )
}

@Composable
private fun TypingIndicator(modifier: Modifier = Modifier) {
    // Static dots when system animations are off.
    val transition = if (rememberReducedMotion()) null else rememberInfiniteTransition(label = "typingIndicator")
    Row(
        modifier = modifier.padding(vertical = Dimens.SpaceXXS),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXXS)
    ) {
        repeat(3) { index ->
            val alpha = if (transition == null) 0.6f else {
                val animated by transition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, delayMillis = index * 150),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "typingDot$index"
                )
                animated
            }
            Box(
                modifier = Modifier
                    .size(Dimens.TypingDotSize)
                    .background(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                        shape = CircleShape
                    )
            )
        }
    }
}
