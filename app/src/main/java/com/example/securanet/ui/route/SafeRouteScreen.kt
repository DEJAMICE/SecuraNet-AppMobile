package com.example.securanet.ui.route

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.domain.model.Place
import com.example.securanet.presentation.route.RouteKind
import com.example.securanet.presentation.route.RouteOption
import com.example.securanet.presentation.route.SafeRouteState
import com.example.securanet.presentation.route.SafeRouteViewModel
import com.example.securanet.presentation.route.TransportMode
import com.example.securanet.ui.components.AppTextField
import com.example.securanet.ui.components.ErrorBanner
import com.example.securanet.ui.components.PrimaryButton
import com.example.securanet.ui.map.MapCamera
import com.example.securanet.ui.map.MapIcons
import com.example.securanet.ui.map.MapMarker
import com.example.securanet.ui.map.MapRoute
import com.example.securanet.ui.map.SecuraMap
import com.example.securanet.ui.theme.CardBorder
import com.example.securanet.ui.theme.SosRed
import com.example.securanet.ui.theme.Spacing
import com.example.securanet.ui.theme.WarningColor

/**
 * "Ruta segura" (M05/M06, EXP-02). Variant B reaches it from its own tab or the
 * "¿A dónde vas?" card and can toggle the community-reports layer; variant A
 * reaches it from the chip on the Home map.
 */
