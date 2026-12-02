package com.soulware.sgt.plots.presentation.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.soulware.sgt.plots.domain.model.BoundingBox
import com.soulware.sgt.plots.domain.model.LngLat
import com.soulware.sgt.plots.domain.model.PlotFootprint
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.sources.GeoJsonSource

/** The colours plots are drawn in, from sgt's design tokens, as the web map draws them. */
private object PlotColours {
    const val REGISTERED = "#128579"
    const val REGISTERED_EDGE = "#0E6E66"
    const val CROSSED = "#C03A3A"
    const val SELECTED = "#182E5A"
    const val DRAFT = "#1E3A70"
}

/** Where the map opens before it has anything to show: all of Peru. */
private val PERU = LatLng(-9.19, -75.02)
private const val PERU_ZOOM = 4.6

/**
 * A map of plots on an OpenStreetMap basemap, drawn with MapLibre, the engine the web application
 * draws its map with too. People pan and zoom it as they like; rotating and tilting are off, so
 * north stays up as surveyors read plots.
 *
 * @param registered  the registered plots to draw
 * @param crossedIds  those to draw as crossed by the draft, or refused for it, in red
 * @param selectedId  the one picked, outlined
 * @param draft       a plot not registered, drawn dashed: a closed ring on WGS 84
 * @param focus       points the camera fits each time they change, such as the draft's corners
 * @param focusRequest bumped to fit the camera to [focus] again, as when asked to recentre
 * @param onViewIdle  told the view and the zoom each time the camera comes to rest
 * @param onPlotTap   told the id of a registered plot tapped
 */
@Composable
fun PlotMap(
    tilesUrl: String,
    modifier: Modifier = Modifier,
    registered: List<PlotFootprint> = emptyList(),
    crossedIds: Set<String> = emptySet(),
    selectedId: String? = null,
    draft: List<LngLat>? = null,
    draftCrossing: Boolean = false,
    focus: List<LngLat>? = null,
    focusRequest: Int = 0,
    onViewIdle: ((BoundingBox, Double) -> Unit)? = null,
    onPlotTap: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focusPadding = with(LocalDensity.current) { 56.dp.roundToPx() }
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var ready by remember { mutableStateOf<ReadyMap?>(null) }
    val latestOnViewIdle by rememberUpdatedState(onViewIdle)
    val latestOnPlotTap by rememberUpdatedState(onPlotTap)

    MapLifecycle(mapView, lifecycle)

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            map.uiSettings.isCompassEnabled = false
            map.cameraPosition = CameraPosition.Builder().target(PERU).zoom(PERU_ZOOM).build()
            map.setStyle(Style.Builder().fromJson(basemapStyle(tilesUrl))) { style ->
                addPlotLayers(style)
                ready = ReadyMap(map, style)
            }
            map.addOnCameraIdleListener {
                val bounds = map.projection.visibleRegion.latLngBounds
                latestOnViewIdle?.invoke(
                    BoundingBox(bounds.getLonWest(), bounds.getLatSouth(), bounds.getLonEast(), bounds.getLatNorth()),
                    map.cameraPosition.zoom,
                )
            }
            map.addOnMapClickListener { point ->
                val onTap = latestOnPlotTap ?: return@addOnMapClickListener false
                val tapped = map.queryRenderedFeatures(map.projection.toScreenLocation(point), REGISTERED_FILL, CROSSED_FILL, SELECTED_FILL)
                    .firstNotNullOfOrNull { it.getStringProperty(PLOT_ID) }
                tapped?.let(onTap)
                tapped != null
            }
        }
    }

    LaunchedEffect(ready, registered, crossedIds, selectedId) {
        val style = ready?.style ?: return@LaunchedEffect
        style.source(REGISTERED)?.setGeoJson(featureCollection(registered.filter { it.id !in crossedIds && it.id != selectedId }))
        style.source(CROSSED)?.setGeoJson(featureCollection(registered.filter { it.id in crossedIds && it.id != selectedId }))
        style.source(SELECTED)?.setGeoJson(featureCollection(registered.filter { it.id == selectedId }))
    }

    LaunchedEffect(ready, draft, draftCrossing) {
        val style = ready?.style ?: return@LaunchedEffect
        val ring = draft?.takeIf { it.size >= 4 }
        style.source(DRAFT)?.setGeoJson(featureCollection(listOfNotNull(ring?.let { PlotFootprint(DRAFT_ID, null, it) })))
        val colour = if (draftCrossing) PlotColours.CROSSED else PlotColours.DRAFT
        style.getLayer(DRAFT_LINE)?.setProperties(lineColor(colour))
        style.getLayer(DRAFT_FILL)?.setProperties(fillColor(colour))
    }

    LaunchedEffect(ready, focus, focusRequest) {
        val map = ready?.map ?: return@LaunchedEffect
        val points = focus?.takeIf { it.size >= 2 } ?: return@LaunchedEffect
        val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.latitude, it.longitude) }).build()
        map.easeCamera(CameraUpdateFactory.newLatLngBounds(bounds, focusPadding), FOCUS_DURATION_MS)
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

