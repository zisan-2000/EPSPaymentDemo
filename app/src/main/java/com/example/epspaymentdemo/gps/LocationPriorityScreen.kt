package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import java.util.Locale

private const val TEST_DURATION_MS = 60_000L
private const val UPDATE_INTERVAL_MS = 5_000L
private const val MAX_AGE_NS = 5_000_000_000L
private const val ACCURACY_TARGET = 5f

// Four Location Priorities

private enum class PriorityMode(
    val label: String,
    val priority: Int
) {

    HIGH(
        "High Accuracy",
        Priority.PRIORITY_HIGH_ACCURACY
    ),

    BALANCED(
        "Balanced Power Accuracy",
        Priority.PRIORITY_BALANCED_POWER_ACCURACY
    ),

    LOW(
        "Low Power",
        Priority.PRIORITY_LOW_POWER
    ),

    PASSIVE(
        "Passive",
        Priority.PRIORITY_PASSIVE
    )
}

// Statistics for each test

private data class PriorityStats(

    val latestAccuracy: Float? = null,

    val bestAccuracy: Float? = null,

    val accuracySum: Double = 0.0,

    val validReadings: Int = 0,

    val rejectedReadings: Int = 0,

    val targetReadings: Int = 0,

    val firstReadingMs: Long? = null,

    val lastFixNanos: Long = 0L,

    val status: String = "Not tested"

) {

    val averageAccuracy: Double?
        get() = if (validReadings > 0) {

            accuracySum / validReadings

        } else {

            null
        }
}