@Composable
fun SafeRouteScreen(viewModel: SafeRouteViewModel, entryPoint: String, onOpenReports: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val live by viewModel.liveLocation.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.onOpened(entryPoint) }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(context.getString(it))
            viewModel.consumeMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.md)
        ) {
            Column {
                Text(stringResource(R.string.route_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
                Text(stringResource(R.string.route_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            RouteMap(state, viewModel, userPoint = state.simulatedPosition ?: live.point)
            if (state.reportsLayerVisible) {
                TextButton(onClick = onOpenReports) {
                    Icon(painterResource(R.drawable.warning_24px), contentDescription = null, tint = SosRed, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.route_reports_list), modifier = Modifier.padding(start = 6.dp))
                }
            }

            val active = state.activeRoute
            if (active != null) {
                ActiveRouteCard(
                    destination = active.destination,
                    minutes = active.estimatedMinutes,
                    shared = active.sharedWithContacts,
                    isFinishing = state.isFinishing,
                    isSimulating = state.isSimulating,
                    detoursTaken = state.detoursTaken,
                    onToggleSimulation = viewModel::toggleSimulation,
                    onArrived = { viewModel.finishRoute(arrived = true) },
                    onStop = { viewModel.finishRoute(arrived = false) }
                )
            } else {
                PlannerCard(state, viewModel)
            }
        }
        SnackbarHost(snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    state.nudge?.let { nudge ->
        RiskNudgeSheet(
            nudge = nudge,
            onAccept = viewModel::acceptDetour,
            onDismiss = viewModel::dismissNudge
        )
    }
}

/** EXP-04 · B (US23): proactive warning with reason, extra time and a one-tap detour. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RiskNudgeSheet(
    nudge: com.example.securanet.presentation.route.RiskNudge,
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(nudge.zone.id) {
        // Discreet vibration only (style guide: risk-zone warnings are vibration-backed)
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
    }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(painterResource(R.drawable.warning_24px), contentDescription = null, tint = SosRed, modifier = Modifier.size(24.dp))
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(R.string.nudge_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        stringResource(R.string.nudge_extra_minutes, nudge.extraMinutes),
                        style = MaterialTheme.typography.labelLarge,
                        color = SosRed
                    )
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(nudge.zone.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(nudge.zone.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            PrimaryButton(
                text = stringResource(R.string.nudge_take_detour),
                onClick = onAccept,
                icon = R.drawable.navigation_24px,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.nudge_keep_route), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}


// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun RouteMap(state: SafeRouteState, viewModel: SafeRouteViewModel, userPoint: com.example.securanet.domain.model.LatLng) {
    val safeColor = MaterialTheme.colorScheme.secondary
    val origin = state.origin?.point ?: userPoint
    val destination = state.destination

    val routes = buildList {
        if (state.activeRoute != null) {
            add(MapRoute("active", state.activeRoutePoints, safeColor, widthDp = 7f))
        } else {
            // Unselected first (underneath), selected on top
            state.options.sortedBy { it.kind == state.selected }.forEach { option ->
                val isSafe = option.kind == RouteKind.SAFE
                val selected = option.kind == state.selected
                add(
                    MapRoute(
                        id = option.kind.name,
                        points = option.points,
                        color = (if (isSafe) safeColor else WarningColor).copy(alpha = if (selected) 1f else 0.55f),
                        widthDp = if (selected) 7f else 5f,
                        dashed = !isSafe
                    )
                )
            }
        }
    }
    val markers = buildList {
        add(MapMarker("origin", origin, safeColor, MapIcons.origin, 30))
        destination?.let { add(MapMarker("destination", it.location, SosRed, MapIcons.destination, 32)) }
        if (state.reportsLayerVisible) {
            state.reports.mapNotNull { r -> r.location?.let { MapMarker("report_${r.id}", it, SosRed, MapIcons.danger, 26) } }
                .forEach(::add)
        }
    }
    val fit = when {
        state.activeRoutePoints.isNotEmpty() -> state.activeRoutePoints
        state.options.isNotEmpty() -> state.options.flatMap { it.points }
        destination != null -> listOf(origin, destination.location)
        else -> emptyList()
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        Box {
            SecuraMap(
                camera = MapCamera(center = origin, zoom = 15.0, fitPoints = fit, key = "route-${state.cameraKey}-${state.activeRoute?.id}"),
                userLocation = userPoint,
                riskZones = viewModel.riskZones + state.dynamicZones,
                markers = markers,
                routes = routes,
                onMapTap = if (state.activeRoute == null) viewModel::onMapTap else null,
                modifier = Modifier.fillMaxSize()
            )
            if (state.showReportsLayerToggle) {
                FilterChip(
                    selected = state.reportsLayerVisible,
                    onClick = viewModel::toggleReportsLayer,
                    label = { Text(stringResource(R.string.route_reports_layer, state.reports.size)) },
                    leadingIcon = { Icon(painterResource(R.drawable.warning_24px), contentDescription = null, modifier = Modifier.size(18.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        selectedLeadingIconColor = SosRed
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
            if (state.activeRoute == null && state.options.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        stringResource(R.string.route_tap_map_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannerCard(state: SafeRouteState, viewModel: SafeRouteViewModel) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.place_24px), contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                Column(Modifier.padding(start = Spacing.sm)) {
                    Text(stringResource(R.string.route_origin), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = state.origin?.let { if (it.isSimulated) stringResource(R.string.route_origin_demo, it.label) else stringResource(R.string.route_origin_current) }
                            ?: stringResource(R.string.route_origin_locating),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            AppTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                label = stringResource(R.string.route_destination),
                leadingIcon = R.drawable.flag_24px,
                errorText = state.destinationError?.let { stringResource(it) }
            )
            if (state.isSearching) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.route_searching), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (state.searchResults.isNotEmpty()) {
                SearchResults(state.searchResults, onSelect = viewModel::selectDestination)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                viewModel.quickDestinations.forEach { place ->
                    val selected = state.destination == place
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectDestination(place) },
                        label = { Text(place.name) },
                        border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = CardBorder, selectedBorderColor = MaterialTheme.colorScheme.secondary),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
            }

            Text(stringResource(R.string.route_transport), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            TransportSelector(selected = state.transportMode, onSelect = viewModel::onTransportChange)

            if (state.isOffline) ErrorBanner(message = stringResource(R.string.route_offline))
            state.routeError?.let { ErrorBanner(message = stringResource(it)) }

            if (state.options.isEmpty()) {
                PrimaryButton(
                    text = stringResource(R.string.route_calculate),
                    onClick = viewModel::calculate,
                    isLoading = state.isCalculating,
                    icon = R.drawable.navigation_24px
                )
            } else {
                Text(stringResource(R.string.route_options_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    state.options.forEach { option ->
                        RouteOptionCard(option, selected = option.kind == state.selected, onSelect = { viewModel.onRouteSelected(option.kind) })
                    }
                }
                ShareToggle(checked = state.shareWithContacts, onCheckedChange = viewModel::onShareChange)
                PrimaryButton(
                    text = stringResource(R.string.route_start),
                    onClick = viewModel::startRoute,
                    isLoading = state.isStarting,
                    icon = R.drawable.navigation_24px
                )
            }
        }
    }
}

@Composable
private fun SearchResults(results: List<Place>, onSelect: (Place) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, CardBorder),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            results.forEachIndexed { index, place ->
                if (index > 0) HorizontalDivider(color = CardBorder)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.touchTarget)
                        .selectable(false, onClick = { onSelect(place) })
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(painterResource(R.drawable.place_24px), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Text(
                        place.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TransportSelector(selected: TransportMode, onSelect: (TransportMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        TransportMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val label = when (mode) {
                TransportMode.WALK -> R.string.transport_walk
                TransportMode.BIKE -> R.string.transport_bike
                TransportMode.CAR -> R.string.transport_car
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else CardBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Spacing.touchTarget)
                    .selectable(isSelected, role = Role.RadioButton, onClick = { onSelect(mode) })
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteOptionCard(option: RouteOption, selected: Boolean, onSelect: () -> Unit) {
    val isSafe = option.kind == RouteKind.SAFE
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.secondary else CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (isSafe) MaterialTheme.colorScheme.secondary else WarningColor)
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    stringResource(if (isSafe) R.string.route_safe else R.string.route_fast),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.route_eta, option.minutes, option.km),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val detail = when {
                    option.zonesCrossed == 0 && option.zonesAvoided > 0 -> stringResource(R.string.route_safe_detail, option.zonesAvoided)
                    option.zonesCrossed == 0 -> stringResource(R.string.route_no_zones)
                    else -> stringResource(R.string.route_crosses_zones, option.zonesCrossed)
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (option.zonesCrossed == 0) MaterialTheme.colorScheme.secondary else SosRed
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${option.safetyPercent}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.route_safety), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ShareToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp)
    ) {
        Column(Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(stringResource(R.string.route_share_title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.route_share_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.secondary))
    }
}

/** M06: tracking banner + "Llegué seguro". */
@Composable
private fun ActiveRouteCard(
    destination: String,
    minutes: Int,
    shared: Boolean,
    isFinishing: Boolean,
    isSimulating: Boolean,
    detoursTaken: Int,
    onToggleSimulation: () -> Unit,
    onArrived: () -> Unit,
    onStop: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                    Spacer(Modifier.size(8.dp))
                    Text(
                        stringResource(if (shared) R.string.route_tracking_shared else R.string.route_tracking_private),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Text(destination, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.route_remaining, minutes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (detoursTaken > 0) {
                Text(stringResource(R.string.route_detours_taken, detoursTaken), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
            // Demo helper for the video / evaluation (Wizard of Oz): walks the route
            androidx.compose.material3.OutlinedButton(
                onClick = onToggleSimulation,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.touchTarget)
            ) {
                Text(
                    stringResource(if (isSimulating) R.string.route_simulation_pause else R.string.route_simulation_start),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            PrimaryButton(
                text = stringResource(R.string.route_arrived),
                onClick = onArrived,
                isLoading = isFinishing,
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
            TextButton(onClick = onStop, enabled = !isFinishing, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.route_stop), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
