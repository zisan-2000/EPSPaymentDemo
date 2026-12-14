package com.example.epspaymentdemo.gps

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import org.maplibre.android.geometry.LatLng
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTrackingScreen() {

    val context = LocalContext.current

    val lifecycleOwner =
        LocalLifecycleOwner.current

    // Create Tracking Engine

    val engine = remember(context.applicationContext) {

        LiveTrackingEngine(context.applicationContext)
    }

    // Step 08: camera controls belong to the UI, not the GPS engine.
    var autoFollow by remember { mutableStateOf(true) }
    var recenterRequest by remember { mutableStateOf(0) }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            engine.onPermissionResult()
        }

    // Session Timer

    LaunchedEffect(engine.running) {

        while (engine.running) {

            engine.tick()

            delay(1000L)
        }
    }

    // Lifecycle Management

    DisposableEffect(engine, lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                if (event == Lifecycle.Event.ON_STOP) {

                    engine.stop(
                        "Tracking stopped in background"
                    )
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            engine.stop()
        }
    }

    // User Interface

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {

        Column(

            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),

            verticalArrangement =
                Arrangement.spacedBy(16.dp)

        ) {

            Text(
                text = "GPS Tracking",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Lesson 11.1 — Real-time Tracking with MapLibre"
            )

            // Tracking Status

            LiveInfoCard(

                title = "Tracking Status",

                value = engine.status
            )

            LiveInfoCard(

                title = "Location Update Status",

                value = engine.freshnessStatus
            )

            LiveInfoCard(

                title = "Session Duration",

                value = formatTrackingDuration(
                    engine.durationSeconds
                )
            )

            // Start Tracking Button

            Button(

                enabled = !engine.running,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),

                onClick = {

                    engine.start()

                    if (!engine.hasFinePermission()) {

                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }

            ) {

                Text(
                    if (engine.running)
                        "Tracking Running..."
                    else
                        "Start Tracking"
                )
            }

            // Stop Tracking Button

            OutlinedButton(

                enabled = engine.running,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),

                onClick = {

                    engine.stop()
                }

            ) {

                Text("Stop Tracking")
            }

            if (engine.running) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Clear Previous Session

            OutlinedButton(

                enabled = !engine.running,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    engine.clearHistory()
                }

            ) {

                Text("Clear History")
            }

            HorizontalDivider()

            // MapLibre Live GPS Map

            Text(
                text = "Live GPS Map",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            val mapLocation = engine.latest?.data

            // Snapshot the existing accepted GPS history in chronological order.
            // Reading the observable history here allows Compose to update the route.
            val routePoints = engine.history.map { item ->
                LatLng(
                    item.data.latitude.toDouble(),
                    item.data.longitude.toDouble()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto Follow", fontWeight = FontWeight.Bold)
                    Text(
                        text = if (autoFollow) "Camera follows GPS" else "Manual map control",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoFollow,
                    onCheckedChange = { autoFollow = it }
                )
            }

            MapLibreTestScreen(
                latitude = mapLocation?.latitude?.toDouble(),
                longitude = mapLocation?.longitude?.toDouble(),
                accuracyMeters = mapLocation?.accuracy?.toDouble(),
                routePoints = routePoints,
                autoFollow = autoFollow,
                recenterRequest = recenterRequest,
                onUserGesture = { autoFollow = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            )

            OutlinedButton(
                enabled = mapLocation != null,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    autoFollow = true
                    recenterRequest++
                }
            ) {
                Text("Recenter Map")
            }

            Text(
                text = when {
                    mapLocation == null -> "Waiting for GPS location..."
                    engine.running -> "Showing latest accepted GPS location"
                    else -> "Showing last location snapshot"
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Route points: ${routePoints.size} / 500",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // Session Statistics

            Text(
                text = "Session Statistics",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Row(

                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)

            ) {

                LiveInfoCard(

                    title = "Valid Readings",

                    value = "${engine.validCount}",

                    modifier = Modifier.weight(1f)
                )

                LiveInfoCard(

                    title = "Rejected Readings",

                    value = "${engine.rejectedCount}",

                    modifier = Modifier.weight(1f)
                )
            }

            LiveInfoCard(

                title = "Readings Within 5m",

                value = "${engine.targetCount}"
            )

            LiveInfoCard(

                title = "Best Accuracy",

                value = engine.bestAccuracy?.let {

                    String.format(
                        Locale.US,
                        "%.2f m",
                        it
                    )

                } ?: "Unavailable"
            )

            LiveInfoCard(

                title = "Last Rejection Reason",

                value = engine.lastRejectedReason
            )

            HorizontalDivider()

            // Latest Location Data

            Text(

                text = if (engine.running)
                    "Latest Location"
                else
                    "Last Location Snapshot",

                fontSize = 22.sp,

                fontWeight = FontWeight.Bold
            )

            val point = engine.latest

            if (point == null) {

                Text("No location received yet")

            } else {

                val data = point.data

                LiveInfoCard(

                    title = "Latitude",

                    value = "${data.latitude}"
                )

                LiveInfoCard(

                    title = "Longitude",

                    value = "${data.longitude}"
                )

                LiveInfoCard(

                    title = "Current Accuracy",

                    value = String.format(
                        Locale.US,
                        "%.2f m",
                        data.accuracy
                    )
                )

                LiveInfoCard(

                    title = "Accuracy Quality",

                    value = if (data.accuracy <= 5f)
                        "5m TARGET MET"
                    else
                        "ABOVE 5m TARGET"
                )

                LiveInfoCard(

                    title = if (engine.running)
                        "Location Age"
                    else
                        "Location Age at Stop",

                    value = engine.locationAgeSeconds?.let {

                        String.format(
                            Locale.US,
                            "%.2f sec",
                            it
                        )

                    } ?: "Unknown"
                )

                LiveInfoCard(

                    title = "Speed",

                    value = data.speed?.let {

                        String.format(
                            Locale.US,
                            "%.2f km/h",
                            it * 3.6f
                        )

                    } ?: "Unavailable"
                )

                LiveInfoCard(

                    title = "Bearing",

                    value = data.bearing?.let {

                        String.format(
                            Locale.US,
                            "%.2f°",
                            it
                        )

                    } ?: "Unavailable"
                )

                LiveInfoCard(

                    title = "Location Time",

                    value = DateFormat.getTimeInstance()
                        .format(Date(data.timestamp))
                )
            }

            HorizontalDivider()

            // Tracking History

            Text(

                text = "Location History",

                fontSize = 22.sp,

                fontWeight = FontWeight.Bold
            )

            Text(

                text = "Stored in memory: " +
                        "${engine.history.size} / 500 points"
            )

            if (engine.history.isEmpty()) {

                Text("No location history yet")

            } else {

                // Display the latest five points

                engine.history
                    .takeLast(5)
                    .asReversed()
                    .forEach { item ->

                        LiveHistoryCard(item)
                    }
            }

            Text(

                text = "Showing the latest 5 points. " +
                        "Starting a new session clears previous history.",

                fontSize = 12.sp
            )

            Text(

                text = "Foreground tracking only. " +
                        "History is not saved permanently or sent to a server.",

                color = MaterialTheme.colorScheme.error,

                fontSize = 12.sp
            )
        }
    }
}

// Reusable Information Card

@Composable
private fun LiveInfoCard(

    title: String,

    value: String,

    modifier: Modifier = Modifier.fillMaxWidth()

) {

    Card(modifier = modifier) {

        Column(

            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(
                text = title,
                fontSize = 14.sp
            )

            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// Individual History Card

@Composable
private fun LiveHistoryCard(
    point: LiveTrackingPoint
) {

    val data = point.data

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(

            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(6.dp)

        ) {

            Text(

                text = "Point #${point.sequence}",

                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Latitude: ${data.latitude}"
            )

            Text(
                text = "Longitude: ${data.longitude}"
            )

            Text(

                text = String.format(
                    Locale.US,
                    "Accuracy: %.2f m",
                    data.accuracy
                )
            )

            Text(

                text = "Time: " +
                        DateFormat.getTimeInstance()
                            .format(Date(data.timestamp))
            )

            Text(

                text = if (data.accuracy <= 5f)
                    "Target met"
                else
                    "Above accuracy target",

                color = if (data.accuracy <= 5f)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.error,

                fontSize = 12.sp
            )
        }
    }
}

// Format Session Duration

private fun formatTrackingDuration(
    seconds: Long
): String {

    val hours = seconds / 3600

    val minutes = (seconds % 3600) / 60

    val remainingSeconds = seconds % 60

    return String.format(
        Locale.US,
        "%02d:%02d:%02d",
        hours,
        minutes,
        remainingSeconds
    )
}
