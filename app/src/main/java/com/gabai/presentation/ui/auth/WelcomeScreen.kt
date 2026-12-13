package com.gabai.presentation.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabai.R
import com.gabai.data.auth.GoogleAuthHelper
import com.gabai.data.auth.GoogleSignInResult
import com.gabai.data.local.repository.AuthSessionStore
import com.gabai.data.remote.api.RetrofitClient
import com.gabai.data.remote.models.GuestSignInRequest
import com.gabai.data.remote.models.GoogleSignInRequest
import com.gabai.presentation.theme.*
import kotlinx.coroutines.launch

private const val NICKNAME_MAX_LENGTH = 80

// The app's first screen. Anyone can start chatting as a guest with just a
// nickname; an account (email or Google) is only required to book a
// consultation, so registering happens there instead of up front.
@Composable
fun WelcomeScreen(
    modifier: Modifier = Modifier,
    onSignedIn: (needsLocation: Boolean) -> Unit = {},
    onNavigateToLogin: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var nickname by remember { mutableStateOf("") }
    var isStartingGuest by remember { mutableStateOf(false) }
    var guestErrorMessage by remember { mutableStateOf<String?>(null) }
    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var googleErrorMessage by remember { mutableStateOf<String?>(null) }

    val isBusy = isStartingGuest || isGoogleSigningIn
    val canContinueAsGuest = nickname.isNotBlank() && !isBusy

    fun continueAsGuest() {
        if (!canContinueAsGuest) return
        guestErrorMessage = null
        isStartingGuest = true
        coroutineScope.launch {
            try {
                val response = RetrofitClient.getApiService(context)
                    .guestSignIn(GuestSignInRequest(nickname.trim()))
                AuthSessionStore(context).saveSession(response)
                // A guest has no location to fill in; that's asked for only
                // when they register to book a consultation.
                onSignedIn(false)
            } catch (e: Exception) {
                guestErrorMessage = "Couldn't reach GabAI. Check your connection and try again."
            } finally {
                isStartingGuest = false
            }
        }
    }

    fun continueWithGoogle() {
        googleErrorMessage = null
        isGoogleSigningIn = true
        coroutineScope.launch {
            when (val result = GoogleAuthHelper.signIn(context)) {
                is GoogleSignInResult.Success -> {
                    try {
                        val response = RetrofitClient.getApiService(context)
                            .googleSignIn(GoogleSignInRequest(result.idToken))
                        AuthSessionStore(context).saveSession(response)
                        val needsLocation = response.user.province.isNullOrBlank() || response.user.city.isNullOrBlank()
                        onSignedIn(needsLocation)
                    } catch (e: Exception) {
                        googleErrorMessage = "Couldn't sign in with Google. Please try again."
                    }
                }
                is GoogleSignInResult.Cancelled -> Unit
                is GoogleSignInResult.NotConfigured ->
                    googleErrorMessage = "Google sign-in isn't set up for this build yet."
                is GoogleSignInResult.Failure -> googleErrorMessage = result.message
            }
            isGoogleSigningIn = false
        }
    }

    WelcomeContent(
        modifier = modifier,
        nickname = nickname,
        onNicknameChange = { nickname = it.take(NICKNAME_MAX_LENGTH) },
        canContinueAsGuest = canContinueAsGuest,
        isStartingGuest = isStartingGuest,
        guestErrorMessage = guestErrorMessage,
        onContinueAsGuest = { continueAsGuest() },
        onLogin = onNavigateToLogin,
        isGoogleSigningIn = isGoogleSigningIn,
        isSignInEnabled = !isBusy,
        googleErrorMessage = googleErrorMessage,
        onContinueWithGoogle = { continueWithGoogle() }
    )
}

@Composable
private fun WelcomeContent(
    nickname: String,
    onNicknameChange: (String) -> Unit,
    canContinueAsGuest: Boolean,
    isStartingGuest: Boolean,
    guestErrorMessage: String?,
    onContinueAsGuest: () -> Unit,
    onLogin: () -> Unit,
    isGoogleSigningIn: Boolean,
    isSignInEnabled: Boolean,
    googleErrorMessage: String?,
    onContinueWithGoogle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val windowWidthSize = rememberWindowWidthSize()

    Scaffold(modifier = modifier.fillMaxSize()) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .screenContentPadding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (windowWidthSize == WindowWidthSize.COMPACT) Dp.Unspecified else Dimens.ReadingMaxWidth)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)
            ) {
                Spacer(modifier = Modifier.height(Dimens.SpaceXL))

                Image(
                    painter = painterResource(R.drawable.logo_gabai),
                    contentDescription = "GabAI",
                    modifier = Modifier.size(Dimens.AuthIconBadgeSize)
                )

                Spacer(modifier = Modifier.height(Dimens.SpaceS))

                Text(
                    text = "Welcome to GabAI",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Support for whatever you're going through. " +
                        "Tell us what to call you to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Dimens.SpaceM))

                OutlinedTextField(
                    value = nickname,
                    onValueChange = onNicknameChange,
                    label = { Text("Nickname") },
                    placeholder = { Text("What should we call you?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(onGo = { onContinueAsGuest() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        focusedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )

                if (guestErrorMessage != null) {
                    Text(
                        text = guestErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    onClick = onContinueAsGuest,
                    enabled = canContinueAsGuest,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    if (isStartingGuest) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Dimens.SpaceM),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Continue as guest",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f))
                    Text(
                        text = "or",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Dimens.SpaceS)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f))
                }

                OutlinedButton(
                    onClick = onLogin,
                    enabled = isSignInEnabled,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight)
                ) {
                    Text("Log in")
                }

                OutlinedButton(
                    onClick = onContinueWithGoogle,
                    enabled = isSignInEnabled,
                    shape = PillShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Dimens.ButtonHeight)
                ) {
                    if (isGoogleSigningIn) {
                        CircularProgressIndicator(modifier = Modifier.size(Dimens.SpaceM), strokeWidth = 2.dp)
                    } else {
                        Text("Continue with Google")
                    }
                }

                if (googleErrorMessage != null) {
                    Text(
                        text = googleErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Text(
                    text = "You'll only need an account if you book a consultation with a doctor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Dimens.SpaceM))
            }
        }
    }
}

@Preview(name = "Welcome - light", showBackground = true)
@Composable
private fun WelcomeContentLightPreview() {
    GabAITheme(darkTheme = false) { WelcomePreviewContent() }
}

@Preview(name = "Welcome - dark", showBackground = true)
@Composable
private fun WelcomeContentDarkPreview() {
    GabAITheme(darkTheme = true) { WelcomePreviewContent() }
}

@Composable
private fun WelcomePreviewContent() {
    WelcomeContent(
        nickname = "Bea",
        onNicknameChange = {},
        canContinueAsGuest = true,
        isStartingGuest = false,
        guestErrorMessage = null,
        onContinueAsGuest = {},
        onLogin = {},
        isGoogleSigningIn = false,
        isSignInEnabled = true,
        googleErrorMessage = null,
        onContinueWithGoogle = {}
    )
}
