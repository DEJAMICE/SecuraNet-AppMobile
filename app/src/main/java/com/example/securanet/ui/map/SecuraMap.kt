package com.example.securanet.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.securanet.R
import com.example.securanet.domain.model.LatLng
import com.example.securanet.domain.model.RiskLevel
import com.example.securanet.domain.model.RiskZone
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline

/** Polyline drawn on the map (safe route, alternative route, live trip…). */
data class MapRoute(
    val id: String,
    val points: List<LatLng>,
    val color: Color,
    val widthDp: Float = 6f,
    val dashed: Boolean = false
)

/** Round pin with an icon (origin, destination, reports, cameras…). */
data class MapMarker(
    val id: String,
    val location: LatLng,
    val color: Color,
    @DrawableRes val icon: Int? = null,
    val sizeDp: Int = 32
)

/**
 * Where the camera should go. Change [key] to move it (e.g. "recenter",
 * "route-<id>"); with [fitPoints] the camera frames all those points.
 */
data class MapCamera(
    val center: LatLng,
    val zoom: Double = 15.0,
    val fitPoints: List<LatLng> = emptyList(),
    val key: Any = center
)

fun RiskLevel.color(): Color = when (this) {
    RiskLevel.HIGH -> Color(0xFFD32F2F)
    RiskLevel.MEDIUM -> Color(0xFFD97706)
    RiskLevel.LOW_LIGHT -> Color(0xFFEA580C)
}

/**
 * OpenStreetMap (osmdroid) map for Compose, edge-to-edge friendly and themed:
 * in dark mode the tiles are inverted/dimmed so the map does not dazzle at night
 * (style guide 4.1.3). Risk zones are low-opacity polygons so streets stay visible.
 */
