package com.gabai.presentation.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.gabai.domain.model.HistoryItem
import com.gabai.presentation.navigation.Routes
import com.gabai.presentation.navigation.openChatSession
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.GabAIShapes
import com.gabai.presentation.theme.LocalGabAIAccents
import com.gabai.presentation.theme.screenContentPadding
import com.gabai.presentation.util.formatFriendlyDateTime
import androidx.compose.ui.res.painterResource
import com.gabai.R
import androidx.annotation.DrawableRes
import com.gabai.presentation.ui.common.GabAILogoButton
import com.gabai.presentation.ui.common.SkeletonList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(navController: NavController? = null) {
    val context = LocalContext.current
    val viewModel: HistoryViewModel = viewModel(factory = HistoryViewModelFactory(context))
    val accents = LocalGabAIAccents.current

    val items by viewModel.items.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val error by viewModel.error.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) { viewModel.refresh() }

    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastVisibleIndex ->
                if (lastVisibleIndex != null && items.isNotEmpty() && lastVisibleIndex >= items.size - 3) {
                    viewModel.loadMore()
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { GabAILogoButton(navController) }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .screenContentPadding(paddingValues)
        ) {
            when {
                isLoading && items.isEmpty() -> SkeletonList(loadingDescription = "Loading history")

                error != null && items.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }

                items.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Nothing here yet. Your chats, requests, and consultations will show up here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(Dimens.SpaceL)
                    )
                }

                else -> LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXXS)
                ) {
                    items(items, key = { it.itemKey() }) { historyItem ->
                        HistoryRow(
                            item = historyItem,
                            greenAccent = accents.teal,
                            indigoAccent = accents.periwinkle,
                            onClick = {
                                when (historyItem) {
                                    is HistoryItem.ChatSessionItem ->
                                        navController?.openChatSession(historyItem.chatSessionId)

                                    is HistoryItem.EscalationItem ->
                                        navController?.navigate(
                                            Routes.escalationRoute(historyItem.crisisLevel, historyItem.escalationId, sessionId = null)
                                        )

                                    is HistoryItem.ConsultationItem ->
                                        navController?.navigate(Routes.consultationDetailRoute(historyItem.consultationId))
                                }
                            }
                        )
                    }
                    if (isLoadingMore) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(Dimens.SpaceM), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun HistoryItem.itemKey(): String = when (this) {
    is HistoryItem.ChatSessionItem -> "chat-$chatSessionId"
    is HistoryItem.EscalationItem -> "escalation-$escalationId"
    is HistoryItem.ConsultationItem -> "consultation-$consultationId"
}

@Composable
private fun HistoryRow(
    item: HistoryItem,
    greenAccent: Color,
    indigoAccent: Color,
    onClick: () -> Unit
) {
    val (icon, accentColor, title, subtitle) = when (item) {
        is HistoryItem.ChatSessionItem -> HistoryRowContent(
            icon = R.drawable.ic_lucide_messages_square,
            accentColor = greenAccent,
            title = "Chat with GabAI",
            subtitle = buildString {
                append(formatFriendlyDateTime(item.date))
                append(" • ${item.messageCount} messages")
                if (item.hadEscalation) append(" • Escalated")
            }
        )

        is HistoryItem.EscalationItem -> HistoryRowContent(
            icon = R.drawable.ic_lucide_triangle_alert,
            accentColor = MaterialTheme.colorScheme.error,
            title = "Support Request",
            subtitle = buildString {
                append(formatFriendlyDateTime(item.date))
                append(" • ${escalationStatusLabel(item.status)}")
                if (item.claimedByStaffName != null) append(" • ${item.claimedByStaffName}")
            }
        )

        is HistoryItem.ConsultationItem -> HistoryRowContent(
            icon = R.drawable.ic_lucide_stethoscope,
            accentColor = indigoAccent,
            title = "Consultation with ${item.doctorName}",
            subtitle = "${formatFriendlyDateTime(item.slotStartTime)} • " +
                item.status.lowercase().replaceFirstChar(Char::uppercase)
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        shape = GabAIShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // The card blends into the page, so its padding reads as gap
                // between rows; keep it tight so the list stays scannable.
                .padding(horizontal = Dimens.SpaceXS, vertical = Dimens.SpaceS),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.ListBadgeSize)
                    .background(accentColor.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(painter = painterResource(icon), contentDescription = null, tint = accentColor)
            }
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXXS)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private data class HistoryRowContent(
    @DrawableRes val icon: Int,
    val accentColor: Color,
    val title: String,
    val subtitle: String
)

private fun escalationStatusLabel(status: String): String =
    if (status == "TRANSFERRED") "Endorsed to a doctor"
    else status.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
