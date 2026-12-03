package lat.soulware.sgt.plots.presentation.map

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import lat.soulware.sgt.plots.domain.model.BoundingBox
import lat.soulware.sgt.plots.domain.model.LngLat
import lat.soulware.sgt.plots.domain.model.PlotFootprint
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
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineDasharray
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point

/** The colours plots are drawn in, from sgt's design tokens, as the web map draws them. */
private object PlotColours {
    const val REGISTERED = "#0E6E66"
    const val CROSSED = "#C03A3A"
    const val LABEL = "#FFFFFF"
    const val DRAFT = "#1E3A70"
}

/** Where the map opens before it has anything to show: all of Peru. */
private val PERU = LatLng(-9.2, -75.0)
private val PERU_BOUNDS = LatLngBounds.from(0.1, -68.6, -18.4, -81.4)
private const val PERU_ZOOM = 5.0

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
 * @param focusTopInsetPx height of the controls over the top of the map, in pixels
 * @param onViewIdle  enables the clustered overview and reports the visible area and zoom
 * @param onPlotTap   told the id of a registered plot tapped
 * @param controls    optional controls over the map, with a callback to zoom by a number of levels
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
    focusTopInsetPx: Int = 0,
    onViewIdle: ((BoundingBox, Double) -> Unit)? = null,
    onPlotTap: ((String) -> Unit)? = null,
    controls: @Composable BoxScope.((Double) -> Unit) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focusMargin = with(LocalDensity.current) { 24.dp.roundToPx() }
    val tapMargin = with(LocalDensity.current) { 18.dp.toPx() }
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    var ready by remember { mutableStateOf<ReadyMap?>(null) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var overviewFramed by remember { mutableStateOf(false) }
    val overview = onViewIdle != null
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
                addPlotLayers(style, overview)
                ready = ReadyMap(map, style)
            }
            map.addOnCameraIdleListener {
                if (ready != null && viewport != IntSize.Zero) {
                    latestOnViewIdle?.let { map.reportViewport(it) }
                }
            }
            map.addOnMapClickListener { point ->
                val onTap = latestOnPlotTap ?: return@addOnMapClickListener false
                val screenPoint = map.projection.toScreenLocation(point)
                val tapped = map.plotAt(screenPoint, tapMargin) ?: return@addOnMapClickListener false
                if (tapped.hasProperty(POINT_COUNT)) {
                    val centre = tapped.geometry() as? Point ?: return@addOnMapClickListener false
                    val source = ready?.style?.source(CENTRES) ?: return@addOnMapClickListener false
                    val zoom = source.getClusterExpansionZoom(tapped).toDouble()
                    val target = LatLng(centre.latitude(), centre.longitude())
                    map.easeCamera(CameraUpdateFactory.newLatLngZoom(target, zoom), FOCUS_DURATION_MS)
                } else {
                    val id = tapped.getStringProperty(PLOT_ID) ?: return@addOnMapClickListener false
                    onTap(id)
                }
                true
            }
        }
    }

    LaunchedEffect(ready, viewport) {
        val map = ready?.map ?: return@LaunchedEffect
        val report = latestOnViewIdle ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        if (!overviewFramed) {
            overviewFramed = true
            val margin = minOf(focusMargin, viewport.width / 8, viewport.height / 8)
            map.getCameraForLatLngBounds(PERU_BOUNDS, intArrayOf(margin, margin, margin, margin))?.let { camera ->
                map.cameraPosition = CameraPosition.Builder(camera).zoom(camera.zoom.coerceAtMost(PERU_ZOOM)).build()
            }
        }
        map.reportViewport(report)
    }

    LaunchedEffect(ready, registered) {
        ready?.style?.source(CENTRES)?.setGeoJson(centreCollection(registered))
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

    LaunchedEffect(ready, focus, focusRequest, viewport, focusTopInsetPx, focusMargin) {
        val map = ready?.map ?: return@LaunchedEffect
        val points = focus?.takeIf { it.size >= 2 } ?: return@LaunchedEffect
        if (viewport.width == 0 || viewport.height == 0) return@LaunchedEffect
        val bounds = LatLngBounds.Builder().includes(points.map { LatLng(it.latitude, it.longitude) }).build()
        val margin = minOf(focusMargin, viewport.width / 8, viewport.height / 8)
        val top = (focusTopInsetPx + margin).coerceAtMost(viewport.height / 2)
        val camera = map.getCameraForLatLngBounds(bounds, intArrayOf(margin, top, margin, margin))
            ?: return@LaunchedEffect
        val fitted = CameraPosition.Builder(camera).zoom(camera.zoom.coerceAtMost(FIT_MAX_ZOOM)).build()
        map.easeCamera(CameraUpdateFactory.newCameraPosition(fitted), FOCUS_DURATION_MS)
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize().onSizeChanged { viewport = it })
        controls { levels -> ready?.map?.easeCamera(CameraUpdateFactory.zoomBy(levels), ZOOM_DURATION_MS) }
    }
}

