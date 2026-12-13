package com.farmdecor.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.util.Log
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ImageCapture.OutputFileOptions
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox


import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.text.HtmlCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

private data class PlantIdentificationReport(
    val result: IdentifyResponseDto,
    val imagePaths: List<String> = emptyList(),
    val imageUris: List<Uri> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

private fun printPlantReports(context: Context, reports: List<PlantIdentificationReport>) {
    if (reports.isEmpty()) return
    val file = runCatching { createPlantReportsPdf(context, reports) }.getOrElse { error ->
        Log.e("GrowAssistantPDF", "Could not create plant identification PDF", error)
        return
    }
    val manager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val pageCount = reports.size
    manager.print(
        "Farm Decor plant identification",
        object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal.isCanceled) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal,
                callback: WriteResultCallback
            ) {
                try {
                    if (cancellationSignal.isCanceled) {
                        callback.onWriteCancelled()
                        return
                    }
                    FileInputStream(file).use { source ->
                        FileOutputStream(destination.fileDescriptor).use { output -> source.copyTo(output) }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (error: Exception) {
                    callback.onWriteFailed(error.message ?: "The PDF could not be sent to the printer.")
                } finally {
                    runCatching { destination.close() }
                }
            }
        },
        PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
    )
}

private fun createPlantReportsPdf(context: Context, reports: List<PlantIdentificationReport>): File {
    val document = PdfDocument()
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 22f; isFakeBoldText = true }
    val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 15f; isFakeBoldText = true }
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
    val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f }
    reports.forEachIndexed { index, report ->
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, index + 1).create())
        val canvas = page.canvas
        var y = 42f
        canvas.drawText("Farm Decor · Grow Assistant", 40f, y, mutedPaint)
        y += 32f
        canvas.drawText("Plant identification report", 40f, y, titlePaint)
        y += 24f
        val bitmap = report.imagePaths.firstOrNull()?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
            ?: report.imageUris.firstOrNull()?.let { uri ->
                runCatching { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
        if (bitmap != null) {
            val maxWidth = 515f
            val maxHeight = 245f
            val scale = minOf(maxWidth / bitmap.width, maxHeight / bitmap.height)
            val width = bitmap.width * scale
            val height = bitmap.height * scale
            canvas.drawBitmap(bitmap, null, RectF(40f, y, 40f + width, y + height), null)
            y += height + 24f
            bitmap.recycle()
        }
        val match = report.result.identification
        val plantName = match?.commonName ?: match?.scientificName ?: "No likely plant match returned"
        canvas.drawText(plantName.take(65), 40f, y, headingPaint)
        y += 22f
        match?.scientificName?.takeIf { it.isNotBlank() }?.let {
            canvas.drawText(it.take(85), 40f, y, mutedPaint)
            y += 18f
        }
        match?.confidence?.let { confidenceLabel(it) }?.let {
            canvas.drawText("Identification confidence: $it", 40f, y, bodyPaint)
            y += 20f
        }
        y += 4f
        if (match?.candidates.orEmpty().size > 1) {
            canvas.drawText("Other possibilities", 40f, y, headingPaint)
            y += 20f
            match?.candidates.orEmpty().drop(1).take(6).forEach { candidate ->
                val name = candidate.commonName ?: candidate.scientificName ?: "Possible match"
                canvas.drawText("• $name".take(85), 48f, y, bodyPaint)
                y += 17f
            }
        }
        report.result.farmDecorPlant?.let { plant ->
            y += 8f
            canvas.drawText("Farm Decor catalogue: ${plant.name}", 40f, y, headingPaint)
            y += 20f
            canvas.drawText(if (plant.guideAvailable) "Growing guidance is available." else "No growing guide is currently available.", 40f, y, bodyPaint)
            y += 18f
        }
        if (report.result.guides.isNotEmpty()) {
            y += 8f
            canvas.drawText("Related growing guides", 40f, y, headingPaint)
            y += 20f
            report.result.guides.take(8).forEach { guide ->
                canvas.drawText("• ${guide.title}".take(90), 48f, y, bodyPaint)
                y += 17f
            }
        }
        y += 16f
        canvas.drawText("Identified: ${java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(report.createdAt))}", 40f, y, mutedPaint)
        canvas.drawText("Identification results are suggestions; verify uncertain matches before acting.", 40f, 812f, mutedPaint)
        document.finishPage(page)
    }
    val directory = File(context.cacheDir, "grow-assistant-reports").apply { mkdirs() }
    val file = File(directory, "plant-identification-${System.currentTimeMillis()}.pdf")
    FileOutputStream(file).use { document.writeTo(it) }
    document.close()
    return file
}

private fun confidenceLabel(score: Double): String? {
    if (!score.isFinite() || score < 0.0) return null
    val normalized = if (score <= 1.0) score else if (score <= 100.0) score / 100.0 else return null
    return when {
        normalized >= 0.70 -> "Strong match"
        normalized >= 0.40 -> "Possible match"
        else -> "Uncertain identification"
    }
}

private data class OfflineGuide(
    val id: String,
    val title: String,
    val summary: String,
    val content: String
)

/** Small bundled fallback. Server guides will replace these after the first successful sync. */
private val OFFLINE_GUIDES = listOf(
    OfflineGuide(
        "container-garden",
        "Container vegetable gardening",
        "Grow vegetables where garden space is limited.",
        "Choose a clean bucket, sack or container with drainage holes. Use a suitable growing medium mixed with mature compost. Place it where the crop receives enough sunlight, water consistently without waterlogging, and check leaves regularly for pests. Choose a container size that suits the crop's roots."
    ),
    OfflineGuide(
        "compost-basics",
        "Making compost",
        "Turn suitable farm and kitchen waste into a soil amendment.",
        "Mix dry materials such as dry leaves with green materials such as fresh plant trimmings. Keep the pile moist but not waterlogged and turn it periodically to introduce air. Avoid adding plastics, treated materials or meat and dairy waste to a simple household compost pile. Allow the material to mature before applying it."
    ),
    OfflineGuide(
        "small-poultry",
        "Starting a small poultry unit",
        "Plan housing, feeding, water and health management.",
        "Prepare a secure, dry and well-ventilated shelter before bringing in birds. Provide clean water and suitable feed every day. Follow a vaccination and biosecurity plan recommended by a local veterinary professional. Keep records of feed, mortality, treatments and production."
    )
)