@SuppressLint("MissingPermission")
@Composable
fun LocationPriorityScreen() {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val fusedClient = remember(context) {

        LocationServices
            .getFusedLocationProviderClient(context)
    }

    val locationManager = remember(context) {

        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    // UI States

    val results = remember {

        mutableStateMapOf<PriorityMode, PriorityStats>()
    }

    var status by remember {

        mutableStateOf("Ready to test location priorities")
    }

    var runningMode by remember {

        mutableStateOf<PriorityMode?>(null)
    }

    var activeCallback by remember {

        mutableStateOf<LocationCallback?>(null)
    }

    var remainingSeconds by remember {

        mutableStateOf(60)
    }

    var startedAtNanos by remember {

        mutableStateOf(0L)
    }

    val isRunning = activeCallback != null

    // Permission Check

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            status = if (hasFinePermission()) {

                "Precise permission granted. Start a test."

            } else {

                "Precise Location Permission Required"
            }
        }

    // Stop Current Test

    fun stopTest(message: String) {

        val callback = activeCallback ?: return

        val mode = runningMode

        activeCallback = null

        runningMode = null

        runCatching {

            fusedClient.removeLocationUpdates(callback)
        }

        mode?.let {

            val old = results[it] ?: PriorityStats()

            results[it] = old.copy(
                status = message
            )
        }

        status = message
    }

    // Countdown Timer

    LaunchedEffect(activeCallback) {

        val callback =
            activeCallback ?: return@LaunchedEffect

        while (activeCallback === callback) {

            val elapsed =
                (
                        SystemClock.elapsedRealtimeNanos() -
                                startedAtNanos
                        ) / 1_000_000L

            val remaining =
                (TEST_DURATION_MS - elapsed)
                    .coerceAtLeast(0L)

            remainingSeconds =
                ((remaining + 999L) / 1000L).toInt()

            if (!hasFinePermission()) {

                stopTest("Location permission removed")
                break
            }

            if (!LocationManagerCompat.isLocationEnabled(
                    locationManager
                )
            ) {

                stopTest("Phone Location is OFF")
                break
            }

            if (remaining == 0L) {

                val count =
                    results[runningMode]?.validReadings ?: 0

                stopTest(
                    if (count > 0) {
                        "Test Completed"
                    } else {
                        "Completed — No valid readings"
                    }
                )

                break
            }

            delay(250L)
        }
    }

    // Lifecycle Management

    DisposableEffect(lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                if (event == Lifecycle.Event.ON_STOP) {

                    stopTest("Test stopped in background")
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            stopTest("Test stopped")
        }
    }

    // Start Selected Priority Test

    fun startTest(mode: PriorityMode) {

        if (activeCallback != null) return

        if (!hasFinePermission()) {

            status = "Precise Location Permission Required"

            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )

            return
        }

        if (!LocationManagerCompat.isLocationEnabled(
                locationManager
            )
        ) {

            status = "Phone Location is OFF"
            return
        }

        if (
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context)
            != ConnectionResult.SUCCESS
        ) {

            status = "Google Play Services unavailable"
            return
        }

        // Reset only the selected mode's previous result

        results[mode] = PriorityStats(
            status = "Running"
        )

        runningMode = mode

        remainingSeconds = 60

        startedAtNanos =
            SystemClock.elapsedRealtimeNanos()

        status = "Testing ${mode.label}..."

        // Configure Location Request

        val request = LocationRequest.Builder(
            mode.priority,
            UPDATE_INTERVAL_MS
        )
            .setMinUpdateIntervalMillis(
                UPDATE_INTERVAL_MS
            )
            .setMaxUpdateAgeMillis(0L)
            .setWaitForAccurateLocation(false)
            .setDurationMillis(TEST_DURATION_MS)
            .build()

        // Receive Location Updates

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                result: LocationResult
            ) {

                if (activeCallback !== this) return

                for (location in result.locations) {

                    val now =
                        SystemClock.elapsedRealtimeNanos()

                    val elapsedNanos =
                        now - startedAtNanos

                    if (
                        elapsedNanos >=
                        TEST_DURATION_MS * 1_000_000L
                    ) {

                        return
                    }

                    val ageNanos =
                        now - location.elapsedRealtimeNanos

                    val old =
                        results[mode] ?: PriorityStats()

                    // Validate reading

                    val valid =
                        location.hasAccuracy() &&
                                location.accuracy.isFinite() &&
                                location.accuracy > 0f &&
                                location.latitude in -90.0..90.0 &&
                                location.longitude in -180.0..180.0 &&
                                ageNanos in 0L..MAX_AGE_NS &&
                                location.elapsedRealtimeNanos >=
                                startedAtNanos &&
                                location.elapsedRealtimeNanos >
                                old.lastFixNanos &&
                                !LocationCompat.isMock(location)

                    if (!valid) {

                        results[mode] = old.copy(
                            rejectedReadings =
                                old.rejectedReadings + 1
                        )

                        continue
                    }

                    val accuracy = location.accuracy

                    val best = old.bestAccuracy

                    // Update statistics

                    results[mode] = old.copy(

                        latestAccuracy = accuracy,

                        bestAccuracy = if (
                            best == null || accuracy < best
                        ) {

                            accuracy

                        } else {

                            best
                        },

                        accuracySum =
                            old.accuracySum + accuracy,

                        validReadings =
                            old.validReadings + 1,

                        targetReadings =
                            old.targetReadings +
                                    if (accuracy <= ACCURACY_TARGET)
                                        1
                                    else
                                        0,

                        firstReadingMs =
                            old.firstReadingMs
                                ?: (elapsedNanos / 1_000_000L),

                        lastFixNanos =
                            location.elapsedRealtimeNanos,

                        status = "Receiving location"
                    )
                }
            }
        }

        activeCallback = callback

        try {

            fusedClient.requestLocationUpdates(
                request,
                callback,
                Looper.getMainLooper()

            ).addOnSuccessListener {

                if (activeCallback !== callback) {

                    fusedClient.removeLocationUpdates(callback)
                }

            }.addOnFailureListener { error ->

                if (activeCallback === callback) {

                    stopTest(
                        error.localizedMessage
                            ?: "Location request failed"
                    )
                }
            }

        } catch (e: RuntimeException) {

            stopTest("Unable to start location request")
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

            Text("Lesson 09 — Location Priority")

            PriorityInfoCard(
                title = "Test Status",
                value = status
            )

            PriorityInfoCard(
                title = "Active Priority",
                value = runningMode?.label ?: "None"
            )

            PriorityInfoCard(
                title = "Remaining Time",
                value = "$remainingSeconds seconds"
            )

            LinearProgressIndicator(
                progress = {
                    (60 - remainingSeconds) / 60f
                },
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Select Location Priority",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            // Four Priority Buttons

            PriorityMode.entries.forEach { mode ->

                Button(

                    enabled = !isRunning,

                    onClick = {
                        startTest(mode)
                    },

                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)

                ) {

                    Text(mode.label)
                }
            }

            if (isRunning) {

                OutlinedButton(

                    onClick = {
                        stopTest("Test Cancelled")
                    },

                    modifier = Modifier.fillMaxWidth()

                ) {

                    Text("Stop Test")
                }
            }

            OutlinedButton(

                enabled = !isRunning,

                onClick = {

                    results.clear()

                    remainingSeconds = 60

                    status = "All test results cleared"
                },

                modifier = Modifier.fillMaxWidth()

            ) {

                Text("Clear All Results")
            }

            HorizontalDivider()

            Text(
                text = "Priority Comparison",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            PriorityMode.entries.forEach { mode ->

                PriorityResultCard(

                    title = mode.label,

                    stats =
                        results[mode] ?: PriorityStats()
                )
            }

            Text(
                text = "Battery consumption is not measured " +
                        "in this test. Reported accuracy does not " +
                        "guarantee actual positioning error.",
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun PriorityResultCard(

    title: String,

    stats: PriorityStats

) {

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(

            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(10.dp)

        ) {

            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Text("Status: ${stats.status}")

            HorizontalDivider()

            Text(
                text = "Latest Accuracy: " +
                        priorityMeters(stats.latestAccuracy)
            )

            Text(
                text = "Best Accuracy: " +
                        priorityMeters(stats.bestAccuracy),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Average Accuracy: " +
                        priorityMeters(stats.averageAccuracy)
            )

            Text(
                text = "First Valid Reading: " +
                        (
                                stats.firstReadingMs?.let {
                                    "$it ms"
                                } ?: "Unavailable"
                                )
            )

            Text(
                text = "Valid Readings: ${stats.validReadings}"
            )

            Text(
                text = "Rejected Readings: ${stats.rejectedReadings}"
            )

            Text(
                text = "Readings Within 5m: ${stats.targetReadings}"
            )

            Text(

                text = when {

                    stats.validReadings == 0 ->
                        "Target Not Verified"

                    stats.targetReadings > 0 ->
                        "5m Target Observed"

                    else ->
                        "5m Target Not Achieved"
                },

                fontWeight = FontWeight.Bold,

                color = if (stats.targetReadings > 0) {

                    MaterialTheme.colorScheme.primary

                } else {

                    MaterialTheme.colorScheme.error
                }
            )
        }
    }
}

@Composable
private fun PriorityInfoCard(
    title: String,
    value: String
) {

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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

private fun priorityMeters(value: Number?): String {

    return value?.let {

        String.format(
            Locale.US,
            "%.2f m",
            it.toDouble()
        )

    } ?: "Unavailable"
}