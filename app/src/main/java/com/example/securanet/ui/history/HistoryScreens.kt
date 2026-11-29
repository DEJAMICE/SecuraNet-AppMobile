package com.example.securanet.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.domain.model.Alert
import com.example.securanet.domain.model.AlertStatus
import com.example.securanet.domain.model.AppNotification
import com.example.securanet.presentation.history.AlertFilter
import com.example.securanet.presentation.history.AlertHistoryViewModel
import com.example.securanet.presentation.history.NotificationsViewModel
import com.example.securanet.presentation.history.ResolutionKind
import com.example.securanet.ui.components.Pill
import com.example.securanet.ui.components.formatApiDate
import com.example.securanet.ui.contacts.CenteredLoading
import com.example.securanet.ui.contacts.StateMessage
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

// ─────────────────────────────────────────────────────────────────────────────
// Shared chrome
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ScreenHeader(title: String, subtitle: String, onBack: () -> Unit, action: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Spacing.xs, end = Spacing.sm, top = Spacing.sm)) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.arrow_back_24px), contentDescription = stringResource(R.string.back))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action()
    }
}

@Composable
private fun MessageEffect(message: Int?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(context.getString(it))
            onShown()
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Historial de alertas
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertHistoryScreen(viewModel: AlertHistoryViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar, viewModel::consumeMessage)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(stringResource(R.string.alert_history_title), stringResource(R.string.alert_history_subtitle), onBack)
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            ) {
                AlertFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        AlertFilter.ALL -> R.string.filter_all
                        AlertFilter.ACTIVE -> R.string.filter_active
                        AlertFilter.RESOLVED -> R.string.filter_resolved
                        AlertFilter.CANCELLED -> R.string.filter_cancelled
                    }
                    val count = when (filter) {
                        AlertFilter.ALL -> state.all.size
                        AlertFilter.ACTIVE -> state.all.count { it.status == AlertStatus.ACTIVE }
                        AlertFilter.RESOLVED -> state.all.count { it.status == AlertStatus.RESOLVED }
                        AlertFilter.CANCELLED -> state.all.count { it.status == AlertStatus.CANCELLED }
                    }
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text("${stringResource(label)} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(true, state.filter == filter, borderColor = CardBorder, selectedBorderColor = MaterialTheme.colorScheme.secondary)
                    )
                }
            }
            PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                when {
                    state.isLoading -> CenteredLoading()
                    state.loadError != null -> StateMessage(
                        R.drawable.cloud_off_24px, stringResource(R.string.alert_history_load_error),
                        stringResource(state.loadError!!), stringResource(R.string.retry), viewModel::refresh
                    )
                    state.visible.isEmpty() -> StateMessage(
                        R.drawable.shield_check_24px, stringResource(R.string.alert_history_empty),
                        stringResource(R.string.alert_history_empty_hint), stringResource(R.string.retry), viewModel::refresh
                    )
                    else -> LazyColumn(
                        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.visible, key = { it.id }) { alert ->
                            AlertCard(alert, onResolve = { viewModel.startResolve(alert) }, modifier = Modifier.animateItem())
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    state.resolving?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissResolve,
            title = { Text(stringResource(R.string.alert_resolve_title)) },
            text = { Text(stringResource(R.string.alert_resolve_message)) },
            confirmButton = {
                TextButton(onClick = { viewModel.resolve(ResolutionKind.REAL) }, enabled = !state.isSaving) {
                    Text(stringResource(R.string.alert_resolve_real))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.resolve(ResolutionKind.FALSE_ALARM) }, enabled = !state.isSaving) {
                    Text(stringResource(R.string.alert_resolve_false))
                }
            }
        )
    }
}