private class ReadyMap(val map: MapLibreMap, val style: Style)

/** Moves the map view through the screen's lifecycle, and destroys it when it leaves the screen. */
@Composable
private fun MapLifecycle(mapView: MapView, lifecycle: Lifecycle) {
    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart().also { started = true }
                Lifecycle.Event.ON_RESUME -> mapView.onResume().also { resumed = true }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause().also { resumed = false }
                Lifecycle.Event.ON_STOP -> mapView.onStop().also { started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
}

private const val BASEMAP = "basemap"
private const val REGISTERED = "registered"
private const val CROSSED = "crossed"
private const val SELECTED = "selected"
private const val DRAFT = "draft"
private const val REGISTERED_FILL = "registered-fill"
private const val CROSSED_FILL = "crossed-fill"
private const val SELECTED_FILL = "selected-fill"
private const val DRAFT_FILL = "draft-fill"
private const val DRAFT_LINE = "draft-line"
private const val DRAFT_ID = "draft"
private const val PLOT_ID = "plotId"
private const val FOCUS_DURATION_MS = 700

private fun Style.source(id: String): GeoJsonSource? = getSourceAs(id)

private fun addPlotLayers(style: Style) {
    val empty = featureCollection(emptyList())
    listOf(REGISTERED, CROSSED, SELECTED, DRAFT).forEach { style.addSource(GeoJsonSource(it, empty)) }

    style.addLayer(FillLayer(REGISTERED_FILL, REGISTERED).withProperties(fillColor(PlotColours.REGISTERED), fillOpacity(0.25f)))
    style.addLayer(LineLayer("registered-line", REGISTERED).withProperties(lineColor(PlotColours.REGISTERED_EDGE), lineWidth(1.5f)))

    style.addLayer(FillLayer(CROSSED_FILL, CROSSED).withProperties(fillColor(PlotColours.CROSSED), fillOpacity(0.35f)))
    style.addLayer(LineLayer("crossed-line", CROSSED).withProperties(lineColor(PlotColours.CROSSED), lineWidth(2.5f)))

    style.addLayer(FillLayer(SELECTED_FILL, SELECTED).withProperties(fillColor(PlotColours.SELECTED), fillOpacity(0.2f)))
    style.addLayer(LineLayer("selected-line", SELECTED).withProperties(lineColor(PlotColours.SELECTED), lineWidth(3.5f)))

    style.addLayer(FillLayer(DRAFT_FILL, DRAFT).withProperties(fillColor(PlotColours.DRAFT), fillOpacity(0.15f)))
    style.addLayer(
        LineLayer(DRAFT_LINE, DRAFT).withProperties(
            lineColor(PlotColours.DRAFT),
            lineWidth(3f),
            lineDasharray(arrayOf(2f, 1.5f)),
            lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
}

/** A raster basemap and nothing else; the plots are added on top once it loads. */
private fun basemapStyle(tilesUrl: String): String = buildJsonObject {
    put("version", 8)
    putJsonObject("sources") {
        putJsonObject(BASEMAP) {
            put("type", "raster")
            putJsonArray("tiles") { add(tilesUrl) }
            put("tileSize", 256)
            put("maxzoom", 19)
            put("attribution", "© OpenStreetMap contributors")
        }
    }
    putJsonArray("layers") {
        addJsonObject {
            put("id", BASEMAP)
            put("type", "raster")
            put("source", BASEMAP)
        }
    }
}.toString()

/** Plots as a GeoJSON FeatureCollection of polygons, each naming its plot's id. */
private fun featureCollection(plots: List<PlotFootprint>): String = buildJsonObject {
    put("type", "FeatureCollection")
    putJsonArray("features") {
        plots.filter { it.ring.size >= 4 }.forEach { plot ->
            addJsonObject {
                put("type", "Feature")
                putJsonObject("properties") { put(PLOT_ID, plot.id) }
                putJsonObject("geometry") {
                    put("type", "Polygon")
                    putJsonArray("coordinates") {
                        addJsonArray {
                            plot.ring.forEach { point ->
                                addJsonArray {
                                    add(point.longitude)
                                    add(point.latitude)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}.toString()
