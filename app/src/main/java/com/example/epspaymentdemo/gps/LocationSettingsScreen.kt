package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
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
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

private enum class SettingsPhase {

    IDLE,
    CHECKING,
    DIALOG,
    FETCHING
}

@SuppressLint("MissingPermission")
@Composable
fun LocationSettingsScreen() {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    // Android Location Manager

    val locationManager = remember(context) {

        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    // Google Location Settings Client

    val settingsClient = remember(context) {

        LocationServices.getSettingsClient(context)
    }

    // Google Fused Location Client

    val fusedClient = remember(context) {

        LocationServices
            .getFusedLocationProviderClient(context)
    }

    // UI States

    var locationEnabled by remember {

        mutableStateOf(
            LocationManagerCompat.isLocationEnabled(
                locationManager
            )
        )
    }

    var status by remember {

        mutableStateOf("Ready to check location settings")
    }

    var settingsStatus by remember {

        mutableStateOf("Not checked")
    }

    var dialogResult by remember {

        mutableStateOf("Not requested")
    }

    var phase by remember {

        mutableStateOf(SettingsPhase.IDLE)
    }

    var gpsLocation by remember {

        mutableStateOf<GpsLocation?>(null)
    }

    var qualityPassed by remember {

        mutableStateOf(false)
    }

    var requestId by remember {

        mutableStateOf(0L)
    }

    var activeToken by remember {

        mutableStateOf<CancellationTokenSource?>(null)
    }

    val isBusy = phase != SettingsPhase.IDLE

    // Check Precise Location Permission

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Refresh Location ON/OFF State

    fun refreshLocationSwitch() {

        locationEnabled =
            LocationManagerCompat.isLocationEnabled(
                locationManager
            )
    }

    // Cancel Pending Work

    fun cancelPending(message: String) {

        requestId++

        val token = activeToken

        activeToken = null

        token?.cancel()

        phase = SettingsPhase.IDLE

        status = message
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            status = if (hasFinePermission()) {

                "Precise permission granted. Try again."

            } else {

                "Precise Location Permission Required"
            }
        }

    // Get Location After Settings Validation

    fun getLocation(id: Long) {

        if (id != requestId) return

        refreshLocationSwitch()

        if (!hasFinePermission()) {

            cancelPending("Location Permission Required")

            return
        }

        if (!locationEnabled) {

            cancelPending("Phone Location is OFF")

            return
        }

        phase = SettingsPhase.FETCHING

        status = "Getting fresh location..."

        val token = CancellationTokenSource()

        activeToken = token

        try {

            val request = CurrentLocationRequest.Builder()

                .setPriority(
                    Priority.PRIORITY_HIGH_ACCURACY
                )

                .setMaxUpdateAgeMillis(0L)

                .setDurationMillis(30_000L)

                .build()

            fusedClient.getCurrentLocation(
                request,
                token.token
            ).addOnCompleteListener { task ->

                if (
                    id != requestId ||
                    activeToken !== token
                ) {

                    return@addOnCompleteListener
                }

                activeToken = null

                phase = SettingsPhase.IDLE

                refreshLocationSwitch()

                when {

                    !hasFinePermission() -> {

                        status = "Location Permission Removed"
                    }

                    !locationEnabled -> {

                        status = "Phone Location is OFF"
                    }

                    task.isCanceled -> {

                        status = "Location Request Cancelled"
                    }

                    !task.isSuccessful -> {

                        status = task.exception
                            ?.localizedMessage
                            ?: "Location Request Failed"
                    }

                    else -> {

                        val location = task.result

                        if (location == null) {

                            status = "Location Unavailable"

                            return@addOnCompleteListener
                        }

                        val validAccuracy =
                            location.hasAccuracy() &&
                                    location.accuracy.isFinite() &&
                                    location.accuracy > 0f

                        val ageNanos =
                            SystemClock.elapsedRealtimeNanos() -
                                    location.elapsedRealtimeNanos

                        qualityPassed =
                            validAccuracy &&
                                    location.accuracy <= 5f &&
                                    ageNanos in 0L..5_000_000_000L &&
                                    location.latitude in -90.0..90.0 &&
                                    location.longitude in -180.0..180.0 &&
                                    !LocationCompat.isMock(location)

                        gpsLocation = GpsLocation(

                            latitude = location.latitude,

                            longitude = location.longitude,

                            accuracy = if (validAccuracy)
                                location.accuracy
                            else
                                Float.NaN,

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

                        status = "Location Found"
                    }
                }
            }

        } catch (e: SecurityException) {

            cancelPending("Location Permission Required")

        } catch (e: RuntimeException) {

            cancelPending("Unable to request location")
        }
    }

    // Check Location Settings

    fun checkSettings(
        resolve: ((ResolvableApiException) -> Unit)? = null
    ) {

        if (phase != SettingsPhase.IDLE) return

        gpsLocation = null

        qualityPassed = false

        refreshLocationSwitch()

        if (!hasFinePermission()) {

            status = "Precise Location Permission Required"

            return
        }

        if (
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(context)
            != ConnectionResult.SUCCESS
        ) {

            status = "Google Play Services unavailable"

            settingsStatus = "Check unavailable"

            return
        }

        phase = SettingsPhase.CHECKING

        status = "Checking location settings..."

        settingsStatus = "Checking..."

        val id = ++requestId

        try {

            // Define Location Requirements

            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                1000L
            ).build()

            // Build Settings Request

            val settingsRequest =
                LocationSettingsRequest.Builder()

                    .addLocationRequest(locationRequest)

                    .setAlwaysShow(true)

                    .build()

            // Check Device Settings

            settingsClient.checkLocationSettings(
                settingsRequest

            ).addOnSuccessListener {

                if (id != requestId) {

                    return@addOnSuccessListener
                }

                refreshLocationSwitch()

                settingsStatus = "All requirements satisfied"

                // Automatically get location

                getLocation(id)

            }.addOnFailureListener { error ->

                if (id != requestId) {

                    return@addOnFailureListener
                }

                refreshLocationSwitch()

                settingsStatus = "Requirements not satisfied"

                if (
                    error is ResolvableApiException &&
                    resolve != null
                ) {

                    phase = SettingsPhase.DIALOG

                    dialogResult = "Waiting for user"

                    status = "Location settings change required"

                    try {

                        resolve(error)

                    } catch (e: Exception) {

                        phase = SettingsPhase.IDLE

                        dialogResult = "Unable to open dialog"

                        status = "Please open Location Settings"
                    }

                } else {

                    phase = SettingsPhase.IDLE

                    status = "Please check device Location Settings"
                }

            }.addOnCanceledListener {

                if (id == requestId) {

                    cancelPending("Settings Check Cancelled")
                }
            }

        } catch (e: RuntimeException) {

            cancelPending("Unable to check location settings")
        }
    }

    // System Settings Dialog Launcher

    val settingsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->

            if (phase == SettingsPhase.DIALOG) {

                phase = SettingsPhase.IDLE

                refreshLocationSwitch()

                if (result.resultCode == Activity.RESULT_OK) {

                    dialogResult = "Accepted"

                    status = "Verifying updated settings..."

                    // Recheck before collecting location.
                    // Do not automatically show another dialog.

                    checkSettings()

                } else {

                    dialogResult = "Cancelled or not completed"

                    settingsStatus = "Recheck required"

                    status = "Location settings change not completed"
                }
            }
        }

    // Lifecycle Management

    DisposableEffect(lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                when (event) {

                    Lifecycle.Event.ON_RESUME -> {

                        refreshLocationSwitch()
                    }

                    Lifecycle.Event.ON_STOP -> {

                        if (
                            phase == SettingsPhase.CHECKING ||
                            phase == SettingsPhase.FETCHING
                        ) {

                            cancelPending(
                                "Request stopped in background"
                            )
                        }
                    }

                    else -> Unit
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            requestId++

            activeToken?.cancel()

            activeToken = null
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
                text = "Lesson 08 — Location Settings API"
            )

            SettingsInfoCard(
                title = "Phone Location",
                value = if (locationEnabled) "ON" else "OFF"
            )

            SettingsInfoCard(
                title = "Location Status",
                value = status
            )

            SettingsInfoCard(
                title = "Settings Validation",
                value = settingsStatus
            )

            SettingsInfoCard(
                title = "System Dialog Result",
                value = dialogResult
            )

            // Main Button

            Button(

                enabled = !isBusy,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),

                onClick = {

                    dialogResult = "Not requested"

                    if (!hasFinePermission()) {

                        gpsLocation = null

                        status =
                            "Precise Location Permission Required"

                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )

                    } else {

                        checkSettings { exception ->

                            val intentSender =
                                IntentSenderRequest.Builder(
                                    exception.resolution
                                ).build()

                            settingsLauncher.launch(
                                intentSender
                            )
                        }
                    }
                }

            ) {

                Text("Check Settings & Get Location")
            }

            // Refresh Button

            OutlinedButton(

                enabled = !isBusy,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    refreshLocationSwitch()

                    settingsStatus = "Recheck required"
                }

            ) {

                Text("Refresh Location Status")
            }

            // Manual Settings Fallback

            OutlinedButton(

                enabled = !isBusy,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    try {

                        context.startActivity(
                            Intent(
                                Settings.ACTION_LOCATION_SOURCE_SETTINGS
                            )
                        )

                    } catch (e: Exception) {

                        status = "Unable to open Location Settings"
                    }
                }

            ) {

                Text("Open Location Settings")
            }

            // Loading and Cancellation

            if (
                phase == SettingsPhase.CHECKING ||
                phase == SettingsPhase.FETCHING
            ) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(

                    modifier = Modifier.fillMaxWidth(),

                    onClick = {

                        cancelPending("Request Cancelled")
                    }

                ) {

                    Text("Cancel Request")
                }
            }

            // Location Result

            gpsLocation?.let { data ->

                HorizontalDivider()

                Text(
                    text = "Location Result",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                SettingsInfoCard(
                    title = "Latitude",
                    value = "${data.latitude}"
                )

                SettingsInfoCard(
                    title = "Longitude",
                    value = "${data.longitude}"
                )

                SettingsInfoCard(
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

                SettingsInfoCard(
                    title = "Quality Target at Receipt",
                    value = if (qualityPassed) {

                        "PASSED"

                    } else {

                        "NOT PASSED"
                    }
                )

                Text(
                    text = "Location settings satisfied does not " +
                            "guarantee 5-meter accuracy. " +
                            "This is a single location snapshot.",
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsInfoCard(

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