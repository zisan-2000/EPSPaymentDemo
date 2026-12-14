package com.example.epspaymentdemo.gps

import android.Manifest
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
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.text.DateFormat
import java.util.Date

@Composable
fun FusedLocationScreen() {

    val context = LocalContext.current

    // Google Fused Location Client

    val fusedLocationClient = remember(context) {

        LocationServices
            .getFusedLocationProviderClient(context)
    }

    // Android Location Manager

    val locationManager = remember(context) {

        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    // UI States

    var gpsLocation by remember {
        mutableStateOf<GpsLocation?>(null)
    }

    var status by remember {
        mutableStateOf("Ready to get location")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var locationAge by remember {
        mutableStateOf(0L)
    }

    var activeRequest by remember {
        mutableStateOf<CancellationTokenSource?>(null)
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            status = when {

                permissions[
                    Manifest.permission.ACCESS_FINE_LOCATION
                ] == true ->
                    "Precise Location Granted. Try again."

                permissions[
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ] == true ->
                    "Approximate Location Granted. Try again."

                else ->
                    "Location Permission Denied"
            }
        }

    // Cancel request when leaving the screen

    DisposableEffect(Unit) {

        onDispose {
            val request = activeRequest
            activeRequest = null
            request?.cancel()
        }
    }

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
                text = "Lesson 05 — Fused Location"
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    Text("Location Status")

                    Text(
                        text = status,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Button(

                enabled = !isLoading,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    gpsLocation = null

                    // Check permissions

                    val finePermission =
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                    val coarsePermission =
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                    if (!finePermission && !coarsePermission) {

                        status = "Location Permission Required"

                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )

                    } else if (
                        !LocationManagerCompat.isLocationEnabled(
                            locationManager
                        )
                    ) {

                        status = "Phone Location is OFF"

                    } else if (
                        GoogleApiAvailability.getInstance()
                            .isGooglePlayServicesAvailable(context)
                        != ConnectionResult.SUCCESS
                    ) {

                        status = "Google Play Services unavailable"

                    } else {

                        isLoading = true

                        status = "Searching for location..."

                        val request =
                            CancellationTokenSource()

                        activeRequest = request

                        try {

                            fusedLocationClient.getCurrentLocation(

                                Priority.PRIORITY_HIGH_ACCURACY,

                                request.token

                            ).addOnSuccessListener { location ->

                                if (activeRequest === request) {

                                    isLoading = false
                                    activeRequest = null

                                    if (location != null) {

                                        gpsLocation = GpsLocation(

                                            latitude =
                                                location.latitude,

                                            longitude =
                                                location.longitude,

                                            accuracy =
                                                if (location.hasAccuracy())
                                                    location.accuracy
                                                else
                                                    Float.NaN,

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

                                            timestamp =
                                                location.time
                                        )

                                        locationAge =
                                            (
                                                    (
                                                            SystemClock
                                                                .elapsedRealtimeNanos() -
                                                                    location.elapsedRealtimeNanos
                                                            ) / 1_000_000_000L
                                                    ).coerceAtLeast(0L)

                                        status = if (finePermission) {
                                            "Location Found"
                                        } else {
                                            "Approximate Location Found"
                                        }

                                    } else {

                                        status = "Location unavailable. Try again."
                                    }
                                }

                            }.addOnFailureListener { error ->

                                if (activeRequest === request) {

                                    activeRequest = null
                                    isLoading = false

                                    status = "Error: ${
                                        error.localizedMessage
                                            ?: "Location request failed"
                                    }"
                                }

                            }.addOnCanceledListener {

                                if (activeRequest === request) {

                                    activeRequest = null
                                    isLoading = false
                                    status = "Location Request Cancelled"
                                }
                            }

                        } catch (e: SecurityException) {

                            activeRequest = null
                            isLoading = false

                            status = "Location Permission Required"
                        }
                    }
                }
            ) {

                Text(
                    if (isLoading)
                        "Getting Location..."
                    else
                        "Get Fused Location"
                )
            }

            // Loading and cancellation

            if (isLoading) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(

                    modifier = Modifier.fillMaxWidth(),

                    onClick = {

                        val request = activeRequest

                        activeRequest = null

                        request?.cancel()

                        isLoading = false

                        status = "Location Request Cancelled"
                    }
                ) {

                    Text("Cancel")
                }
            }

            // Display real location data

            gpsLocation?.let { data ->

                FusedDataCard(
                    "Latitude",
                    "${data.latitude}"
                )

                FusedDataCard(
                    "Longitude",
                    "${data.longitude}"
                )

                FusedDataCard(
                    "Accuracy",
                    if (data.accuracy.isNaN())
                        "Unavailable"
                    else
                        "${data.accuracy} m"
                )

                FusedDataCard(
                    "Altitude",
                    data.altitude?.let {
                        "$it m"
                    } ?: "Unavailable"
                )

                FusedDataCard(
                    "Speed",
                    data.speed?.let {
                        "${it * 3.6f} km/h"
                    } ?: "Unavailable"
                )

                FusedDataCard(
                    "Bearing",
                    data.bearing?.let {
                        "$it°"
                    } ?: "Unavailable"
                )

                FusedDataCard(
                    "Timestamp",
                    DateFormat.getDateTimeInstance()
                        .format(Date(data.timestamp))
                )

                FusedDataCard(
                    "Location Age at Receipt",
                    "$locationAge seconds"
                )

                FusedDataCard(
                    "Location Method",
                    "Google Fused Location Provider"
                )
            }
        }
    }
}

@Composable
private fun FusedDataCard(
    title: String,
    value: String
) {

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                text = title,
                fontSize = 14.sp
            )

            Spacer(
                modifier = Modifier.height(6.dp)
            )

            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}