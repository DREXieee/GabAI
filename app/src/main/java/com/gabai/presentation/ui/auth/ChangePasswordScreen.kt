package com.gabai.presentation.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabai.R
import com.gabai.data.remote.api.RetrofitClient
import com.gabai.data.remote.models.ChangePasswordRequest
import com.gabai.presentation.theme.*
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val MIN_PASSWORD_LENGTH = 8

// Settings > Change password. The current password is checked first; the
// backend then signs out every other device but keeps this one signed in.
// Accounts that only sign in with Google have no password, so they get a
// note instead of the form.
@Composable
fun ChangePasswordScreen(
    modifier: Modifier = Modifier,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Null while loading. Assumed true if the check fails: the backend
    // still refuses a wrong current password either way.
    var hasPassword by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        hasPassword = runCatching { RetrofitClient.getApiService(context).getPatientInfo().info.hasPassword }
            .getOrDefault(true)
    }

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isDone by remember { mutableStateOf(false) }

    ChangePasswordContent(
        modifier = modifier,
        hasPassword = hasPassword,
        currentPassword = currentPassword,
        onCurrentPasswordChange = { currentPassword = it },
        newPassword = newPassword,
        onNewPasswordChange = { newPassword = it },
        confirmPassword = confirmPassword,
        onConfirmPasswordChange = { confirmPassword = it },
        isSubmitting = isSubmitting,
        errorMessage = errorMessage,
        isDone = isDone,
        onNavigateBack = onNavigateBack,
        onSubmit = {
            errorMessage = null
            isSubmitting = true
            coroutineScope.launch {
                try {
                    val response = RetrofitClient.getApiService(context)
                        .changePassword(ChangePasswordRequest(currentPassword, newPassword))
                    if (response.isSuccessful) {
                        isDone = true
                        currentPassword = ""
                        newPassword = ""
                        confirmPassword = ""
                    } else {
                        // The backend's own message: "Current password is
                        // incorrect", a rejected new password, and so on.
                        errorMessage = runCatching {
                            JSONObject(response.errorBody()?.string().orEmpty()).getString("error")
                        }.getOrNull() ?: "Couldn't change your password (${response.code()}). Please try again."
                    }
                } catch (e: Exception) {
                    errorMessage = "Couldn't reach GabAI. Check your connection and try again."
                } finally {
                    isSubmitting = false
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePasswordContent(
    hasPassword: Boolean?,
    currentPassword: String,
    onCurrentPasswordChange: (String) -> Unit,
    newPassword: String,
    onNewPasswordChange: (String) -> Unit,
    confirmPassword: String,
    onConfirmPasswordChange: (String) -> Unit,
    isSubmitting: Boolean,
    errorMessage: String?,
    isDone: Boolean,
    onSubmit: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val windowWidthSize = rememberWindowWidthSize()
    val passwordsMatch = newPassword == confirmPassword
    val canSubmit = currentPassword.isNotEmpty() &&
        newPassword.length >= MIN_PASSWORD_LENGTH &&
        passwordsMatch &&
        newPassword != currentPassword &&
        !isSubmitting

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Change password", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(painterResource(R.drawable.ic_lucide_chevron_left), contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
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
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)
            ) {
                when (hasPassword) {
                    null -> Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    false -> Text(
                        text = "You sign in with Google, so there's no GabAI password to change. " +
                            "Manage your password in your Google account.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    true -> {
                        Text(
                            text = "Enter your current password first. Changing it signs you out on your other devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PasswordField(currentPassword, onCurrentPasswordChange, "Current password")
                        PasswordField(newPassword, onNewPasswordChange, "New password", placeholder = "At least 8 characters")
                        PasswordField(
                            confirmPassword,
                            onConfirmPasswordChange,
                            "Confirm new password",
                            supportingText = if (confirmPassword.isNotEmpty() && !passwordsMatch) "Passwords don't match" else null
                        )

                        if (isDone) {
                            Text(
                                text = "Your password is changed.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = onSubmit,
                            enabled = canSubmit,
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
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(Dimens.SpaceM),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Change password",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    supportingText: String? = null
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        isError = supportingText != null,
        supportingText = supportingText?.let { { Text(it) } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painter = painterResource(if (visible) R.drawable.ic_lucide_eye_off else R.drawable.ic_lucide_eye),
                    contentDescription = if (visible) "Hide password" else "Show password"
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            focusedLabelColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Preview(name = "Change password - light", showBackground = true)
@Composable
private fun ChangePasswordLightPreview() {
    GabAITheme(darkTheme = false) { ChangePasswordPreviewContent() }
}

@Preview(name = "Change password - dark", showBackground = true)
@Composable
private fun ChangePasswordDarkPreview() {
    GabAITheme(darkTheme = true) { ChangePasswordPreviewContent() }
}

@Composable
private fun ChangePasswordPreviewContent() {
    ChangePasswordContent(
        hasPassword = true,
        currentPassword = "",
        onCurrentPasswordChange = {},
        newPassword = "",
        onNewPasswordChange = {},
        confirmPassword = "",
        onConfirmPasswordChange = {},
        isSubmitting = false,
        errorMessage = null,
        isDone = false,
        onSubmit = {},
        onNavigateBack = {}
    )
}