private class ReadyMap(val map: MapLibreMap, val style: Style)

/** A nearby marker still responds to a finger tap, favouring the closest centre. */
private fun MapLibreMap.plotAt(hit: PointF, margin: Float): Feature? {
    queryRenderedFeatures(hit, CLUSTERS, POINTS, SELECTED_FILL, CROSSED_FILL, REGISTERED_FILL)
        .firstOrNull()?.let { return it }

    val area = RectF(hit.x - margin, hit.y - margin, hit.x + margin, hit.y + margin)
    val mapProjection = projection
    return queryRenderedFeatures(area, CLUSTERS, POINTS)
        .mapNotNull { feature ->
            val centre = feature.geometry() as? Point ?: return@mapNotNull null
            val position = mapProjection.toScreenLocation(LatLng(centre.latitude(), centre.longitude()))
            val dx = position.x - hit.x
            val dy = position.y - hit.y
            feature to (dx * dx + dy * dy)
        }
        .minByOrNull { it.second }?.first
}

private fun MapLibreMap.reportViewport(onViewIdle: (BoundingBox, Double) -> Unit) {
    val bounds = projection.visibleRegion.latLngBounds
    onViewIdle(
        BoundingBox(bounds.getLonWest(), bounds.getLatSouth(), bounds.getLonEast(), bounds.getLatNorth()),
        cameraPosition.zoom,
    )
}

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
private const val CENTRES = "centres"
private const val CROSSED = "crossed"
private const val SELECTED = "selected"
private const val DRAFT = "draft"
private const val REGISTERED_FILL = "registered-fill"
private const val CROSSED_FILL = "crossed-fill"
private const val SELECTED_FILL = "selected-fill"
private const val CLUSTERS = "clusters"
private const val POINTS = "points"
private const val DRAFT_FILL = "draft-fill"
private const val DRAFT_LINE = "draft-line"
private const val DRAFT_ID = "draft"
private const val PLOT_ID = "plotId"
private const val POINT_COUNT = "point_count"
private const val FOCUS_DURATION_MS = 700
private const val ZOOM_DURATION_MS = 240
private const val FIT_MAX_ZOOM = 17.0

private fun Style.source(id: String): GeoJsonSource? = getSourceAs(id)

