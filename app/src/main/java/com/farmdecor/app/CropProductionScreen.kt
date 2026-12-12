package com.farmdecor.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** A Ghana-oriented starter catalogue. Variety recommendations will be added with sourced crop profiles. */
data class CropCatalogueItem(val key: String, val name: String, val group: String)

object CropCatalogue {
    val crops = listOf(
        CropCatalogueItem("maize", "Maize", "Cereal"),
        CropCatalogueItem("rice", "Rice", "Cereal"),
        CropCatalogueItem("cassava", "Cassava", "Root and tuber"),
        CropCatalogueItem("yam", "Yam", "Root and tuber"),
        CropCatalogueItem("plantain", "Plantain", "Fruit"),
        CropCatalogueItem("tomato", "Tomato", "Vegetable"),
        CropCatalogueItem("pepper", "Pepper", "Vegetable"),
        CropCatalogueItem("okra", "Okra", "Vegetable"),
        CropCatalogueItem("garden_egg", "Garden egg", "Vegetable"),
        CropCatalogueItem("cocoyam", "Cocoyam", "Root and tuber"),
        CropCatalogueItem("onion", "Onion", "Vegetable"),
        CropCatalogueItem("groundnut", "Groundnut", "Legume")
    )
}

private fun cropDateLabel(timestamp: Long?): String =
    timestamp?.let { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(it)) } ?: "Not set"

/** Material 3 DatePicker uses UTC-midnight values. Store selected calendar dates at local noon. */
private fun cropDateToPickerMillis(timestamp: Long?): Long? {
    if (timestamp == null) return null
    val local = Calendar.getInstance().apply { timeInMillis = timestamp }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
    }.timeInMillis
}

