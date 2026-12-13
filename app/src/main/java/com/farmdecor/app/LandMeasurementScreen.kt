package com.farmdecor.app

import androidx.compose.foundation.layout.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@Composable
fun LandMeasurementSection(vm: FarmViewModel) {
    val plots by vm.landPlots.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<LandPlot?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showGps by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LandPlot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showManager by remember { mutableStateOf(false) }
    FloatingActionButton(onClick = { showManager = true }, modifier = Modifier.size(56.dp), content = { Text("📐", style = MaterialTheme.typography.titleLarge) })
    if (showManager) Dialog(onDismissRequest = { showManager = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
            Column(Modifier.heightIn(max = 680.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Land & Plot Management", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showManager = false }) { Text("Close") }
                }
                Text("Measure farm spaces and keep the results with your local farm records.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { editing = null; showEditor = true }, modifier = Modifier.fillMaxWidth()) { Text("Manual measurement") }
                OutlinedButton(onClick = { showGps = true }, modifier = Modifier.fillMaxWidth()) { Text("Walk boundary with GPS") }
                if (plots.isEmpty()) Text("No saved plots yet. Measurements remain available offline.")
                plots.forEach { plot ->
                    HorizontalDivider()
                    Text(plot.name, fontWeight = FontWeight.SemiBold)
                    Text("${formatLandMeasurementValue(plot.areaSquareMetres)} m²  ·  ${formatLandMeasurementValue(plot.areaSquareMetres / 4046.8564224)} acres")
                    Text("${formatLandMeasurementValue(plot.areaSquareMetres / 10000.0)} ha  ·  Perimeter ${formatLandMeasurementValue(plot.perimeterMetres)} m", style = MaterialTheme.typography.bodySmall)
                    Text("${plot.plotType} · ${plot.shapeType.lowercase().replaceFirstChar { it.uppercase() }} · ${plot.measurementMethod.lowercase().replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    val knownConditions = listOf(
                        plot.soilTexture.takeIf { it != "UNKNOWN" }?.let { "Soil: ${it.lowercase().replaceFirstChar { c -> c.uppercase() }}" },
                        plot.drainage.takeIf { it != "UNKNOWN" }?.let { "Drainage: ${it.lowercase().replace('_', ' ')}" },
                        plot.waterAvailability.takeIf { it != "UNKNOWN" }?.let { "Water: ${it.lowercase().replace('_', ' ')}" },
                        plot.sunlight.takeIf { it != "UNKNOWN" }?.let { "Sunlight: ${it.lowercase()}" }
                    ).filterNotNull()
                    if (knownConditions.isNotEmpty()) Text(knownConditions.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { editing = plot; showEditor = true }) { Text("Edit") }
                        TextButton(onClick = { deleting = plot }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                }
                Text("Planning estimates only — not legal land surveys.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (showGps) GpsBoundaryMeasurementDialog(
        units = units,
        onLoadDraft = { callback -> vm.loadGpsDraft(callback) },
        onPersistDraft = { draft, points -> vm.persistGpsDraft(draft, points) },
        onDismiss = { showGps = false },
        onSave = { plot, points ->
        vm.saveGpsLandPlot(plot, points) { error = it }
        showGps = false
    })
    if (showEditor) LandPlotEditor(editing, units, onDismiss = { showEditor = false; editing = null },
        onSave = { vm.saveLandPlot(it) { error = it }; showEditor = false; editing = null })
    deleting?.let { plot ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete ${plot.name}?") },
            text = { Text("Only this saved measurement will be deleted. Farm activities will remain unchanged.") },
            confirmButton = { TextButton(onClick = { vm.deleteLandPlot(plot) { error = it }; deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
    error?.let { message -> AlertDialog(onDismissRequest = { error = null }, title = { Text("Unable to save plot") },
        text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } }) }
}

@Composable
private fun LandPlotEditor(initial: LandPlot?, units: List<ProductionUnit>, onDismiss: () -> Unit, onSave: (LandPlot) -> Unit) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
    var plotType by remember(initial?.id) { mutableStateOf(initial?.plotType ?: "Field") }
    var soilTexture by remember(initial?.id) { mutableStateOf(initial?.soilTexture ?: "UNKNOWN") }
    var drainage by remember(initial?.id) { mutableStateOf(initial?.drainage ?: "UNKNOWN") }
    var waterAvailability by remember(initial?.id) { mutableStateOf(initial?.waterAvailability ?: "UNKNOWN") }
    var sunlight by remember(initial?.id) { mutableStateOf(initial?.sunlight ?: "UNKNOWN") }
    var shape by remember(initial?.id) { mutableStateOf(initial?.shapeType ?: "RECTANGLE") }
    var unit by remember(initial?.id) { mutableStateOf(LandLengthUnit.METRES) }
    var length by remember(initial?.id) { mutableStateOf(initial?.lengthMetres?.toString().orEmpty()) }
    var width by remember(initial?.id) { mutableStateOf(initial?.widthMetres?.toString().orEmpty()) }
    var a by remember(initial?.id) { mutableStateOf(initial?.sideAMetres?.toString().orEmpty()) }
    var b by remember(initial?.id) { mutableStateOf(initial?.sideBMetres?.toString().orEmpty()) }
    var c by remember(initial?.id) { mutableStateOf(initial?.sideCMetres?.toString().orEmpty()) }
    var linkedUnit by remember(initial?.id) { mutableStateOf(initial?.productionUnitId) }
    var unitMenu by remember { mutableStateOf(false) }
    val isGpsPlot = initial?.measurementMethod == "GPS" || initial?.shapeType == "POLYGON"
    val result = remember(shape, length, width, a, b, c, unit) {
        runCatching {
            when (shape) {
                "RECTANGLE" -> LandMeasurementCalculator.rectangle(length.toDouble(), width.toDouble(), unit)
                "SQUARE" -> LandMeasurementCalculator.square(length.toDouble(), unit)
                else -> LandMeasurementCalculator.triangle(a.toDouble(), b.toDouble(), c.toDouble(), unit)
            }
        }.getOrNull()
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initial == null) "Measure a plot" else "Edit plot") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Plot name") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") })
                Text("Plot type")
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Field", "Garden", "Poultry", "Fish pond", "Livestock").chunked(2).forEach { rowTypes ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowTypes.forEach { type ->
                                FilterChip(modifier = Modifier.weight(1f), selected = plotType == type,
                                    onClick = { plotType = type }, label = { Text(type, maxLines = 1) })
                            }
                            if (rowTypes.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                if (!isGpsPlot) {
                    Text("Shape")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("RECTANGLE", "SQUARE", "TRIANGLE").forEach {
                            FilterChip(selected = shape == it, onClick = { shape = it }, label = { Text(it.lowercase().replaceFirstChar { ch -> ch.uppercase() }) })
                        }
                    }
                    Text("Dimension unit")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        LandLengthUnit.entries.forEach {
                            FilterChip(selected = unit == it, onClick = { unit = it }, label = { Text(it.label) })
                        }
                    }
                    if (shape == "RECTANGLE") {
                        OutlinedTextField(length, { length = it }, label = { Text("Length (${unit.label})") }, singleLine = true)
                        OutlinedTextField(width, { width = it }, label = { Text("Width (${unit.label})") }, singleLine = true)
                    } else if (shape == "SQUARE") {
                        OutlinedTextField(length, { length = it }, label = { Text("Side (${unit.label})") }, singleLine = true)
                    } else {
                        OutlinedTextField(a, { a = it }, label = { Text("Side A (${unit.label})") }, singleLine = true)
                        OutlinedTextField(b, { b = it }, label = { Text("Side B (${unit.label})") }, singleLine = true)
                        OutlinedTextField(c, { c = it }, label = { Text("Side C (${unit.label})") }, singleLine = true)
                    }
                } else {
                    Text("GPS boundary geometry is preserved when editing plot details.", style = MaterialTheme.typography.bodySmall)
                    Text("Measured area: ${formatLandMeasurementValue(initial!!.areaSquareMetres)} m²")
                    Text("Perimeter: ${formatLandMeasurementValue(initial.perimeterMetres)} m")
                }
                Text("Growing conditions (optional)", style = MaterialTheme.typography.titleSmall)
                Text("Choose what you know about this plot. Leave any item as Not recorded if you are unsure. These observations do not yet produce a suitability score.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PlotConditionSelector("Soil texture", soilTexture, listOf("UNKNOWN" to "Not recorded", "SANDY" to "Sandy", "LOAMY" to "Loamy", "CLAYEY" to "Clayey", "SILT" to "Silty", "MIXED" to "Mixed")) { soilTexture = it }
                PlotConditionSelector("Drainage", drainage, listOf("UNKNOWN" to "Not recorded", "WELL_DRAINED" to "Drains well", "MODERATE" to "Moderate", "POOR" to "Poor drainage / water stays")) { drainage = it }
                PlotConditionSelector("Water availability", waterAvailability, listOf("UNKNOWN" to "Not recorded", "RAINFED" to "Rain-fed only", "SEASONAL" to "Seasonal water access", "RELIABLE" to "Reliable water / irrigation")) { waterAvailability = it }
                PlotConditionSelector("Sunlight", sunlight, listOf("UNKNOWN" to "Not recorded", "FULL" to "Mostly full sun", "PARTIAL" to "Partial shade", "SHADE" to "Mostly shaded")) { sunlight = it }
                Text("Link to existing production unit (optional)")
                OutlinedButton(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(units.firstOrNull { it.id == linkedUnit }?.name ?: "No linked unit")
                }
                DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                    DropdownMenuItem(text = { Text("No linked unit") }, onClick = { linkedUnit = null; unitMenu = false })
                    units.forEach { existing ->
                        DropdownMenuItem(text = { Text(existing.name) }, onClick = { linkedUnit = existing.id; unitMenu = false })
                    }
                }
                if (!isGpsPlot && result != null) {
                    ElevatedCard {
                        Column(Modifier.padding(12.dp)) {
                            Text("Estimated area", style = MaterialTheme.typography.labelLarge)
                            Text("${formatLandMeasurementValue(result.areaSquareMetres)} m²", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("${formatLandMeasurementValue(result.area(LandAreaUnit.ACRES))} acres · ${formatLandMeasurementValue(result.area(LandAreaUnit.HECTARES))} ha")
                            Text("Perimeter: ${formatLandMeasurementValue(result.perimeterMetres)} m")
                        }
                    }
                } else if (!isGpsPlot) {
                    Text("Enter valid dimensions to calculate the area and perimeter.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && (isGpsPlot || result != null), onClick = {
                val selectedLink = linkedUnit?.takeIf { id -> units.any { it.id == id } }
                if (isGpsPlot && initial != null) {
                    onSave(initial.copy(name = name.trim(), description = description.trim(),
                        plotType = plotType, soilTexture = soilTexture, drainage = drainage, waterAvailability = waterAvailability, sunlight = sunlight, productionUnitId = selectedLink))
                } else {
                    val r = result ?: return@TextButton
                    onSave(LandPlot(id = initial?.id ?: 0L, name = name.trim(), description = description.trim(),
                        plotType = plotType, soilTexture = soilTexture, drainage = drainage, waterAvailability = waterAvailability, sunlight = sunlight, shapeType = shape, measurementMethod = "MANUAL",
                        areaSquareMetres = r.areaSquareMetres, perimeterMetres = r.perimeterMetres,
                        lengthMetres = if (shape != "TRIANGLE") LandMeasurementCalculator.toMetres(length.toDouble(), unit) else null,
                        widthMetres = if (shape == "RECTANGLE") LandMeasurementCalculator.toMetres(width.toDouble(), unit) else null,
                        sideAMetres = if (shape == "TRIANGLE") LandMeasurementCalculator.toMetres(a.toDouble(), unit) else null,
                        sideBMetres = if (shape == "TRIANGLE") LandMeasurementCalculator.toMetres(b.toDouble(), unit) else null,
                        sideCMetres = if (shape == "TRIANGLE") LandMeasurementCalculator.toMetres(c.toDouble(), unit) else null,
                        productionUnitId = selectedLink, createdAt = initial?.createdAt ?: System.currentTimeMillis()))
                }
            }) { Text("Save plot") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun formatLandMeasurementValue(value: Double) = String.format(Locale.getDefault(), "%.3f", value)


@Composable
private fun PlotConditionSelector(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit
) {
    var expanded by remember(label) { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: "Not recorded"
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(selectedLabel)
                    Text("▾")
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, title) ->
                    DropdownMenuItem(text = { Text(title) }, onClick = { onSelected(value); expanded = false })
                }
            }
        }
    }
}
