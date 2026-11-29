package com.example.securanet.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securanet.R
import com.example.securanet.domain.model.RiskZone
import com.example.securanet.presentation.map.MapViewModel
import com.example.securanet.ui.map.MapCamera
import com.example.securanet.ui.map.MapIcons
import com.example.securanet.ui.map.MapMarker
import com.example.securanet.ui.map.SecuraMap
import com.example.securanet.ui.map.color
import com.example.securanet.ui.theme.MapOverlaySurface
import com.example.securanet.ui.theme.SosRed

/**
 * M04 — Edge-to-edge OpenStreetMap with risk zones, safety points and the
 * user's position. Overlays (cards, SOS) are placed by HomeIdleScreen on top.
 */
@Composable
fun HomeMap(mapViewModel: MapViewModel, modifier: Modifier = Modifier) {
    val location by mapViewModel.location.collectAsStateWithLifecycle()
    val state by mapViewModel.state.collectAsStateWithLifecycle()
    val safeColor = MaterialTheme.colorScheme.secondary
    val reports by mapViewModel.reports.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        mapViewModel.onVisible()
        onDispose { mapViewModel.onHidden() }
    }

    val markers = mapViewModel.mapPoints.map { p ->
        MapMarker(
            id = p.id,
            location = p.location,
            color = if (p.isSafe) safeColor else SosRed,
            icon = if (p.isSafe) MapIcons.safe else MapIcons.danger,
            sizeDp = 30
        )
    } + reports.mapNotNull { r ->
        r.location?.let { MapMarker("report_${r.id}", it, SosRed, MapIcons.danger, 24) }
    }

    SecuraMap(
        camera = MapCamera(center = location.point, zoom = 15.5, key = "home-${state.recenterKey}"),
        userLocation = location.point,
        riskZones = mapViewModel.riskZones,
        markers = markers,
        onZoneTap = { mapViewModel.selectZone(it) },
        onMapTap = { mapViewModel.selectZone(null) },
        modifier = modifier
    )
}

/** Right-side controls: location chip, "Mi ubicación" and "Reportar" (FAB, Android guidelines 4.1.3.2). */
@Composable
fun HomeMapControls(mapViewModel: MapViewModel, onReport: () -> Unit, modifier: Modifier = Modifier) {
    val location by mapViewModel.location.collectAsStateWithLifecycle()
    val state by mapViewModel.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        mapViewModel.onPermissionResult(result.values.any { it })
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!state.hasPermission) {
            Surface(
                onClick = {
                    launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 3.dp,
                modifier = Modifier.heightIn(min = 40.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Icon(painterResource(R.drawable.place_24px), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        stringResource(R.string.map_enable_location),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        } else if (location.isSimulated) {
            Surface(shape = CircleShape, color = MapOverlaySurface, shadowElevation = 2.dp) {
                Text(
                    stringResource(R.string.map_demo_location),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        SmallFloatingActionButton(
            onClick = mapViewModel::recenter,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.secondary
        ) {
            Icon(painterResource(R.drawable.my_location_24px), contentDescription = stringResource(R.string.map_my_location))
        }
        androidx.compose.material3.ExtendedFloatingActionButton(
            onClick = onReport,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = SosRed,
            icon = { Icon(painterResource(R.drawable.warning_24px), contentDescription = null) },
            text = { Text(stringResource(R.string.report_button), fontWeight = FontWeight.SemiBold) }
        )
    }
}

/** Details of the tapped risk zone. */
@Composable
fun RiskZoneCard(mapViewModel: MapViewModel, modifier: Modifier = Modifier) {
    val state by mapViewModel.state.collectAsStateWithLifecycle()
    AnimatedVisibility(visible = state.selectedZone != null, modifier = modifier) {
        state.selectedZone?.let { zone -> ZoneInfo(zone, onClose = { mapViewModel.selectZone(null) }) }
    }
}

@Composable
private fun ZoneInfo(zone: RiskZone, onClose: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.warning_24px), contentDescription = null, tint = zone.level.color(), modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(zone.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(zone.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.map_zone_incidents, zone.incidents),
                    style = MaterialTheme.typography.labelMedium,
                    color = zone.level.color(),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.close_24px), contentDescription = stringResource(R.string.close))
            }
        }
    }
}