@Composable
fun CropGrowingGuides(cropName: String) {
    val context = LocalContext.current
    val dao = remember(context) { GrowAssistantDb.get(context).guides() }
    val savedGuides by dao.observeGuides().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var expanded by remember(cropName) { mutableStateOf(false) }
    var loading by remember(cropName) { mutableStateOf(false) }
    var error by remember(cropName) { mutableStateOf<String?>(null) }
    var results by remember(cropName) { mutableStateOf<List<GrowGuideEntity>>(emptyList()) }
    var openedGuide by remember(cropName) { mutableStateOf<GrowGuideEntity?>(null) }
    var opening by remember(cropName) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = {
                expanded = !expanded
                if (expanded && results.isEmpty() && !loading) {
                    loading = true
                    error = null
                    scope.launch {
                        try {
                            val response = GrowAssistantApi().searchGuides(cropName)
                            if (!response.success) throw GrowAssistantApiException(response.message ?: "Growing guides could not be searched.")
                            response.guides.forEach { remote ->
                                val key = "server-${remote.id}"
                                val cached = dao.getGuide(key)
                                dao.upsert(
                                    GrowGuideEntity(
                                        guideId = key,
                                        title = remote.title,
                                        summary = remote.shortDescription,
                                        coverPhotoUrl = remote.coverPhotoUrl,
                                        content = cached?.content.orEmpty(),
                                        contentFormat = cached?.contentFormat ?: "plain",
                                        contentVersion = cached?.contentVersion ?: 1,
                                        lastFetchedAt = cached?.lastFetchedAt ?: 0L,
                                        isBookmarked = cached?.isBookmarked ?: false,
                                        isSavedOffline = cached?.isSavedOffline ?: false
                                    )
                                )
                            }
                            results = response.guides.mapNotNull { dao.getGuide("server-${it.id}") }
                            if (results.isEmpty()) error = "No published growing guides were found for $cropName yet."
                        } catch (e: Exception) {
                            error = e.message ?: "The guide library is unavailable. Showing matching guides already saved on this device."
                            results = savedGuides.filter { guide ->
                                guide.title.contains(cropName, ignoreCase = true) || guide.summary.contains(cropName, ignoreCase = true)
                            }
                        } finally {
                            loading = false
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (expanded) "Hide growing guides" else "Find $cropName growing guides") }

        if (expanded) {
            if (loading) Text("Searching Farm Decor's growing guide library…", style = MaterialTheme.typography.bodySmall)
            results.forEach { guide ->
                TextButton(
                    onClick = {
                        if (guide.content.isNotBlank()) {
                            openedGuide = guide
                        } else {
                            opening = true
                            error = null
                            scope.launch {
                                try {
                                    val remoteId = guide.guideId.removePrefix("server-").toLong()
                                    val response = GrowAssistantApi().fetchGuide(remoteId)
                                    if (!response.success) throw GrowAssistantApiException(response.message ?: "This guide could not be loaded.")
                                    val detail = response.guide ?: throw GrowAssistantApiException("The server did not return this guide.")
                                    val updated = guide.copy(
                                        title = detail.title,
                                        summary = detail.shortDescription,
                                        content = GrowAssistantJson.instance.encodeToString(detail.content),
                                        contentFormat = "blocks-json",
                                        lastFetchedAt = System.currentTimeMillis(),
                                        isSavedOffline = true
                                    )
                                    dao.upsert(updated)
                                    openedGuide = updated
                                } catch (e: Exception) {
                                    error = e.message ?: "This guide could not be loaded. Please try again."
                                } finally {
                                    opening = false
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(guide.title, fontWeight = FontWeight.SemiBold)
                        if (guide.summary.isNotBlank()) Text(guide.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            listOfNotNull(if (guide.isBookmarked) "Bookmarked" else null, if (guide.isSavedOffline) "Saved offline" else null).joinToString(" · ").ifBlank { "Open guide" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (opening) Text("Opening guide…", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }

    openedGuide?.let { guide ->
        AlertDialog(
            onDismissRequest = { openedGuide = null },
            title = { Text(guide.title) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { GuideContent(guide) } },
            confirmButton = {
                TextButton(onClick = { openedGuide = null }) { Text("Close") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        scope.launch { dao.setBookmarked(guide.guideId, !guide.isBookmarked) }
                        openedGuide = guide.copy(isBookmarked = !guide.isBookmarked)
                    }) { Text(if (guide.isBookmarked) "Remove bookmark" else "Bookmark") }
                    if (guide.guideId.startsWith("server-")) {
                        TextButton(onClick = {
                            scope.launch { dao.setSavedOffline(guide.guideId, !guide.isSavedOffline) }
                            openedGuide = guide.copy(isSavedOffline = !guide.isSavedOffline)
                        }) { Text(if (guide.isSavedOffline) "Remove offline copy" else "Save offline") }
                    }
                }
            }
        )
    }
}

@Composable
fun GrowAssistantScreen(vm: FarmViewModel) {
    val context = LocalContext.current
    val activities by vm.activities.collectAsState()
    val cropCycles by vm.cropProductionCycles.collectAsState()
    val cropHealthLinks by vm.cropHealthAssessmentLinks.collectAsState()
    val cropGardenActivities = activities.filter { it.type == ActivityType.CROPS || it.type == ActivityType.GARDEN }
    val scope = rememberCoroutineScope()
    var cameraVisible by remember { mutableStateOf(false) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var photoProcessing by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var isIdentifying by remember { mutableStateOf(false) }
    var identification by remember { mutableStateOf<IdentifyResponseDto?>(null) }
    var identificationError by remember { mutableStateOf<String?>(null) }
    var isCheckingHealth by remember { mutableStateOf(false) }
    var healthResult by remember { mutableStateOf<DiseaseIdentificationDto?>(null) }
    var healthError by remember { mutableStateOf<String?>(null) }
    var healthCropName by remember { mutableStateOf("") }
    var healthCheckCycleId by remember { mutableStateOf<Long?>(null) }
    var showHealthCheckCyclePicker by remember { mutableStateOf(false) }
    var healthCheckLinkMessage by remember { mutableStateOf<String?>(null) }
    var selectedHealthAssessmentId by remember { mutableStateOf<String?>(null) }
    var selectedHealthCycleId by remember { mutableStateOf<Long?>(null) }
    var healthLinkError by remember { mutableStateOf<String?>(null) }
    var showAllHealthHistory by remember { mutableStateOf(false) }
    var showAddToFarm by remember { mutableStateOf(false) }
    var selectedActivityId by remember { mutableStateOf<Long?>(null) }
    var newActivityType by remember { mutableStateOf(ActivityType.CROPS) }
    var hasChosenFarmTarget by remember { mutableStateOf(false) }
    var isSavingPlant by remember { mutableStateOf(false) }
    var farmSaveMessage by remember { mutableStateOf<String?>(null) }
    var isLoadingGuide by remember { mutableStateOf<String?>(null) }
    var guideError by remember { mutableStateOf<String?>(null) }
    var guideSyncMessage by remember { mutableStateOf<String?>(null) }
    val growDb = remember { GrowAssistantDb.get(context) }
    val guideDao = remember { growDb.guides() }
    val historyDao = remember { growDb.history() }
    val diseaseHistoryDao = remember { growDb.diseaseHistory() }
    val diseaseHistoryItems by diseaseHistoryDao.observeHistory(20).collectAsState(initial = emptyList())
    val guides by guideDao.observeGuides().collectAsState(initial = emptyList())
    var historyLimit by remember { mutableStateOf(20) }
    val historyItems by historyDao.observeHistory(historyLimit).collectAsState(initial = emptyList())
    val historyCount by historyDao.observeCount().collectAsState(initial = 0)
    var showHistoryDialog by remember { mutableStateOf(false) }
    var selectedHistoryIds by remember { mutableStateOf(setOf<String>()) }
    var openedHistory by remember { mutableStateOf<PlantIdentificationHistoryEntity?>(null) }
    var openedGuideId by remember { mutableStateOf<String?>(null) }
    val openedGuide = guides.firstOrNull { it.guideId == openedGuideId }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val photoCache = File(context.cacheDir, "grow-assistant")
            photoCache.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 24L * 60 * 60 * 1000 }?.forEach { it.delete() }
        }
        val syncPrefs = context.getSharedPreferences("grow_assistant_sync", Context.MODE_PRIVATE)
        if (!syncPrefs.getBoolean("guides_synced_successfully", false) || guideDao.count() == 0) {
            guideDao.insertFallbackGuides(OFFLINE_GUIDES.map { guide ->
                GrowGuideEntity(guideId = guide.id, title = guide.title, summary = guide.summary, content = guide.content, isSavedOffline = true)
            })
        }
        val now = System.currentTimeMillis()
        val lastAttempt = syncPrefs.getLong("guides_last_attempt", 0L)
        if (now - lastAttempt > 15L * 60 * 1000) {
            syncPrefs.edit().putLong("guides_last_attempt", now).apply()
            try {
                val response = GrowAssistantApi().searchGuides()
                if (response.success && response.guides.isNotEmpty()) {
                    cacheGuideSummaries(guideDao, response.guides)
                    guideDao.removeUnbookmarkedFallbackGuides()
                    syncPrefs.edit().putBoolean("guides_synced_successfully", true).apply()
                    guideSyncMessage = null
                } else if (response.success) {
                    guideSyncMessage = "No published online guides are available yet. Your offline starter guides remain available."
                } else {
                    guideSyncMessage = "The online guide library is unavailable. Your offline guides are still available."
                }
            } catch (_: Exception) {
                guideSyncMessage = "Offline mode: your starter and saved guides remain available."
            }
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Android owns the permission experience. On denial, do not show a custom rationale
        // or settings prompt; the user can retry or choose a photo from the system Photo Picker.
        if (granted) {
            permissionMessage = null
            cameraVisible = true
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris ->
        if (uris.isNotEmpty()) {
            val remaining = (5 - selectedPhotos.size).coerceAtLeast(0)
            if (remaining == 0) {
                permissionMessage = "You can submit up to five photos of the same plant."
            } else {
                photoProcessing = true
                scope.launch {
                    val prepared = mutableListOf<Uri>()
                    var failedCount = 0
                    var lastPhotoPreparationError: String? = null
                    uris.take(remaining).forEach { uri ->
                        try {
                            prepared += compressGrowPhoto(context, uri)
                        } catch (error: Exception) {
                            Log.e("GrowAssistantPhoto", "Gallery preparation failed; scheme=${uri.scheme}, mime=${runCatching { context.contentResolver.getType(uri) }.getOrNull()}", error)
                            lastPhotoPreparationError = error.message
                            failedCount++
                        }
                    }
                    selectedPhotos = selectedPhotos + prepared
                    identification = null
                    healthResult = null
                    healthError = null
                    identificationError = null
                    photoProcessing = false
                    permissionMessage = when {
                        prepared.isEmpty() -> "We couldn't prepare any of those photos. ${lastPhotoPreparationError ?: "Please choose another image."}"
                        failedCount > 0 -> "${failedCount} photo(s) could not be prepared and were not added. ${prepared.size} photo(s) are ready."
                        else -> null
                    }
                }
            }
        }
    }

    BackHandler(enabled = cameraVisible) { cameraVisible = false }

    if (cameraVisible) {
        PlantCameraCapture(
            onPhotoCaptured = { uri ->
                cameraVisible = false
                photoProcessing = true
                scope.launch {
                    try {
                        val prepared = compressGrowPhoto(context, uri)
                        selectedPhotos = selectedPhotos + prepared
                        healthResult = null
                        healthError = null
                        permissionMessage = null
                    } catch (error: Exception) {
                        Log.e("GrowAssistantPhoto", "Camera preparation failed", error)
                        permissionMessage = "We couldn't process that photo. It was not added. ${error.message ?: "Please try again."}"
                    } finally {
                        identification = null
                        identificationError = null
                        photoProcessing = false
                    }
                }
            },
            onCancel = { cameraVisible = false }
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Grow Assistant", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Identify plants and learn how to grow them. Plant identification will use Farm Decor's secure service; your photo will not be sent directly to an identification provider by the app.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FarmCard(
            modifier = Modifier.fillMaxWidth(),
            colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Identify a plant", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showHistoryDialog = true; selectedHistoryIds = emptySet(); historyLimit = 20 }) { Text("ⓘ History") }
                }
                Text("Take a clear photo of the whole plant, leaf, flower or fruit. You can also choose a photo already on your phone.")
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) cameraVisible = true else {
                            cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                    },
                    enabled = selectedPhotos.size < 5
                ) { Text(if (selectedPhotos.isEmpty()) "Open camera" else "Take another photo") }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = selectedPhotos.size < 5
                ) { Text(if (selectedPhotos.isEmpty()) "Choose photo(s)" else "Choose more photos") }
            }
        }

        permissionMessage?.let { message ->
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { permissionMessage = null }) { Text("Dismiss") }
                }
            }
        }

        if (photoProcessing) {
            Text("Preparing photo…", style = MaterialTheme.typography.bodyMedium)
        }

        if (selectedPhotos.isNotEmpty()) {
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Photos ready · ${selectedPhotos.size}/5", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        selectedPhotos.forEachIndexed { index, photo ->
                            Column(Modifier.width(176.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = "Plant photograph ${index + 1}",
                                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f)
                                )
                                TextButton(onClick = {
                                    selectedPhotos = selectedPhotos.filterIndexed { itemIndex, _ -> itemIndex != index }
                                    identification = null
                                    healthResult = null
                                    healthError = null
                                }) { Text("Remove photo") }
                            }
                        }
                    }
                    Text("Use up to five photos of the same plant, such as the whole plant, leaves, flowers or fruit. Photos are resized on this device before being sent securely to Farm Decor's API.", style = MaterialTheme.typography.bodySmall)
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isIdentifying && !photoProcessing,
                        onClick = {
                            scope.launch {
                                isIdentifying = true
                                identificationError = null
                                identification = null
                                try {
                                    val photos = selectedPhotos.toList()
                                    val imageBytes = withContext(Dispatchers.IO) {
                                        photos.map { photo ->
                                            context.contentResolver.openInputStream(photo)?.use { input ->
                                                readBoundedGrowPhoto(input)
                                            } ?: throw IllegalArgumentException("One of the selected photos could not be opened.")
                                        }
                                    }
                                    val response = GrowAssistantApi().identify(context, imageBytes)
                                    if (!response.success) throw GrowAssistantApiException(response.message ?: response.error?.toString() ?: "Plant identification was not completed.")
                                    identification = response
                                    cacheGuideSummaries(guideDao, response.guides)
                                    runCatching {
                                        val historyId = UUID.randomUUID().toString()
                                        val savedImages = withContext(Dispatchers.IO) {
                                            persistIdentificationPhotos(context, photos, historyId)
                                        }
                                        historyDao.insert(
                                            PlantIdentificationHistoryEntity(
                                                id = historyId,
                                                resultJson = GrowAssistantJson.instance.encodeToString(response),
                                                imagePathsJson = GrowAssistantJson.instance.encodeToString(savedImages),
                                                createdAt = System.currentTimeMillis()
                                            )
                                        )
                                    }.onFailure { error ->
                                        Log.e("GrowAssistantHistory", "Could not save plant identification history", error)
                                        identificationError = "Plant identified, but its history could not be saved on this device."
                                    }
                                } catch (error: Exception) {
                                    identificationError = error.message ?: "Farm Decor could not identify this plant. Please try again."
                                } finally {
                                    isIdentifying = false
                                }
                            }
                        }
                    ) { Text(if (isIdentifying) "Identifying…" else "Identify plant") }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedPhotos.size < 5,
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) cameraVisible = true else cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                    ) { Text("Take another photo") }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selectedPhotos.size < 5,
                        onClick = { photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    ) { Text("Choose more photos") }
                    OutlinedButton(onClick = { selectedPhotos = emptyList(); identification = null; healthResult = null; healthError = null }) { Text("Clear photos") }
                }
            }
        }

        identificationError?.let { error ->
            FarmCard(Modifier.fillMaxWidth()) {
                Text(error, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.error)
            }
        }

        identification?.let { result ->
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Identification result", style = MaterialTheme.typography.titleLarge)
                    val match = result.identification
                    Text(match?.commonName ?: match?.scientificName ?: "No likely plant match returned", style = MaterialTheme.typography.titleMedium)
                    match?.scientificName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    match?.confidence?.let { score ->
                        confidenceLabel(score)?.let { label ->
                            Text("Identification confidence: $label", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedButton(onClick = {
                        printPlantReports(context, listOf(PlantIdentificationReport(result = result, imageUris = selectedPhotos)))
                    }, modifier = Modifier.fillMaxWidth()) { Text("Print result as PDF") }
                    if (match?.candidates.orEmpty().size > 1) {
                        Text("Other possibilities", style = MaterialTheme.typography.titleSmall)
                        match?.candidates.orEmpty().drop(1).forEach { candidate ->
                            Text("• ${candidate.commonName ?: candidate.scientificName ?: "Possible match"}")
                        }
                    }
                    if (result.farmDecorPlant != null) {
                        Text(
                            if (result.farmDecorPlant.guideAvailable) "Farm Decor has growing guidance for this plant." else "This plant is identified, but a Farm Decor guide is not available yet.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text("No exact Farm Decor catalogue match was found. You can still add the identified plant to My Farm.", style = MaterialTheme.typography.bodySmall)
                    }
                    val plantName = result.farmDecorPlant?.name ?: match?.commonName ?: match?.scientificName
                    if (!plantName.isNullOrBlank()) {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedActivityId = null
                                newActivityType = ActivityType.CROPS
                                hasChosenFarmTarget = false
                                isSavingPlant = false
                                farmSaveMessage = null
                                showAddToFarm = true
                            }
                        ) { Text("Add to My Farm") }
                    }
                    result.guides.forEach { guide ->
                        Text("• ${guide.title}", style = MaterialTheme.typography.bodySmall)
                    }
                    farmSaveMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        Text("Growing guides", style = MaterialTheme.typography.titleLarge)
        Text(
            "Browse Farm Decor guides and your saved offline reading. Opening an online guide saves its text for offline use; guide images are not downloaded yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        guides.forEach { guide ->
            FarmCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (guide.content.isNotBlank()) {
                        openedGuideId = guide.guideId
                    } else if (guide.guideId.startsWith("server-")) {
                        isLoadingGuide = guide.guideId
                        guideError = null
                        scope.launch {
                            try {
                                val remoteId = guide.guideId.removePrefix("server-").toLong()
                                val response = GrowAssistantApi().fetchGuide(remoteId)
                                if (!response.success) throw GrowAssistantApiException(response.message ?: "This guide could not be loaded.")
                                val detail = response.guide ?: throw GrowAssistantApiException("The server did not return this guide.")
                                val cached = guideDao.getGuide(guide.guideId) ?: guide
                                guideDao.upsert(
                                    cached.copy(
                                        title = detail.title,
                                        summary = detail.shortDescription,
                                        content = GrowAssistantJson.instance.encodeToString(detail.content),
                                        contentFormat = "blocks-json",
                                        lastFetchedAt = System.currentTimeMillis(),
                                        isSavedOffline = true
                                    )
                                )
                                openedGuideId = guide.guideId
                            } catch (error: Exception) {
                                guideError = error.message ?: "This guide could not be loaded. Please try again."
                            } finally {
                                isLoadingGuide = null
                            }
                        }
                    } else {
                        openedGuideId = guide.guideId
                    }
                }
            ) {
                Column {
                    if (!guide.coverPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = guide.coverPhotoUrl,
                            contentDescription = "Cover photograph for ${guide.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        )
                    }
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(guide.title, style = MaterialTheme.typography.titleMedium)
                    Text(guide.summary, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOfNotNull(if (guide.isBookmarked) "Bookmarked" else null, if (guide.isSavedOffline) "Available offline" else null).joinToString(" · ").ifBlank { "Read guide" },
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge
                    )
                    }
                }
            }
        }
        guideError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        guideSyncMessage?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        isLoadingGuide?.let { Text("Loading guide…", style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(8.dp))
    }


        FarmCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Plant Health Check", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showAllHealthHistory = !showAllHealthHistory }) {
                        Text(if (showAllHealthHistory) "Hide history" else "History · ${diseaseHistoryItems.size}")
                    }
                }
                Text(
                    "Check photographs for possible diseases or pests. Use clear close-ups of affected leaves, stems or fruit. All selected photos must show the same plant.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = healthCropName,
                    onValueChange = { healthCropName = it.take(120) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Crop or plant name (optional)") },
                    supportingText = { Text("This labels your saved check; the assessment is based on the photographs.") },
                    singleLine = true
                )
                val selectedHealthCycle = cropCycles.firstOrNull { it.id == healthCheckCycleId }
                OutlinedButton(
                    onClick = { showHealthCheckCyclePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(selectedHealthCycle?.let { "Crop cycle: ${it.cropName} · Change" } ?: "Link this check to a crop cycle (optional)")
                }
                selectedHealthCycle?.let {
                    Text("This health assessment will be added to the selected crop cycle when the check is saved.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                healthCheckLinkMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedPhotos.isNotEmpty() && !isCheckingHealth && !photoProcessing,
                    onClick = {
                        scope.launch {
                            isCheckingHealth = true
                            healthError = null
                            healthResult = null
                            try {
                                val photos = selectedPhotos.toList()
                                val imageBytes = withContext(Dispatchers.IO) {
                                    photos.map { photo ->
                                        context.contentResolver.openInputStream(photo)?.use { input ->
                                            readBoundedGrowPhoto(input)
                                        } ?: throw IllegalArgumentException("One of the selected photos could not be opened.")
                                    }
                                }
                                val response = GrowAssistantApi().identifyDisease(context, imageBytes, healthCropName)
                                if (!response.success) throw GrowAssistantApiException(response.message ?: "Plant health check was not completed.")
                                healthResult = response
                                runCatching {
                                    val historyId = UUID.randomUUID().toString()
                                    val savedImages = withContext(Dispatchers.IO) {
                                        persistIdentificationPhotos(context, photos, historyId)
                                    }
                                    diseaseHistoryDao.insert(
                                        DiseaseIdentificationHistoryEntity(
                                            id = historyId,
                                            resultJson = GrowAssistantJson.instance.encodeToString(response),
                                            imagePathsJson = GrowAssistantJson.instance.encodeToString(savedImages),
                                            createdAt = System.currentTimeMillis()
                                        )
                                    )
                                    healthCheckCycleId?.let { cycleId ->
                                        vm.linkHealthAssessmentToCycle(
                                            historyId,
                                            cycleId,
                                            onDone = { healthCheckLinkMessage = "Health check saved and linked to the selected crop cycle." },
                                            onError = { healthCheckLinkMessage = "Health check saved, but its crop-cycle link failed: " + it }
                                        )
                                    } ?: run {
                                        healthCheckLinkMessage = "Health check saved to Grow Assistant history."
                                    }
                                }.onFailure { error ->
                                    Log.e("GrowAssistantHealth", "Could not save plant health history", error)
                                    healthError = "The assessment completed, but its history could not be saved on this device."
                                }
                            } catch (error: Exception) {
                                healthError = error.message ?: "Farm Decor could not complete the plant health check. Please try again."
                            } finally {
                                isCheckingHealth = false
                            }
                        }
                    }
                ) { Text(if (isCheckingHealth) "Checking plant health…" else "Check plant health") }

                healthError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                healthResult?.let { result ->
                    HorizontalDivider()
                    Text(
                        if (result.results.isEmpty()) "No likely condition identified" else "Possible conditions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    result.results.forEachIndexed { index, candidate ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${index + 1}. ${candidate.name}", style = MaterialTheme.typography.bodyLarge)
                            Text("EPPO: ${candidate.eppoCode} · Confidence: ${(candidate.confidence * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(result.message.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    Text(result.disclaimer.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (showAllHealthHistory) {
                    HorizontalDivider()
                    Text("Recent plant health checks", style = MaterialTheme.typography.titleMedium)
                    if (diseaseHistoryItems.isEmpty()) {
                        Text("Your completed plant health checks will appear here.")
                    } else {
                        diseaseHistoryItems.take(20).forEach { item ->
                            val savedPaths = runCatching { GrowAssistantJson.instance.decodeFromString<List<String>>(item.imagePathsJson) }.getOrDefault(emptyList())
                            val savedResult = runCatching { GrowAssistantJson.instance.decodeFromString<DiseaseIdentificationDto>(item.resultJson) }.getOrNull()
                            Row(Modifier.fillMaxWidth().clickable {
                                healthResult = savedResult
                                healthCropName = savedResult?.cropName.orEmpty()
                                showAllHealthHistory = false
                            }, verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = savedPaths.firstOrNull()?.let { File(it) },
                                    contentDescription = "Open saved plant health check",
                                    modifier = Modifier.width(64.dp).aspectRatio(1f)
                                )
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(savedResult?.results?.firstOrNull()?.name ?: "Inconclusive assessment", style = MaterialTheme.typography.titleSmall)
                                    Text(java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(item.createdAt)), style = MaterialTheme.typography.bodySmall)
                                    val linkedCycleId = cropHealthLinks.firstOrNull { it.assessmentId == item.id }?.cropProductionCycleId
                                    val linkedCycle = cropCycles.firstOrNull { it.id == linkedCycleId }
                                    Text(linkedCycle?.let { "Crop cycle: ${it.cropName} · ${it.varietyName}".trimEnd(' ', '·') } ?: if (linkedCycleId != null) "Linked crop cycle unavailable" else "Not linked to a crop cycle", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    TextButton(onClick = { selectedHealthAssessmentId = item.id; selectedHealthCycleId = linkedCycleId; healthLinkError = null }) { Text(if (linkedCycleId == null) "Link to crop cycle" else "Change crop cycle") }
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        savedPaths.forEach { path -> runCatching { File(path).delete() } }
                                        savedPaths.firstOrNull()?.let { runCatching { File(it).parentFile?.deleteRecursively() } }
                                        diseaseHistoryDao.delete(item.id)
                                        vm.unlinkHealthAssessment(item.id)
                                    }
                                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                    selectedHealthAssessmentId?.let { assessmentId ->
                        AlertDialog(
                            onDismissRequest = { selectedHealthAssessmentId = null; healthLinkError = null },
                            title = { Text("Link health check to crop cycle") },
                            text = {
                                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Choose the crop cycle this assessment belongs to. The saved health check and photographs remain in Grow Assistant history.")
                                    if (cropCycles.isEmpty()) Text("Create a crop cycle in My Farm first.")
                                    cropCycles.forEach { cycle ->
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { selectedHealthCycleId = cycle.id }) {
                                            RadioButton(selected = selectedHealthCycleId == cycle.id, onClick = { selectedHealthCycleId = cycle.id })
                                            Column {
                                                Text(cycle.cropName + if (cycle.varietyName.isBlank()) "" else " · ${cycle.varietyName}")
                                                Text("Planted ${java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(cycle.plantedAt))}", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    healthLinkError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                                }
                            },
                            confirmButton = {
                                TextButton(enabled = selectedHealthCycleId != null, onClick = {
                                    selectedHealthCycleId?.let { cycleId ->
                                        vm.linkHealthAssessmentToCycle(assessmentId, cycleId, onDone = { selectedHealthAssessmentId = null; healthLinkError = null }, onError = { healthLinkError = it })
                                    }
                                }) { Text("Save link") }
                            },
                            dismissButton = {
                                Row {
                                    if (cropHealthLinks.any { it.assessmentId == assessmentId && it.cropProductionCycleId != null }) {
                                        TextButton(onClick = { vm.unlinkHealthAssessment(assessmentId, onDone = { selectedHealthAssessmentId = null; healthLinkError = null }, onError = { healthLinkError = it }) }) { Text("Unlink") }
                                    }
                                    TextButton(onClick = { selectedHealthAssessmentId = null; healthLinkError = null }) { Text("Cancel") }
                                }
                            }
                        )
                    }
                }
            }
        }

        if (showHealthCheckCyclePicker) {
            AlertDialog(
                onDismissRequest = { showHealthCheckCyclePicker = false },
                title = { Text("Link to a crop cycle") },
                text = {
                    Column(
                        Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Choose the crop cycle this health check belongs to. You can also leave it unlinked and connect it later from history.")
                        cropCycles.forEach { cycle ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    healthCheckCycleId = cycle.id
                                    healthCropName = cycle.cropName
                                    healthCheckLinkMessage = null
                                    showHealthCheckCyclePicker = false
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = healthCheckCycleId == cycle.id,
                                    onClick = {
                                        healthCheckCycleId = cycle.id
                                        healthCropName = cycle.cropName
                                        healthCheckLinkMessage = null
                                        showHealthCheckCyclePicker = false
                                    }
                                )
                                Column {
                                    Text(cycle.cropName + if (cycle.varietyName.isBlank()) "" else " · " + cycle.varietyName)
                                    Text("Planted " + java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(cycle.plantedAt)), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (cropCycles.isEmpty()) Text("Create a crop cycle in My Farm first.")
                    }
                },
                confirmButton = {
                    TextButton(onClick = { healthCheckCycleId = null; showHealthCheckCyclePicker = false }) { Text("Clear selection") }
                },
                dismissButton = {
                    TextButton(onClick = { showHealthCheckCyclePicker = false }) { Text("Cancel") }
                }
            )
        }


    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false; selectedHistoryIds = emptySet() },
            title = { Text("Plant identification history · $historyCount") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (historyItems.isEmpty()) {
                        Text("Your identified plants will appear here with their photographs.")
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${historyItems.size} of $historyCount shown", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = {
                                selectedHistoryIds = if (selectedHistoryIds.size == historyItems.size) emptySet() else historyItems.map { it.id }.toSet()
                            }) { Text(if (selectedHistoryIds.size == historyItems.size) "Clear selection" else "Select all") }
                        }
                        if (selectedHistoryIds.isNotEmpty()) {
                            TextButton(onClick = {
                                val chosen = historyItems.filter { it.id in selectedHistoryIds }
                                printPlantReports(context, chosen.mapNotNull { item ->
                                    val result = runCatching { GrowAssistantJson.instance.decodeFromString<IdentifyResponseDto>(item.resultJson) }.getOrNull()
                                    val paths = runCatching { GrowAssistantJson.instance.decodeFromString<List<String>>(item.imagePathsJson) }.getOrDefault(emptyList())
                                    result?.let { PlantIdentificationReport(it, paths, createdAt = item.createdAt) }
                                })
                            }) { Text("Print selected PDF") }
                            TextButton(onClick = {
                                val chosen = historyItems.filter { it.id in selectedHistoryIds }
                                scope.launch {
                                    chosen.forEach { removeIdentificationImages(it) }
                                    historyDao.deleteMany(chosen.map { it.id })
                                    selectedHistoryIds = emptySet()
                                }
                            }) { Text("Delete selected (${selectedHistoryIds.size})", color = MaterialTheme.colorScheme.error) }
                        }
                        historyItems.forEach { item ->
                            val savedPaths = runCatching { GrowAssistantJson.instance.decodeFromString<List<String>>(item.imagePathsJson) }.getOrDefault(emptyList())
                            val savedResult = runCatching { GrowAssistantJson.instance.decodeFromString<IdentifyResponseDto>(item.resultJson) }.getOrNull()
                            FarmCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = item.id in selectedHistoryIds, onCheckedChange = { checked ->
                                            selectedHistoryIds = if (checked) selectedHistoryIds + item.id else selectedHistoryIds - item.id
                                        })
                                        AsyncImage(model = savedPaths.firstOrNull()?.let { File(it) }, contentDescription = "Identified plant photograph", modifier = Modifier.width(76.dp).aspectRatio(1f))
                                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                            Text(savedResult?.identification?.commonName ?: savedResult?.identification?.scientificName ?: "Plant identification", style = MaterialTheme.typography.titleSmall)
                                            Text(java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(item.createdAt)), style = MaterialTheme.typography.bodySmall)
                                            savedResult?.identification?.confidence?.let { confidenceLabel(it) }?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { openedHistory = item; showHistoryDialog = false }) { Text("View result") }
                                        TextButton(onClick = {
                                            savedResult?.let { printPlantReports(context, listOf(PlantIdentificationReport(it, savedPaths, createdAt = item.createdAt))) }
                                        }, enabled = savedResult != null) { Text("Print PDF") }
                                        TextButton(onClick = {
                                            scope.launch {
                                                removeIdentificationImages(item)
                                                historyDao.delete(item.id)
                                                selectedHistoryIds = selectedHistoryIds - item.id
                                            }
                                        }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                        if (historyItems.size < historyCount) {
                            OutlinedButton(onClick = { historyLimit += 20 }, modifier = Modifier.fillMaxWidth()) { Text("Load more") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHistoryDialog = false; selectedHistoryIds = emptySet() }) { Text("Close") } }
        )
    }

    openedHistory?.let { item ->
        val savedResult = remember(item.id) { runCatching { GrowAssistantJson.instance.decodeFromString<IdentifyResponseDto>(item.resultJson) }.getOrNull() }
        val savedPaths = remember(item.id) { runCatching { GrowAssistantJson.instance.decodeFromString<List<String>>(item.imagePathsJson) }.getOrDefault(emptyList()) }
        AlertDialog(
            onDismissRequest = { openedHistory = null },
            title = { Text("Identification result") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedPaths.forEachIndexed { index, path ->
                        AsyncImage(model = File(path), contentDescription = "Plant photograph ${index + 1}", modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                    }
                    val match = savedResult?.identification
                    Text(match?.commonName ?: match?.scientificName ?: "No likely plant match returned", style = MaterialTheme.typography.titleMedium)
                    match?.scientificName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    match?.confidence?.let { confidenceLabel(it) }?.let { Text("Identification confidence: $it", style = MaterialTheme.typography.bodySmall) }
                    match?.candidates.orEmpty().drop(1).forEach { candidate ->
                        Text("• ${candidate.commonName ?: candidate.scientificName ?: "Possible match"}")
                    }
                    savedResult?.farmDecorPlant?.let { plant ->
                        Text("Farm Decor catalogue: ${plant.name}", style = MaterialTheme.typography.titleSmall)
                        Text(if (plant.guideAvailable) "Growing guidance is available." else "No growing guide is currently available.")
                    }
                    savedResult?.guides.orEmpty().forEach { guide -> Text("• ${guide.title}") }
                    Text(java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault()).format(java.util.Date(item.createdAt)), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { openedHistory = null }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    savedResult?.let { printPlantReports(context, listOf(PlantIdentificationReport(it, savedPaths, createdAt = item.createdAt))) }
                }, enabled = savedResult != null) { Text("Print PDF") }
            }
        )
    }

    if (showAddToFarm) {
        val plantName = identification?.farmDecorPlant?.name
            ?: identification?.identification?.commonName
            ?: identification?.identification?.scientificName
        if (!plantName.isNullOrBlank()) {
            AlertDialog(
                onDismissRequest = { if (!isSavingPlant) showAddToFarm = false },
                title = { Text("Add $plantName to My Farm") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Choose an existing Crops or Garden activity, or create a new one.")
                        cropGardenActivities.forEach { activity ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = hasChosenFarmTarget && selectedActivityId == activity.id,
                                    onClick = { selectedActivityId = activity.id; hasChosenFarmTarget = true }
                                )
                                Text("${activity.name} · ${activity.type.label}")
                            }
                        }
                        if (cropGardenActivities.isNotEmpty()) HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = hasChosenFarmTarget && selectedActivityId == null && newActivityType == ActivityType.CROPS, onClick = {
                                selectedActivityId = null
                                newActivityType = ActivityType.CROPS
                                hasChosenFarmTarget = true
                            })
                            Text("Create a new Crops activity")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = hasChosenFarmTarget && selectedActivityId == null && newActivityType == ActivityType.GARDEN, onClick = {
                                selectedActivityId = null
                                newActivityType = ActivityType.GARDEN
                                hasChosenFarmTarget = true
                            })
                            Text("Create a new Garden activity")
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = hasChosenFarmTarget && !isSavingPlant,
                        onClick = {
                            if (!hasChosenFarmTarget || isSavingPlant) return@TextButton
                            isSavingPlant = true
                            vm.addIdentifiedPlantToFarm(
                                plantName = plantName,
                                existingActivityId = selectedActivityId,
                                newActivityType = newActivityType,
                                onDone = {
                                    isSavingPlant = false
                                    farmSaveMessage = "$plantName was added to My Farm."
                                    showAddToFarm = false
                                },
                                onError = { error ->
                                    isSavingPlant = false
                                    farmSaveMessage = error
                                }
                            )
                        }
                    ) { Text(if (isSavingPlant) "Adding…" else "Confirm and add") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddToFarm = false }, enabled = !isSavingPlant) { Text("Cancel") }
                }
            )
        }
    }

    openedGuide?.let { guide ->
        AlertDialog(
            onDismissRequest = { openedGuideId = null },
            title = { Text(guide.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) { GuideContent(guide) }
            },
            confirmButton = { TextButton(onClick = { openedGuideId = null }) { Text("Close") } },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { scope.launch { guideDao.setBookmarked(guide.guideId, !guide.isBookmarked) } }) {
                        Text(if (guide.isBookmarked) "Remove bookmark" else "Bookmark")
                    }
                    if (guide.guideId.startsWith("server-")) {
                        TextButton(onClick = { scope.launch { guideDao.setSavedOffline(guide.guideId, !guide.isSavedOffline) } }) {
                            Text(if (guide.isSavedOffline) "Remove offline copy" else "Save offline")
                        }
                    }
                }
            }
        )
    }
}


