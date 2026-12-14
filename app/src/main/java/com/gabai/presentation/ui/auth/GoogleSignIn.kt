package com.gabai.presentation.ui.auth

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gabai.data.auth.GoogleAuthHelper
import com.gabai.data.auth.GoogleSignInResult
import com.gabai.data.local.repository.AuthSessionStore
import com.gabai.data.remote.api.RetrofitClient
import com.gabai.data.remote.models.GoogleSignInRequest
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.PillShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Google sign-in shared by the Welcome and Log in screens, so both offer it
// the same way.
@Stable
class GoogleSignInState internal constructor(
    private val scope: CoroutineScope,
    // Returns an error message to show, or null on success or cancel.
    private val signInWithGoogle: suspend () -> String?
) {
    var isSigningIn by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    fun signIn() {
        if (isSigningIn) return
        errorMessage = null
        isSigningIn = true
        scope.launch {
            try {
                errorMessage = signInWithGoogle()
            } finally {
                isSigningIn = false
            }
        }
    }
}

@Composable
fun rememberGoogleSignInState(onSignedIn: (needsLocation: Boolean) -> Unit): GoogleSignInState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)

    return remember {
        GoogleSignInState(scope) {
            when (val result = GoogleAuthHelper.signIn(context)) {
                is GoogleSignInResult.Success -> try {
                    val response = RetrofitClient.getApiService(context)
                        .googleSignIn(GoogleSignInRequest(result.idToken))
                    AuthSessionStore(context).saveSession(response)
                    val needsLocation = response.user.province.isNullOrBlank() || response.user.city.isNullOrBlank()
                    currentOnSignedIn(needsLocation)
                    null
                } catch (e: Exception) {
                    "Couldn't sign in with Google. Please try again."
                }
                is GoogleSignInResult.Cancelled -> null
                is GoogleSignInResult.NotConfigured -> "Google sign-in isn't set up for this build yet."
                is GoogleSignInResult.Failure -> result.message
            }
        }
    }
}

@Composable
fun ContinueWithGoogleButton(
    isSigningIn: Boolean,
    enabled: Boolean,
    errorMessage: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = PillShape,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.ButtonHeight)
    ) {
        if (isSigningIn) {
            CircularProgressIndicator(modifier = Modifier.size(Dimens.SpaceM), strokeWidth = 2.dp)
        } else {
            Text("Continue with Google")
        }
    }

    if (errorMessage != null) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun AuthOrDivider(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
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
}
