package com.gabai.presentation.ui.chatbot

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.gabai.R
import com.gabai.domain.model.ChatHandoff
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.GabAIShapes
import com.gabai.presentation.theme.GabAITheme

// Above the conversation while it's in an escalation: who is replying (a
// named staff member, or still GabAI while the person waits for one).
@Composable
fun HandoffBanner(
    handoff: ChatHandoff,
    onJoinCall: () -> Unit,
    modifier: Modifier = Modifier,
    // Below the banner's text, e.g. the call request controls.
    content: @Composable () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            // Read out when it changes, e.g. when a staff member joins.
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = GabAIShapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(Dimens.SpaceS),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.SendButtonSize)
                    .background(MaterialTheme.colorScheme.secondary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_user),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondary
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXXS)
            ) {
                Text(
                    text = if (handoff.staffHandling)
                        "You're talking with ${handoff.staffName ?: "a GabAI staff member"}"
                    else
                        "Waiting for a GabAI staff member",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (handoff.staffHandling && handoff.isDoctor)
                        "A doctor working with the GabAI team. GabAI's AI won't reply while they're with you."
                    else if (handoff.staffHandling)
                        "A person from the GabAI team. GabAI's AI won't reply while they're with you."
                    else
                        "GabAI will keep replying until one joins this chat.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (handoff.inCall) {
                    Button(onClick = onJoinCall, modifier = Modifier.padding(top = Dimens.SpaceXXS)) {
                        Icon(painterResource(R.drawable.ic_lucide_phone), contentDescription = null)
                        Text("Join the call", modifier = Modifier.padding(start = Dimens.SpaceXS))
                    }
                }
                content()
            }
        }
    }
}

private val previewHandoff = ChatHandoff(
    escalationId = "preview",
    status = "CLAIMED",
    staffHandling = true,
    staffName = "Maria Santos"
)

@Preview(name = "Handoff banner, light", showBackground = true)
@Composable
private fun HandoffBannerPreview() {
    GabAITheme(darkTheme = false) { HandoffBanner(handoff = previewHandoff, onJoinCall = {}) }
}

@Preview(name = "Handoff banner in a call, dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HandoffBannerDarkPreview() {
    GabAITheme(darkTheme = true) {
        HandoffBanner(handoff = previewHandoff.copy(status = "IN_CALL"), onJoinCall = {})
    }
}
