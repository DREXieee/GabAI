package com.gabai.presentation.navigation

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.gabai.data.local.repository.AuthSessionStore
import com.gabai.domain.model.CrisisLevel
import com.gabai.presentation.ui.auth.ChangePasswordScreen
import com.gabai.presentation.ui.auth.CompleteProfileScreen
import com.gabai.presentation.ui.auth.ForgotPasswordScreen
import com.gabai.presentation.ui.auth.LoginScreen
import com.gabai.presentation.ui.auth.PatientInfoScreen
import com.gabai.presentation.ui.auth.WelcomeScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.gabai.presentation.ui.call.CallScreen
import com.gabai.presentation.ui.chatbot.ChatbotScreen
import com.gabai.presentation.ui.clinics.NearestClinicsScreen
import com.gabai.presentation.ui.consultation.ConsultationBookingScreen
import com.gabai.presentation.ui.consultation.ConsultationDetailScreen
import com.gabai.presentation.ui.consultation.ConsultationListScreen
import com.gabai.presentation.ui.dashboard.DashboardScreen
import com.gabai.presentation.ui.escalation.EscalationScreen
import com.gabai.presentation.ui.history.HistoryScreen
import com.gabai.presentation.ui.preevaluation.PreEvaluationScreen
import com.gabai.presentation.ui.settings.SettingsScreen
import com.gabai.presentation.ui.wellness.WellnessDetailScreen
import com.gabai.presentation.ui.wellness.WellnessScreen

private const val ARG_CRISIS_LEVEL = "crisisLevel"
private const val ARG_ESCALATION_ID = "escalationId"
private const val ARG_SESSION_ID = "sessionId"
private const val ARG_ROOM_URL = "roomUrl"
private const val ARG_TOKEN = "token"
private const val ARG_WELLNESS_ITEM_ID = "itemId"
private const val ARG_CONSULTATION_ID = "consultationId"

// Navigation routes. AUTH is the welcome screen (continue as a guest, log in,
// or Google). The chat is the app's home: signing in and a restored session
// all land on CHATBOT -- by way of PRE_EVALUATION until a
// patient has answered it -- and the logo in its top bar opens DASHBOARD (the
// menu) on top of it.
object Routes {
    const val AUTH = "auth"
    const val LOGIN = "login"
    const val COMPLETE_PROFILE = "complete_profile"
    const val PRE_EVALUATION = "pre_evaluation"
    const val FORGOT_PASSWORD = "forgot_password"
    const val DASHBOARD = "dashboard"
    const val CHATBOT = "chatbot"
    const val ESCALATION = "escalation"
    const val CALL = "call"
    const val CONSULTATION = "consultation"
    const val SETTINGS = "settings"
    const val PROFILE = "profile"
    const val CHANGE_PASSWORD = "change_password"
    const val WELLNESS = "wellness"
    const val WELLNESS_DETAIL = "wellness_detail"
    const val CONSULTATION_BOOKING = "consultation_booking"
    const val CONSULTATION_DETAIL = "consultation_detail"
    const val HISTORY = "history"
    const val NEAREST_CLINICS = "nearest_clinics"

    // escalationId/sessionId are server-issued, so they must be optional query
    // params, not path segments -- LOCAL_KEYWORD/FALLBACK responses that never
    // reached the backend have neither (see ChatViewModel).
    const val ESCALATION_ROUTE =
        "$ESCALATION/{$ARG_CRISIS_LEVEL}?$ARG_ESCALATION_ID={$ARG_ESCALATION_ID}&$ARG_SESSION_ID={$ARG_SESSION_ID}"

    const val CALL_ROUTE = "$CALL?$ARG_ROOM_URL={$ARG_ROOM_URL}&$ARG_TOKEN={$ARG_TOKEN}"

    const val WELLNESS_DETAIL_ROUTE = "$WELLNESS_DETAIL/{$ARG_WELLNESS_ITEM_ID}"
    const val CONSULTATION_DETAIL_ROUTE = "$CONSULTATION_DETAIL/{$ARG_CONSULTATION_ID}"

    fun escalationRoute(crisisLevel: CrisisLevel, escalationId: String?, sessionId: String?): String {
        val base = "$ESCALATION/${crisisLevel.name}"
        val query = listOfNotNull(
            escalationId?.let { "$ARG_ESCALATION_ID=${Uri.encode(it)}" },
            sessionId?.let { "$ARG_SESSION_ID=${Uri.encode(it)}" }
        ).joinToString("&")
        return if (query.isEmpty()) base else "$base?$query"
    }

    fun callRoute(roomUrl: String, token: String): String =
        "$CALL?$ARG_ROOM_URL=${Uri.encode(roomUrl)}&$ARG_TOKEN=${Uri.encode(token)}"

    fun wellnessDetailRoute(itemId: String): String = "$WELLNESS_DETAIL/${Uri.encode(itemId)}"

