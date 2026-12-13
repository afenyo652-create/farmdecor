package com.farmdecor.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.serialization.decodeFromString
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
        CropCatalogueItem("jute", "Jute", "Leafy vegetable"),
        CropCatalogueItem("rice", "Rice", "Cereal"),
        CropCatalogueItem("cassava", "Cassava", "Root and tuber"),
        CropCatalogueItem("yam", "Yam", "Root and tuber"),
        CropCatalogueItem("plantain", "Plantain", "Fruit"),
        CropCatalogueItem("banana", "Banana", "Fruit"),
        CropCatalogueItem("tomato", "Tomato", "Vegetable"),
        CropCatalogueItem("pepper", "Pepper", "Vegetable"),
        CropCatalogueItem("okra", "Okra", "Vegetable"),
        CropCatalogueItem("garden_egg", "Garden egg", "Vegetable"),
        CropCatalogueItem("cocoyam", "Cocoyam", "Root and tuber"),
        CropCatalogueItem("onion", "Onion", "Vegetable"),
        CropCatalogueItem("groundnut", "Groundnut", "Legume"),
        CropCatalogueItem("beans", "Beans", "Legume")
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
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val healthLinks by vm.cropHealthAssessmentLinks.collectAsStateWithLifecycle()
    val harvestRecords by vm.cropHarvestRecords.collectAsStateWithLifecycle()
    val growthObservations by vm.cropGrowthObservations.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val growHealthDao = remember(context) { GrowAssistantDb.get(context).diseaseHistory() }
    val savedHealthChecks by growHealthDao.observeHistory(500).collectAsStateWithLifecycle(initialValue = emptyList())
    var expandedHealthCycleId by remember { mutableStateOf<Long?>(null) }
    var expandedHarvestHistoryCycleId by remember { mutableStateOf<Long?>(null) }
    var harvestCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
    var observationCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
    var observationText by remember { mutableStateOf("") }
    var observationNotes by remember { mutableStateOf("") }
    var observationDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var observationDateOpen by remember { mutableStateOf(false) }
    var observationError by remember { mutableStateOf<String?>(null) }
    var editingHarvest by remember { mutableStateOf<CropHarvestRecord?>(null) }
    var pendingHarvestDelete by remember { mutableStateOf<CropHarvestRecord?>(null) }
    var harvestQuantity by remember { mutableStateOf("") }
    var harvestLoss by remember { mutableStateOf("0") }
    var harvestUnit by remember { mutableStateOf("kg") }
    var harvestQuality by remember { mutableStateOf("") }
    var harvestStorage by remember { mutableStateOf("") }
    var harvestNotes by remember { mutableStateOf("") }
    var harvestDate by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var harvestDateOpen by remember { mutableStateOf(false) }
    var harvestError by remember { mutableStateOf<String?>(null) }
    val units by vm.units.collectAsStateWithLifecycle()
    var editingCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
    var pendingDelete by remember { mutableStateOf<CropProductionCycle?>(null) }
    var taskCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
    var taskTitle by remember { mutableStateOf("") }
    var taskNotes by remember { mutableStateOf("") }
    var taskDueAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var taskReminder by remember { mutableStateOf(true) }
    var taskDateOpen by remember { mutableStateOf(false) }
    var taskError by remember { mutableStateOf<String?>(null) }
    var riceMethodCycle by remember { mutableStateOf<CropProductionCycle?>(null) }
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
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editingCycle = cycle; error = null; showForm = true }) { Text("Edit cycle") }
                            TextButton(onClick = { taskCycle = cycle; taskTitle = ""; taskNotes = ""; taskDueAt = System.currentTimeMillis(); taskReminder = true; taskError = null }) { Text("Add task") }
                        }
                        Text("${plotNames[cycle.plotId] ?: "Plot unavailable"} · ${"%.2f".format(Locale.US, cycle.cultivatedAreaSqm)} m²", style = MaterialTheme.typography.bodySmall)
                        if (cycle.standCountPlants != null && cycle.standCountSampleAreaSqm != null) {
                            val standEstimate = runCatching { CropStandCountCalculator.estimate(cycle.cultivatedAreaSqm, cycle.standCountPlants, cycle.standCountSampleAreaSqm) }.getOrNull()
                            standEstimate?.let { Text("Field stand estimate: %,d plants (%,d per hectare)".format(Locale.US, it.estimatedPlantsInCultivatedArea, it.estimatedPlantsPerHectare), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary) }
                        }
                        Text("Planted ${cropDateLabel(cycle.plantedAt)} · Planned harvest ${cropDateLabel(cycle.plannedHarvestAt)}", style = MaterialTheme.typography.bodySmall)
                        Text(cycle.status.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        val purposeLabel = CropProductionPurpose.entries.firstOrNull { it.name == cycle.productionPurpose }?.label ?: CropProductionPurpose.UNSPECIFIED.label
                        Text("Production purpose: $purposeLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        val cycleHealthLinks = healthLinks.filter { it.cropProductionCycleId == cycle.id }
                        val cycleHealthIds = cycleHealthLinks.mapTo(mutableSetOf()) { it.assessmentId }
                        val cycleHealthChecks = savedHealthChecks
                            .filter { it.id in cycleHealthIds }
                            .sortedBy { it.createdAt }
                        Text(
                            if (cycleHealthLinks.isEmpty()) "Plant health checks: none linked yet"
                            else "Plant health checks: ${cycleHealthLinks.size} linked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (cycleHealthLinks.isNotEmpty()) {
                            TextButton(
                                onClick = { expandedHealthCycleId = if (expandedHealthCycleId == cycle.id) null else cycle.id },
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                            ) {
                                Text(if (expandedHealthCycleId == cycle.id) "Hide health history" else "View chronological health history")
                            }
                            if (expandedHealthCycleId == cycle.id) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (cycleHealthChecks.isEmpty()) {
                                        Text(
                                            "The linked health-check records are not available in this device's Grow Assistant history.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    } else {
                                        Text("Oldest to newest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        cycleHealthChecks.forEach { check ->
                                            val savedPaths = runCatching {
                                                GrowAssistantJson.instance.decodeFromString<List<String>>(check.imagePathsJson)
                                            }.getOrDefault(emptyList())
                                            val result = runCatching {
                                                GrowAssistantJson.instance.decodeFromString<DiseaseIdentificationDto>(check.resultJson)
                                            }.getOrNull()
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                            ) {
                                                AsyncImage(
                                                    model = savedPaths.firstOrNull()?.let { java.io.File(it) },
                                                    contentDescription = "Plant health check photograph",
                                                    modifier = Modifier.size(52.dp),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        result?.results?.firstOrNull()?.name
                                                            ?: if (result?.assessmentStatus == "inconclusive") "Inconclusive assessment" else "Health assessment",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(cropDateLabel(check.createdAt), style = MaterialTheme.typography.bodySmall)
                                                    Text(
                                                        result?.cropName?.takeIf { it.isNotBlank() } ?: cycle.cropName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                    if (result != null && result.results.size > 1) {
                                                        Text(
                                                            "Other possible conditions: " + result.results.drop(1).take(2).joinToString { it.name },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.secondary
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            taskCycle = cycle
                                                            taskTitle = "Follow up on ${cycle.cropName} health"
                                                            taskNotes = buildString {
                                                                append("Follow-up for plant health check recorded ")
                                                                append(cropDateLabel(check.createdAt))
                                                                result?.results?.firstOrNull()?.name?.let { append(". Possible condition noted: ").append(it) }
                                                                append(". Review the saved assessment in Grow Assistant.")
                                                            }
                                                            taskDueAt = System.currentTimeMillis()
                                                            taskReminder = true
                                                            taskError = null
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                                                    ) { Text("Schedule follow-up") }
                                                }
                                            }
                                            HorizontalDivider()
                                        }
                                    }
                                }
                            }
                        }
                        val cycleObservations = growthObservations.filter { it.cropProductionCycleId == cycle.id }.sortedByDescending { it.observedAt }
                        Text("Growth journal: ${cycleObservations.size} observations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        cycleObservations.take(3).forEach { entry ->
                            Column(modifier = Modifier.fillMaxWidth().padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${cropDateLabel(entry.observedAt)} · ${entry.observation}", style = MaterialTheme.typography.bodyMedium)
                                if (entry.notes.isNotBlank()) Text(entry.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { vm.deleteCropGrowthObservation(entry.id, onError = { error = it }) }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) { Text("Delete observation") }
                            }
                        }
                        TextButton(onClick = {
                            observationCycle = cycle
                            observationText = ""
                            observationNotes = ""
                            observationDate = System.currentTimeMillis()
                            observationError = null
                        }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) { Text("Add growth observation") }
                        val cycleHarvests = harvestRecords.filter { it.cropProductionCycleId == cycle.id }.sortedByDescending { it.harvestedAt }
                        val harvestTotals = cycleHarvests.groupBy { it.unit }.mapValues { (_, rows) -> rows.sumOf { it.quantity } }
                        val harvestLossTotals = cycleHarvests.groupBy { it.unit }.mapValues { (_, rows) -> rows.sumOf { it.lossQuantity } }
                        val harvestNetTotals = harvestTotals.mapValues { (unit, total) -> total - (harvestLossTotals[unit] ?: 0.0) }
                        val targetUnit = cycle.targetYieldUnit
                        val netInTargetUnit = harvestNetTotals[targetUnit]
                        if (cycleHarvests.isNotEmpty()) {
                            Text(
                                "Harvest recorded: " + harvestTotals.entries.joinToString(" · ") { (unit, total) -> "${"%.2f".format(Locale.US, total)} $unit" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text("Harvest events: ${cycleHarvests.size} · First harvest: ${cropDateLabel(cycle.actualHarvestAt)}", style = MaterialTheme.typography.bodySmall)
                            harvestLossTotals.forEach { (unit, lossTotal) ->
                                if (lossTotal > 0.0) Text("Recorded losses: ${"%.2f".format(Locale.US, lossTotal)} $unit", style = MaterialTheme.typography.bodySmall)
                            }
                            if (cycle.targetYield != null) {
                                Text("Target: ${"%.2f".format(Locale.US, cycle.targetYield)} $targetUnit", style = MaterialTheme.typography.bodySmall)
                                if (netInTargetUnit != null) {
                                    val progress = netInTargetUnit / cycle.targetYield * 100.0
                                    Text("Usable harvest: ${"%.2f".format(Locale.US, netInTargetUnit)} $targetUnit · ${"%.1f".format(Locale.US, progress)}% of target", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    if (targetUnit == "kg") {
                                        val kgPerHectare = netInTargetUnit / cycle.cultivatedAreaSqm * 10000.0
                                        Text("Recorded yield rate: ${"%.1f".format(Locale.US, kgPerHectare)} kg/ha", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text("Record harvest in $targetUnit to compare with this target.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            val showAllHarvests = expandedHarvestHistoryCycleId == cycle.id
                            val visibleHarvests = if (showAllHarvests) cycleHarvests else cycleHarvests.take(3)
                            visibleHarvests.forEach { harvest ->
                                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "${cropDateLabel(harvest.harvestedAt)} · ${"%.2f".format(Locale.US, harvest.quantity)} ${harvest.unit}" +
                                            if (harvest.lossQuantity > 0.0) " · Loss: ${"%.2f".format(Locale.US, harvest.lossQuantity)} ${harvest.unit}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        editingHarvest = harvest
                                        harvestCycle = cycle
                                        harvestQuantity = harvest.quantity.toString()
                                        harvestLoss = harvest.lossQuantity.toString()
                                        harvestUnit = harvest.unit
                                        harvestQuality = harvest.qualityGrade
                                        harvestStorage = harvest.storageNotes
                                        harvestNotes = harvest.notes
                                        harvestDate = harvest.harvestedAt
                                        harvestError = null
                                    }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Text("Edit") }
                                    TextButton(onClick = { pendingHarvestDelete = harvest }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Text("Delete") }
                                }
                            }
                            if (cycleHarvests.size > 3) {
                                TextButton(
                                    onClick = {
                                        expandedHarvestHistoryCycleId = if (showAllHarvests) null else cycle.id
                                    },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)
                                ) {
                                    Text(if (showAllHarvests) "Show fewer harvest records" else "View all ${cycleHarvests.size} harvest records")
                                }
                            }
                        } else {
                            Text("No harvests recorded yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        TextButton(onClick = {
                            editingHarvest = null
                            harvestCycle = cycle
                            harvestQuantity = ""
                            harvestLoss = "0"
                            harvestUnit = "kg"
                            harvestQuality = ""
                            harvestStorage = ""
                            harvestNotes = ""
                            harvestDate = System.currentTimeMillis()
                            harvestError = null
                        }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)) { Text("Record harvest") }
                        val cycleTasks = tasks.filter { it.cropProductionCycleId == cycle.id }.sortedBy { it.dueDate }

                        if (cycle.cropKey == "jute" && cycleTasks.none { it.notes.contains("Calendar template: PROTA jute repeated leaf harvest") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.juteTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested jute calendar") }
                            Text(
                                "For this repeated-leaf-harvest calendar, use the cycle date as the field transplanting date. Nursery sowing and direct-sown one-time harvest need a different schedule.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "maize" && cycleTasks.none { it.notes.contains("Calendar template: Ghana MoFA maize calendar") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.maizeTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested maize calendar") }
                        }

                        if (cycle.cropKey == "tomato" && cycleTasks.none { it.notes.contains("Calendar template: Ghana MoFA tomato field calendar") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.tomatoTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested tomato calendar") }
                            Text(
                                "Use the cycle date as the date seedlings were transplanted into this field, not the nursery sowing date. Harvest checks begin around 60–85 days after transplanting, depending on variety.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }



                        if (cycle.cropKey == "cassava" && cycleTasks.none { it.notes.contains("Calendar template: Ghana cassava field and maturity checks") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.cassavaTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested cassava calendar") }
                            Text(
                                "Use the date stem cuttings were planted. Harvest reminders are variety-specific maturity inspections, not fixed harvest dates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }


                        if (cycle.cropKey == "banana" && cycleTasks.none { it.notes.contains("Calendar template: Ghana banana field calendar") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.bananaTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested banana calendar") }
                            Text(
                                "Use the date clean suckers or plantlets were planted. Ghana guidance gives a broad 6–18 month maturity range; harvest reminders are inspections, not fixed dates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "plantain" && cycleTasks.none { it.notes.contains("Calendar template: Ghana plantain field calendar") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.plantainTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested plantain calendar") }
                            Text(
                                "Use the date healthy suckers were planted. Harvest reminders are variety-dependent maturity inspections across a broad 12–18 month window, not fixed harvest dates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "onion" && cycleTasks.none { it.notes.contains("Calendar template: Ghana MoFA onion bulb production") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.onionTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested onion calendar") }
                            Text(
                                "Use the cycle date as the date seedlings were transplanted into this field, not the nursery sowing date. Bulb maturity checks begin around 80–105 days after transplanting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "pepper" && cycleTasks.none { it.notes.contains("Calendar template: Ghana MoFA pepper field calendar") }) {
                            OutlinedButton(
                                onClick = {
                                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                    vm.addTasks(
                                        CropCalendarTemplates.pepperTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId),
                                        onError = { error = it }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested pepper calendar") }
                            Text(
                                "Use the cycle date as the date seedlings were transplanted into this field, not the nursery sowing date. First harvest checks begin around 6–8 weeks after transplanting.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "rice" && cycleTasks.none { it.notes.contains("Calendar template: Ghana rice") }) {
                            OutlinedButton(
                                onClick = { riceMethodCycle = cycle },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Generate suggested rice calendar") }
                            Text(
                                "Choose direct seeding or transplanting. For transplanting, the cycle date must be the date seedlings enter this field, not the nursery sowing date.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (cycle.cropKey == "okra" && cycleTasks.none { it.notes.contains("Calendar template: Ghana okra sowing and repeated pod harvest checks") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.okraTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested okra calendar") }
                            Text("Use the cycle date as the field sowing date. First harvest is commonly checked from 8–10 weeks after sowing; keep picking regularly while plants produce.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cycle.cropKey == "garden_egg" && cycleTasks.none { it.notes.contains("Calendar template: Ghana garden egg transplant and harvest checks") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.gardenEggTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested garden egg calendar") }
                            Text("Use the cycle date as the field transplanting date, not nursery sowing. Ghana sources give a first-harvest window of roughly 60–90 days after transplanting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cycle.cropKey == "beans" && cycleTasks.none { it.notes.contains("Calendar template: Ghana cowpea") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.cowpeaTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested beans calendar") }
                            Text("Beans here means cowpea (black-eyed peas). Variety and local rainfall affect timing; the calendar prompts field checks and maturity inspection rather than prescribing one fixed harvest date.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cycle.cropKey == "groundnut" && cycleTasks.none { it.notes.contains("Calendar template: Ghana groundnut field management and maturity checks") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.groundnutTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested groundnut calendar") }
                            Text("Use the field sowing date. Maturity varies by variety (about 90–120 days in the Northern Ghana guide); inspect sample pods before harvesting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cycle.cropKey == "yam" && cycleTasks.none { it.notes.contains("Calendar template: Ghana yam field and maturity checks") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.yamTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested yam calendar") }
                            Text("Use the date yam setts were planted. Maturity varies widely by yam type, location and season; later reminders are inspections, not fixed harvest dates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cycle.cropKey == "cocoyam" && cycleTasks.none { it.notes.contains("Calendar template: Ghana cocoyam field and maturity checks") }) {
                            OutlinedButton(onClick = {
                                val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                                vm.addTasks(CropCalendarTemplates.cocoyamTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId), onError = { error = it })
                            }, modifier = Modifier.fillMaxWidth()) { Text("Generate suggested cocoyam calendar") }
                            Text("Use the date corms, cormels or corm sections were planted. Ghana guidance gives about 9–12 months, while some CSIR-released varieties are listed at 12–15 months; use the reminders to inspect maturity.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { pendingDelete = cycle }) { Text("Delete cycle") }
                        }


                        if (cycleTasks.isNotEmpty()) {
                            Text("Crop calendar", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            cycleTasks.forEach { task ->
                                val state = when {
                                    task.completed -> "Completed"
                                    task.dueDate < System.currentTimeMillis() -> "Overdue"
                                    else -> "Upcoming"
                                }
                                Text("• ${task.title} · ${cropDateLabel(task.dueDate)} · $state", style = MaterialTheme.typography.bodySmall, color = if (state == "Overdue") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text("No calendar tasks for this crop cycle yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }


    riceMethodCycle?.let { cycle ->
        AlertDialog(
            onDismissRequest = { riceMethodCycle = null },
            title = { Text("How was this rice field established?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose the method used for this crop cycle. The dates and tasks differ by method.")
                    Text("Direct seeding: use the date seed was sown in the field.")
                    Text("Transplanting: use the date seedlings were moved from the nursery into this field.")
                }
            },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                        vm.addTasks(
                            CropCalendarTemplates.riceTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId, CropCalendarTemplates.RiceEstablishment.DIRECT_SEEDING),
                            onError = { error = it }
                        )
                        riceMethodCycle = null
                    }) { Text("Direct seeding") }
                    TextButton(onClick = {
                        val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                        vm.addTasks(
                            CropCalendarTemplates.riceTasks(cycle, plotNames[cycle.plotId] ?: "Farm plot", linkedUnit?.activityId, CropCalendarTemplates.RiceEstablishment.TRANSPLANTING),
                            onError = { error = it }
                        )
                        riceMethodCycle = null
                    }) { Text("Transplanting") }
                }
            },
            dismissButton = { TextButton(onClick = { riceMethodCycle = null }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { cycle ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete crop cycle?") },
            text = { Text("This removes the crop-cycle record. Its calendar tasks and reminders will remain as ordinary farm tasks, but will no longer be linked to this cycle.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteCropProductionCycle(cycle) { error = it }
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }

    taskCycle?.let { cycle ->
        AlertDialog(
            onDismissRequest = { taskCycle = null },
            title = { Text("Add crop calendar task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${cycle.cropName} · ${cycle.varietyName.ifBlank { "No variety selected" }}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = taskTitle, onValueChange = { taskTitle = it.take(160) }, label = { Text("Task or crop stage") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = taskNotes, onValueChange = { taskNotes = it.take(1000) }, label = { Text("Notes (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
                    OutlinedButton(onClick = { taskDateOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Due date: ${cropDateLabel(taskDueAt)}")
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Reminder", modifier = Modifier.weight(1f))
                        Switch(checked = taskReminder, onCheckedChange = { taskReminder = it })
                    }
                    taskError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = taskTitle.isNotBlank(), onClick = {
                    val linkedUnit = units.firstOrNull { it.id == cycle.productionUnitId }
                    vm.addTask(
                        FarmTask(
                            title = taskTitle.trim(),
                            category = "Crop production",
                            dueDate = taskDueAt,
                            activityId = linkedUnit?.activityId,
                            productionUnitId = linkedUnit?.id,
                            notes = listOf("Crop: ${cycle.cropName} · Plot: ${plotNames[cycle.plotId] ?: "Farm plot"}", taskNotes.trim()).filter { it.isNotBlank() }.joinToString("\n"),
                            reminderEnabled = taskReminder,
                            cropProductionCycleId = cycle.id
                        ),
                        onDone = { taskCycle = null; taskError = null },
                        onError = { taskError = it }
                    )
                }) { Text("Save task") }
            },
            dismissButton = { TextButton(onClick = { taskCycle = null }) { Text("Cancel") } }
        )
        if (taskDateOpen) {
            val dateState = rememberDatePickerState(initialSelectedDateMillis = cropDateToPickerMillis(taskDueAt))
            DatePickerDialog(
                onDismissRequest = { taskDateOpen = false },
                confirmButton = {
                    TextButton(onClick = {
                        dateState.selectedDateMillis?.let { taskDueAt = cropPickerMillisToStoredDate(it) }
                        taskDateOpen = false
                    }) { Text("Set date") }
                },
                dismissButton = { TextButton(onClick = { taskDateOpen = false }) { Text("Cancel") } }
            ) { DatePicker(state = dateState, showModeToggle = false) }
        }
    }

    pendingHarvestDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { pendingHarvestDelete = null },
            title = { Text("Delete harvest record?") },
            text = { Text("This removes the recorded harvest entry. Harvest totals and the first-harvest date will be recalculated.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteCropHarvestRecord(record.id,
                        onDone = { pendingHarvestDelete = null },
                        onError = { harvestError = it; pendingHarvestDelete = null }
                    )
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingHarvestDelete = null }) { Text("Cancel") } }
        )
    }

    harvestCycle?.let { cycle ->
        AlertDialog(
            onDismissRequest = { harvestCycle = null; harvestError = null },
            title = { Text(if (editingHarvest == null) "Record harvest · ${cycle.cropName}" else "Edit harvest · ${cycle.cropName}") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { harvestDateOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Harvest date: ${cropDateLabel(harvestDate)}")
                    }
                    OutlinedTextField(value = harvestQuantity, onValueChange = { harvestQuantity = it }, label = { Text("Harvest quantity") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestUnit, onValueChange = { harvestUnit = it }, label = { Text("Unit (kg, g, bag, crate, basket, bunch, pieces)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestLoss, onValueChange = { harvestLoss = it }, label = { Text("Loss / rejected quantity (same unit)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestQuality, onValueChange = { harvestQuality = it }, label = { Text("Quality / grade (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestStorage, onValueChange = { harvestStorage = it }, label = { Text("Storage / handling (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = harvestNotes, onValueChange = { harvestNotes = it }, label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Text("Each picking is saved separately. Use the same unit when comparing harvest totals.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    harvestError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                val quantity = harvestQuantity.toDoubleOrNull()
                val loss = harvestLoss.toDoubleOrNull()
                TextButton(
                    enabled = quantity != null && quantity.isFinite() && quantity > 0.0 &&
                        loss != null && loss.isFinite() && loss >= 0.0 && loss <= quantity &&
                        harvestUnit.trim() in listOf("kg", "g", "bag", "crate", "basket", "bunch", "pieces") &&
                        harvestQuality.length <= 80 && harvestStorage.length <= 500 && harvestNotes.length <= 2000 &&
                        harvestDate >= cycle.plantedAt,
                    onClick = {
                        val record = (editingHarvest ?: CropHarvestRecord(cropProductionCycleId = cycle.id, harvestedAt = harvestDate, quantity = quantity!!)).copy(
                            cropProductionCycleId = cycle.id,
                            harvestedAt = harvestDate,
                            quantity = quantity!!,
                            unit = harvestUnit.trim(),
                            lossQuantity = loss!!,
                            qualityGrade = harvestQuality.trim(),
                            storageNotes = harvestStorage.trim(),
                            notes = harvestNotes.trim()
                        )
                        val done = { harvestCycle = null; editingHarvest = null; harvestError = null }
                        val failed: (String) -> Unit = { harvestError = it }
                        if (editingHarvest == null) vm.addCropHarvestRecord(record, onDone = done, onError = failed)
                        else vm.updateCropHarvestRecord(record, onDone = done, onError = failed)
                    }
                ) { Text(if (editingHarvest == null) "Save harvest" else "Save changes") }
            },
            dismissButton = { TextButton(onClick = { harvestCycle = null; harvestError = null }) { Text("Cancel") } }
        )
    }
    if (harvestDateOpen && harvestCycle != null) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = cropDateToPickerMillis(harvestDate))
        DatePickerDialog(
            onDismissRequest = { harvestDateOpen = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { harvestDate = cropPickerMillisToStoredDate(it) }
                    harvestDateOpen = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { harvestDateOpen = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState, showModeToggle = false) }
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
        var purposeMenu by remember { mutableStateOf(false) }
        var productionPurpose by remember(editingCycle?.id) { mutableStateOf(CropProductionPurpose.entries.firstOrNull { it.name == editingCycle?.productionPurpose } ?: CropProductionPurpose.UNSPECIFIED) }
        var variety by remember(editingCycle?.id) { mutableStateOf(editingCycle?.varietyName.orEmpty()) }
        var area by remember(editingCycle?.id, selectedPlot?.id) {
            mutableStateOf(editingCycle?.cultivatedAreaSqm?.let { "%.2f".format(Locale.US, it) }
                ?: selectedPlot?.areaSquareMetres?.let { "%.2f".format(Locale.US, it) }.orEmpty())
        }
        var seedSource by remember(editingCycle?.id) { mutableStateOf(editingCycle?.seedSource.orEmpty()) }
        var notes by remember(editingCycle?.id) { mutableStateOf(editingCycle?.notes.orEmpty()) }
        var targetYieldText by remember(editingCycle?.id) { mutableStateOf(editingCycle?.targetYield?.let { it.toString() }.orEmpty()) }
        var targetYieldUnit by remember(editingCycle?.id) { mutableStateOf(editingCycle?.targetYieldUnit ?: "kg") }
        var standCountPlantsText by remember(editingCycle?.id) { mutableStateOf(editingCycle?.standCountPlants?.toString().orEmpty()) }
        var standCountSampleAreaText by remember(editingCycle?.id) { mutableStateOf(editingCycle?.standCountSampleAreaSqm?.let { "%.2f".format(Locale.US, it) }.orEmpty()) }
        var plantedAt by remember(editingCycle?.id) { mutableLongStateOf(editingCycle?.plantedAt ?: System.currentTimeMillis()) }
        var plannedHarvestAt by remember(editingCycle?.id) { mutableStateOf(editingCycle?.plannedHarvestAt) }
        var generateCalendarOnSave by remember(editingCycle?.id) { mutableStateOf(editingCycle == null) }
        var dateTarget by remember { mutableStateOf<String?>(null) }
        var formError by remember { mutableStateOf<String?>(null) }
        val standCountInputsValid = (standCountPlantsText.isBlank() && standCountSampleAreaText.isBlank()) ||
            (standCountPlantsText.toIntOrNull()?.let { it >= 0 } == true &&
                standCountSampleAreaText.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 && it <= (area.toDoubleOrNull() ?: 0.0) } == true)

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
                    Text("Learn before planting", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Review the growing guidance for your selected crop before setting up its season.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    CropGrowingGuides(selectedCrop.name)
                    CropSuitabilityProfileCard(selectedCrop.key, selectedPlot)
                    Box {
                        OutlinedButton(onClick = { purposeMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Production purpose: ${productionPurpose.label}")
                        }
                        DropdownMenu(expanded = purposeMenu, onDismissRequest = { purposeMenu = false }) {
                            CropProductionPurpose.entries.forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { productionPurpose = option; purposeMenu = false })
                            }
                        }
                    }
                    OutlinedTextField(value = variety, onValueChange = { variety = it }, label = { Text("Variety (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    CropSpacingGuidance(selectedCrop.key)
                    OutlinedTextField(value = area, onValueChange = { area = it }, label = { Text("Cultivated area (m²)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    CropPlantingStationEstimateView(selectedCrop.key, area)
                    Text("After seedlings emerge: record a field count", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Count the living crop plants in a measured sample area. You can add this later by editing the crop cycle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = standCountPlantsText, onValueChange = { standCountPlantsText = it.filter(Char::isDigit) }, label = { Text("Living plants counted") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = standCountSampleAreaText, onValueChange = { standCountSampleAreaText = it }, label = { Text("Sample area counted (m²)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    CropStandCountEstimateView(area, standCountPlantsText, standCountSampleAreaText)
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
                    OutlinedTextField(value = targetYieldText, onValueChange = { targetYieldText = it }, label = { Text("Target harvest quantity (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = targetYieldUnit, onValueChange = { targetYieldUnit = it }, label = { Text("Target unit (kg, g, bag, crate, basket, bunch, pieces)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    if (editingCycle == null) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Checkbox(checked = generateCalendarOnSave, onCheckedChange = { generateCalendarOnSave = it })
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Generate calendar automatically", style = MaterialTheme.typography.bodyMedium)
                                Text("Create suggested crop tasks after saving. You can also generate the calendar later.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        Text("Saving changes will not regenerate or change existing calendar tasks.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selectedPlot != null &&
                        area.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 && it <= (selectedPlot?.areaSquareMetres ?: 0.0) + 0.01 } == true &&
                        variety.length <= 120 && seedSource.length <= 160 && notes.length <= 2000 &&
                        (targetYieldText.isBlank() || targetYieldText.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true) &&
                        targetYieldUnit.trim() in listOf("kg", "g", "bag", "crate", "basket", "bunch", "pieces") &&
                        standCountInputsValid &&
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
                                targetYield = targetYieldText.toDoubleOrNull(),
                                targetYieldUnit = targetYieldUnit.trim(),
                                productionPurpose = productionPurpose.name,
                                standCountPlants = if (standCountPlantsText.isBlank()) null else standCountPlantsText.toIntOrNull(),
                                standCountSampleAreaSqm = if (standCountSampleAreaText.isBlank()) null else standCountSampleAreaText.toDoubleOrNull(),
                                seedSource = seedSource.trim(),
                                notes = notes.trim()
                            ),
                            onDone = { savedCycleId ->
                                showForm = false
                                editingCycle = null
                                error = null
                                if (generateCalendarOnSave && editingCycle == null) {
                                    val savedCycle = CropProductionCycle(
                                        id = savedCycleId,
                                        plotId = plot.id,
                                        productionUnitId = plot.productionUnitId,
                                        cropKey = selectedCrop.key,
                                        cropName = selectedCrop.name,
                                        varietyName = variety.trim(),
                                        plantedAt = plantedAt,
                                        plannedHarvestAt = plannedHarvestAt,
                                        cultivatedAreaSqm = cultivatedArea,
                                        targetYield = targetYieldText.toDoubleOrNull(),
                                        targetYieldUnit = targetYieldUnit.trim(),
                                        productionPurpose = productionPurpose.name,
                                        seedSource = seedSource.trim(),
                                        notes = notes.trim()
                                    )
                                    if (savedCycle.cropKey == "rice") {
                                        riceMethodCycle = savedCycle
                                    } else {
                                        val linkedUnit = units.firstOrNull { it.id == savedCycle.productionUnitId }
                                        val plotName = plotNames[savedCycle.plotId] ?: "Farm plot"
                                        val calendarTasks = when (savedCycle.cropKey) {
                                            "jute" -> CropCalendarTemplates.juteTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "maize" -> CropCalendarTemplates.maizeTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "tomato" -> CropCalendarTemplates.tomatoTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "cassava" -> CropCalendarTemplates.cassavaTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "banana" -> CropCalendarTemplates.bananaTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "plantain" -> CropCalendarTemplates.plantainTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "onion" -> CropCalendarTemplates.onionTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "pepper" -> CropCalendarTemplates.pepperTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "okra" -> CropCalendarTemplates.okraTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "garden_egg" -> CropCalendarTemplates.gardenEggTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "beans" -> CropCalendarTemplates.cowpeaTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "groundnut" -> CropCalendarTemplates.groundnutTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "yam" -> CropCalendarTemplates.yamTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            "cocoyam" -> CropCalendarTemplates.cocoyamTasks(savedCycle, plotName, linkedUnit?.activityId)
                                            else -> emptyList()
                                        }
                                        if (calendarTasks.isNotEmpty()) {
                                            vm.addTasks(calendarTasks, onError = { error = it })
                                        }
                                    }
                                }
                            },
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
    observationCycle?.let { cycle ->
        AlertDialog(
            onDismissRequest = { observationCycle = null; observationError = null },
            title = { Text("Record growth observation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${cycle.cropName} · ${cropDateLabel(cycle.plantedAt)} planted", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { observationDateOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Observation date: ${cropDateLabel(observationDate)}")
                    }
                    OutlinedTextField(value = observationText, onValueChange = { observationText = it.take(120) }, label = { Text("What do you observe?") }, placeholder = { Text("Describe the crop's current condition or progress") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = observationNotes, onValueChange = { observationNotes = it.take(2000) }, label = { Text("Additional notes (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Text("Record what you see. This journal does not diagnose plant health or assume a fixed growth stage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    observationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(enabled = observationText.isNotBlank() && observationDate >= cycle.plantedAt, onClick = {
                    vm.addCropGrowthObservation(
                        CropGrowthObservation(cropProductionCycleId = cycle.id, observedAt = observationDate, observation = observationText.trim(), notes = observationNotes.trim()),
                        onDone = { observationCycle = null; observationError = null },
                        onError = { observationError = it }
                    )
                }) { Text("Save observation") }
            },
            dismissButton = { TextButton(onClick = { observationCycle = null; observationError = null }) { Text("Cancel") } }
        )
    }
    if (observationDateOpen && observationCycle != null) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = cropDateToPickerMillis(observationDate))
        DatePickerDialog(
            onDismissRequest = { observationDateOpen = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { observationDate = cropPickerMillisToStoredDate(it) }
                    observationDateOpen = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { observationDateOpen = false }) { Text("Cancel") } }
        ) { DatePicker(state = dateState, showModeToggle = false) }
    }

}
