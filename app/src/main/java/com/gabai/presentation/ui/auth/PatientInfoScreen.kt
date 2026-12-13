package com.gabai.presentation.ui.auth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gabai.R
import com.gabai.data.local.repository.AuthSessionStore
import com.gabai.data.remote.api.RetrofitClient
import com.gabai.data.remote.models.PatientInfoDto
import com.gabai.data.remote.models.PatientInfoRequest
import com.gabai.data.remote.models.UpgradeGuestRequest
import com.gabai.presentation.theme.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val PHONE_NUMBER = Regex("^[0-9+()\\-\\s]{7,30}$")

private enum class SexAtBirth(val apiValue: String, val label: String) {
    MALE("MALE", "Male"),
    FEMALE("FEMALE", "Female")
}

// The DatePicker works in UTC midnight millis; the API wants YYYY-MM-DD.
private fun isoDateFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

private fun displayDateFormat() = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}

// Everything the form holds, so the content can be previewed without the
// network calls around it.
private class PatientInfoFormState(info: PatientInfoDto? = null) {
    var displayName by mutableStateOf(info?.displayName.orEmpty())
    var email by mutableStateOf(info?.email.orEmpty())
    var password by mutableStateOf("")
    var passwordVisible by mutableStateOf(false)
    var lastName by mutableStateOf(info?.lastName.orEmpty())
    var firstName by mutableStateOf(info?.firstName.orEmpty())
    var middleName by mutableStateOf(info?.middleName.orEmpty())
    var birthDateMillis by mutableStateOf(
        info?.birthDate?.let { runCatching { isoDateFormat().parse(it)?.time }.getOrNull() }
    )
    var sexAtBirth by mutableStateOf(SexAtBirth.entries.firstOrNull { it.apiValue == info?.sexAtBirth })
    var address by mutableStateOf(info?.address.orEmpty())
    var province by mutableStateOf(info?.province)
    var city by mutableStateOf(info?.city)
    var isLocationValid by mutableStateOf(false)
    var contactNumber by mutableStateOf(info?.contactNumber.orEmpty())
    var emergencyContactName by mutableStateOf(info?.emergencyContactName.orEmpty())
    var emergencyContactRelationship by mutableStateOf(info?.emergencyContactRelationship.orEmpty())
    var emergencyContactNumber by mutableStateOf(info?.emergencyContactNumber.orEmpty())
    var medicalConditions by mutableStateOf(info?.medicalConditions.orEmpty())
    val hasPrivacyConsent = info?.hasPrivacyConsent == true
    var privacyConsent by mutableStateOf(false)

    val initialProvince = info?.province
    val initialCity = info?.city

    val birthDateIso: String? get() = birthDateMillis?.let { isoDateFormat().format(Date(it)) }

    fun isValid(isGuest: Boolean, isProfile: Boolean): Boolean =
        (!isGuest || (email.isNotBlank() && password.length >= 8)) &&
            (!isProfile || isGuest || displayName.isNotBlank()) &&
            (hasPrivacyConsent || privacyConsent) &&
            lastName.isNotBlank() &&
            firstName.isNotBlank() &&
            birthDateMillis != null &&
            sexAtBirth != null &&
            address.isNotBlank() &&
            isLocationValid &&
            PHONE_NUMBER.matches(contactNumber.trim()) &&
            emergencyContactName.isNotBlank() &&
            emergencyContactRelationship.isNotBlank() &&
            PHONE_NUMBER.matches(emergencyContactNumber.trim())

    fun toRequest(includeDisplayName: Boolean = false) = PatientInfoRequest(
        lastName = lastName.trim(),
        firstName = firstName.trim(),
        middleName = middleName.trim().ifBlank { null },
        birthDate = birthDateIso.orEmpty(),
        sexAtBirth = sexAtBirth?.apiValue.orEmpty(),
        address = address.trim(),
        province = province.orEmpty(),
        city = city.orEmpty(),
        contactNumber = contactNumber.trim(),
        emergencyContactName = emergencyContactName.trim(),
        emergencyContactRelationship = emergencyContactRelationship.trim(),
        emergencyContactNumber = emergencyContactNumber.trim(),
        medicalConditions = medicalConditions.trim().ifBlank { null },
        displayName = if (includeDisplayName) displayName.trim() else null,
        privacyConsent = if (hasPrivacyConsent) null else privacyConsent
    )