@Composable
private fun AlertCard(alert: Alert, onResolve: () -> Unit, modifier: Modifier = Modifier) {
    val isActive = alert.status == AlertStatus.ACTIVE
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (isActive) SosRed.copy(alpha = 0.6f) else CardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isActive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        painterResource(R.drawable.notifications_active_24px),
                        contentDescription = null,
                        tint = if (isActive) SosRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        alert.notes.ifBlank { stringResource(R.string.alert_history_item_title) },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(formatApiDate(alert.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                StatusPill(alert.status)
            }
            if (alert.locationAddress.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.place_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Text(alert.locationAddress, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 6.dp))
                }
            }
            Text(
                buildString {
                    append(stringResource(R.string.sos_dispatch_contacts, alert.contactsNotifiedCount))
                    if (alert.policeNotified) append(" · ").append(stringResource(R.string.alert_police_short))
                    if (alert.deviceName.isNotBlank()) append(" · ").append(alert.deviceName)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (alert.closingNote.isNotBlank()) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = alert.closingNote + if (alert.closedAt.isNotBlank()) " · ${formatApiDate(alert.closedAt)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
            if (isActive) {
                OutlinedButton(
                    onClick = onResolve,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Icon(painterResource(R.drawable.check_circle_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.alert_mark_resolved), color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: AlertStatus) {
    val (label, bg, fg) = when (status) {
        AlertStatus.ACTIVE -> Triple(R.string.alert_status_active, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        AlertStatus.RESOLVED -> Triple(R.string.alert_status_resolved, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        AlertStatus.CANCELLED -> Triple(R.string.alert_status_cancelled, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        AlertStatus.UNKNOWN -> Triple(R.string.alert_status_unknown, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Pill(stringResource(label), bg, fg)
}

// ─────────────────────────────────────────────────────────────────────────────
// Notificaciones
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(state.message, snackbar, viewModel::consumeMessage)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = stringResource(R.string.notifications_title),
                subtitle = if (state.unread > 0) stringResource(R.string.notifications_unread, state.unread) else stringResource(R.string.notifications_all_read),
                onBack = onBack,
                action = {
                    if (state.unread > 0) {
                        TextButton(onClick = viewModel::markAllRead) { Text(stringResource(R.string.notifications_mark_all)) }
                    }
                }
            )
            PullToRefreshBox(isRefreshing = state.isRefreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize().padding(top = Spacing.sm)) {
                when {
                    state.isLoading -> CenteredLoading()
                    state.loadError != null -> StateMessage(
                        R.drawable.cloud_off_24px, stringResource(R.string.notifications_load_error),
                        stringResource(state.loadError!!), stringResource(R.string.retry), viewModel::refresh
                    )
                    state.items.isEmpty() -> StateMessage(
                        R.drawable.notifications_active_24px, stringResource(R.string.notifications_empty),
                        stringResource(R.string.notifications_empty_hint), stringResource(R.string.retry), viewModel::refresh
                    )
                    else -> LazyColumn(
                        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.items, key = { it.id }) { item ->
                            NotificationRow(item, onOpen = { viewModel.open(item) }, onDelete = { viewModel.delete(item) }, modifier = Modifier.animateItem())
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun NotificationRow(item: AppNotification, onOpen: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val type = item.type.lowercase()
    val (icon, tint) = when {
        "sos" in type || "alert" in type || "emerg" in type -> R.drawable.notifications_active_24px to SosRed
        "route" in type || "ruta" in type || "track" in type -> R.drawable.map_24px to MaterialTheme.colorScheme.secondary
        "report" in type || "zone" in type || "risk" in type -> R.drawable.warning_24px to WarningColor
        "device" in type || "battery" in type -> R.drawable.devices_24px to MaterialTheme.colorScheme.secondary
        else -> R.drawable.info_24px to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = if (item.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (item.isRead) CardBorder else MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = Spacing.md, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(38.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f))
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title.ifBlank { stringResource(R.string.notifications_title) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!item.isRead) {
                        Spacer(Modifier.size(6.dp))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                    }
                }
                if (item.message.isNotBlank()) {
                    Text(item.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatApiDate(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.delete_24px), contentDescription = stringResource(R.string.notification_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}
