package com.gabai.data.local.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gabai.data.remote.models.AuthResponse
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.authDataStore by preferencesDataStore(name = "auth_session")

private val KEY_ACCESS_TOKEN = stringPreferencesKey("access_token")
private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
private val KEY_EXPIRES_AT = longPreferencesKey("expires_at")
private val KEY_USER_ID = stringPreferencesKey("user_id")
private val KEY_EMAIL = stringPreferencesKey("email")
private val KEY_DISPLAY_NAME = stringPreferencesKey("display_name")
private val KEY_NEEDS_PRE_EVALUATION = booleanPreferencesKey("needs_pre_evaluation")
private val KEY_IS_GUEST = booleanPreferencesKey("is_guest")
private val KEY_NEEDS_PATIENT_INFO = booleanPreferencesKey("needs_patient_info")

data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String,
    val displayName: String,
    // Null when unknown (a session saved before the pre-evaluation existed):
    // PreEvaluationScreen then asks the backend.
    val needsPreEvaluation: Boolean?,
    // Signed in with only a nickname; see UserDto.isGuest.
    val isGuest: Boolean,
    // Null when unknown (a session saved before this existed): the
    // consultations gate then asks the backend.
    val needsPatientInfo: Boolean?
)

class AuthSessionStore(private val context: Context) {

    suspend fun saveSession(auth: AuthResponse) {
        context.authDataStore.edit { prefs ->
            prefs[KEY_ACCESS_TOKEN] = auth.accessToken
            prefs[KEY_REFRESH_TOKEN] = auth.refreshToken
            prefs[KEY_EXPIRES_AT] = auth.expiresAt ?: 0L
            prefs[KEY_USER_ID] = auth.user.id
            prefs[KEY_EMAIL] = auth.user.email
            prefs[KEY_DISPLAY_NAME] = auth.user.displayName
            prefs[KEY_IS_GUEST] = auth.user.isGuest
            val needsPatientInfo = auth.user.needsPatientInfo
            if (needsPatientInfo != null) {
                prefs[KEY_NEEDS_PATIENT_INFO] = needsPatientInfo
            } else {
                prefs.remove(KEY_NEEDS_PATIENT_INFO)
            }
            val needsPreEvaluation = auth.user.needsPreEvaluation
            if (needsPreEvaluation != null) {
                prefs[KEY_NEEDS_PRE_EVALUATION] = needsPreEvaluation
            } else {
                prefs.remove(KEY_NEEDS_PRE_EVALUATION)
            }
        }
    }

    suspend fun markPreEvaluationDone() {
        context.authDataStore.edit { it[KEY_NEEDS_PRE_EVALUATION] = false }
    }

    suspend fun markPatientInfoDone() {
        context.authDataStore.edit { it[KEY_NEEDS_PATIENT_INFO] = false }
    }

    suspend fun updateDisplayName(displayName: String) {
        context.authDataStore.edit { it[KEY_DISPLAY_NAME] = displayName }
    }

    suspend fun clearSession() {
        context.authDataStore.edit { it.clear() }
    }

    val session: Flow<StoredSession?> = context.authDataStore.data.map { prefs ->
        val accessToken = prefs[KEY_ACCESS_TOKEN] ?: return@map null
        val refreshToken = prefs[KEY_REFRESH_TOKEN] ?: return@map null
        StoredSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            userId = prefs[KEY_USER_ID].orEmpty(),
            email = prefs[KEY_EMAIL].orEmpty(),
            displayName = prefs[KEY_DISPLAY_NAME].orEmpty(),
            needsPreEvaluation = prefs[KEY_NEEDS_PRE_EVALUATION],
            isGuest = prefs[KEY_IS_GUEST] ?: false,
            needsPatientInfo = prefs[KEY_NEEDS_PATIENT_INFO]
        )
    }

    suspend fun accessTokenOnce(): String? = session.first()?.accessToken
}