private fun addPlotLayers(style: Style, overview: Boolean) {
    val empty = featureCollection(emptyList())
    listOf(REGISTERED, CROSSED, SELECTED, DRAFT).forEach { style.addSource(GeoJsonSource(it, empty)) }

    val registeredFill = FillLayer(REGISTERED_FILL, REGISTERED)
        .withProperties(fillColor(PlotColours.REGISTERED), fillOpacity(0.3f))
    val registeredLine = LineLayer("registered-line", REGISTERED)
        .withProperties(lineColor(PlotColours.REGISTERED), lineWidth(1.5f))
    if (overview) {
        addClusterLayers(style, empty)
        registeredFill.minZoom = PLOT_OUTLINE_ZOOM.toFloat()
        registeredLine.minZoom = PLOT_OUTLINE_ZOOM.toFloat()
    }
    style.addLayer(registeredFill)
    style.addLayer(registeredLine)

    style.addLayer(FillLayer(CROSSED_FILL, CROSSED).withProperties(fillColor(PlotColours.CROSSED), fillOpacity(0.35f)))
    style.addLayer(LineLayer("crossed-line", CROSSED).withProperties(lineColor(PlotColours.CROSSED), lineWidth(2.5f)))

    style.addLayer(FillLayer(SELECTED_FILL, SELECTED).withProperties(fillColor(PlotColours.REGISTERED), fillOpacity(0.25f)))
    style.addLayer(LineLayer("selected-edge", SELECTED).withProperties(lineColor(PlotColours.REGISTERED), lineWidth(5f)))
    style.addLayer(LineLayer("selected-line", SELECTED).withProperties(lineColor(PlotColours.LABEL), lineWidth(2f)))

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

private fun addClusterLayers(style: Style, empty: String) {
    val outlineZoom = PLOT_OUTLINE_ZOOM.toFloat()
    val clustered = Expression.has(POINT_COUNT)
    style.addSource(
        GeoJsonSource(
            CENTRES,
            empty,
            GeoJsonOptions().withCluster(true).withClusterRadius(50).withClusterMaxZoom(PLOT_OUTLINE_ZOOM - 1),
        ),
    )
    style.addLayer(
        CircleLayer(CLUSTERS, CENTRES).withFilter(clustered).withProperties(
            circleColor(PlotColours.REGISTERED),
            circleRadius(Expression.step(Expression.get(POINT_COUNT), 16, Expression.stop(10, 20), Expression.stop(50, 26))),
            circleStrokeColor(PlotColours.LABEL),
            circleStrokeWidth(2f),
        ).apply { maxZoom = outlineZoom },
    )
    style.addLayer(
        SymbolLayer("cluster-counts", CENTRES).withFilter(clustered).withProperties(
            textField(Expression.toString(Expression.get("point_count_abbreviated"))),
            textFont(arrayOf("Open Sans Semibold")),
            textSize(13f),
            textColor(PlotColours.LABEL),
        ).apply { maxZoom = outlineZoom },
    )
    style.addLayer(
        CircleLayer(POINTS, CENTRES).withFilter(Expression.not(clustered)).withProperties(
            circleColor(PlotColours.REGISTERED),
            circleRadius(6f),
            circleStrokeColor(PlotColours.LABEL),
            circleStrokeWidth(2f),
        ).apply { maxZoom = outlineZoom },
    )
}

/** A raster basemap and nothing else; the plots are added on top once it loads. */
private fun basemapStyle(tilesUrl: String): String = buildJsonObject {
    put("version", 8)
    put("glyphs", "https://demotiles.maplibre.org/font/{fontstack}/{range}.pbf")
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

/** The mean of each plot's vertices, using its closing vertex only once. */
private fun centreCollection(plots: List<PlotFootprint>): String = buildJsonObject {
    put("type", "FeatureCollection")
    putJsonArray("features") {
        plots.filter { it.ring.size >= 4 }.forEach { plot ->
            val ring = plot.ring
            val vertices = if (ring.first() == ring.last()) ring.dropLast(1) else ring
            addJsonObject {
                put("type", "Feature")
                putJsonObject("properties") { put(PLOT_ID, plot.id) }
                putJsonObject("geometry") {
                    put("type", "Point")
                    putJsonArray("coordinates") {
                        add(vertices.map { it.longitude }.average())
                        add(vertices.map { it.latitude }.average())
                    }
                }
            }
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