    fun consultationDetailRoute(consultationId: String): String = "$CONSULTATION_DETAIL/${Uri.encode(consultationId)}"
}

// Where History leaves a chat session for ChatbotScreen to pick back up.
const val RESUME_SESSION_KEY = "resumeSessionId"

// Opens a past conversation in the chat, ready to continue. The chat is the
// root screen, so it is normally already underneath: return to it (keeping
// one chat screen, not stacking a second) and hand it the session.
fun NavController.openChatSession(sessionId: String) {
    val chat = runCatching { getBackStackEntry(Routes.CHATBOT) }.getOrNull()
    if (chat != null) {
        chat.savedStateHandle[RESUME_SESSION_KEY] = sessionId
        popBackStack(Routes.CHATBOT, inclusive = false)
    } else {
        navigate(Routes.CHATBOT)
        currentBackStackEntry?.savedStateHandle?.set(RESUME_SESSION_KEY, sessionId)
    }
}

private val MotionEasing = FastOutSlowInEasing

@Composable
fun GabAINavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    onStartDestinationResolved: () -> Unit = {}
) {
    val context = LocalContext.current
    val authStore = remember { AuthSessionStore(context) }
    val coroutineScope = rememberCoroutineScope()

    // Where a signed-in user goes once their profile is complete: the
    // pre-evaluation until they've answered it, then the chat. Unknown (null)
    // also goes to PRE_EVALUATION, which asks the backend and moves on if done.
    suspend fun homeDestination(): String =
        if (authStore.session.first()?.needsPreEvaluation == false) Routes.CHATBOT else Routes.PRE_EVALUATION

    fun goAfterSignIn(needsLocation: Boolean) {
        coroutineScope.launch {
            val destination = if (needsLocation) Routes.COMPLETE_PROFILE else homeDestination()
            navController.navigate(destination) {
                popUpTo(navController.graph.startDestinationId) { inclusive = true }
            }
        }
    }

    // NavHost needs a startDestination up front, so resolve it from the stored
    // session before composing the graph at all -- without this, every cold
    // start unconditionally rendered the auth screen even with a perfectly
    // valid saved session, which looked exactly like an automatic logout.
    var startDestination by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        val hasSession = authStore.session.first() != null
        startDestination = if (hasSession) homeDestination() else Routes.AUTH
        onStartDestinationResolved()
    }

    val resolvedStartDestination = startDestination
    if (resolvedStartDestination == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Reactively bounce back to the auth flow the moment the stored session
    // disappears out from under an already-running app -- a force-invalidated
    // session (e.g. another device resetting the password) or a failed silent
    // refresh both end in RetrofitClient's authenticator calling
    // clearSession(), but nothing was previously watching for that while the
    // user was already past login, so the app just silently started failing
    // API calls on whatever screen it was on. Centralized here rather than
    // duplicated at each call site (including the manual "Log out" button,
    // which now only needs to clear the session, not navigate itself).
    LaunchedEffect(navController) {
        var hasSeenSession = resolvedStartDestination != Routes.AUTH
        authStore.session.collect { session ->
            if (session != null) {
                hasSeenSession = true
            } else if (hasSeenSession) {
                hasSeenSession = false
                navController.navigate(Routes.AUTH) {
                    popUpTo(0)
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = resolvedStartDestination,
        modifier = modifier,
        enterTransition = {
            fadeIn(tween(350, easing = MotionEasing)) +
                slideInHorizontally(tween(350, easing = MotionEasing)) { it / 4 }
        },
        exitTransition = {
            fadeOut(tween(150, easing = MotionEasing)) +
                slideOutHorizontally(tween(350, easing = MotionEasing)) { -it / 8 }
        },
        popEnterTransition = {
            fadeIn(tween(350, easing = MotionEasing)) +
                slideInHorizontally(tween(350, easing = MotionEasing)) { -it / 4 }
        },
        popExitTransition = {
            fadeOut(tween(150, easing = MotionEasing)) +
                slideOutHorizontally(tween(350, easing = MotionEasing)) { it / 8 }
        }
    ) {
        // Welcome screen: nickname + continue as guest, log in, or Google
        composable(Routes.AUTH) {
            WelcomeScreen(
                onSignedIn = { needsLocation -> goAfterSignIn(needsLocation) },
                onNavigateToLogin = { navController.navigate(Routes.LOGIN) }
            )
        }

        // Login screen
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginComplete = { needsLocation -> goAfterSignIn(needsLocation) },
                onNavigateBack = { navController.popBackStack() },
                onNavigateToForgotPassword = { navController.navigate(Routes.FORGOT_PASSWORD) }
            )
        }

        // Post-Google-signup profile completion (province/city)
        composable(Routes.COMPLETE_PROFILE) {
            CompleteProfileScreen(
                onLocationSaved = { goAfterSignIn(needsLocation = false) }
            )
        }

        // PHQ-9 + GAD-7 pre-evaluation, required once before the chat
        composable(Routes.PRE_EVALUATION) {
            PreEvaluationScreen(navController = navController)
        }

        // Forgot password screen
        composable(Routes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Dashboard screen
        composable(Routes.DASHBOARD) {
            DashboardScreen(navController = navController)
        }

        // Chatbot screen
        composable(Routes.CHATBOT) { backStackEntry ->
            ChatbotScreen(navController = navController, savedStateHandle = backStackEntry.savedStateHandle)
        }

        // Escalation screen
        composable(
            route = Routes.ESCALATION_ROUTE,
            arguments = listOf(
                navArgument(ARG_CRISIS_LEVEL) { type = NavType.StringType },
                navArgument(ARG_ESCALATION_ID) { type = NavType.StringType; nullable = true },
                navArgument(ARG_SESSION_ID) { type = NavType.StringType; nullable = true }
            )
        ) { backStackEntry ->
            val crisisLevel = runCatching {
                CrisisLevel.valueOf(backStackEntry.arguments?.getString(ARG_CRISIS_LEVEL) ?: "NONE")
            }.getOrDefault(CrisisLevel.NONE)
            val escalationId = backStackEntry.arguments?.getString(ARG_ESCALATION_ID)
            val sessionId = backStackEntry.arguments?.getString(ARG_SESSION_ID)

            EscalationScreen(
                crisisLevel = crisisLevel,
                escalationId = escalationId,
                sessionId = sessionId,
                navController = navController
            )
        }

        // Call screen (Daily.co WebView)
        composable(
            route = Routes.CALL_ROUTE,
            arguments = listOf(
                navArgument(ARG_ROOM_URL) { type = NavType.StringType },
                navArgument(ARG_TOKEN) { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val roomUrl = backStackEntry.arguments?.getString(ARG_ROOM_URL).orEmpty()
            val token = backStackEntry.arguments?.getString(ARG_TOKEN).orEmpty()

            CallScreen(
                roomUrl = roomUrl,
                token = token,
                navController = navController
            )
        }

        // Consultation screens
        composable(Routes.CONSULTATION) {
            ConsultationGate(authStore = authStore, onNavigateBack = { navController.popBackStack() }) {
                ConsultationListScreen(navController = navController)
            }
        }

        composable(Routes.CONSULTATION_BOOKING) {
            ConsultationGate(authStore = authStore, onNavigateBack = { navController.popBackStack() }) {
                ConsultationBookingScreen(navController = navController)
            }
        }

        composable(
            route = Routes.CONSULTATION_DETAIL_ROUTE,
            arguments = listOf(navArgument(ARG_CONSULTATION_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val consultationId = backStackEntry.arguments?.getString(ARG_CONSULTATION_ID).orEmpty()
            ConsultationDetailScreen(consultationId = consultationId, navController = navController)
        }

        // History screens
        composable(Routes.HISTORY) {
            HistoryScreen(navController = navController)
        }

        // Nearest Clinics screen
        composable(Routes.NEAREST_CLINICS) {
            NearestClinicsScreen(navController = navController)
        }

        // Settings screen
        composable(Routes.SETTINGS) {
            SettingsScreen(navController = navController)
        }

        // Settings > Edit profile: the patient details form, nickname included.
        // For a guest it's where they create their account.
        composable(Routes.PROFILE) {
            val session by authStore.session.collectAsState(initial = null)
            session?.let { current ->
                // Keyed so a guest who registers here reloads as an account.
                key(current.isGuest) {
                    PatientInfoScreen(
                        isGuest = current.isGuest,
                        isProfile = true,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }
        }

        composable(Routes.CHANGE_PASSWORD) {
            ChangePasswordScreen(onNavigateBack = { navController.popBackStack() })
        }

        // Wellness for Betterness screens
        composable(Routes.WELLNESS) {
            WellnessScreen(navController = navController)
        }

        composable(
            route = Routes.WELLNESS_DETAIL_ROUTE,
            arguments = listOf(navArgument(ARG_WELLNESS_ITEM_ID) { type = NavType.StringType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString(ARG_WELLNESS_ITEM_ID).orEmpty()
            WellnessDetailScreen(itemId = itemId, navController = navController)
        }
    }
}

// Consultations need a registered account with the patient's details filled
// in. Until then -- a guest, or an older account missing them -- this shows
// PatientInfoScreen in place of the screen asked for. Saving the details
// updates the stored session, which swaps the real screen in, so every
// button can keep navigating to the consultation routes directly.
@Composable
private fun ConsultationGate(
    authStore: AuthSessionStore,
    onNavigateBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val session by authStore.session.collectAsState(initial = null)
    val current = session ?: return
    if (!current.isGuest && current.needsPatientInfo == false) {
        content()
    } else {
        PatientInfoScreen(isGuest = current.isGuest, onNavigateBack = onNavigateBack)
    }
}
