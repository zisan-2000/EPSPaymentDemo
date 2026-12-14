package com.example.epspaymentdemo.gps

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun LocationRecoveryScreen() {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val scope = rememberCoroutineScope()

    val engine = remember(context) {

        LocationRecoveryEngine(context)
    }

    // UI States

    var status by remember {

        mutableStateOf("Ready to start recovery")
    }

    var gnssStatus by remember {

        mutableStateOf("No GNSS report")
    }

    var logs by remember {

        mutableStateOf<List<String>>(emptyList())
    }

    var result by remember {

        mutableStateOf<RecoveryResult?>(null)
    }

    var activeJob by remember {

        mutableStateOf<Job?>(null)
    }

    var requestId by remember {

        mutableStateOf(0L)
    }

    var preciseGranted by remember {

        mutableStateOf(engine.hasFinePermission())
    }

    var locationEnabled by remember {

        mutableStateOf(engine.isLocationEnabled())
    }

    val isRunning = activeJob != null

    // Refresh Device Status

    fun refreshStatus() {

        preciseGranted =
            engine.hasFinePermission()

        locationEnabled =
            engine.isLocationEnabled()
    }

    // Permission Launcher

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {

            refreshStatus()

            status = if (preciseGranted) {

                "Permission granted. Start again."

            } else {

                "Precise permission required. " +
                        "Check app permissions."
            }
        }

    // Stop Recovery

    fun stopRecovery(message: String) {

        val job = activeJob ?: return

        requestId++

        activeJob = null

        job.cancel()

        status = message

        logs = (logs + message).takeLast(30)
    }

    // Start Recovery Engine

    fun startRecovery() {

        if (activeJob != null) return

        refreshStatus()

        result = null

        logs = emptyList()

        gnssStatus = "No GNSS report"

        if (!preciseGranted) {

            status = "Precise Location Permission Required"

            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )

            return
        }

        if (!locationEnabled) {

            status = "Phone Location is OFF"

            return
        }

        status = "Starting recovery engine..."

        val id = ++requestId

        val job = scope.launch(
            start = CoroutineStart.LAZY
        ) {

            try {

                val recoveryResult = engine.search(

                    onLog = { message ->

                        if (id == requestId) {

                            logs =
                                (logs + message).takeLast(30)

                            status = message
                        }
                    },

                    onGnss = { message ->

                        if (id == requestId) {

                            gnssStatus = message
                        }
                    }
                )

                if (id == requestId) {

                    result = recoveryResult

                    status = recoveryResult.message

                    logs = (
                            logs + recoveryResult.message
                            ).takeLast(30)
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                if (id == requestId) {

                    status = "Unexpected recovery error"

                    logs = (
                            logs + status
                            ).takeLast(30)
                }

            } finally {

                if (id == requestId) {

                    activeJob = null

                    refreshStatus()
                }
            }
        }

        activeJob = job

        job.start()
    }

    // Lifecycle Management

    DisposableEffect(lifecycleOwner) {

        val observer =
            LifecycleEventObserver { _, event ->

                when (event) {

                    Lifecycle.Event.ON_RESUME -> {

                        refreshStatus()
                    }

                    Lifecycle.Event.ON_STOP -> {

                        stopRecovery(
                            "Recovery stopped in background"
                        )
                    }

                    else -> Unit
                }
            }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {

            lifecycleOwner.lifecycle.removeObserver(observer)

            stopRecovery("Recovery stopped")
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
                text = "Lesson 10 — Location Recovery"
            )

            RecoveryInfoCard(
                title = "Recovery Status",
                value = status
            )

            RecoveryInfoCard(
                title = "Location Permission",
                value = if (preciseGranted)
                    "Precise Granted"
                else
                    "Precise Required"
            )

            RecoveryInfoCard(
                title = "Phone Location",
                value = if (locationEnabled)
                    "ON"
                else
                    "OFF"
            )

            RecoveryInfoCard(
                title = "Accuracy Target",
                value = "5.00 m or better"
            )

            Button(

                enabled = !isRunning,

                onClick = {
                    startRecovery()
                },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)

            ) {

                Text(
                    if (isRunning)
                        "Recovery Running..."
                    else
                        "Start Location Recovery"
                )
            }

            if (isRunning) {

                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(

                    onClick = {

                        stopRecovery(
                            "Recovery cancelled by user"
                        )
                    },

                    modifier = Modifier.fillMaxWidth()

                ) {

                    Text("Stop Recovery")
                }
            }

            // Open Location Settings

            OutlinedButton(

                enabled = !isRunning,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    try {

                        context.startActivity(
                            Intent(
                                Settings.ACTION_LOCATION_SOURCE_SETTINGS
                            )
                        )

                    } catch (e: Exception) {

                        status =
                            "Unable to open Location Settings"
                    }
                }

            ) {

                Text("Open Location Settings")
            }

            // Open App Permission Settings

            OutlinedButton(

                enabled = !isRunning,

                modifier = Modifier.fillMaxWidth(),

                onClick = {

                    try {

                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse(
                                "package:${context.packageName}"
                            )
                        )

                        context.startActivity(intent)

                    } catch (e: Exception) {

                        status =
                            "Unable to open App Settings"
                    }
                }

            ) {

                Text("Open App Permission Settings")
            }

            HorizontalDivider()

            Text(
                text = "GNSS Diagnostics",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            RecoveryInfoCard(
                title = "Last GNSS Report",
                value = gnssStatus
            )

            Text(
                text = if (isRunning) {

                    "Monitoring during recovery"

                } else {

                    "Monitoring stopped"
                },

                fontSize = 12.sp
            )

            HorizontalDivider()

            Text(
                text = "Recovery Activity Log",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(

                    modifier = Modifier.padding(16.dp),

                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)

                ) {

                    if (logs.isEmpty()) {

                        Text("No recovery activity yet")

                    } else {

                        logs.forEachIndexed { index, log ->

                            Text(
                                text = "${index + 1}. $log",
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // Final Result

            result?.let { recovery ->

                HorizontalDivider()

                Text(
                    text = "Recovery Result",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                RecoveryInfoCard(

                    title = "Quality Target",

                    value = if (recovery.accepted != null) {

                        "PASSED"

                    } else {

                        "NOT PASSED"
                    }
                )

                val reading =
                    recovery.accepted
                        ?: recovery.bestObserved

                reading?.let {

                    RecoveryInfoCard(
                        title = "Selected Provider",
                        value = it.source
                    )

                    RecoveryInfoCard(
                        title = "Latitude",
                        value = "${it.data.latitude}"
                    )

                    RecoveryInfoCard(
                        title = "Longitude",
                        value = "${it.data.longitude}"
                    )

                    RecoveryInfoCard(
                        title = "Reported Accuracy",
                        value = String.format(
                            Locale.US,
                            "%.2f m",
                            it.data.accuracy
                        )
                    )

                    RecoveryInfoCard(
                        title = "Location Age at Receipt",
                        value = "${it.ageMillis} ms"
                    )

                    if (recovery.accepted == null) {

                        Text(
                            text = "Best observed location only. " +
                                    "Accuracy target was not met.",
                            color =
                                MaterialTheme.colorScheme.error
                        )
                    }

                    Text(
                        text = "This is a historical snapshot, " +
                                "not a live location.",
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecoveryInfoCard(
    title: String,
    value: String
) {

    Card(
        modifier = Modifier.fillMaxWidth()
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