private fun cropPickerMillisToStoredDate(timestamp: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = timestamp }
    return Calendar.getInstance().apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
    }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropProductionSection(vm: FarmViewModel) {
    val plots by vm.landPlots.collectAsStateWithLifecycle()
    val cycles by vm.cropProductionCycles.collectAsStateWithLifecycle()
    var editingCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val plotNames = remember(plots) { plots.associate { it.id to it.name } }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Crop production", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Plan and track each crop season against a measured farm plot.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { editingCycle = null; error = null; showForm = true }, enabled = plots.isNotEmpty()) {
                Text("Start a crop cycle")
            }
            if (plots.isEmpty()) {
                Text("Create and save a measured plot first. Your crop cycles will be linked to those plots.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            if (cycles.isEmpty()) {
                Text("No crop cycles yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                cycles.forEach { cycle ->
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(cycle.cropName + if (cycle.varietyName.isNotBlank()) " · ${cycle.varietyName}" else "", fontWeight = FontWeight.SemiBold)
                        Text("${plotNames[cycle.plotId] ?: "Plot unavailable"} · ${"%.2f".format(Locale.US, cycle.cultivatedAreaSqm)} m²", style = MaterialTheme.typography.bodySmall)
                        Text("Planted ${cropDateLabel(cycle.plantedAt)} · Planned harvest ${cropDateLabel(cycle.plannedHarvestAt)}", style = MaterialTheme.typography.bodySmall)
                        Text(cycle.status.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editingCycle = cycle; error = null; showForm = true }) { Text("Edit cycle") }
                            TextButton(onClick = { vm.deleteCropProductionCycle(cycle) { error = it } }) { Text("Delete") }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }

    if (showForm) {
        var selectedPlot by remember(editingCycle?.id, plots) {
            mutableStateOf(plots.firstOrNull { it.id == editingCycle?.plotId } ?: plots.firstOrNull())
        }
        var selectedCrop by remember(editingCycle?.id) {
            mutableStateOf(CropCatalogue.crops.firstOrNull { it.key == editingCycle?.cropKey } ?: CropCatalogue.crops.first())
        }
        var cropMenu by remember { mutableStateOf(false) }
        var plotMenu by remember { mutableStateOf(false) }
        var variety by remember(editingCycle?.id) { mutableStateOf(editingCycle?.varietyName.orEmpty()) }
        var area by remember(editingCycle?.id, selectedPlot?.id) {
            mutableStateOf(editingCycle?.cultivatedAreaSqm?.let { "%.2f".format(Locale.US, it) }
                ?: selectedPlot?.areaSquareMetres?.let { "%.2f".format(Locale.US, it) }.orEmpty())
        }
        var seedSource by remember(editingCycle?.id) { mutableStateOf(editingCycle?.seedSource.orEmpty()) }
        var notes by remember(editingCycle?.id) { mutableStateOf(editingCycle?.notes.orEmpty()) }
        var plantedAt by remember(editingCycle?.id) { mutableLongStateOf(editingCycle?.plantedAt ?: System.currentTimeMillis()) }
        var plannedHarvestAt by remember(editingCycle?.id) { mutableStateOf(editingCycle?.plannedHarvestAt) }
        var dateTarget by remember { mutableStateOf<String?>(null) }
        var formError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false; editingCycle = null },
            title = { Text(if (editingCycle == null) "Start a crop cycle" else "Edit crop cycle") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box {
                        OutlinedButton(onClick = { plotMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedPlot?.name ?: "Choose a plot")
                        }
                        DropdownMenu(expanded = plotMenu, onDismissRequest = { plotMenu = false }) {
                            plots.forEach { plot ->
                                DropdownMenuItem(text = { Text("${plot.name} · ${"%.2f".format(Locale.US, plot.areaSquareMetres)} m²") }, onClick = {
                                    selectedPlot = plot
                                    if (editingCycle == null) area = "%.2f".format(Locale.US, plot.areaSquareMetres)
                                    plotMenu = false
                                })
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { cropMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("${selectedCrop.name} · ${selectedCrop.group}")
                        }
                        DropdownMenu(expanded = cropMenu, onDismissRequest = { cropMenu = false }) {
                            CropCatalogue.crops.forEach { crop ->
                                DropdownMenuItem(text = { Text(crop.name) }, onClick = { selectedCrop = crop; cropMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(value = variety, onValueChange = { variety = it }, label = { Text("Variety (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Cultivated area (m²)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { dateTarget = "planting" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Planting date: ${cropDateLabel(plantedAt)}")
                    }
                    OutlinedButton(onClick = { dateTarget = "harvest" }, modifier = Modifier.fillMaxWidth()) {
                        Text("Planned harvest: ${cropDateLabel(plannedHarvestAt)}")
                    }
                    if (plannedHarvestAt != null) {
                        TextButton(onClick = { plannedHarvestAt = null }) { Text("Clear planned harvest date") }
                    }
                    OutlinedTextField(value = seedSource, onValueChange = { seedSource = it }, label = { Text("Seed / planting material source (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedPlot != null &&
                        area.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 && it <= (selectedPlot?.areaSquareMetres ?: 0.0) + 0.01 } == true &&
                        variety.length <= 120 && seedSource.length <= 160 && notes.length <= 2000 &&
                        (plannedHarvestAt == null || plannedHarvestAt!! > plantedAt),
                    onClick = {
                        val plot = selectedPlot ?: return@TextButton
                        val cultivatedArea = area.toDoubleOrNull() ?: return@TextButton
                        vm.saveCropProductionCycle(
                            (editingCycle ?: CropProductionCycle(
                                plotId = plot.id,
                                productionUnitId = plot.productionUnitId,
                                cropKey = selectedCrop.key,
                                cropName = selectedCrop.name,
                                plantedAt = plantedAt,
                                cultivatedAreaSqm = cultivatedArea
                            )).copy(
                                plotId = plot.id,
                                productionUnitId = plot.productionUnitId,
                                cropKey = selectedCrop.key,
                                cropName = selectedCrop.name,
                                varietyName = variety.trim(),
                                plantedAt = plantedAt,
                                plannedHarvestAt = plannedHarvestAt,
                                cultivatedAreaSqm = cultivatedArea,
                                seedSource = seedSource.trim(),
                                notes = notes.trim()
                            ),
                            onDone = { showForm = false; editingCycle = null; error = null },
                            onError = { formError = it }
                        )
                    }
                ) { Text(if (editingCycle == null) "Save cycle" else "Save changes") }
            },
            dismissButton = { TextButton(onClick = { showForm = false; editingCycle = null }) { Text("Cancel") } }
        )

        dateTarget?.let { target ->
            val initial = if (target == "planting") plantedAt else plannedHarvestAt ?: (plantedAt + 90L * 24 * 60 * 60 * 1000)
            val dateState = rememberDatePickerState(initialSelectedDateMillis = cropDateToPickerMillis(initial))
            DatePickerDialog(
                onDismissRequest = { dateTarget = null },
                confirmButton = {
                    TextButton(onClick = {
                        dateState.selectedDateMillis?.let { selected ->
                            val stored = cropPickerMillisToStoredDate(selected)
                            if (target == "planting") plantedAt = stored else plannedHarvestAt = stored
                        }
                        dateTarget = null
                    }) { Text("Set date") }
                },
                dismissButton = { TextButton(onClick = { dateTarget = null }) { Text("Cancel") } }
            ) {
                DatePicker(state = dateState, showModeToggle = false)
            }
        }
    }
}
