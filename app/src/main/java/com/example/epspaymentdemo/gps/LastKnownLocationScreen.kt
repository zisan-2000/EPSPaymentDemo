package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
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
import com.google.android.gms.location.LocationServices
import java.text.DateFormat
import java.util.Date
import java.util.Locale

// Cached Location Information

private data class CachedLocationResult(

    val location: GpsLocation,

    val ageMillis: Long?,

    val responseMillis: Long,

    val provider: String,

    val isMock: Boolean
)

@SuppressLint("MissingPermission")
@Composable
fun LastKnownLocationScreen() {

    val context = LocalContext.current

    val fusedClient = remember(context) {

        LocationServices
            .getFusedLocationProviderClient(context)
    }

    // UI States

    var cachedResult by remember {
        mutableStateOf<CachedLocationResult?>(null)
    }

    var status by remember {
        mutableStateOf("Ready to check location cache")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var requestVersion by remember {
        mutableStateOf(0)
    }

    // Ignore pending results after leaving the screen

    DisposableEffect(Unit) {

        onDispose {
            requestVersion++
        }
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

                    "Precise permission granted. Try again."

                permissions[
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ] == true ->

                    "Approximate permission granted. Try again."

                else ->

                    "Location permission denied"
            }
        }

    // Read Last Known Location

    fun getLastKnownLocation() {

        if (isLoading) return

        cachedResult = null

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

            return
        }

        isLoading = true

        status = "Checking location cache..."

        val currentRequest = ++requestVersion

        val startTime =
            SystemClock.elapsedRealtime()

        try {

            // Read cached location

            fusedClient.lastLocation
                .addOnCompleteListener { task ->

                    if (currentRequest != requestVersion) {
                        return@addOnCompleteListener
                    }

                    val responseTime =
                        SystemClock.elapsedRealtime() -
                                startTime

                    isLoading = false

                    if (task.isCanceled) {

                        status = "Request cancelled"

                    } else if (!task.isSuccessful) {

                        status = task.exception
                            ?.localizedMessage
                            ?: "Unable to read location cache"

                    } else {

                        val location = task.result

                        if (location == null) {

                            status = "No Cached Location Available"

                        } else {

                            // Calculate location age

                            val now =
                                SystemClock.elapsedRealtimeNanos()

                            val fixTime =
                                location.elapsedRealtimeNanos

                            val ageMillis =
                                if (
                                    fixTime > 0L &&
                                    fixTime <= now
                                ) {

                                    (now - fixTime) / 1_000_000L

                                } else {

                                    null
                                }

                            val data = GpsLocation(

                                latitude = location.latitude,

                                longitude = location.longitude,

                                accuracy = if (
                                    location.hasAccuracy()
                                ) location.accuracy
                                else Float.NaN,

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

                            cachedResult = CachedLocationResult(

                                location = data,

                                ageMillis = ageMillis,

                                responseMillis = responseTime,

                                provider =
                                    location.provider ?: "Unknown",

                                isMock =
                                    LocationCompat.isMock(location)
                            )

                            status = "Cached Location Found"
                        }
                    }
                }

        } catch (e: SecurityException) {

            isLoading = false

            status = "Location Permission Required"

        } catch (e: RuntimeException) {

            isLoading = false

            status = "Unable to read location cache"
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
                text = "Lesson 06 — Last Known Location"
            )

            CacheInfoCard(
                title = "Location Status",
                value = status
            )

            Button(

                enabled = !isLoading,

                onClick = {
                    getLastKnownLocation()
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)

            ) {

                Text(
                    if (isLoading)
                        "Checking Cache..."
                    else
                        "Get Last Known Location"
                )
            }

            if (isLoading) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            cachedResult?.let { result ->

                val data = result.location

                val age = result.ageMillis

                val freshness = when {

                    age == null -> "Unknown Age"

                    age <= 5_000L -> "Recent"

                    age <= 60_000L -> "Aging"

                    else -> "Stale"
                }

                val accuracyValid =
                    data.accuracy.isFinite() &&
                            data.accuracy > 0f

                val qualityPassed =
                    accuracyValid &&
                            data.accuracy <= 5f &&
                            age != null &&
                            age <= 5_000L &&
                            !result.isMock

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {

                    CacheInfoCard(
                        title = "Response Time",
                        value = "${result.responseMillis} ms",
                        modifier = Modifier.weight(1f)
                    )

                    CacheInfoCard(
                        title = "Location Age",
                        value = age?.let {

                            String.format(
                                Locale.US,
                                "%.2f sec",
                                it / 1000.0
                            )

                        } ?: "Unknown",
                        modifier = Modifier.weight(1f)
                    )
                }

                CacheInfoCard(
                    title = "Freshness at Receipt",
                    value = freshness
                )

                CacheInfoCard(
                    title = "Latitude",
                    value = "${data.latitude}"
                )

                CacheInfoCard(
                    title = "Longitude",
                    value = "${data.longitude}"
                )

                CacheInfoCard(
                    title = "Accuracy",
                    value = if (accuracyValid) {

                        String.format(
                            Locale.US,
                            "%.2f m",
                            data.accuracy
                        )

                    } else {

                        "Unavailable"
                    }
                )

                CacheInfoCard(
                    title = "Location Provider",
                    value = result.provider
                )

                CacheInfoCard(
                    title = "Original Location Time",
                    value = DateFormat.getDateTimeInstance()
                        .format(Date(data.timestamp))
                )

                CacheInfoCard(
                    title = "Mock Location Flag",
                    value = if (result.isMock)
                        "Detected"
                    else
                        "Not flagged"
                )

                CacheInfoCard(
                    title = "Quality Target at Receipt",
                    value = if (qualityPassed)
                        "PASSED"
                    else
                        "NOT PASSED"
                )

                Text(
                    text = "This is a cached location snapshot. " +
                            "It is not guaranteed to represent " +
                            "your current position.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CacheInfoCard(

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