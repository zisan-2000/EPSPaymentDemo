package com.example.epspaymentdemo.gps

import android.Manifest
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HybridLocationScreen() {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val engine = remember(context) {
        HybridLocationEngine(context)
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            engine.onPermissionResult()
        }

    // Countdown Timer

    LaunchedEffect(engine.running) {

        while (engine.running) {

            engine.tick()

            delay(250L)
        }
    }

    // Lifecycle Management

    DisposableEffect(engine, lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                if (event == Lifecycle.Event.ON_STOP) {

                    engine.stop(
                        "Search stopped in background"
                    )
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            engine.stop("Search stopped")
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
                text = "Lesson 05.2 — Hybrid Location Engine"
            )

            HybridInfoCard(
                title = "Location Status",
                value = engine.status
            )

            HybridInfoCard(
                title = "Target Accuracy",
                value = "5.00 m or better"
            )

            HybridInfoCard(
                title = "Remaining Time",
                value = "${engine.remainingSeconds} seconds"
            )

            LinearProgressIndicator(
                progress = {
                    (60 - engine.remainingSeconds) / 60f
                },
                modifier = Modifier.fillMaxWidth()
            )

            Button(

                enabled = !engine.running,

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),

                onClick = {

                    if (!engine.hasFinePermission()) {

                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )

                    } else {

                        engine.start()
                    }
                }

            ) {

                Text(
                    if (engine.running)
                        "Comparing Providers..."
                    else
                        "Start Hybrid Search"
                )
            }

            if (engine.running) {

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),

                    onClick = {

                        engine.stop("Search Cancelled")
                    }
                ) {

                    Text("Stop Search")
                }
            }

            HorizontalDivider()

            // Provider Comparison

            Text(
                text = "Provider Comparison",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                HybridProviderCard(
                    title = "Native GPS",
                    stats = engine.native,
                    modifier = Modifier.weight(1f)
                )

                HybridProviderCard(
                    title = "Fused Location",
                    stats = engine.fused,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider()

            // Best Reading

            Text(
                text = "Hybrid Selection",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            val selected = engine.selected

            HybridInfoCard(
                title = "Selected Provider",
                value = selected?.source?.label
                    ?: "No fresh reading"
            )

            HybridInfoCard(
                title = "Reported Provider Name",
                value = selected?.provider
                    ?: "Unavailable"
            )

            HybridInfoCard(
                title = "Selected Accuracy",
                value = hybridMeters(
                    selected?.data?.accuracy
                )
            )

            HybridInfoCard(
                title = "Location Age at Selection",
                value = engine.selectedAgeMs?.let {

                    String.format(
                        Locale.US,
                        "%.2f seconds",
                        it / 1000.0
                    )

                } ?: "Unavailable"
            )

            val passed =
                selected != null &&
                        selected.data.accuracy <= HYBRID_TARGET

            val result = when {

                engine.running && passed ->
                    "TARGET MET — SEARCHING"

                engine.running ->
                    "SEARCHING"

                selected == null ->
                    "NOT VERIFIED"

                passed ->
                    "PASSED"

                else ->
                    "NOT PASSED"
            }

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    Text("Accuracy Target Result")

                    Text(
                        text = result,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (passed) {

                            MaterialTheme.colorScheme.primary

                        } else {

                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            HybridInfoCard(
                title = "Best Accuracy During Session",
                value = hybridMeters(
                    engine.overallBest?.data?.accuracy
                )
            )

            HybridInfoCard(
                title = "Best Observed Provider",
                value = engine.overallBest?.source?.label
                    ?: "Unavailable"
            )

            Text(
                text = "Best observed location is historical. " +
                        "Only a fresh reading is used for selection.",
                fontSize = 12.sp
            )

            HorizontalDivider()

            // GNSS Diagnostics

            Text(
                text = "GNSS Diagnostics",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            val report = engine.gnssReport

            HybridInfoCard(
                title = "GNSS Status",
                value = engine.gnssState
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                HybridInfoCard(
                    title = "Satellites Detected",
                    value = report?.detected?.toString()
                        ?: "No data",
                    modifier = Modifier.weight(1f)
                )

                HybridInfoCard(
                    title = "Satellites Used",
                    value = report?.usedInFix?.toString()
                        ?: "No data",
                    modifier = Modifier.weight(1f)
                )
            }

            HybridInfoCard(
                title = "Strongest Signal",
                value = report?.strongestSignal?.let {

                    String.format(
                        Locale.US,
                        "%.1f dB-Hz",
                        it
                    )

                } ?: "No data"
            )

            HybridInfoCard(
                title = "GNSS Systems",
                value = report?.constellations
                    ?: "No data"
            )

            // Carrier Frequency Detection

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                HybridInfoCard(
                    title = "L1 / E1 Band",
                    value = if (
                        report != null &&
                        report.knownFrequencies > 0
                    ) {

                        "${report.l1Signals} signals"

                    } else {

                        "No data"
                    },

                    modifier = Modifier.weight(1f)
                )

                HybridInfoCard(
                    title = "L5 / E5a Band",
                    value = if (
                        report != null &&
                        report.knownFrequencies > 0
                    ) {

                        "${report.l5Signals} signals"

                    } else {

                        "No data"
                    },

                    modifier = Modifier.weight(1f)
                )
            }

            HybridInfoCard(

                title = "Frequency Observation",

                value = when {

                    report == null ||
                            report.knownFrequencies == 0 ->

                        "No frequency data"

                    report.l1Signals > 0 &&
                            report.l5Signals > 0 ->

                        "L1 and L5 bands observed"

                    report.l5Signals > 0 ->

                        "L5 band observed"

                    report.l1Signals > 0 ->

                        "L1 band observed"

                    else ->

                        "Other GNSS frequencies observed"
                }
            )

            Text(
                text = "Frequency observations do not prove " +
                        "which signals contributed to a fused location.",
                fontSize = 12.sp
            )

            // Selected Location Data

            selected?.let { reading ->

                val data = reading.data

                HorizontalDivider()

                Text(
                    text = if (engine.running) {

                        "Current Selected Location"

                    } else {

                        "Final Location Snapshot"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                HybridInfoCard(
                    title = "Latitude",
                    value = "${data.latitude}"
                )

                HybridInfoCard(
                    title = "Longitude",
                    value = "${data.longitude}"
                )

                HybridInfoCard(
                    title = "Horizontal Accuracy",
                    value = hybridMeters(data.accuracy)
                )

                HybridInfoCard(
                    title = "Altitude",
                    value = data.altitude?.let {

                        String.format(
                            Locale.US,
                            "%.2f m",
                            it
                        )

                    } ?: "Unavailable"
                )

                HybridInfoCard(
                    title = "Speed",
                    value = data.speed?.let {

                        String.format(
                            Locale.US,
                            "%.2f km/h",
                            it * 3.6f
                        )

                    } ?: "Unavailable"
                )

                HybridInfoCard(
                    title = "Bearing",
                    value = data.bearing?.let {

                        String.format(
                            Locale.US,
                            "%.2f°",
                            it
                        )

                    } ?: "Unavailable"
                )

                HybridInfoCard(
                    title = "Location Timestamp",
                    value = DateFormat
                        .getDateTimeInstance()
                        .format(Date(data.timestamp))
                )

                if (!engine.running) {

                    Text(
                        text = "This is a location snapshot " +
                                "from the completed search, not live tracking.",
                        fontSize = 12.sp
                    )
                }

                if (!passed) {

                    Text(
                        text = "This reading did not meet " +
                                "the 5-meter accuracy target.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun HybridProviderCard(

    title: String,
    stats: ProviderStats,
    modifier: Modifier = Modifier

) {

    Card(modifier = modifier) {

        Column(

            modifier = Modifier.padding(14.dp),

            verticalArrangement =
                Arrangement.spacedBy(8.dp)

        ) {

            Text(
                text = title,
                fontWeight = FontWeight.Bold
            )

            HorizontalDivider()

            Text(
                text = "Latest Accuracy",
                fontSize = 12.sp
            )

            Text(
                text = hybridMeters(
                    stats.latest?.data?.accuracy
                ),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Best Accuracy",
                fontSize = 12.sp
            )

            Text(
                text = hybridMeters(
                    stats.best?.data?.accuracy
                ),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            HorizontalDivider()

            Text("Valid: ${stats.valid}")

            Text("Rejected: ${stats.rejected}")

            Text(
                text = "Last status: ${stats.status}",
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun HybridInfoCard(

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

private fun hybridMeters(value: Float?): String {

    return value?.let {

        String.format(
            Locale.US,
            "%.2f m",
            it
        )

    } ?: "Unavailable"
}