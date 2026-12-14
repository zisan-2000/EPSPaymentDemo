package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.LocationManager
import android.os.Handler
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
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private const val TARGET_ACCURACY = 5f
private const val SEARCH_DURATION = 60_000L
private const val MAX_LOCATION_AGE = 5_000L

@SuppressLint("MissingPermission")
@Composable
fun HighAccuracyScreen() {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val fusedClient = remember(context) {
        LocationServices.getFusedLocationProviderClient(context)
    }

    val locationManager = remember(context) {
        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    // Location States

    var currentLocation by remember {
        mutableStateOf<GpsLocation?>(null)
    }

    var bestLocation by remember {
        mutableStateOf<GpsLocation?>(null)
    }

    var status by remember {
        mutableStateOf("Ready to search")
    }

    var targetAchieved by remember {
        mutableStateOf(false)
    }

    var readingCount by remember {
        mutableStateOf(0)
    }

    var rejectedCount by remember {
        mutableStateOf(0)
    }

    // Timer States

    var remainingSeconds by remember {
        mutableStateOf(60)
    }

    var startedAt by remember {
        mutableStateOf(0L)
    }

    // Satellite States

    var satellitesDetected by remember {
        mutableStateOf<Int?>(null)
    }

    var satellitesUsed by remember {
        mutableStateOf<Int?>(null)
    }

    var strongestSignal by remember {
        mutableStateOf<Float?>(null)
    }

    var gnssStatus by remember {
        mutableStateOf("Not monitoring")
    }

    // Active Callbacks

    var activeCallback by remember {
        mutableStateOf<LocationCallback?>(null)
    }

    var activeGnssCallback by remember {
        mutableStateOf<GnssStatus.Callback?>(null)
    }

    val isSearching = activeCallback != null

    // Check Precise Permission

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
                "Precise permission granted. Start again."
            } else {
                "Precise Location Permission Required"
            }
        }

    // Stop Location and Satellite Monitoring

    fun stopSearch(message: String) {

        val callback = activeCallback
        activeCallback = null

        callback?.let {
            fusedClient.removeLocationUpdates(it)
        }

        val gnssCallback = activeGnssCallback
        activeGnssCallback = null

        gnssCallback?.let {
            locationManager.unregisterGnssStatusCallback(it)
        }

        gnssStatus = "Monitoring stopped"
        status = message
    }

    // Handle Timeout

    fun finishTimeout() {

        remainingSeconds = 0

        stopSearch(
            if (bestLocation != null) {
                "Target Not Achieved. Best reading retained."
            } else {
                "No valid location found."
            }
        )
    }

    // Countdown Timer

    LaunchedEffect(activeCallback) {

        val session = activeCallback
            ?: return@LaunchedEffect

        while (activeCallback === session) {

            val elapsed =
                SystemClock.elapsedRealtime() - startedAt

            val remaining =
                (SEARCH_DURATION - elapsed)
                    .coerceAtLeast(0L)

            remainingSeconds =
                ((remaining + 999L) / 1000L).toInt()

            if (remaining == 0L) {

                finishTimeout()
                break
            }

            if (!LocationManagerCompat.isLocationEnabled(
                    locationManager
                )
            ) {

                stopSearch("Phone Location is OFF")
                break
            }

            if (!hasFinePermission()) {

                stopSearch("Precise permission required")
                break
            }

            delay(250L)
        }
    }

    // Lifecycle Management

    DisposableEffect(lifecycleOwner) {

        val observer = LifecycleEventObserver { _, event ->

            if (
                event == Lifecycle.Event.ON_STOP &&
                activeCallback != null
            ) {

                stopSearch("Search stopped in background")
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            stopSearch("Search stopped")
        }
    }

    // Start High Accuracy Search

    fun startSearch() {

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

        // Reset previous session

        currentLocation = null
        bestLocation = null
        targetAchieved = false

        readingCount = 0
        rejectedCount = 0

        satellitesDetected = null
        satellitesUsed = null
        strongestSignal = null

        remainingSeconds = 60

        startedAt = SystemClock.elapsedRealtime()

        val sessionStartNanos =
            SystemClock.elapsedRealtimeNanos()

        status = "Searching for 5m accuracy..."

        // Location Request Configuration

        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            1000L
        )
            .setMinUpdateIntervalMillis(1000L)
            .setMaxUpdateAgeMillis(0L)
            .setWaitForAccurateLocation(true)
            .setDurationMillis(SEARCH_DURATION)
            .build()

        // Receive Continuous Location Updates

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                result: LocationResult
            ) {

                if (activeCallback !== this) return

                for (location in result.locations) {

                    if (activeCallback !== this) break

                    val elapsed =
                        SystemClock.elapsedRealtime() - startedAt

                    if (elapsed >= SEARCH_DURATION) {

                        finishTimeout()
                        break
                    }

                    // Check Location Age

                    val ageNanos =
                        SystemClock.elapsedRealtimeNanos() -
                                location.elapsedRealtimeNanos

                    val ageMillis = ageNanos / 1_000_000L

                    // Reject invalid or old readings

                    if (
                        !location.hasAccuracy() ||
                        !location.accuracy.isFinite() ||
                        location.accuracy <= 0f ||
                        ageNanos < 0L ||
                        ageMillis > MAX_LOCATION_AGE ||
                        location.elapsedRealtimeNanos <
                        sessionStartNanos ||
                        LocationCompat.isMock(location)
                    ) {

                        rejectedCount++
                        continue
                    }

                    val data = GpsLocation(

                        latitude = location.latitude,

                        longitude = location.longitude,

                        accuracy = location.accuracy,

                        altitude =
                            if (location.hasAltitude())
                                location.altitude
                            else null,

                        speed =
                            if (location.hasSpeed())
                                location.speed
                            else null,

                        bearing =
                            if (location.hasBearing())
                                location.bearing
                            else null,

                        timestamp = location.time
                    )

                    readingCount++

                    currentLocation = data

                    // Keep the best reported accuracy

                    if (
                        bestLocation == null ||
                        data.accuracy <= bestLocation!!.accuracy
                    ) {

                        bestLocation = data
                    }

                    // Check the 5-meter target

                    if (data.accuracy <= TARGET_ACCURACY) {

                        targetAchieved = true

                        stopSearch("Target Achieved!")

                        break

                    } else {

                        status = "Improving location accuracy..."
                    }
                }
            }
        }

        activeCallback = callback

        // GNSS Satellite Monitoring

        val satelliteCallback =
            object : GnssStatus.Callback() {

                override fun onSatelliteStatusChanged(
                    satelliteStatus: GnssStatus
                ) {

                    if (activeGnssCallback !== this) return

                    satellitesDetected =
                        satelliteStatus.satelliteCount

                    satellitesUsed =
                        (0 until satelliteStatus.satelliteCount)
                            .count {
                                satelliteStatus.usedInFix(it)
                            }

                    strongestSignal =
                        (0 until satelliteStatus.satelliteCount)
                            .maxOfOrNull {
                                satelliteStatus.getCn0DbHz(it)
                            }

                    gnssStatus = "GNSS status received"
                }
            }

        activeGnssCallback = satelliteCallback

        try {

            val registered =
                locationManager.registerGnssStatusCallback(
                    satelliteCallback,
                    Handler(Looper.getMainLooper())
                )

            gnssStatus = if (registered) {
                "Waiting for satellite data"
            } else {
                activeGnssCallback = null
                "GNSS monitoring unavailable"
            }

        } catch (e: RuntimeException) {

            activeGnssCallback = null

            gnssStatus = "GNSS monitoring unavailable"
        }

        // Begin Fused Location Updates

        try {

            fusedClient.requestLocationUpdates(
                locationRequest,
                callback,
                Looper.getMainLooper()
            ).addOnSuccessListener {

                if (activeCallback !== callback) {

                    fusedClient.removeLocationUpdates(callback)
                }

            }.addOnFailureListener { error ->

                if (activeCallback === callback) {

                    stopSearch(
                        error.localizedMessage
                            ?: "Location request failed"
                    )
                }
            }

        } catch (e: SecurityException) {

            stopSearch("Location Permission Required")

        } catch (e: RuntimeException) {

            stopSearch("Unable to start location search")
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

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                text = "GPS Tracking",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Lesson 05.1 — High Accuracy Engine"
            )

            AccuracyInfoCard(
                title = "Location Status",
                value = status
            )

            AccuracyInfoCard(
                title = "Target Accuracy",
                value = "5.00 m or better"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                AccuracyInfoCard(
                    title = "Current Accuracy",
                    value = currentLocation?.let {
                        formatAccuracy(it.accuracy)
                    } ?: "Unavailable",
                    modifier = Modifier.weight(1f)
                )

                AccuracyInfoCard(
                    title = "Best Accuracy",
                    value = bestLocation?.let {
                        formatAccuracy(it.accuracy)
                    } ?: "Unavailable",
                    modifier = Modifier.weight(1f)
                )
            }

            AccuracyInfoCard(
                title = "Accuracy Target Result",
                value = when {
                    targetAchieved -> "PASSED"
                    isSearching -> "SEARCHING"
                    bestLocation != null -> "NOT PASSED"
                    else -> "NOT VERIFIED"
                }
            )

            AccuracyInfoCard(
                title = "Remaining Time",
                value = "$remainingSeconds seconds"
            )

            LinearProgressIndicator(
                progress = {
                    (60 - remainingSeconds) / 60f
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                AccuracyInfoCard(
                    title = "Valid Readings",
                    value = "$readingCount",
                    modifier = Modifier.weight(1f)
                )

                AccuracyInfoCard(
                    title = "Invalid Readings",
                    value = "$rejectedCount",
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                enabled = !isSearching,
                onClick = { startSearch() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {

                Text(
                    if (isSearching)
                        "Searching..."
                    else
                        "Start High Accuracy Search"
                )
            }

            if (isSearching) {

                OutlinedButton(
                    onClick = {
                        stopSearch("Search Cancelled")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text("Stop Search")
                }
            }

            HorizontalDivider()

            Text(
                text = "GNSS Diagnostics",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            AccuracyInfoCard(
                title = "GNSS Status",
                value = gnssStatus
            )

            AccuracyInfoCard(
                title = "Last Report: Satellites Detected",
                value = satellitesDetected?.toString()
                    ?: "No data"
            )

            AccuracyInfoCard(
                title = "Last Report: Satellites Used in Fix",
                value = satellitesUsed?.toString()
                    ?: "No data"
            )

            AccuracyInfoCard(
                title = "Strongest Satellite Signal",
                value = strongestSignal?.let {

                    String.format(
                        Locale.US,
                        "%.1f dB-Hz",
                        it
                    )

                } ?: "No data"
            )

            Text(
                text = "GNSS diagnostics do not identify the exact source of a fused location.",
                fontSize = 12.sp
            )

            bestLocation?.let { data ->

                HorizontalDivider()

                Text(
                    text = if (targetAchieved) {
                        "Accepted Location"
                    } else {
                        "Best Observed Location"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                AccuracyInfoCard(
                    title = "Latitude",
                    value = "${data.latitude}"
                )

                AccuracyInfoCard(
                    title = "Longitude",
                    value = "${data.longitude}"
                )

                AccuracyInfoCard(
                    title = "Best Horizontal Accuracy",
                    value = formatAccuracy(data.accuracy)
                )

                AccuracyInfoCard(
                    title = "Location Timestamp",
                    value = DateFormat.getDateTimeInstance()
                        .format(Date(data.timestamp))
                )

                if (!targetAchieved) {

                    Text(
                        text = "This reading did not meet the accuracy target. It may no longer represent the current location.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private fun formatAccuracy(value: Float): String {

    return String.format(
        Locale.US,
        "%.2f m",
        value
    )
}

@Composable
private fun AccuracyInfoCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {

    Card(modifier = modifier) {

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