    fun toUpgradeRequest() = toRequest().let {
        UpgradeGuestRequest(
            email = email.trim(),
            password = password,
            lastName = it.lastName,
            firstName = it.firstName,
            middleName = it.middleName,
            birthDate = it.birthDate,
            sexAtBirth = it.sexAtBirth,
            address = it.address,
            province = it.province,
            city = it.city,
            contactNumber = it.contactNumber,
            emergencyContactName = it.emergencyContactName,
            emergencyContactRelationship = it.emergencyContactRelationship,
            emergencyContactNumber = it.emergencyContactNumber,
            medicalConditions = it.medicalConditions,
            privacyConsent = it.privacyConsent
        )
    }
}

// Shown in front of consultations until a patient has given the details a
// doctor needs. A guest also creates their account here (email and
// password), keeping their nickname and chats. Saving updates the stored
// session, which is what lets the consultations gate move on.
//
// With isProfile, the same form is the patient's profile (Settings > Edit
// profile): it also edits the nickname, and saving stays on the screen.
@Composable
fun PatientInfoScreen(
    isGuest: Boolean,
    modifier: Modifier = Modifier,
    isProfile: Boolean = false,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val authStore = remember { AuthSessionStore(context) }

    var form by remember { mutableStateOf<PatientInfoFormState?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    // Prefill with whatever is already saved. An account that turns out to
    // be complete (a session saved before this check existed) moves on.
    LaunchedEffect(isGuest) {
        val info = runCatching { RetrofitClient.getApiService(context).getPatientInfo().info }.getOrNull()
        if (info != null && !info.needsPatientInfo && !isGuest && !isProfile) {
            authStore.markPatientInfoDone()
        } else {
            form = PatientInfoFormState(info)
        }
    }

    val loadedForm = form
    if (loadedForm == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    PatientInfoContent(
        form = loadedForm,
        isGuest = isGuest,
        isProfile = isProfile,
        isSubmitting = isSubmitting,
        errorMessage = errorMessage,
        savedMessage = savedMessage,
        modifier = modifier,
        onNavigateBack = onNavigateBack,
        onSubmit = {
            errorMessage = null
            savedMessage = null
            isSubmitting = true
            coroutineScope.launch {
                try {
                    val api = RetrofitClient.getApiService(context)
                    if (isGuest) {
                        authStore.saveSession(api.upgradeGuest(loadedForm.toUpgradeRequest()))
                    } else {
                        val saved = api.savePatientInfo(loadedForm.toRequest(includeDisplayName = isProfile)).info
                        saved.displayName?.let { authStore.updateDisplayName(it) }
                        authStore.markPatientInfoDone()
                        if (isProfile) savedMessage = "Your profile is saved."
                    }
                } catch (e: HttpException) {
                    errorMessage = when {
                        e.code() == 400 && isGuest ->
                            "That email may already be registered. Check your details and try again."
                        e.code() == 400 -> "Some details weren't accepted. Check them and try again."
                        else -> "Couldn't save your details (${e.code()}). Please try again."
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

@Composable
private fun PatientInfoContent(
    form: PatientInfoFormState,
    isGuest: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    isProfile: Boolean = false,
    savedMessage: String? = null,
    onSubmit: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val windowWidthSize = rememberWindowWidthSize()
    var isDatePickerOpen by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { if (isProfile) ProfileTopBar(isGuest = isGuest, onNavigateBack = onNavigateBack) }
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
                if (isProfile) {
                    if (isGuest) {
                        Text(
                            text = "You're using GabAI as a guest. Create an account to keep your chats " +
                                "and book consultations. Your nickname and chats so far stay with you.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(Dimens.SpaceL))

                    Text(
                        text = "Before your first consultation",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = if (isGuest) {
                            "Create an account and fill in your information so a doctor can see you. " +
                                "Your nickname and your chats so far stay with you."
                        } else {
                            "Fill in your information so a doctor can see you. You only need to do this once."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isGuest) {
                    SectionTitle("Your account")
                    FormTextField(
                        value = form.email,
                        onValueChange = { form.email = it },
                        label = "Email address",
                        keyboardType = KeyboardType.Email
                    )
                    OutlinedTextField(
                        value = form.password,
                        onValueChange = { form.password = it },
                        label = { Text("Password") },
                        placeholder = { Text("At least 8 characters") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (form.passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { form.passwordVisible = !form.passwordVisible }) {
                                Icon(
                                    painter = painterResource(if (form.passwordVisible) R.drawable.ic_lucide_eye_off else R.drawable.ic_lucide_eye),
                                    contentDescription = if (form.passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        colors = formFieldColors()
                    )
                }

                SectionTitle("Your information")
                if (isProfile && !isGuest) {
                    FormTextField(
                        value = form.displayName,
                        onValueChange = { form.displayName = it.take(80) },
                        label = "Nickname",
                        placeholder = "What GabAI calls you",
                        capitalizeWords = true
                    )
                }
                FormTextField(form.lastName, { form.lastName = it }, "Last name", capitalizeWords = true)
                FormTextField(form.firstName, { form.firstName = it }, "First name", capitalizeWords = true)
                FormTextField(form.middleName, { form.middleName = it }, "Middle name (optional)", capitalizeWords = true)

                // Read-only; tapping anywhere on it opens the date picker.
                Box {
                    OutlinedTextField(
                        value = form.birthDateMillis?.let { displayDateFormat().format(Date(it)) }.orEmpty(),
                        onValueChange = {},
                        label = { Text("Date of birth") },
                        placeholder = { Text("Select a date") },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = formFieldColors()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                onClickLabel = "Choose date of birth",
                                role = Role.Button,
                                onClick = { isDatePickerOpen = true }
                            )
                    )
                }

                Text(
                    text = "Sex at birth",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.selectableGroup()) {
                    SexAtBirth.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = form.sexAtBirth == option,
                                    onClick = { form.sexAtBirth = option },
                                    role = Role.RadioButton
                                )
                                .padding(end = Dimens.SpaceL),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = form.sexAtBirth == option, onClick = null)
                            Spacer(modifier = Modifier.width(Dimens.SpaceXS))
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                FormTextField(
                    value = form.address,
                    onValueChange = { form.address = it },
                    label = "Address (house no., street, barangay)",
                    capitalizeWords = true,
                    singleLine = false
                )
                ProvinceCityFields(
                    initialProvince = form.initialProvince,
                    initialCity = form.initialCity
                ) { province, city, isValid ->
                    form.province = province
                    form.city = city
                    form.isLocationValid = isValid
                }
                FormTextField(
                    value = form.contactNumber,
                    onValueChange = { form.contactNumber = it },
                    label = "Contact number",
                    placeholder = "09XX XXX XXXX",
                    keyboardType = KeyboardType.Phone
                )
                if (!isGuest && form.email.isNotBlank()) {
                    OutlinedTextField(
                        value = form.email,
                        onValueChange = {},
                        label = { Text("Email address") },
                        readOnly = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionTitle("Emergency contact")
                Text(
                    text = "Someone you trust whom we can reach if you need help.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FormTextField(
                    form.emergencyContactName,
                    { form.emergencyContactName = it },
                    "Trusted person's name",
                    capitalizeWords = true
                )
                FormTextField(
                    value = form.emergencyContactRelationship,
                    onValueChange = { form.emergencyContactRelationship = it },
                    label = "Relationship to you",
                    placeholder = "e.g. Mother, friend, partner",
                    capitalizeWords = true
                )
                FormTextField(
                    value = form.emergencyContactNumber,
                    onValueChange = { form.emergencyContactNumber = it },
                    label = "Their contact number",
                    placeholder = "09XX XXX XXXX",
                    keyboardType = KeyboardType.Phone
                )

                SectionTitle("Health")
                FormTextField(
                    value = form.medicalConditions,
                    onValueChange = { form.medicalConditions = it.take(2000) },
                    label = "Medical conditions (optional)",
                    placeholder = "e.g. asthma, hypertension, a diagnosed mental health condition, " +
                        "medicines you take, allergies",
                    singleLine = false
                )
                Text(
                    text = "Anything you'd like your doctor to know before your consultation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!form.hasPrivacyConsent) {
                    PrivacyConsent(
                        checked = form.privacyConsent,
                        onCheckedChange = { form.privacyConsent = it }
                    )
                }

                if (savedMessage != null) {
                    Text(
                        text = savedMessage,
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
                    enabled = form.isValid(isGuest, isProfile) && !isSubmitting,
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
                            text = when {
                                isGuest -> "Create account"
                                isProfile -> "Save changes"
                                else -> "Save and continue"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!isProfile) {
                    TextButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Not now")
                    }
                }

                if (form.hasPrivacyConsent) {
                    Text(
                        text = "Your information is kept confidential and is not shared with third parties. " +
                            "Only verified GabAI staff and doctors can see it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(Dimens.SpaceM))
            }
        }
    }

    if (isDatePickerOpen) {
        BirthDatePickerDialog(
            initialMillis = form.birthDateMillis,
            onDismiss = { isDatePickerOpen = false },
            onConfirm = {
                form.birthDateMillis = it
                isDatePickerOpen = false
            }
        )
    }
}

// What the patient agrees to before their details are saved. Plain,
// conservative wording: no formal compliance claim without a legal review
// behind it. Keep in step with gabai-web's PatientInfoGate and bump
// PRIVACY_CONSENT_VERSION in gabai-backend when it changes.
private val PRIVACY_POINTS = listOf(
    "What we collect: the details on this form, including your medical conditions, and what you share in your chats.",
    "Why: so GabAI can support you, and so GabAI staff and doctors can care for you and hold your consultations.",
    "Who can see it: only verified GabAI staff and doctors. It isn't shared with third parties.",
    "Your emergency contact may be reached if you need urgent help."
)

@Composable
private fun PrivacyConsent(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SpaceM),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)
        ) {
            Text(
                text = "Your privacy",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            PRIVACY_POINTS.forEach { point ->
                Text(
                    text = "• $point",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Checkbox),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Spacer(modifier = Modifier.width(Dimens.SpaceXS))
                Text(
                    text = "I agree to GabAI collecting and using my personal and health information as described above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileTopBar(isGuest: Boolean, onNavigateBack: () -> Unit) {
    TopAppBar(
        title = { Text(if (isGuest) "Create your account" else "Your profile", fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(painterResource(R.drawable.ic_lucide_chevron_left), contentDescription = "Back")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDatePickerDialog(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        initialDisplayMode = DisplayMode.Input,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < now
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let(onConfirm) },
                enabled = state.selectedDateMillis != null
            ) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state, title = {
            Text("Date of birth", modifier = Modifier.padding(start = Dimens.SpaceL, top = Dimens.SpaceM))
        })
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Dimens.SpaceS)
    )
}

@Composable
private fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalizeWords: Boolean = false,
    singleLine: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = if (capitalizeWords) KeyboardCapitalization.Words else KeyboardCapitalization.None
        ),
        colors = formFieldColors()
    )
}

@Composable
private fun formFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.primary
)

@Preview(name = "Patient info (guest) - light", showBackground = true)
@Composable
private fun PatientInfoGuestLightPreview() {
    GabAITheme(darkTheme = false) {
        PatientInfoContent(
            form = remember { PatientInfoFormState() },
            isGuest = true,
            isSubmitting = false,
            errorMessage = null,
            onSubmit = {},
            onNavigateBack = {}
        )
    }
}

@Preview(name = "Patient info (account) - dark", showBackground = true)
@Composable
private fun PatientInfoAccountDarkPreview() {
    GabAITheme(darkTheme = true) {
        PatientInfoContent(
            form = remember { PatientInfoFormState(PatientInfoDto(email = "bea@example.com", firstName = "Bea")) },
            isGuest = false,
            isSubmitting = false,
            errorMessage = null,
            onSubmit = {},
            onNavigateBack = {}
        )
    }
}
