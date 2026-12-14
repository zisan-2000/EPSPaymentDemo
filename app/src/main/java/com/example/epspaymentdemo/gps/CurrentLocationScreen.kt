package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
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
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.text.DateFormat
import java.util.Date
import java.util.Locale

// Request Configuration

private const val REQUEST_DURATION_MS = 30_000L
private const val QUALITY_MAX_AGE_NS = 5_000_000_000L
private const val QUALITY_TARGET_METERS = 5f

// Request Modes

private enum class CurrentRequestMode(
    val label: String,
    val maxCacheAgeMillis: Long
) {

    SMART(
        "Smart Mode",
        5_000L
    ),

    FRESH_ONLY(
        "Fresh Only Mode",
        0L
    )
}

// Location Result Model

private data class CurrentRequestResult(

    val data: GpsLocation,

    val mode: CurrentRequestMode,

    val responseMillis: Long,

    val ageNanos: Long?,

    val provider: String,

    val fixTiming: String,

    val permission: String,

    val isMock: Boolean,

    val qualityPassed: Boolean
)

@SuppressLint("MissingPermission")
@Composable
fun CurrentLocationScreen() {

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

    var status by remember {

        mutableStateOf("Ready to request location")
    }

    var selectedMode by remember {

        mutableStateOf(CurrentRequestMode.SMART)
    }

    var locationResult by remember {

        mutableStateOf<CurrentRequestResult?>(null)
    }

    var activeRequest by remember {

        mutableStateOf<CancellationTokenSource?>(null)
    }

    val isLoading = activeRequest != null

    // Check Location Permissions

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCoarsePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            status = when {

                hasFinePermission() ->
                    "Precise permission granted. Try again."

                hasCoarsePermission() ->
                    "Approximate permission granted. Try again."

                else ->
                    "Location Permission Denied"
            }
        }

    // Cancel Current Request

    fun cancelRequest(message: String) {

        val request = activeRequest ?: return

        activeRequest = null

        request.cancel()

        status = message
    }

    // Stop Request in Background

    DisposableEffect(lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                if (event == Lifecycle.Event.ON_STOP) {

                    cancelRequest(
                        "Request stopped in background"
                    )
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            cancelRequest("Request cancelled")
        }
    }

    // Main Location Request Function

    fun requestCurrentLocation(
        mode: CurrentRequestMode
    ) {

        if (activeRequest != null) return

        locationResult = null

        selectedMode = mode

        val finePermission = hasFinePermission()

        val coarsePermission = hasCoarsePermission()

        // Permission Validation

        if (!finePermission && !coarsePermission) {

            status = "Location Permission Required"

            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )

            return
        }

        // Check Phone Location

        if (!LocationManagerCompat.isLocationEnabled(
                locationManager
            )
        ) {

            status = "Phone Location is OFF"

            return
        }

        // Check Google Play Services

        if (
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context)
            != ConnectionResult.SUCCESS
        ) {

            status = "Google Play Services unavailable"

            return
        }

        // Create Cancellation Token

        val tokenSource = CancellationTokenSource()

        activeRequest = tokenSource

        status = "Requesting ${mode.label}..."

        val startedAt =
            SystemClock.elapsedRealtimeNanos()

        try {

            // Build Current Location Request

            val request = CurrentLocationRequest.Builder()

                .setPriority(
                    Priority.PRIORITY_HIGH_ACCURACY
                )

                .setMaxUpdateAgeMillis(
                    mode.maxCacheAgeMillis
                )

                .setDurationMillis(
                    REQUEST_DURATION_MS
                )

                .setGranularity(
                    Granularity.GRANULARITY_PERMISSION_LEVEL
                )

                .build()

            // Execute Location Request

            fusedClient.getCurrentLocation(
                request,
                tokenSource.token
            ).addOnCompleteListener { task ->

                // Ignore old or cancelled requests

                if (activeRequest !== tokenSource) {

                    return@addOnCompleteListener
                }

                activeRequest = null

                val receivedAt =
                    SystemClock.elapsedRealtimeNanos()

                val responseMillis =
                    (receivedAt - startedAt) / 1_000_000L

                when {

                    task.isCanceled -> {

                        status = "Request Cancelled"
                    }

                    !task.isSuccessful -> {

                        status = task.exception
                            ?.localizedMessage
                            ?: "Location Request Failed"
                    }

                    else -> {

                        val location = task.result

                        if (location == null) {

                            status =
                                "No location available within request time"

                            return@addOnCompleteListener
                        }

                        if (
                            !hasFinePermission() &&
                            !hasCoarsePermission()
                        ) {

                            status = "Location permission removed"

                            return@addOnCompleteListener
                        }

                        // Calculate Location Age

                        val fixTime =
                            location.elapsedRealtimeNanos

                        val ageNanos =
                            if (
                                fixTime > 0L &&
                                fixTime <= receivedAt
                            ) {

                                receivedAt - fixTime

                            } else {

                                null
                            }

                        // Compare Fix Time With Request Start

                        val fixTiming = when {

                            ageNanos == null ->
                                "Unknown"

                            fixTime < startedAt ->
                                "Before request"

                            else ->
                                "During request"
                        }

                        // Accuracy Validation

                        val accuracyValid =
                            location.hasAccuracy() &&
                                    location.accuracy.isFinite() &&
                                    location.accuracy > 0f

                        val accuracyPassed =
                            accuracyValid &&
                                    location.accuracy <=
                                    QUALITY_TARGET_METERS

                        val freshnessPassed =
                            ageNanos != null &&
                                    ageNanos <= QUALITY_MAX_AGE_NS

                        val coordinatesValid =
                            location.latitude in -90.0..90.0 &&
                                    location.longitude in -180.0..180.0

                        val isMock =
                            LocationCompat.isMock(location)

                        val precisePermission =
                            finePermission && hasFinePermission()

                        // Final Quality Validation

                        val qualityPassed =
                            accuracyPassed &&
                                    freshnessPassed &&
                                    coordinatesValid &&
                                    precisePermission &&
                                    !isMock

                        // Convert Android Location
                        // To Our GpsLocation Model

                        val data = GpsLocation(

                            latitude = location.latitude,

                            longitude = location.longitude,

                            accuracy = if (accuracyValid) {
                                location.accuracy
                            } else {
                                Float.NaN
                            },

                            altitude = if (
                                location.hasAltitude()
                            ) location.altitude else null,

                            speed = if (
                                location.hasSpeed()
                            ) location.speed else null,

                            bearing = if (
                                location.hasBearing()
                            ) location.bearing else null,

                            timestamp = location.time
                        )

                        locationResult = CurrentRequestResult(

                            data = data,

                            mode = mode,

                            responseMillis = responseMillis,

                            ageNanos = ageNanos,

                            provider =
                                location.provider ?: "Unknown",

                            fixTiming = fixTiming,

                            permission = if (precisePermission) {
                                "Precise"
                            } else {
                                "Approximate"
                            },

                            isMock = isMock,

                            qualityPassed = qualityPassed
                        )

                        status = if (qualityPassed) {

                            "Location Found — Quality Target Met"

                        } else {

                            "Location Found — Quality Target Not Met"
                        }
                    }
                }
            }

        } catch (e: SecurityException) {

            cancelRequest("Location Permission Required")

        } catch (e: RuntimeException) {

            cancelRequest("Unable to request location")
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
                text = "Lesson 07 — Current Location Request"
            )

            CurrentInfoCard(
                title = "Location Status",
                value = status
            )

            CurrentInfoCard(
                title = "Request Mode",
                value = selectedMode.label
            )

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                CurrentInfoCard(
                    title = "Max Cache Age",
                    value =
                        "${selectedMode.maxCacheAgeMillis / 1000} sec",
                    modifier = Modifier.weight(1f)
                )

                CurrentInfoCard(
                    title = "Request Duration",
                    value = "30 sec",
                    modifier = Modifier.weight(1f)
                )
            }

            CurrentInfoCard(
                title = "Accuracy Target",
                value = "5.00 m or better"
            )

            // Smart Mode Button

            Button(

                enabled = !isLoading,

                onClick = {

                    requestCurrentLocation(
                        CurrentRequestMode.SMART
                    )
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)

            ) {

                Text("Get Smart Location")
            }

            // Fresh Only Mode Button

            OutlinedButton(

                enabled = !isLoading,

                onClick = {

                    requestCurrentLocation(
                        CurrentRequestMode.FRESH_ONLY
                    )
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)

            ) {

                Text("Get Fresh Location")
            }

            // Loading and Cancellation

            if (isLoading) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(

                    onClick = {

                        cancelRequest(
                            "Request Cancelled"
                        )
                    },

                    modifier = Modifier.fillMaxWidth()

                ) {

                    Text("Cancel Request")
                }
            }

            // Location Result

            locationResult?.let { result ->

                val data = result.data

                HorizontalDivider()

                Text(
                    text = "Location Result",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    CurrentInfoCard(
                        title = "Response Time",
                        value = "${result.responseMillis} ms",
                        modifier = Modifier.weight(1f)
                    )

                    CurrentInfoCard(
                        title = "Location Age",
                        value = result.ageNanos?.let {

                            String.format(
                                Locale.US,
                                "%.2f sec",
                                it / 1_000_000_000.0
                            )

                        } ?: "Unknown",

                        modifier = Modifier.weight(1f)
                    )
                }

                CurrentInfoCard(
                    title = "Fix Timestamp Relative to Request",
                    value = result.fixTiming
                )

                CurrentInfoCard(
                    title = "Freshness at Receipt",
                    value = when {

                        result.ageNanos == null ->
                            "Unknown"

                        result.ageNanos <= QUALITY_MAX_AGE_NS ->
                            "Recent"

                        else ->
                            "Not Recent"
                    }
                )

                CurrentInfoCard(
                    title = "Latitude",
                    value = "${data.latitude}"
                )

                CurrentInfoCard(
                    title = "Longitude",
                    value = "${data.longitude}"
                )

                CurrentInfoCard(
                    title = "Accuracy",
                    value = if (data.accuracy.isFinite()) {

                        String.format(
                            Locale.US,
                            "%.2f m",
                            data.accuracy
                        )

                    } else {

                        "Unavailable"
                    }
                )

                CurrentInfoCard(
                    title = "Location Provider",
                    value = result.provider
                )

                CurrentInfoCard(
                    title = "Permission Level",
                    value = result.permission
                )

                CurrentInfoCard(
                    title = "Mock Location Flag",
                    value = if (result.isMock) {
                        "Detected"
                    } else {
                        "Not flagged"
                    }
                )

                CurrentInfoCard(
                    title = "Location Timestamp",
                    value = DateFormat.getDateTimeInstance()
                        .format(Date(data.timestamp))
                )

                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Column(
                        modifier = Modifier.padding(20.dp),

                        verticalArrangement =
                            Arrangement.spacedBy(8.dp)
                    ) {

                        Text("Quality Target at Receipt")

                        Text(
                            text = if (result.qualityPassed) {

                                "PASSED"

                            } else {

                                "NOT PASSED"
                            },

                            fontSize = 22.sp,

                            fontWeight = FontWeight.Bold,

                            color = if (result.qualityPassed) {

                                MaterialTheme.colorScheme.primary

                            } else {

                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }

                Text(
                    text = "This result is a single location snapshot. " +
                            "Freshness does not guarantee accuracy.",
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CurrentInfoCard(

    title: String,

    value: String,

    modifier: Modifier = Modifier.fillMaxWidth()

) {

    Card(
        modifier = modifier
    ) {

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