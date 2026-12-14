package com.example.epspaymentdemo.gps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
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
import java.text.DateFormat
import java.util.Date

@Composable
fun GpsLocationScreen() {

    val context = LocalContext.current

    val locationManager = remember(context) {
        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    var gpsLocation by remember {
        mutableStateOf<GpsLocation?>(null)
    }

    var status by remember {
        mutableStateOf("Ready to get location")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var cancellationSignal by remember {
        mutableStateOf<CancellationSignal?>(null)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->

            status = if (
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
            ) {
                "Precise Location Granted"
            } else {
                "Precise Location Permission Required"
            }
        }

    DisposableEffect(Unit) {
        onDispose {
            cancellationSignal?.cancel()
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

            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Text(
                text = "GPS Tracking",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Lesson 04 — LocationManager"
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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

                    val permission =
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )

                    if (
                        permission != PackageManager.PERMISSION_GRANTED
                    ) {

                        status = "Precise Location Permission Required"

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
                        !locationManager.isProviderEnabled(
                            LocationManager.GPS_PROVIDER
                        )
                    ) {

                        status = "GPS Provider is disabled or unavailable"

                    } else {

                        isLoading = true
                        status = "Searching for GPS Location..."

                        val signal = CancellationSignal()
                        cancellationSignal = signal

                        try {

                            LocationManagerCompat.getCurrentLocation(
                                locationManager,
                                LocationManager.GPS_PROVIDER,
                                signal,
                                ContextCompat.getMainExecutor(context)
                            ) { location ->

                                if (!signal.isCanceled) {

                                    isLoading = false
                                    cancellationSignal = null

                                    if (location != null) {

                                        gpsLocation = GpsLocation(
                                            latitude = location.latitude,
                                            longitude = location.longitude,
                                            accuracy = location.accuracy,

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

                                    } else {

                                        status = "Location unavailable. Try outdoors."
                                    }
                                }
                            }

                        } catch (e: SecurityException) {

                            isLoading = false
                            cancellationSignal = null
                            status = "Location Permission Required"

                        } catch (e: IllegalArgumentException) {

                            isLoading = false
                            cancellationSignal = null
                            status = "GPS Provider unavailable"
                        }
                    }
                }
            ) {

                Text(
                    if (isLoading)
                        "Getting Location..."
                    else
                        "Get Current Location"
                )
            }

            if (isLoading) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        cancellationSignal?.cancel()
                        cancellationSignal = null
                        isLoading = false
                        status = "Location Request Cancelled"
                    }
                ) {
                    Text("Cancel")
                }
            }

            gpsLocation?.let { data ->

                LocationDataCard(
                    "Latitude",
                    "${data.latitude}"
                )

                LocationDataCard(
                    "Longitude",
                    "${data.longitude}"
                )

                LocationDataCard(
                    "Accuracy",
                    "${data.accuracy} m"
                )

                LocationDataCard(
                    "Altitude",
                    data.altitude?.let {
                        "$it m"
                    } ?: "Unavailable"
                )

                LocationDataCard(
                    "Speed",
                    data.speed?.let {
                        "${it * 3.6f} km/h"
                    } ?: "Unavailable"
                )

                LocationDataCard(
                    "Bearing",
                    data.bearing?.let {
                        "$it°"
                    } ?: "Unavailable"
                )

                LocationDataCard(
                    "Timestamp",
                    DateFormat.getDateTimeInstance()
                        .format(Date(data.timestamp))
                )
            }
        }
    }
}

@Composable
private fun LocationDataCard(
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