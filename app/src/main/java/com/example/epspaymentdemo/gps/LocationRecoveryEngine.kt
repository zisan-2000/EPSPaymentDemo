package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TARGET_ACCURACY = 5f
private const val MAX_AGE_NS = 5_000_000_000L
private const val ATTEMPT_TIMEOUT = 15_000L

// Error Classification

internal enum class RecoveryProblem(
    val message: String,
    val fatal: Boolean = false
) {

    PERMISSION_REQUIRED(
        "Precise location permission required", true
    ),

    LOCATION_DISABLED(
        "Phone location is OFF", true
    ),

    TIMEOUT("Location request timed out"),

    NO_FIX("No location fix available"),

    LOW_ACCURACY("Accuracy target not achieved"),

    STALE_LOCATION("Location is too old"),

    INVALID_LOCATION("Invalid location data"),

    MOCK_LOCATION("Mock location flagged", true),

    PROVIDER_UNAVAILABLE("Provider unavailable"),

    PROVIDER_ERROR("Location provider error")
}

// Location Source

private enum class RecoverySource(
    val label: String
) {

    FUSED("Fused Location"),

    NATIVE("Native GPS")
}

// Location Reading

internal data class RecoveryReading(

    val data: GpsLocation,

    val source: String,

    val ageMillis: Long
)

// Individual Attempt Result

private data class RecoveryAttempt(

    val reading: RecoveryReading? = null,

    val problem: RecoveryProblem? = null
)

// Final Recovery Result

internal data class RecoveryResult(

    val accepted: RecoveryReading? = null,

    val bestObserved: RecoveryReading? = null,

    val message: String
)

private data class FixResponse(
    val location: Location?
)