@Composable
fun SecuraMap(
    camera: MapCamera,
    modifier: Modifier = Modifier,
    userLocation: LatLng? = null,
    riskZones: List<RiskZone> = emptyList(),
    markers: List<MapMarker> = emptyList(),
    routes: List<MapRoute> = emptyList(),
    interactive: Boolean = true,
    onMapTap: ((LatLng) -> Unit)? = null,
    onZoneTap: ((RiskZone) -> Unit)? = null,
    onMarkerTap: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val userColor = MaterialTheme.colorScheme.secondary
    val holder = remember { MapStateHolder() }
    val mapView = remember {
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setTileSource(TileSourceFactory.MAPNIK)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            controller.setZoom(camera.zoom)
            controller.setCenter(camera.center.toGeo())
        }
    }

    // Forward lifecycle to osmdroid (tile loading / location of the view)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(modifier) {
        AndroidView(
            factory = { mapView },
            update = { view ->
                view.setMultiTouchControls(interactive)
                view.isClickable = interactive
                view.overlayManager.tilesOverlay.setColorFilter(if (isDark) darkTilesFilter else null)

                val content = MapContent(userLocation, riskZones, markers, routes, isDark)
                if (content != holder.lastContent) {
                    holder.lastContent = content
                    rebuildOverlays(view, context, content, userColor, onMapTap, onZoneTap, onMarkerTap)
                }
                if (camera.key != holder.lastCameraKey) {
                    holder.lastCameraKey = camera.key
                    moveCamera(view, camera)
                }
            }
        )
        // OSM tiles require attribution
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
        ) {
            Text(
                text = "© OpenStreetMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────

private class MapStateHolder {
    var lastContent: MapContent? = null
    var lastCameraKey: Any? = null
}

private data class MapContent(
    val user: LatLng?,
    val zones: List<RiskZone>,
    val markers: List<MapMarker>,
    val routes: List<MapRoute>,
    val dark: Boolean
)

private fun LatLng.toGeo() = GeoPoint(lat, lng)

/**
 * Tiles: OpenStreetMap standard layer. Its usage policy requires a unique,
 * identifying User-Agent (set in SecuraNetApplication) and light usage; generic
 * agents such as "com.example.*" or "osmdroid" receive a 403 "Access blocked"
 * tile. For production traffic switch to a keyed provider (MapTiler, Stadia,
 * Google Maps) here.
 *
 * Night mode: inverted, slightly teal-tinted and dimmed tiles.
 */
private val darkTilesFilter = ColorMatrixColorFilter(
    ColorMatrix().apply {
        setSaturation(0.2f) // mostly grey first, so inverting does not produce blue/purple streets
        postConcat(
            ColorMatrix(
                floatArrayOf(
                    -0.82f, 0f, 0f, 0f, 222f,
                    0f, -0.82f, 0f, 0f, 232f,
                    0f, 0f, -0.82f, 0f, 236f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
)

private fun moveCamera(view: MapView, camera: MapCamera) {
    if (camera.fitPoints.size >= 2) {
        val box = BoundingBox.fromGeoPoints(camera.fitPoints.map { it.toGeo() })
        // zoomToBoundingBox needs the view measured
        view.post { view.zoomToBoundingBox(box.increaseByScale(1.35f), true, 48) }
    } else {
        view.controller.animateTo(camera.center.toGeo(), camera.zoom, 600L)
    }
}

private fun rebuildOverlays(
    view: MapView,
    context: Context,
    content: MapContent,
    userColor: Color,
    onMapTap: ((LatLng) -> Unit)?,
    onZoneTap: ((RiskZone) -> Unit)?,
    onMarkerTap: ((String) -> Unit)?
) {
    view.overlays.clear()

    // Taps on empty map
    if (onMapTap != null) {
        view.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                onMapTap(LatLng(p.latitude, p.longitude)); return true
            }
            override fun longPressHelper(p: GeoPoint): Boolean = false
        }))
    }

    // Risk zones
    content.zones.forEach { zone ->
        val c = zone.level.color()
        view.overlays.add(Polygon(view).apply {
            points = Polygon.pointsAsCircle(zone.center.toGeo(), zone.radiusMeters)
            fillPaint.color = c.copy(alpha = if (content.dark) 0.28f else 0.20f).toArgb()
            outlinePaint.color = c.toArgb()
            outlinePaint.strokeWidth = 3f
            infoWindow = null
            setOnClickListener { _, _, _ -> onZoneTap?.invoke(zone); onZoneTap != null }
        })
    }

    // Routes (later in the list = drawn on top)
    content.routes.forEach { route ->
        if (route.points.size < 2) return@forEach
        view.overlays.add(Polyline(view).apply {
            setPoints(route.points.map { it.toGeo() })
            outlinePaint.color = route.color.toArgb()
            outlinePaint.strokeWidth = route.widthDp * context.resources.displayMetrics.density
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            if (route.dashed) outlinePaint.pathEffect = DashPathEffect(floatArrayOf(24f, 18f), 0f)
            infoWindow = null
        })
    }

    // Pins
    content.markers.forEach { m ->
        view.overlays.add(Marker(view).apply {
            position = m.location.toGeo()
            icon = BitmapDrawable(context.resources, pinBitmap(context, m.color, m.icon, m.sizeDp))
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            setOnMarkerClickListener { _, _ -> onMarkerTap?.invoke(m.id); onMarkerTap != null }
        })
    }

    // User location (on top of everything)
    content.user?.let { user ->
        view.overlays.add(Marker(view).apply {
            position = user.toGeo()
            icon = BitmapDrawable(context.resources, userDotBitmap(context, userColor))
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true }
        })
    }
    view.invalidate()
}

private fun pinBitmap(context: Context, color: Color, @DrawableRes icon: Int?, sizeDp: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = size / 2f
    paint.color = android.graphics.Color.argb(60, 0, 0, 0)
    canvas.drawCircle(r, r + density, r - density, paint)           // soft shadow
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(r, r, r - density, paint)                     // white border
    paint.color = color.toArgb()
    canvas.drawCircle(r, r, r - 3 * density, paint)                 // fill
    icon?.let { res ->
        ContextCompat.getDrawable(context, res)?.mutate()?.let { d ->
            d.setTint(android.graphics.Color.WHITE)
            val inset = (size * 0.27f).toInt()
            d.setBounds(inset, inset, size - inset, size - inset)
            d.draw(canvas)
        }
    }
    return bitmap
}

private fun userDotBitmap(context: Context, color: Color): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (40 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val r = size / 2f
    paint.color = color.copy(alpha = 0.22f).toArgb()
    canvas.drawCircle(r, r, r, paint)                               // accuracy halo
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(r, r, 10 * density, paint)
    paint.color = color.toArgb()
    canvas.drawCircle(r, r, 7 * density, paint)
    return bitmap
}

/** Convenience markers shared by several screens. */
object MapIcons {
    val origin = R.drawable.place_24px
    val destination = R.drawable.flag_24px
    val danger = R.drawable.warning_24px
    val safe = R.drawable.shield_check_24px
}
