package com.example.epspaymentdemo.gps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import kotlin.math.abs

internal const val HYBRID_TARGET = 5f
private const val DURATION_MS = 60_000L
private const val MAX_AGE_NS = 5_000_000_000L

// Location Source

internal enum class HybridSource(val label: String) {

    NATIVE("Native GPS"),
    FUSED("Fused Location")
}

// Individual Location Reading

internal data class HybridReading(

    val source: HybridSource,
    val provider: String,
    val data: GpsLocation,
    val elapsedNanos: Long
)

// Statistics for each provider

internal data class ProviderStats(

    val latest: HybridReading? = null,
    val best: HybridReading? = null,
    val valid: Int = 0,
    val rejected: Int = 0,
    val status: String = "Not started"
)

// GNSS Diagnostic Report

internal data class HybridGnssReport(

    val detected: Int,
    val usedInFix: Int,
    val strongestSignal: Float?,
    val knownFrequencies: Int,
    val l1Signals: Int,
    val l5Signals: Int,
    val constellations: String
)

internal class HybridLocationEngine(
    context: Context
) {

    private val appContext = context.applicationContext

    private val manager =
        appContext.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager

    private val fusedClient =
        LocationServices.getFusedLocationProviderClient(
            appContext
        )

    var native by mutableStateOf(ProviderStats())
        private set

    var fused by mutableStateOf(ProviderStats())
        private set

    var gnssReport by mutableStateOf<HybridGnssReport?>(null)
        private set

    var gnssState by mutableStateOf("Not monitoring")
        private set

    var selected by mutableStateOf<HybridReading?>(null)
        private set

    var selectedAgeMs by mutableStateOf<Long?>(null)
        private set

    var status by mutableStateOf("Ready to search")
        private set

    var running by mutableStateOf(false)
        private set

    var remainingSeconds by mutableStateOf(60)
        private set

    private var sessionId = 0L
    private var startedAtNanos = 0L

    private var nativeListener: LocationListener? = null
    private var fusedCallback: LocationCallback? = null
    private var gnssCallback: GnssStatus.Callback? = null

    // Best reading observed throughout the session

    val overallBest: HybridReading?
        get() = listOfNotNull(
            native.best,
            fused.best
        ).minWithOrNull(
            compareBy<HybridReading> {
                it.data.accuracy
            }.thenByDescending {
                it.elapsedNanos
            }
        )

    // Permission Check

    fun hasFinePermission(): Boolean {

        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun onPermissionResult() {

        status = if (hasFinePermission()) {
            "Precise permission granted. Start again."
        } else {
            "Precise Location Permission Required"
        }
    }

    private fun isActive(id: Long): Boolean {

        return running && sessionId == id
    }

    private fun getStats(
        source: HybridSource
    ): ProviderStats {

        return if (source == HybridSource.NATIVE) {
            native
        } else {
            fused
        }
    }

    private fun updateStats(
        source: HybridSource,
        update: (ProviderStats) -> ProviderStats
    ) {

        if (source == HybridSource.NATIVE) {
            native = update(native)
        } else {
            fused = update(fused)
        }
    }

    // Start Hybrid Search

    fun start() {

        if (running) return

        if (!hasFinePermission()) {

            status = "Precise Location Permission Required"
            return
        }

        if (!LocationManagerCompat.isLocationEnabled(manager)) {

            status = "Phone Location is OFF"
            return
        }

        native = ProviderStats(status = "Waiting for GPS")
        fused = ProviderStats(status = "Waiting for Fused Location")

        gnssReport = null
        gnssState = "Waiting for GNSS data"

        selected = null
        selectedAgeMs = null

        remainingSeconds = 60

        startedAtNanos =
            SystemClock.elapsedRealtimeNanos()

        sessionId++

        running = true

        status = "Comparing both providers..."

        val id = sessionId

        startGnssMonitoring(id)
        startNativeGps(id)
        startFusedLocation(id)

        if (nativeListener == null && fusedCallback == null) {

            stop("No location provider could start")
        }
    }

    // Native GPS Collection

    @SuppressLint("MissingPermission")
    private fun startNativeGps(id: Long) {

        val listener = object : LocationListener {

            override fun onLocationChanged(
                location: Location
            ) {

                acceptReading(
                    HybridSource.NATIVE,
                    location,
                    id
                )
            }

            override fun onProviderEnabled(
                provider: String
            ) {

                if (isActive(id)) {

                    native = native.copy(
                        status = "GPS provider enabled"
                    )
                }
            }

            override fun onProviderDisabled(
                provider: String
            ) {

                if (isActive(id)) {

                    native = native.copy(
                        latest = null,
                        status = "GPS provider disabled"
                    )

                    refreshSelection()
                }
            }

            @Suppress("DEPRECATION")
            override fun onStatusChanged(
                provider: String?,
                status: Int,
                extras: Bundle?
            ) {
                // Legacy Android callback
            }
        }

        try {

            if (!manager.isProviderEnabled(
                    LocationManager.GPS_PROVIDER
                )
            ) {

                native = native.copy(
                    status = "GPS provider unavailable"
                )

                return
            }

            nativeListener = listener

            manager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                1000L,
                0f,
                listener,
                Looper.getMainLooper()
            )

        } catch (e: RuntimeException) {

            nativeListener = null

            runCatching {
                manager.removeUpdates(listener)
            }

            native = native.copy(
                status = "Native GPS unavailable"
            )
        }
    }

    // Fused Location Collection

    @SuppressLint("MissingPermission")
    private fun startFusedLocation(id: Long) {

        if (
            GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(appContext)
            != ConnectionResult.SUCCESS
        ) {

            fused = fused.copy(
                status = "Google Play Services unavailable"
            )

            return
        }

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            1000L
        )
            .setMinUpdateIntervalMillis(1000L)
            .setMaxUpdateAgeMillis(0L)
            .setWaitForAccurateLocation(true)
            .setDurationMillis(DURATION_MS)
            .build()

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                result: LocationResult
            ) {

                if (!isActive(id)) return

                for (location in result.locations) {

                    acceptReading(
                        HybridSource.FUSED,
                        location,
                        id
                    )
                }
            }
        }

        fusedCallback = callback

        try {

            fusedClient.requestLocationUpdates(
                request,
                callback,
                Looper.getMainLooper()

            ).addOnSuccessListener {

                if (!isActive(id)) {

                    fusedClient.removeLocationUpdates(callback)
                }

            }.addOnFailureListener { error ->

                if (isActive(id)) {

                    fusedCallback = null

                    fused = fused.copy(
                        latest = null,
                        status = error.localizedMessage
                            ?: "Fused request failed"
                    )

                    refreshSelection()
                }
            }

        } catch (e: RuntimeException) {

            fusedCallback = null

            fused = fused.copy(
                status = "Fused Location unavailable"
            )
        }
    }

    // Validate each incoming reading

    private fun acceptReading(
        source: HybridSource,
        location: Location,
        id: Long
    ) {

        if (!isActive(id)) return

        val now =
            SystemClock.elapsedRealtimeNanos()

        if (now - startedAtNanos >= DURATION_MS * 1_000_000L) {
            return
        }

        val age =
            now - location.elapsedRealtimeNanos

        val previous = getStats(source)

        val valid =
            location.hasAccuracy() &&
                    location.accuracy.isFinite() &&
                    location.accuracy > 0f &&
                    location.latitude in -90.0..90.0 &&
                    location.longitude in -180.0..180.0 &&
                    age >= 0 &&
                    age <= MAX_AGE_NS &&
                    location.elapsedRealtimeNanos >= startedAtNanos &&
                    location.elapsedRealtimeNanos >
                    (previous.latest?.elapsedNanos ?: 0L) &&
                    !LocationCompat.isMock(location)

        if (!valid) {

            updateStats(source) {

                it.copy(
                    rejected = it.rejected + 1
                )
            }

            return
        }

        val reading = HybridReading(

            source = source,

            provider = location.provider ?: "Unknown",

            elapsedNanos = location.elapsedRealtimeNanos,

            data = GpsLocation(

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
        )

        updateStats(source) { stats ->

            val best = stats.best

            val newBest = if (
                best == null ||
                reading.data.accuracy <= best.data.accuracy
            ) {

                reading

            } else {

                best
            }

            stats.copy(
                latest = reading,
                best = newBest,
                valid = stats.valid + 1,
                status = "Receiving location"
            )
        }

        refreshSelection()
    }

    // Select best fresh location

    private fun refreshSelection() {

        val now = SystemClock.elapsedRealtimeNanos()

        val candidates = listOfNotNull(
            native.latest,
            fused.latest
        ).filter {

            val age = now - it.elapsedNanos

            age in 0L..MAX_AGE_NS
        }

        val winner = candidates.minWithOrNull(
            compareBy<HybridReading> {
                it.data.accuracy
            }.thenByDescending {
                it.elapsedNanos
            }
        )

        selected = winner

        selectedAgeMs = winner?.let {

            (now - it.elapsedNanos) / 1_000_000L
        }
    }

    // GNSS Monitoring

    @SuppressLint("MissingPermission")
    private fun startGnssMonitoring(id: Long) {

        val callback = object : GnssStatus.Callback() {

            override fun onSatelliteStatusChanged(
                report: GnssStatus
            ) {

                if (!isActive(id)) return

                val indices =
                    0 until report.satelliteCount

                // Count unique satellites

                val detected = indices.distinctBy {

                    report.getConstellationType(it) to
                            report.getSvid(it)

                }.size

                val used = indices.filter {

                    report.usedInFix(it)

                }.distinctBy {

                    report.getConstellationType(it) to
                            report.getSvid(it)

                }.size

                val strongest = indices.maxOfOrNull {

                    report.getCn0DbHz(it)
                }

                var known = 0
                var l1 = 0
                var l5 = 0

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

                    for (i in indices) {

                        if (report.hasCarrierFrequencyHz(i)) {

                            known++

                            val mhz =
                                report.getCarrierFrequencyHz(i) /
                                        1_000_000f

                            when {

                                abs(mhz - 1575.45f) <= 2f -> l1++

                                abs(mhz - 1176.45f) <= 2f -> l5++
                            }
                        }
                    }
                }

                val systems = indices.map {

                    constellationName(
                        report.getConstellationType(it)
                    )

                }.distinct().joinToString(", ")

                gnssReport = HybridGnssReport(

                    detected = detected,

                    usedInFix = used,

                    strongestSignal = strongest,

                    knownFrequencies = known,

                    l1Signals = l1,

                    l5Signals = l5,

                    constellations =
                        systems.ifEmpty { "None detected" }
                )

                gnssState = "Receiving GNSS data"
            }
        }

        gnssCallback = callback

        try {

            val registered =
                manager.registerGnssStatusCallback(
                    callback,
                    Handler(Looper.getMainLooper())
                )

            if (!registered) {

                gnssCallback = null

                gnssState = "GNSS registration failed"
            }

        } catch (e: RuntimeException) {

            gnssCallback = null

            gnssState = "GNSS monitoring unavailable"
        }
    }

    private fun constellationName(
        type: Int
    ): String {

        return when (type) {

            GnssStatus.CONSTELLATION_GPS -> "GPS"

            GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"

            GnssStatus.CONSTELLATION_GALILEO -> "Galileo"

            GnssStatus.CONSTELLATION_BEIDOU -> "BeiDou"

            GnssStatus.CONSTELLATION_QZSS -> "QZSS"

            GnssStatus.CONSTELLATION_IRNSS -> "NavIC"

            GnssStatus.CONSTELLATION_SBAS -> "SBAS"

            else -> "Unknown"
        }
    }

    // Timer and continuous freshness check

    fun tick() {

        if (!running) return

        if (!hasFinePermission()) {

            stop("Location permission removed")
            return
        }

        if (!LocationManagerCompat.isLocationEnabled(manager)) {

            stop("Phone Location is OFF")
            return
        }

        val elapsed =
            (SystemClock.elapsedRealtimeNanos() -
                    startedAtNanos) / 1_000_000L

        val remaining =
            (DURATION_MS - elapsed).coerceAtLeast(0L)

        remainingSeconds =
            ((remaining + 999L) / 1000L).toInt()

        refreshSelection()

        if (remaining == 0L) {

            val winner = selected

            val message = when {

                winner == null ->
                    "No fresh reading at finish"

                winner.data.accuracy <= HYBRID_TARGET ->
                    "Target Achieved!"

                else ->
                    "Target Not Achieved"
            }

            stop(
                message = message,
                keepSelection = true
            )
        }
    }

    // Stop all providers and release resources

    fun stop(
        message: String,
        keepSelection: Boolean = false
    ) {

        if (!running) return

        running = false

        val gps = nativeListener
        val fusedRequest = fusedCallback
        val gnss = gnssCallback

        nativeListener = null
        fusedCallback = null
        gnssCallback = null

        gps?.let {

            runCatching {
                manager.removeUpdates(it)
            }
        }

        fusedRequest?.let {

            runCatching {
                fusedClient.removeLocationUpdates(it)
            }
        }

        gnss?.let {

            runCatching {
                manager.unregisterGnssStatusCallback(it)
            }
        }

        if (!keepSelection) {

            selected = null
            selectedAgeMs = null
        }

        gnssState = if (gnssReport != null) {

            "Stopped. Last report retained."

        } else {

            "Stopped. No GNSS report received."
        }

        status = message
    }
}