private fun persistIdentificationPhotos(context: Context, photos: List<Uri>, historyId: String): List<String> {
    val directory = File(context.filesDir, "grow-assistant-history/$historyId")
    if (!directory.exists() && !directory.mkdirs()) throw IllegalStateException("Could not create identification history storage.")
    return photos.mapIndexed { index, uri ->
        val destination = File(directory, "photo-${index + 1}.jpg")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("An identification photo could not be saved.")
        input.use { source -> FileOutputStream(destination).use { output -> source.copyTo(output) } }
        destination.absolutePath
    }
}

private fun removeIdentificationImages(item: PlantIdentificationHistoryEntity) {
    val paths = runCatching { GrowAssistantJson.instance.decodeFromString<List<String>>(item.imagePathsJson) }.getOrDefault(emptyList())
    paths.forEach { path -> runCatching { File(path).delete() } }
    paths.firstOrNull()?.let { runCatching { File(it).parentFile?.deleteRecursively() } }
}

private suspend fun cacheGuideSummaries(dao: GrowGuideDao, remoteGuides: List<GuideSummaryDto>) {
    remoteGuides.forEach { remote ->
        val key = "server-${remote.id}"
        val cached = dao.getGuide(key)
        dao.upsert(
            GrowGuideEntity(
                guideId = key,
                title = remote.title,
                summary = remote.shortDescription,
                content = cached?.content.orEmpty(),
                coverPhotoUrl = remote.coverPhotoUrl ?: cached?.coverPhotoUrl,
                contentFormat = cached?.contentFormat ?: "blocks-json",
                contentVersion = cached?.contentVersion ?: 1,
                lastFetchedAt = System.currentTimeMillis(),
                isBookmarked = cached?.isBookmarked ?: false,
                isSavedOffline = cached?.isSavedOffline ?: false
            )
        )
    }
}


