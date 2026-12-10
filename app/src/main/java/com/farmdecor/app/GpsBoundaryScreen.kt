package com.farmdecor.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun GpsBoundaryMeasurementDialog(
    units: List<ProductionUnit>,
    onLoadDraft: ((Pair<GpsMeasurementDraft, List<GeoPoint>>?) -> Unit) -> Unit,
    onPersistDraft: (GpsMeasurementDraft, List<GeoPoint>) -> Unit,
    onDismiss: () -> Unit,
    onSave: (LandPlot, List<GeoPoint>) -> Unit
) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    val lifecycleOwner = LocalLifecycleOwner.current
    val points = remember { mutableStateListOf<GeoPoint>() }
    val recorder = remember { GpsBoundaryRecorder() }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    var latest by remember { mutableStateOf<Location?>(null) }
    var latestIsLiveGps by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var confirmStartOver by remember { mutableStateOf(false) }
    val recordingNow by rememberUpdatedState(recording)
    val pausedNow by rememberUpdatedState(paused)
    var gpsError by remember { mutableStateOf<String?>(null) }
    var warning by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var plotType by remember { mutableStateOf("Field") }
    var linkedUnit by remember { mutableStateOf<Long?>(null) }
    var unitMenu by remember { mutableStateOf(false) }
    var draftLoaded by remember { mutableStateOf(false) }
    var restoredDraft by remember { mutableStateOf(false) }
    var boundaryHelpExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        onLoadDraft { draft ->
            if (draft != null) {
                name = draft.first.name
                plotType = draft.first.plotType
                linkedUnit = draft.first.productionUnitId?.takeIf { id -> units.any { it.id == id } }
                points.clear()
                points.addAll(draft.second)
                recorder.reset()
                draft.second.forEach { point -> recorder.consider(point, point.timestamp ?: System.currentTimeMillis()) }
                restoredDraft = draft.second.isNotEmpty()
            }
            draftLoaded = true
        }
    }
    LaunchedEffect(name, plotType, linkedUnit, points.toList(), draftLoaded) {
        // Persist metadata even before the first accepted GPS point.
        if (draftLoaded) {
            onPersistDraft(GpsMeasurementDraft(name = name, plotType = plotType, productionUnitId = linkedUnit), points.toList())
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        permission = result[Manifest.permission.ACCESS_FINE_LOCATION] == true &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!permission) gpsError = "Precise location permission is required. Manual measurement remains available."
    }

    var latestProvider by remember { mutableStateOf<String?>(null) }
    var satellitesInView by remember { mutableIntStateOf(0) }
    var satellitesUsed by remember { mutableIntStateOf(0) }
    var gpsFixesReceived by remember { mutableIntStateOf(0) }
    var gpsFixesStale by remember { mutableIntStateOf(0) }
    var gpsAccepted by remember { mutableIntStateOf(0) }
    var gpsPoorAccuracy by remember { mutableIntStateOf(0) }
    var gpsTooClose by remember { mutableIntStateOf(0) }
    var gpsSuspiciousJumps by remember { mutableIntStateOf(0) }
    var gpsInvalid by remember { mutableIntStateOf(0) }
    DisposableEffect(permission, lifecycleOwner) {
        var listener: LocationListener? = null
        var gnssCallback: android.location.GnssStatus.Callback? = null
        fun stopUpdates() {
            listener?.let { manager.removeUpdates(it) }
            listener = null
            gnssCallback?.let { callback ->
                runCatching { manager.unregisterGnssStatusCallback(callback) }
            }
            gnssCallback = null
        }
        fun startUpdates() {
            if (!permission || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || listener != null) return
            val nextListener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    // Boundary capture is satellite-GPS-only. Network-assisted fixes may
                    // help Android acquire a position, but must not become plot vertices.
                    if (location.provider != LocationManager.GPS_PROVIDER) return
                    gpsFixesReceived += 1
                    val now = System.currentTimeMillis()
                    // Every fresh fix must reach the recorder. Comparing each fix against
                    // the previous fix's accuracy here can permanently starve recording:
                    // phones commonly report several consecutive fixes with equal accuracy.
                    // GpsBoundaryRecorder independently enforces accuracy, distance and
                    // plausible walking-speed rules before accepting a boundary point.
                    if (!GpsFixQuality.isFreshElapsedRealtime(location.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos())) {
                        gpsFixesStale += 1
                        return
                    }
                    latest = location
                    latestIsLiveGps = true
                    latestProvider = location.provider
                    if (recordingNow && !pausedNow) {
                        val accuracyValue = if (location.accuracy.isFinite() && location.accuracy > 0f) location.accuracy.toDouble() else null
                        val point = GeoPoint(location.latitude, location.longitude, accuracyValue, location.time)
                        when (recorder.consider(point, location.time, location.elapsedRealtimeNanos)) {
                            GpsBoundaryRecorder.Decision.Accepted -> { gpsAccepted += 1; points.add(point); warning = null }
                            GpsBoundaryRecorder.Decision.PoorAccuracy -> { gpsPoorAccuracy += 1; warning = "Location accuracy is not yet good enough. Wait for a clearer fix." }
                            GpsBoundaryRecorder.Decision.SuspiciousJump -> { gpsSuspiciousJumps += 1; warning = "A sudden location jump was ignored. Wait for the signal to settle." }
                            GpsBoundaryRecorder.Decision.Invalid -> { gpsInvalid += 1; warning = "An invalid, inaccurate or outdated location reading was ignored." }
                            GpsBoundaryRecorder.Decision.TooSoonOrTooClose -> gpsTooClose += 1
                        }
                    }
                }
                @Deprecated("Deprecated in platform API")
                override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                override fun onProviderEnabled(provider: String) { gpsError = null }
                override fun onProviderDisabled(provider: String) {
                    if (manager.getProviders(true).none { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }) {
                        gpsError = "Location services are turned off. Enable location on your phone."
                    }
                }
            }
            try {
                val enabledProviders = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    .filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }
                if (enabledProviders.isEmpty()) {
                    gpsError = "Location services are turned off. Enable location on your phone."
                    return
                }
                // Warm-start from the best recent cached fix, then listen to both satellite GPS
                // and network-assisted location. Network fixes help acquisition; the recorder
                // still rejects any point whose reported accuracy is worse than 15 metres.
                enabledProviders.mapNotNull { provider ->
                    runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
                }.filter { it.provider == LocationManager.GPS_PROVIDER }
                    .filter { GpsFixQuality.isFresh(it.time, System.currentTimeMillis()) }
                    .sortedBy { if (it.accuracy.isFinite() && it.accuracy > 0f) it.accuracy else Float.MAX_VALUE }
                    .firstOrNull()?.let { cached ->
                        latest = cached
                        latestIsLiveGps = false
                        latestProvider = cached.provider
                    }
                val requestedProviders = enabledProviders.filter { provider ->
                    runCatching {
                        manager.requestLocationUpdates(provider, 1_500L, 0f, nextListener, Looper.getMainLooper())
                    }.isSuccess
                }
                if (requestedProviders.isEmpty()) {
                    gpsError = "Unable to start location updates. Check that location services are enabled."
                    return
                }
                listener = nextListener
                if (requestedProviders.contains(LocationManager.GPS_PROVIDER)) {
                    val callback = object : android.location.GnssStatus.Callback() {
                        override fun onSatelliteStatusChanged(status: android.location.GnssStatus) {
                            satellitesInView = status.satelliteCount
                            satellitesUsed = (0 until status.satelliteCount).count { status.usedInFix(it) }
                        }
                    }
                    if (runCatching { manager.registerGnssStatusCallback(callback, android.os.Handler(Looper.getMainLooper())) }.getOrDefault(false)) {
                        gnssCallback = callback
                    }
                }
                gpsError = null
            } catch (_: SecurityException) {
                gpsError = "Location permission is unavailable. Grant precise location access."
                stopUpdates()
            } catch (e: Exception) {
                gpsError = e.message ?: "Unable to start location updates."
                stopUpdates()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startUpdates()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    if (recordingNow && !pausedNow) { recording = false; paused = true }
                    stopUpdates()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        startUpdates()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopUpdates()
        }
    }

    val nowMillis = System.currentTimeMillis()
    val fresh = latest?.let { GpsFixQuality.isFreshElapsedRealtime(it.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos()) } == true
    val liveGpsReady = latestIsLiveGps && fresh
    val accuracy = latest?.accuracy?.takeIf { it.isFinite() && it > 0f }
    val ready = liveGpsReady && latest?.let { it.accuracy.isFinite() && it.accuracy > 0f && it.accuracy <= GpsFixQuality.MAX_BOUNDARY_ACCURACY_METRES } == true
    var acquisitionSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(permission, ready) {
        if (permission && !ready) {
            acquisitionSeconds = 0
            while (true) {
                delay(1_000L)
                acquisitionSeconds += 1
            }
        } else {
            acquisitionSeconds = 0
        }
    }
    val result = remember(points.size, points.toList()) { runCatching { LandMeasurementCalculator.polygon(points.toList()) }.getOrNull() }
    val polygonError = remember(points.size, points.toList()) {
        if (points.size < 3) "Record at least three distinct boundary points."
        else runCatching { LandMeasurementCalculator.polygon(points.toList()) }.exceptionOrNull()?.message
    }

    AlertDialog(
        onDismissRequest = { recording = false; onDismiss() },
        title = { Text("GPS boundary walking") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when {
                    !permission -> "Location permission required"
                    gpsError != null -> "Location unavailable"
                    !fresh -> "Acquiring location fix"
                    !ready -> "Improving location accuracy"
                    recording && paused -> "Measurement paused"
                    restoredDraft && !recording -> "Recovered draft — review and resume when ready"
                    finished -> "Boundary capture finished"
                    recording -> "Recording boundary"
                    points.isNotEmpty() -> "Boundary capture ready"
                    else -> "Location ready — stand at the starting boundary point"
                }, style = MaterialTheme.typography.titleSmall)
                Text(if (accuracy != null && fresh) "Reported horizontal accuracy: " + String.format(Locale.getDefault(), "%.1f m", accuracy)
                    else "Waiting for a recent location reading", style = MaterialTheme.typography.bodyMedium)
                Text("Source: " + when (latestProvider) {
                    LocationManager.GPS_PROVIDER -> "Satellite GPS"
                    LocationManager.NETWORK_PROVIDER -> "Mobile network / Wi-Fi assisted"
                    else -> "Waiting for provider"
                } + if (satellitesInView > 0) " · $satellitesUsed/$satellitesInView satellites used" else "", style = MaterialTheme.typography.bodySmall)
                if (!ready) Text("Waiting for a usable location fix · ${acquisitionSeconds}s", style = MaterialTheme.typography.bodySmall)
                gpsError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                warning?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!permission) Button(onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }) { Text("Grant location") }
                    else if (finished) {
                        Button(enabled = ready && draftLoaded, onClick = {
                            recording = true
                            paused = false
                            finished = false
                            restoredDraft = false
                        }) { Text("Resume") }
                        OutlinedButton(onClick = { confirmStartOver = true }) { Text("Start over") }
                    }
                    else if (!recording) Button(enabled = ready && draftLoaded, onClick = {
                        if (points.isEmpty()) latest?.takeIf { latestIsLiveGps }?.let { loc ->
                            val first = GeoPoint(loc.latitude, loc.longitude, loc.accuracy.toDouble(), loc.time)
                            if (recorder.consider(first, loc.time, loc.elapsedRealtimeNanos) == GpsBoundaryRecorder.Decision.Accepted) {
                                gpsAccepted += 1
                                points.add(first)
                            }
                        }
                        recording = true; paused = false; restoredDraft = false
                    }) { Text(if (points.isEmpty()) "Start" else "Resume") }
                    else {
                        Button(onClick = { paused = !paused }) { Text(if (paused) "Resume" else "Pause") }
                        OutlinedButton(onClick = { recording = false; paused = false; finished = true }) { Text("Finish") }
                    }
                    OutlinedButton(enabled = points.isNotEmpty() && !recording, onClick = {
                        if (points.isNotEmpty()) {
                            points.removeAt(points.lastIndex)
                            recorder.reset()
                            points.forEach { recorder.consider(it, it.timestamp ?: System.currentTimeMillis()) }
                        }
                    }) { Text("Undo") }
                }
                if (!draftLoaded) Text("Checking for an unfinished GPS measurement…", style = MaterialTheme.typography.bodySmall)
                if (restoredDraft) Text("An unfinished measurement was recovered from this device. GPS tracking is paused until you resume.", style = MaterialTheme.typography.bodySmall)
                Text(
                    "GPS diagnostics · received $gpsFixesReceived · stale $gpsFixesStale · accepted $gpsAccepted · poor accuracy $gpsPoorAccuracy · too close/soon $gpsTooClose · jumps $gpsSuspiciousJumps · invalid $gpsInvalid",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Accepted boundary points: " + points.size, style = MaterialTheme.typography.labelLarge)
                    Box {
                        IconButton(onClick = { boundaryHelpExpanded = true }) { Text("ⓘ") }
                        DropdownMenu(expanded = boundaryHelpExpanded, onDismissRequest = { boundaryHelpExpanded = false }) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        when {
                                            points.size == 0 -> "Start at a boundary corner, then walk the full plot boundary. At least 3 distinct points are needed."
                                            points.size == 1 -> "Record at least 2 more distinct boundary points before you can save this plot."
                                            points.size == 2 -> "Record at least 1 more distinct boundary point before you can save this plot."
                                            polygonError != null -> polygonError
                                            recording -> "Finish or pause boundary recording before saving."
                                            name.isBlank() -> "Enter a plot name to enable Save plot."
                                            else -> "Your boundary is ready. Review the area and perimeter, then save the plot."
                                        } + if (!ready) " Location is still acquiring a usable fix; new boundary points will be accepted when accuracy is 15 m or better." else ""
                                    )
                                },
                                onClick = { boundaryHelpExpanded = false }
                            )
                        }
                    }
                }
                if (result != null) {
                    Text("Estimated area: " + String.format(Locale.getDefault(), "%.2f m²", result.areaSquareMetres))
                    Text(String.format(Locale.getDefault(), "%.3f acres · %.3f ha", result.area(LandAreaUnit.ACRES), result.area(LandAreaUnit.HECTARES)))
                    Text("Perimeter: " + String.format(Locale.getDefault(), "%.2f m", result.perimeterMetres))
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plot name") }, singleLine = true)
                Text("Plot type")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Field", "Garden", "Poultry", "Fish pond", "Livestock").chunked(2).forEach { rowTypes ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowTypes.forEach { type ->
                                FilterChip(
                                    modifier = Modifier.weight(1f),
                                    selected = plotType == type,
                                    onClick = { plotType = type },
                                    label = { Text(type, maxLines = 1) }
                                )
                            }
                            if (rowTypes.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Text("Production unit (optional)", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(units.firstOrNull { it.id == linkedUnit }?.name ?: "No linked unit")
                }
                DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                    DropdownMenuItem(text = { Text("No linked unit") }, onClick = { linkedUnit = null; unitMenu = false })
                    units.forEach { existing ->
                        DropdownMenuItem(text = { Text(existing.name) }, onClick = { linkedUnit = existing.id; unitMenu = false })
                    }
                }
                LazyColumn(Modifier.heightIn(max = 100.dp)) {
                    itemsIndexed(points) { index, point ->
                        Text((index + 1).toString() + ". " + String.format(Locale.US, "%.6f, %.6f · ±%.1f m",
                            point.latitude, point.longitude, point.accuracyMetres ?: 0.0), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text("Walk the full boundary and finish near the starting point. GPS results are estimates, not legal surveys.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = !recording && name.isNotBlank() && points.size >= 3 && result != null, onClick = {
                val measurement = result ?: return@TextButton
                onSave(LandPlot(name = name.trim(), plotType = plotType, shapeType = "POLYGON", measurementMethod = "GPS",
                    areaSquareMetres = measurement.areaSquareMetres, perimeterMetres = measurement.perimeterMetres, productionUnitId = linkedUnit?.takeIf { id -> units.any { it.id == id } }), points.toList())
            }) { Text("Save plot") }
        },
        dismissButton = { TextButton(onClick = { recording = false; onDismiss() }) { Text("Close") } }
    )
    if (confirmStartOver) {
        AlertDialog(
            onDismissRequest = { confirmStartOver = false },
            title = { Text("Start a new boundary?") },
            text = { Text("This will clear the points in the current measurement. You cannot undo this action.") },
            confirmButton = {
                TextButton(onClick = {
                    points.clear()
                    recorder.reset()
                    recording = false
                    paused = false
                    finished = false
                    restoredDraft = false
                    warning = null
                    gpsAccepted = 0
                    gpsPoorAccuracy = 0
                    gpsTooClose = 0
                    gpsSuspiciousJumps = 0
                    gpsInvalid = 0
                    confirmStartOver = false
                }) { Text("Start over") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStartOver = false }) { Text("Cancel") }
            }
        )
    }
}
