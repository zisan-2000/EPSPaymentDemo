package com.example.epspaymentdemo.gps

import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.*

@Composable
fun MapLibreTestScreen(
    latitude: Double? = null,
    longitude: Double? = null,
    modifier: Modifier = Modifier.fillMaxSize(),
    accuracyMeters: Double? = null,
    routePoints: List<LatLng> = emptyList(),
    autoFollow: Boolean = true,
    recenterRequest: Int = 0,
    onUserGesture: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    val mapView = remember(context, lifecycle) {
        MapView(context).apply { onCreate(null) }
    }

    var mapInstance by remember(mapView) {
        mutableStateOf<MapLibreMap?>(null)
    }
    var firstLocationReceived by remember(mapView) {
        mutableStateOf(false)
    }
    var handledRecenterRequest by remember(mapView) {
        mutableStateOf(0)
    }
    // Keep the listener connected to the latest Compose callback.
    val currentOnUserGesture by rememberUpdatedState(onUserGesture)

    DisposableEffect(mapView, lifecycle) {
        var started = false
        var resumed = false
        var destroyed = false

        fun releaseMap() {
            if (destroyed) return
            if (resumed) {
                mapView.onPause()
                resumed = false
            }
            if (started) {
                mapView.onStop()
                started = false
            }
            mapView.onDestroy()
            destroyed = true
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    mapView.onStart()
                    started = true
                }
                Lifecycle.Event.ON_RESUME -> {
                    mapView.onResume()
                    resumed = true
                }
                Lifecycle.Event.ON_PAUSE -> {
                    mapView.onPause()
                    resumed = false
                }
                Lifecycle.Event.ON_STOP -> {
                    mapView.onStop()
                    started = false
                }
                Lifecycle.Event.ON_DESTROY -> releaseMap()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            releaseMap()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    map.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(23.8103, 90.4125), 13.0
                        )
                    )
                    map.setStyle(
                        "https://tiles.openfreemap.org/styles/positron"
                    ) { style ->
                        // Step 06: geographic accuracy area, below the GPS dot.
                        style.addSource(
                            GeoJsonSource("gps-accuracy-source", emptyGpsFeatures())
                        )
                        style.addLayer(
                            FillLayer("gps-accuracy-area", "gps-accuracy-source")
                                .withProperties(
                                    fillColor(Color.argb(55, 37, 99, 235)),
                                    fillOutlineColor(Color.parseColor("#2563EB"))
                                )
                        )

                        // Step 07: route above the accuracy area, below the GPS dot.
                        style.addSource(
                            GeoJsonSource("gps-route-source", emptyGpsFeatures())
                        )
                        style.addLayer(
                            LineLayer("gps-route-line", "gps-route-source")
                                .withProperties(
                                    lineColor(Color.parseColor("#2563EB")),
                                    lineWidth(4f)
                                )
                        )

                        // Existing Step 05: live GPS dot.
                        style.addSource(
                            GeoJsonSource("live-gps-source", emptyGpsFeatures())
                        )
                        style.addLayer(
                            CircleLayer("live-gps-marker", "live-gps-source")
                                .withProperties(
                                    circleRadius(6f),
                                    circleColor(Color.parseColor("#2563EB")),
                                    circleStrokeWidth(2f),
                                    circleStrokeColor(Color.WHITE)
                                )
                        )
                        mapInstance = map
                    }
                }
            }
        }
    )

    // Step 08: distinguish user gestures from programmatic camera moves.
    DisposableEffect(mapInstance) {
        val map = mapInstance
        val listener = MapLibreMap.OnCameraMoveStartedListener { reason ->
            if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                currentOnUserGesture()
            }
        }
        map?.addOnCameraMoveStartedListener(listener)
        onDispose {
            map?.removeOnCameraMoveStartedListener(listener)
        }
    }

    LaunchedEffect(mapInstance, latitude, longitude, accuracyMeters) {
        val map = mapInstance ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val markerSource = style.getSourceAs<GeoJsonSource>("live-gps-source")
            ?: return@LaunchedEffect
        val accuracySource = style.getSourceAs<GeoJsonSource>("gps-accuracy-source")
            ?: return@LaunchedEffect

        if (latitude == null || longitude == null ||
            !latitude.isFinite() || !longitude.isFinite() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            markerSource.setGeoJson(emptyGpsFeatures())
            accuracySource.setGeoJson(emptyGpsFeatures())
            return@LaunchedEffect
        }

        markerSource.setGeoJson(
            Feature.fromGeometry(Point.fromLngLat(longitude, latitude))
        )

        if (accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > 0.0) {
            accuracySource.setGeoJson(
                Feature.fromGeometry(
                    createGpsAccuracyPolygon(latitude, longitude, accuracyMeters)
                )
            )
        } else {
            accuracySource.setGeoJson(emptyGpsFeatures())
        }

    }

    // Step 08: update the camera independently of marker and accuracy data.
    // Accuracy-only changes must not trigger a camera animation.
    LaunchedEffect(mapInstance, latitude, longitude, autoFollow, recenterRequest) {
        val map = mapInstance ?: return@LaunchedEffect

        if (latitude == null || longitude == null ||
            !latitude.isFinite() || !longitude.isFinite() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) {
            firstLocationReceived = false
            handledRecenterRequest = recenterRequest
            return@LaunchedEffect
        }

        val target = LatLng(latitude, longitude)
        val recenterRequested = recenterRequest != handledRecenterRequest

        when {
            // Preserve the existing behavior: center and zoom on the first fix.
            !firstLocationReceived -> {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 19.0))
                firstLocationReceived = true
            }
            // Recenter or follow without resetting the user's zoom level.
            recenterRequested || autoFollow -> {
                map.animateCamera(
                    CameraUpdateFactory.newLatLng(target),
                    500,
                    null
                )
            }
        }
        handledRecenterRequest = recenterRequest
    }

    // Update only the route when the accepted history changes.
    LaunchedEffect(mapInstance, routePoints) {
        val map = mapInstance ?: return@LaunchedEffect
        val source = map.style
            ?.getSourceAs<GeoJsonSource>("gps-route-source")
            ?: return@LaunchedEffect

        val coordinates = routePoints.mapNotNull { point ->
            val lat = point.latitude
            val lon = point.longitude
            if (lat.isFinite() && lon.isFinite() &&
                lat in -90.0..90.0 && lon in -180.0..180.0
            ) {
                // GeoJSON always uses longitude first.
                Point.fromLngLat(lon, lat)
            } else {
                null
            }
        }

        if (coordinates.size >= 2) {
            source.setGeoJson(
                Feature.fromGeometry(LineString.fromLngLats(coordinates))
            )
        } else {
            // LineString needs at least two points; also clears old routes.
            source.setGeoJson(emptyGpsFeatures())
        }
    }
}