/** Accept only server-generated player URLs for the two supported inline providers. */
private fun trustedGuideVideoEmbedUrl(raw: String?, platform: String): String? {
    val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.encodedAuthority?.contains("@") == true) return null
    val host = uri.host?.lowercase().orEmpty()
    val path = uri.path.orEmpty()
    return when (platform) {
        "youtube" -> if (
            host == "www.youtube-nocookie.com" &&
            Regex("^/embed/[A-Za-z0-9_-]{11}$").matches(path)
        ) uri.toString() else null
        "tiktok" -> if (
            host == "www.tiktok.com" &&
            Regex("^/player/v1/[0-9]{8,25}$").matches(path)
        ) uri.toString() else null
        else -> null
    }
}

@Composable
private fun GuideVideoPlayer(embedUrl: String, platform: String) {
    val context = LocalContext.current
    val html = remember(embedUrl) {
        "<!doctype html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1\"></head>" +
            "<body style=\"margin:0;background:#000;overflow:hidden\">" +
            "<iframe title=\"Farm Decor guide video\" src=\"$embedUrl\" " +
            "style=\"border:0;width:100%;height:100%;position:absolute;inset:0\" " +
            "allow=\"accelerometer; autoplay; encrypted-media; gyroscope; picture-in-picture; web-share\" " +
            "allowfullscreen referrerpolicy=\"strict-origin-when-cross-origin\"></iframe></body></html>"
    }
    val webView = remember(context, embedUrl) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest): Boolean {
                    if (!request.isForMainFrame) return false
                    val host = request.url.host?.lowercase().orEmpty()
                    return host !in setOf(
                        "www.youtube-nocookie.com", "www.youtube.com", "m.youtube.com",
                        "consent.youtube.com", "www.tiktok.com", "m.tiktok.com"
                    )
                }
            }
            loadDataWithBaseURL("https://farmdecor.invalid/", html, "text/html", "UTF-8", null)
        }
    }
    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }
    AndroidView(
        factory = { webView },
        modifier = Modifier.fillMaxWidth().aspectRatio(if (platform == "tiktok") 9f / 16f else 16f / 9f)
    )
}

