package com.gabai.presentation.ui.common

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.gabai.R
import com.gabai.domain.model.CallRequest
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.GabAITheme

private fun kind(audioOnly: Boolean) = if (audioOnly) "an audio" else "a video"

// Calls happen only when the person wants one: they ask for one here (staff
// can't decline it), or accept or turn down a staff member's ask. Shown while
// their request is waiting in the queue or with a staff member, before any
// call has started; the caller decides that.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallRequestPanel(
    staffName: String?,
    callRequest: CallRequest?,
    busy: Boolean,
    error: String?,
    onRequest: (audioOnly: Boolean) -> Unit,
    onCancel: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
    // Shown with the fallback note where the screen doesn't already list the
    // hotlines; null hides it.
    onShowHotlines: (() -> Unit)? = null
) {
    val who = staffName ?: "a staff member"
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)) {
        when {
            callRequest?.fromStaff == true -> {
                Text(
                    text = "${staffName ?: "A staff member"} would like to start ${kind(callRequest.audioOnly)} call with you",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)) {
                    Button(onClick = onAccept, enabled = !busy) {
                        Icon(
                            painterResource(if (callRequest.audioOnly) R.drawable.ic_lucide_phone else R.drawable.ic_lucide_video),
                            contentDescription = null
                        )
                        Text("Accept", modifier = Modifier.padding(start = Dimens.SpaceXS))
                    }
                    OutlinedButton(onClick = onDecline, enabled = !busy) { Text("Not now") }
                }
            }

            callRequest != null -> {
                Text(
                    text = "You asked for ${kind(callRequest.audioOnly)} call",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Waiting for $who to accept. The call opens as soon as they do.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (callRequest.fallback) {
                    Text(
                        text = "No one has answered yet. A staff member will call you back as soon as one is " +
                            "free. If you need to talk to someone now, please call a hotline.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                    onShowHotlines?.let { show ->
                        Button(onClick = show) {
                            Icon(painterResource(R.drawable.ic_lucide_phone), contentDescription = null)
                            Text("See hotlines", modifier = Modifier.padding(start = Dimens.SpaceXS))
                        }
                    }
                }
                OutlinedButton(onClick = onCancel, enabled = !busy) { Text("Cancel request") }
            }

            else -> {
                Text(
                    text = "Would you rather talk? Ask for a call and $who will join it.",
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)) {
                    OutlinedButton(onClick = { onRequest(true) }, enabled = !busy) {
                        Icon(painterResource(R.drawable.ic_lucide_phone), contentDescription = null)
                        Text("Audio call", modifier = Modifier.padding(start = Dimens.SpaceXS))
                    }
                    OutlinedButton(onClick = { onRequest(false) }, enabled = !busy) {
                        Icon(painterResource(R.drawable.ic_lucide_video), contentDescription = null)
                        Text("Video call", modifier = Modifier.padding(start = Dimens.SpaceXS))
                    }
                }
            }
        }
        error?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PanelPreview(callRequest: CallRequest?, dark: Boolean) {
    GabAITheme(darkTheme = dark) {
        Surface {
            CallRequestPanel(
                staffName = "Maria Santos",
                callRequest = callRequest,
                busy = false,
                error = null,
                onRequest = {},
                onCancel = {},
                onAccept = {},
                onDecline = {},
                onShowHotlines = {},
                modifier = Modifier.padding(Dimens.SpaceM)
            )
        }
    }
}

@Preview(name = "Ask for a call, light", showBackground = true)
@Composable
private fun CallRequestOfferPreview() = PanelPreview(callRequest = null, dark = false)

@Preview(name = "Waited too long, dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CallRequestFallbackDarkPreview() =
    PanelPreview(CallRequest(id = "r1", fromStaff = false, audioOnly = true, fallback = true), dark = true)

@Preview(name = "Staff asks, dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CallRequestStaffAsksDarkPreview() =
    PanelPreview(CallRequest(id = "r2", fromStaff = true, audioOnly = false, fallback = false), dark = true)
