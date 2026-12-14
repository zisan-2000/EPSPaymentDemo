package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

// Tracking Configuration

private const val LIVE_INTERVAL_MS = 2_000L
private const val LIVE_MAX_AGE_NS = 5_000_000_000L
private const val LIVE_TARGET_METERS = 5f
private const val LIVE_HISTORY_LIMIT = 500

// Individual Tracking Point

internal data class LiveTrackingPoint(

    val sequence: Int,

    val data: GpsLocation,

    val fixNanos: Long
)

internal class LiveTrackingEngine(
    context: Context
) {

    private val appContext =
        context.applicationContext

    private val fusedClient by lazy {

        LocationServices
            .getFusedLocationProviderClient(appContext)
    }

    private val locationManager =
        appContext.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

    // Tracking States

    var running by mutableStateOf(false)
        private set

    var status by mutableStateOf("Ready to start tracking")
        private set

    var validCount by mutableStateOf(0)
        private set

    var rejectedCount by mutableStateOf(0)
        private set

    var targetCount by mutableStateOf(0)
        private set

    var bestAccuracy by mutableStateOf<Float?>(null)
        private set

    var lastRejectedReason by mutableStateOf("None")
        private set

    // Tracking History

    private val points =
        mutableStateListOf<LiveTrackingPoint>()

    val history: List<LiveTrackingPoint>
        get() = points

    val latest: LiveTrackingPoint?
        get() = points.lastOrNull()

    // Session Timer

    private var startedAtNanos by mutableStateOf(0L)

    private var clockNanos by mutableStateOf(0L)

    val durationSeconds: Long
        get() = if (startedAtNanos == 0L) {

            0L

        } else {

            ((clockNanos - startedAtNanos) /
                    1_000_000_000L).coerceAtLeast(0L)
        }

    // Latest Location Age

    val locationAgeSeconds: Double?
        get() = latest?.let {

            (clockNanos - it.fixNanos)
                .coerceAtLeast(0L) / 1_000_000_000.0
        }

    // Update Status

    val freshnessStatus: String
        get() = when {

            !running && latest != null ->
                "Last session snapshot"

            !running ->
                "Not tracking"

            latest == null && durationSeconds >= 10L ->
                "No valid location received"

            latest == null ->
                "Waiting for first location"

            (locationAgeSeconds ?: 0.0) > 10.0 ->
                "Location updates delayed"

            (locationAgeSeconds ?: 0.0) > 5.0 ->
                "Location becoming stale"

            else ->
                "Receiving recent location"
        }

    private var activeCallback: LocationCallback? = null

    // Permission Check

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationEnabled(): Boolean {

        return LocationManagerCompat.isLocationEnabled(
            locationManager
        )
    }

    fun onPermissionResult() {

        status = if (hasFinePermission()) {

            "Permission granted. Start tracking."

        } else {

            "Precise Location Permission Required"
        }
    }

    // Start Tracking Session

    @SuppressLint("MissingPermission")
    fun start() {

        if (running) return

        if (!hasFinePermission()) {

            status = "Precise Location Permission Required"
            return
        }

        if (!isLocationEnabled()) {

            status = "Phone Location is OFF"
            return
        }

        if (
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(appContext)
            != ConnectionResult.SUCCESS
        ) {

            status = "Google Play Services unavailable"
            return
        }

        // Reset previous session

        clearHistory()

        startedAtNanos =
            SystemClock.elapsedRealtimeNanos()

        clockNanos = startedAtNanos

        status = "Starting tracking..."

        // Continuous Location Request

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            LIVE_INTERVAL_MS
        )
            .setMinUpdateIntervalMillis(
                LIVE_INTERVAL_MS
            )
            .setMinUpdateDistanceMeters(0f)
            .setMaxUpdateAgeMillis(0L)
            .setMaxUpdateDelayMillis(0L)
            .setWaitForAccurateLocation(false)
            .build()

        // Receive New Location Points

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                result: LocationResult
            ) {

                if (activeCallback !== this) return

                if (!hasFinePermission()) {

                    stop("Location permission removed")
                    return
                }

                if (!isLocationEnabled()) {

                    stop("Phone Location is OFF")
                    return
                }

                for (location in result.locations) {

                    if (activeCallback !== this) break

                    acceptLocation(location)
                }
            }
        }

        activeCallback = callback

        running = true

        try {

            fusedClient.requestLocationUpdates(
                request,
                callback,
                Looper.getMainLooper()

            ).addOnSuccessListener {

                if (activeCallback !== callback) {

                    removeCallback(callback)

                } else if (latest == null) {

                    status = "Tracking started"
                }

            }.addOnFailureListener { error ->

                if (activeCallback === callback) {

                    stop(
                        error.localizedMessage
                            ?: "Unable to start tracking"
                    )
                }

            }.addOnCanceledListener {

                if (activeCallback === callback) {

                    stop("Location request cancelled")
                }
            }

        } catch (e: SecurityException) {

            stop("Location Permission Required")

        } catch (e: RuntimeException) {

            stop("Unable to start tracking")
        }
    }

    // Validate Incoming Location

    private fun acceptLocation(
        location: Location
    ) {

        val now =
            SystemClock.elapsedRealtimeNanos()

        clockNanos = now

        val ageNanos =
            now - location.elapsedRealtimeNanos

        val reason = when {

            LocationCompat.isMock(location) ->
                "Mock location flagged"

            !location.hasAccuracy() ||
                    !location.accuracy.isFinite() ||
                    location.accuracy <= 0f ->
                "Invalid accuracy"

            location.latitude !in -90.0..90.0 ||
                    location.longitude !in -180.0..180.0 ->
                "Invalid coordinates"

            location.elapsedRealtimeNanos <= 0L ||
                    ageNanos < 0L ->
                "Invalid timestamp"

            location.elapsedRealtimeNanos < startedAtNanos ->
                "Location is older than session"

            ageNanos > LIVE_MAX_AGE_NS ->
                "Stale location"

            location.elapsedRealtimeNanos <=
                    (latest?.fixNanos ?: 0L) ->
                "Duplicate or out-of-order location"

            else -> null
        }

        if (reason != null) {

            rejectedCount++

            lastRejectedReason = reason

            return
        }

        // Convert to existing Location Data Model

        val data = GpsLocation(

            latitude = location.latitude,

            longitude = location.longitude,

            accuracy = location.accuracy,

            altitude = if (location.hasAltitude())
                location.altitude else null,

            speed = if (location.hasSpeed())
                location.speed else null,

            bearing = if (location.hasBearing())
                location.bearing else null,

            timestamp = location.time
        )

        validCount++

        // Count readings meeting the 5-meter target

        if (data.accuracy <= LIVE_TARGET_METERS) {

            targetCount++
        }

        // Best reported accuracy

        val previousBest = bestAccuracy

        if (
            previousBest == null ||
            data.accuracy < previousBest
        ) {

            bestAccuracy = data.accuracy
        }

        // Create Tracking Point

        val point = LiveTrackingPoint(

            sequence = validCount,

            data = data,

            fixNanos = location.elapsedRealtimeNanos
        )

        // Bounded In-Memory History

        points.add(point)

        if (points.size > LIVE_HISTORY_LIMIT) {

            points.removeAt(0)
        }

        status = "Tracking active"
    }

    // Update Timer and Check Device State

    fun tick() {

        if (!running) return

        clockNanos =
            SystemClock.elapsedRealtimeNanos()

        if (!hasFinePermission()) {

            stop("Location permission removed")
            return
        }

        if (!isLocationEnabled()) {

            stop("Phone Location is OFF")
        }
    }

    // Remove Registered Callback

    private fun removeCallback(
        callback: LocationCallback
    ) {

        runCatching {

            fusedClient.removeLocationUpdates(callback)
                .addOnFailureListener { error ->

                    Log.w(
                        "LiveTracking",
                        "Unable to remove callback",
                        error
                    )
                }

        }.onFailure { error ->

            Log.w(
                "LiveTracking",
                "Location cleanup failed",
                error
            )
        }
    }

    // Stop Tracking Session

    fun stop(
        message: String = "Tracking stopped"
    ) {

        val callback = activeCallback ?: return

        activeCallback = null

        running = false

        clockNanos =
            SystemClock.elapsedRealtimeNanos()

        removeCallback(callback)

        status = message
    }

    // Clear Previous Session

    fun clearHistory() {

        if (running) return

        points.clear()

        validCount = 0
        rejectedCount = 0
        targetCount = 0

        bestAccuracy = null

        lastRejectedReason = "None"

        startedAtNanos = 0L
        clockNanos = 0L

        status = "Ready to start tracking"
    }
}