@Composable
private fun GuideContent(guide: GrowGuideEntity) {
    val context = LocalContext.current
    if (guide.contentFormat != "blocks-json") {
        Text(guide.content)
        return
    }
    val blocks = remember(guide.guideId, guide.content) {
        runCatching { GrowAssistantJson.instance.decodeFromString<List<GuideContentBlockDto>>(guide.content) }
            .getOrDefault(emptyList())
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block.type.lowercase()) {
                "heading", "subheading" -> {
                    Text(block.heading ?: block.text.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    block.text?.takeIf { it.isNotBlank() && it != block.heading }?.let { Text(it) }
                }
                "list", "bullets", "steps" -> {
                    block.heading?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                    block.items.forEachIndexed { index, item ->
                        Text(if (block.type.lowercase() == "steps") "${index + 1}. $item" else "• $item")
                    }
                    block.text?.takeIf { it.isNotBlank() }?.let { Text(it) }
                }
                "image" -> {
                    block.heading?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                    block.imageUrl?.let { url ->
                        AsyncImage(model = url, contentDescription = block.altText ?: block.heading ?: "Guide photograph", modifier = Modifier.fillMaxWidth())
                    }
                    (block.imageCaption ?: block.caption)?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    block.text?.takeIf { it.isNotBlank() }?.let { Text(it) }
                }
                "video" -> {
                    val url = block.videoUrl ?: block.url
                    val platform = block.videoPlatform?.lowercase().orEmpty()
                    val label = when (platform) {
                        "tiktok" -> "Open on TikTok"
                        "vimeo" -> "Open on Vimeo"
                        else -> "Open on YouTube"
                    }
                    val embedUrl = trustedGuideVideoEmbedUrl(block.videoEmbedUrl, platform)
                    var isPlaying by remember(guide.guideId, url) { mutableStateOf(false) }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(block.heading ?: "Video demonstration", style = MaterialTheme.typography.titleSmall)
                        block.description?.takeIf { it.isNotBlank() }?.let { Text(it) }
                        block.text?.takeIf { it.isNotBlank() }?.let { Text(it) }
                        if (isPlaying && embedUrl != null) {
                            GuideVideoPlayer(embedUrl, platform)
                            TextButton(onClick = { isPlaying = false }) { Text("Close video") }
                        } else if (embedUrl != null) {
                            Button(onClick = { isPlaying = true }) { Text("Play video") }
                        }
                        url?.takeIf { it.isNotBlank() }?.let { target ->
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                            }) { Text(label) }
                        }
                    }
                }
                "warning" -> {
                    block.heading?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                    Text(block.text ?: block.description.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
                "quote", "blockquote" -> {
                    Text(block.quote ?: block.text.orEmpty(), style = MaterialTheme.typography.bodyLarge)
                    block.attribution?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                "link", "button" -> {
                    val target = block.url
                    block.text?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    if (!target.isNullOrBlank()) {
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) } }) {
                            Text(block.linkText ?: block.heading ?: "Open link")
                        }
                    }
                }
                "html", "rich_text" -> {
                    val markup = block.html ?: block.text.orEmpty()
                    Text(HtmlCompat.fromHtml(markup, HtmlCompat.FROM_HTML_MODE_COMPACT).toString())
                }
                else -> {
                    block.heading?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
                    block.text?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    block.description?.takeIf { it.isNotBlank() }?.let { Text(it) }
                    block.html?.takeIf { it.isNotBlank() }?.let { Text(HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()) }
                    block.items.forEach { Text("• $it") }
                    block.caption?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun PlantCameraCapture(onPhotoCaptured: (Uri) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
    }
    var captureError by remember { mutableStateOf<String?>(null) }
    var isTakingPhoto by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        val listener = Runnable {
            runCatching {
                provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            }.onFailure { captureError = "The camera could not be started. Please try again." }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Take a plant photo", style = MaterialTheme.typography.titleLarge)
        Text("Keep the plant in focus and include useful features such as leaves, flowers or fruit.")
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        captureError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(modifier = Modifier.weight(1f), onClick = onCancel, enabled = !isTakingPhoto) { Text("Cancel") }
            Button(
                modifier = Modifier.weight(1f),
                enabled = !isTakingPhoto,
                onClick = {
                    isTakingPhoto = true
                    val file = File(File(context.cacheDir, "grow-assistant").apply { mkdirs() }, "grow-${UUID.randomUUID()}.jpg")
                    val options = OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                            isTakingPhoto = false
                            onPhotoCaptured(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                        }
                        override fun onError(exception: ImageCaptureException) {
                            isTakingPhoto = false
                            captureError = "Photo capture failed. Please try again."
                        }
                    })
                }
            ) { Text(if (isTakingPhoto) "Capturing…" else "Take photo") }
        }
    }
}

