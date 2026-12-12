package com.farmdecor.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

@Composable
fun CropProductionSection(vm: FarmViewModel) {
    val plots by vm.landPlots.collectAsStateWithLifecycle()
    val cycles by vm.cropProductionCycles.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val plotNames = remember(plots) { plots.associate { it.id to it.name } }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Crop production", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Plan and track each crop season against a measured farm plot.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { error = null; showCreate = true }, enabled = plots.isNotEmpty()) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(cycle.cropName + if (cycle.varietyName.isNotBlank()) " · ${cycle.varietyName}" else "", fontWeight = FontWeight.SemiBold)
                        Text("${plotNames[cycle.plotId] ?: "Plot unavailable"} · ${"%.2f".format(Locale.US, cycle.cultivatedAreaSqm)} m²", style = MaterialTheme.typography.bodySmall)
                        Text("Started ${SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(cycle.plantedAt))} · ${cycle.status.lowercase().replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }

    if (showCreate) {
        var selectedPlot by remember(plots) { mutableStateOf(plots.firstOrNull()) }
        var selectedCrop by remember { mutableStateOf(CropCatalogue.crops.first()) }
        var cropMenu by remember { mutableStateOf(false) }
        var plotMenu by remember { mutableStateOf(false) }
        var variety by remember { mutableStateOf("") }
        var area by remember(selectedPlot?.id) { mutableStateOf(selectedPlot?.areaSquareMetres?.let { "%.2f".format(Locale.US, it) } ?: "") }
        var seedSource by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Start a crop cycle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box {
                        OutlinedButton(onClick = { plotMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedPlot?.name ?: "Choose a plot")
                        }
                        DropdownMenu(expanded = plotMenu, onDismissRequest = { plotMenu = false }) {
                            plots.forEach { plot ->
                                DropdownMenuItem(text = { Text("${plot.name} · ${"%.2f".format(Locale.US, plot.areaSquareMetres)} m²") }, onClick = {
                                    selectedPlot = plot
                                    area = "%.2f".format(Locale.US, plot.areaSquareMetres)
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
                    OutlinedTextField(value = variety, onValueChange = { variety = it }, label = { Text("Variety (optional)") }, singleLine = true)
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Cultivated area (m²)") }, singleLine = true)
                    OutlinedTextField(value = seedSource, onValueChange = { seedSource = it }, label = { Text("Seed / planting material source (optional)") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, minLines = 2)
                    Text("Planting date is set to today. You can refine crop dates and schedules in the next production-calendar stage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedPlot != null && area.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 && it <= (selectedPlot?.areaSquareMetres ?: 0.0) + 0.01 } == true && variety.length <= 120,
                    onClick = {
                        val plot = selectedPlot ?: return@TextButton
                        val now = System.currentTimeMillis()
                        vm.saveCropProductionCycle(
                            CropProductionCycle(
                                plotId = plot.id,
                                productionUnitId = plot.productionUnitId,
                                cropKey = selectedCrop.key,
                                cropName = selectedCrop.name,
                                varietyName = variety.trim(),
                                plantedAt = now,
                                cultivatedAreaSqm = area.toDouble(),
                                seedSource = seedSource.trim(),
                                notes = notes.trim()
                            ),
                            onDone = { showCreate = false },
                            onError = { error = it }
                        )
                    }
                ) { Text("Save cycle") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