private fun emptyGpsFeatures(): FeatureCollection =
    FeatureCollection.fromFeatures(emptyArray<Feature>())

// Approximate a geographic circle with a closed 64-sided polygon.
// Spherical Earth model; suitable for local GPS accuracy visualization.
private fun createGpsAccuracyPolygon(
    latitude: Double,
    longitude: Double,
    radiusMeters: Double
): Polygon {
    val earthRadiusMeters = 6_371_008.8
    val angularDistance = radiusMeters / earthRadiusMeters
    val lat1 = Math.toRadians(latitude)
    val lon1 = Math.toRadians(longitude)
    val ring = ArrayList<Point>(65)

    for (i in 0 until 64) {
        // Counterclockwise exterior ring for GeoJSON.
        val bearing = -2.0 * PI * i / 64.0
        val lat2 = asin(
            (sin(lat1) * cos(angularDistance) +
                    cos(lat1) * sin(angularDistance) * cos(bearing))
                .coerceIn(-1.0, 1.0)
        )
        val lon2 = lon1 + atan2(
            sin(bearing) * sin(angularDistance) * cos(lat1),
            cos(angularDistance) - sin(lat1) * sin(lat2)
        )
        val longitudeDegrees = (Math.toDegrees(lon2) + 540.0) % 360.0 - 180.0
        ring.add(Point.fromLngLat(longitudeDegrees, Math.toDegrees(lat2)))
    }

    ring.add(ring.first())
    return Polygon.fromLngLats(listOf(ring))
}