internal fun growPhotoTargetSize(width: Int, height: Int, maxLongEdge: Int = 2048): Pair<Int, Int> {
    require(width > 0 && height > 0 && maxLongEdge > 0)
    val scale = minOf(1f, maxLongEdge.toFloat() / maxOf(width, height).toFloat())
    return maxOf(1, (width * scale).toInt()) to maxOf(1, (height * scale).toInt())
}

internal fun growPhotoOrientationMatrix(orientation: Int): Matrix? = when (orientation) {
    ExifInterface.ORIENTATION_NORMAL, ExifInterface.ORIENTATION_UNDEFINED -> null
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { setScale(-1f, 1f) }
    ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { setRotate(180f) }
    ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { setRotate(180f); postScale(-1f, 1f) }
    ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply { setRotate(90f); postScale(-1f, 1f) }
    ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { setRotate(90f) }
    ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply { setRotate(-90f); postScale(-1f, 1f) }
    ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { setRotate(-90f) }
    else -> null
}

private suspend fun compressGrowPhoto(context: Context, source: Uri): Uri = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsRead = resolver.openInputStream(source)?.use { input ->
        // Bounds-only decoding fills outWidth/outHeight and returns null by design.
        BitmapFactory.decodeStream(input, null, bounds)
        true
    } ?: false
    if (!boundsRead) throw IllegalArgumentException("Photo could not be opened")
    val sourceWidth = bounds.outWidth
    val sourceHeight = bounds.outHeight
    if (sourceWidth <= 0 || sourceHeight <= 0) {
        throw IllegalArgumentException("The selected file is not a supported image")
    }

    val orientation = resolver.openInputStream(source)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL

    val sourcePixels = sourceWidth.toLong() * sourceHeight.toLong()
    var sample = 1
    while (
        maxOf(sourceWidth, sourceHeight) / sample > 3072 ||
        sourcePixels / (sample.toLong() * sample.toLong()) > 8_000_000L
    ) {
        sample *= 2
    }

    val decoded = resolver.openInputStream(source)?.use { input ->
        BitmapFactory.decodeStream(
            input,
            null,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        )
    } ?: throw IllegalArgumentException("Photo could not be decoded")

    var transformed: Bitmap? = null
    var resized: Bitmap? = null
    try {
        val matrix = growPhotoOrientationMatrix(orientation)
        val oriented = if (matrix != null) {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        } else {
            decoded
        }
        transformed = oriented

        val (targetWidth, targetHeight) = growPhotoTargetSize(oriented.width, oriented.height)
        val outputBitmap = if (targetWidth != oriented.width || targetHeight != oriented.height) {
            Bitmap.createScaledBitmap(oriented, targetWidth, targetHeight, true)
        } else {
            oriented
        }
        resized = outputBitmap

        val outputFile = File(
            File(context.cacheDir, "grow-assistant").apply { mkdirs() },
            "grow-ready-${UUID.randomUUID()}.jpg"
        )
        val compressed = FileOutputStream(outputFile).use { output ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)
        }
        if (!compressed) {
            outputFile.delete()
            throw IllegalStateException("Photo compression failed")
        }
        if (outputFile.length() > MAX_GROW_IMAGE_BYTES) {
            outputFile.delete()
            throw IllegalArgumentException("The prepared photo is too large to upload. Please choose a simpler or smaller photo.")
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outputFile)
    } finally {
        if (resized != null && resized !== transformed && resized !== decoded) resized.recycle()
        if (transformed != null && transformed !== decoded) transformed.recycle()
        decoded.recycle()
    }
}