internal class LocationRecoveryEngine(
    context: Context
) {

    private val appContext =
        context.applicationContext

    private val manager =
        appContext.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

    // Permission Check

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Location ON/OFF Check

    fun isLocationEnabled(): Boolean {

        return LocationManagerCompat.isLocationEnabled(
            manager
        )
    }

    private fun checkPrerequisites(): RecoveryProblem? {

        return when {

            !hasFinePermission() ->
                RecoveryProblem.PERMISSION_REQUIRED

            !isLocationEnabled() ->
                RecoveryProblem.LOCATION_DISABLED

            else -> null
        }
    }

    private fun googleServicesAvailable(): Boolean {

        return GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(appContext) ==
                ConnectionResult.SUCCESS
    }

    // Main Recovery Workflow

    @SuppressLint("MissingPermission")
    suspend fun search(
        onLog: (String) -> Unit,
        onGnss: (String) -> Unit
    ): RecoveryResult {

        checkPrerequisites()?.let {

            onLog(it.message)

            return RecoveryResult(
                message = it.message
            )
        }

        var best: RecoveryReading? = null

        var lastProblem: RecoveryProblem? = null

        // Process each attempt

        fun process(
            result: RecoveryAttempt
        ): RecoveryResult? {

            val problem = result.problem

            lastProblem = problem

            // Fatal errors stop automatic recovery

            if (problem?.fatal == true) {

                onLog(problem.message)

                return RecoveryResult(
                    message = problem.message
                )
            }

            // Retain the best valid reading

            result.reading?.let { reading ->

                if (
                    best == null ||
                    reading.data.accuracy <
                    best!!.data.accuracy
                ) {

                    best = reading
                }

                onLog(
                    "${reading.source}: " +
                            "${reading.data.accuracy} m"
                )
            }

            // Accept only a reading that passed validation

            if (
                problem == null &&
                result.reading != null
            ) {

                onLog("Location quality target passed")

                return RecoveryResult(

                    accepted = result.reading,

                    bestObserved = best,

                    message = "Target Achieved!"
                )
            }

            problem?.let {
                onLog(it.message)
            }

            return null
        }

        // GNSS Diagnostics

        var monitoring = true

        var previouslyUsed = false

        val gnssCallback =
            object : GnssStatus.Callback() {

                override fun onSatelliteStatusChanged(
                    status: GnssStatus
                ) {

                    if (!monitoring) return

                    val used =
                        (0 until status.satelliteCount)
                            .count {
                                status.usedInFix(it)
                            }

                    val message = when {

                        used > 0 ->
                            "GNSS satellites used: $used"

                        previouslyUsed ->
                            "GNSS fix may have been lost"

                        else ->
                            "No satellites used in reported fix"
                    }

                    onGnss(message)

                    previouslyUsed = used > 0
                }

                override fun onStopped() {

                    if (monitoring) {

                        onGnss(
                            "GNSS session stopped"
                        )
                    }
                }
            }

        val registered = try {

            manager.registerGnssStatusCallback(
                gnssCallback,
                Handler(Looper.getMainLooper())
            )

        } catch (e: RuntimeException) {

            false
        }

        onGnss(
            if (registered)
                "Waiting for GNSS report"
            else
                "GNSS monitoring unavailable"
        )

        try {

            // Try Fused Location up to 3 times

            if (googleServicesAvailable()) {

                for (attempt in 0 until 3) {

                    checkPrerequisites()?.let {

                        return RecoveryResult(
                            message = it.message
                        )
                    }

                    // Exponential Backoff: 2s, 4s

                    if (attempt > 0) {

                        val waitMillis =
                            2000L * (1L shl (attempt - 1))

                        onLog(
                            "Retry in ${waitMillis / 1000} seconds"
                        )

                        delay(waitMillis)
                    }

                    onLog(
                        "Fused attempt ${attempt + 1}/3"
                    )

                    val result = requestLocation(
                        RecoverySource.FUSED
                    )

                    process(result)?.let {

                        return it
                    }
                }

            } else {

                onLog(
                    "Google Play Services unavailable"
                )
            }

            // Native GPS Fallback

            onLog("Switching to Native GPS")

            val fallbackResult = requestLocation(
                RecoverySource.NATIVE
            )

            process(fallbackResult)?.let {

                return it
            }

            // No provider achieved the quality target

            return RecoveryResult(

                bestObserved = best,

                message = if (best != null) {

                    "Target Not Achieved. " +
                            "Best observation retained."

                } else {

                    "Recovery failed: " +
                            (lastProblem?.message ?: "No valid location")
                }
            )

        } finally {

            monitoring = false

            if (registered) {

                runCatching {

                    manager.unregisterGnssStatusCallback(
                        gnssCallback
                    )
                }
            }
        }
    }

    // Single Attempt With Timeout

    private suspend fun requestLocation(
        source: RecoverySource
    ): RecoveryAttempt {

        checkPrerequisites()?.let {

            return RecoveryAttempt(problem = it)
        }

        return try {

            if (
                source == RecoverySource.NATIVE &&
                !manager.isProviderEnabled(
                    LocationManager.GPS_PROVIDER
                )
            ) {

                return RecoveryAttempt(
                    problem =
                        RecoveryProblem.PROVIDER_UNAVAILABLE
                )
            }

            val response = withTimeoutOrNull(
                ATTEMPT_TIMEOUT
            ) {

                FixResponse(

                    location = when (source) {

                        RecoverySource.FUSED ->
                            getFusedLocation()

                        RecoverySource.NATIVE ->
                            getNativeLocation()
                    }
                )
            }

            checkPrerequisites()?.let {

                return RecoveryAttempt(problem = it)
            }

            when {

                response == null ->

                    RecoveryAttempt(
                        problem = RecoveryProblem.TIMEOUT
                    )

                response.location == null ->

                    RecoveryAttempt(
                        problem = RecoveryProblem.NO_FIX
                    )

                else ->

                    validateLocation(
                        source,
                        response.location
                    )
            }

        } catch (e: CancellationException) {

            // Never swallow coroutine cancellation

            throw e

        } catch (e: SecurityException) {

            RecoveryAttempt(
                problem =
                    RecoveryProblem.PERMISSION_REQUIRED
            )

        } catch (e: Exception) {

            RecoveryAttempt(
                problem =
                    RecoveryProblem.PROVIDER_ERROR
            )
        }
    }

    // Fused API: Callback to Coroutine

    @SuppressLint("MissingPermission")
    private suspend fun getFusedLocation(): Location? =

        suspendCancellableCoroutine { continuation ->

            val token = CancellationTokenSource()

            continuation.invokeOnCancellation {

                token.cancel()
            }

            try {

                val client =
                    LocationServices
                        .getFusedLocationProviderClient(
                            appContext
                        )

                val request =
                    CurrentLocationRequest.Builder()

                        .setPriority(
                            Priority.PRIORITY_HIGH_ACCURACY
                        )

                        .setMaxUpdateAgeMillis(0L)

                        .setDurationMillis(ATTEMPT_TIMEOUT)

                        .build()

                client.getCurrentLocation(
                    request,
                    token.token
                ).addOnCompleteListener { task ->

                    if (continuation.isActive) {

                        when {

                            task.isCanceled ->

                                continuation.resumeWithException(
                                    IllegalStateException(
                                        "Provider cancelled request"
                                    )
                                )

                            task.isSuccessful ->

                                continuation.resume(
                                    task.result
                                )

                            else ->

                                continuation.resumeWithException(
                                    task.exception
                                        ?: IllegalStateException(
                                            "Fused request failed"
                                        )
                                )
                        }
                    }
                }

            } catch (e: Exception) {

                if (continuation.isActive) {

                    continuation.resumeWithException(e)
                }
            }
        }

    // Native GPS API: Callback to Coroutine

    @SuppressLint("MissingPermission")
    private suspend fun getNativeLocation(): Location? =

        suspendCancellableCoroutine { continuation ->

            val signal = CancellationSignal()

            continuation.invokeOnCancellation {

                signal.cancel()
            }

            try {

                LocationManagerCompat.getCurrentLocation(

                    manager,

                    LocationManager.GPS_PROVIDER,

                    signal,

                    ContextCompat.getMainExecutor(appContext)

                ) { location ->

                    if (continuation.isActive) {

                        continuation.resume(location)
                    }
                }

            } catch (e: Exception) {

                if (continuation.isActive) {

                    continuation.resumeWithException(e)
                }
            }
        }

    // Accuracy and Freshness Validation

    private fun validateLocation(
        source: RecoverySource,
        location: Location
    ): RecoveryAttempt {

        if (LocationCompat.isMock(location)) {

            return RecoveryAttempt(
                problem = RecoveryProblem.MOCK_LOCATION
            )
        }

        val ageNanos =
            SystemClock.elapsedRealtimeNanos() -
                    location.elapsedRealtimeNanos

        if (
            !location.hasAccuracy() ||
            !location.accuracy.isFinite() ||
            location.accuracy <= 0f ||
            location.latitude !in -90.0..90.0 ||
            location.longitude !in -180.0..180.0 ||
            location.elapsedRealtimeNanos <= 0L ||
            ageNanos < 0L
        ) {

            return RecoveryAttempt(
                problem = RecoveryProblem.INVALID_LOCATION
            )
        }

        if (ageNanos > MAX_AGE_NS) {

            return RecoveryAttempt(
                problem = RecoveryProblem.STALE_LOCATION
            )
        }

        val reading = RecoveryReading(

            source = source.label,

            ageMillis = ageNanos / 1_000_000L,

            data = GpsLocation(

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
        )

        return if (
            location.accuracy <= TARGET_ACCURACY
        ) {

            RecoveryAttempt(
                reading = reading
            )

        } else {

            RecoveryAttempt(

                reading = reading,

                problem = RecoveryProblem.LOW_ACCURACY
            )
        }
    }
}