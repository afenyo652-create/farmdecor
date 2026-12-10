package com.farmdecor.app

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class MetricOption(val name: String, val unit: String)
private data class ProductionSummaryKey(val activityId: Long, val batchId: Long?, val productionUnitId: Long?, val metric: String, val unit: String)
private data class DashboardComparisonKey(val activityId: Long, val batchId: Long?, val productionUnitId: Long?, val metric: String, val unit: String)
private fun metricsFor(type: ActivityType): List<MetricOption> = when (type) {
    ActivityType.CROPS, ActivityType.GARDEN -> listOf(MetricOption("Seeds planted", "kg"), MetricOption("Seedlings planted", "plants"), MetricOption("Fertiliser applied", "kg"), MetricOption("Water applied", "litres"), MetricOption("Pest/disease observations", "observations"), MetricOption("Harvest collected", "kg"), MetricOption("Crop loss", "kg"))
    ActivityType.POULTRY -> listOf(MetricOption("Eggs collected", "eggs"), MetricOption("Feed consumed", "kg"), MetricOption("Average bird weight", "kg"), MetricOption("Total flock liveweight", "kg"), MetricOption("Water consumed", "litres"), MetricOption("Birds vaccinated", "birds"), MetricOption("Birds treated", "birds"), MetricOption("Bird mortality", "birds"))
    ActivityType.LIVESTOCK -> listOf(MetricOption("Milk produced", "litres"), MetricOption("Feed consumed", "kg"), MetricOption("Average animal weight", "kg"), MetricOption("Total herd liveweight", "kg"), MetricOption("Animals weighed", "animals"), MetricOption("Animals bred", "animals"), MetricOption("Pregnancy checks", "checks"), MetricOption("Confirmed pregnancies", "animals"), MetricOption("Births", "animals"), MetricOption("Animal mortality", "animals"), MetricOption("Animals treated", "animals"))
    ActivityType.FISH -> listOf(MetricOption("Feed consumed", "kg"), MetricOption("Fish sampled weight", "kg"), MetricOption("Total fish biomass", "kg"), MetricOption("Fish mortality", "fish"), MetricOption("Water temperature", "°C"), MetricOption("Water pH", "pH"), MetricOption("Dissolved oxygen", "mg/L"), MetricOption("Fish harvested", "kg"))
    ActivityType.OTHER -> listOf(MetricOption("Production quantity", "units"), MetricOption("Input used", "units"), MetricOption("Loss", "units"))
}

private fun csvCell(value: String): String = "\"${value.replace("\"", "\"\"")}\""

@Composable
fun ProductionManagement(vm: FarmViewModel) {
    val context = LocalContext.current
    val activities by vm.activities.collectAsStateWithLifecycle()
    val batches by vm.batches.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val logs by vm.productionLogs.collectAsStateWithLifecycle()
    val records by vm.records.collectAsStateWithLifecycle()
    var selectedActivityId by remember(activities) { mutableLongStateOf(activities.firstOrNull()?.id ?: 0L) }
    val selectedActivity = activities.firstOrNull { it.id == selectedActivityId }
    val relevantBatches = batches.filter { it.activityId == selectedActivityId && !it.closed }
    val relevantUnits = units.filter { it.activityId == selectedActivityId }
    var selectedBatchId by remember(selectedActivityId, relevantBatches) { mutableStateOf(relevantBatches.firstOrNull()?.id) }
    var selectedUnitId by remember(selectedActivityId) { mutableStateOf<Long?>(null) }
    val options = selectedActivity?.let { metricsFor(it.type) }.orEmpty()
    var metricName by remember(selectedActivityId, options) { mutableStateOf(options.firstOrNull()?.name.orEmpty()) }
    val selectedMetric = options.firstOrNull { it.name == metricName } ?: options.firstOrNull()
    var quantity by remember { mutableStateOf("") }
    var unit by remember(selectedMetric) { mutableStateOf(selectedMetric?.unit.orEmpty()) }
    var notes by remember { mutableStateOf("") }
    var activityMenu by remember { mutableStateOf(false) }
    var batchMenu by remember { mutableStateOf(false) }
    var unitMenu by remember { mutableStateOf(false) }
    var metricMenu by remember { mutableStateOf(false) }
    var rangeDays by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<ProductionLog?>(null) }
    var editQuantity by remember { mutableStateOf("") }
    var editUnit by remember { mutableStateOf("") }
    var editNotes by remember { mutableStateOf("") }
    val df = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    val cutoff = if (rangeDays == 0) 0L else System.currentTimeMillis() - rangeDays * 86_400_000L
    val filteredLogs = logs.filter { (rangeDays == 0 || it.recordedAt >= cutoff) && (it.activityId == selectedActivityId) }
    val selectedBatchLogs = filteredLogs.filter { it.batchId == selectedBatchId }

    fun exportReport() {
        val rows = filteredLogs.sortedBy { it.recordedAt }
        val csv = buildString {
            appendLine("FarmDecor Production Report")
            appendLine("Report,${csvCell("FarmDecor production records")}")
            appendLine("Period,${csvCell(if (rangeDays == 0) "All time" else "Last $rangeDays days")}")
            appendLine("Date,Enterprise,Batch,Production unit,Measurement,Quantity,Unit,Notes")
            rows.forEach { row ->
                val activity = activities.firstOrNull { it.id == row.activityId }?.name.orEmpty()
                val batch = batches.firstOrNull { it.id == row.batchId }?.name.orEmpty()
                val productionUnit = units.firstOrNull { it.id == row.productionUnitId }?.name.orEmpty()
                appendLine(listOf(df.format(Date(row.recordedAt)), activity, batch, productionUnit, row.metric, row.quantity.toString(), row.unit, row.notes).joinToString(",") { csvCell(it) })
            }
            appendLine()
            appendLine("Summary,Measurement,Unit,Total,Entries")
            rows.groupBy { Triple(it.metric, it.unit, it.batchId) to it.productionUnitId }.forEach { (key, values) ->
                val batch = batches.firstOrNull { it.id == key.first.third }?.name.orEmpty()
                val productionUnit = units.firstOrNull { it.id == key.second }?.name.orEmpty()
                appendLine(listOf("${key.first.first} · $batch · $productionUnit", key.first.first, key.first.second, values.sumOf { it.quantity }.toString(), values.size.toString()).joinToString(",") { csvCell(it) })
            }
        }
        val file = File(context.cacheDir, "farmdecor-production-report-${System.currentTimeMillis()}.csv")
        file.writeText(csv)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/csv"; putExtra(Intent.EXTRA_STREAM, uri); putExtra(Intent.EXTRA_SUBJECT, "FarmDecor production report"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        context.startActivity(Intent.createChooser(intent, "Share production report"))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Production & performance", style = MaterialTheme.typography.headlineSmall)
        Text("Record measurements specific to each farm enterprise. These records complement your existing income, expense, stock and harvest entries.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (activities.isNotEmpty()) FarmProductionDashboard(activities, batches, units, logs, df)
        if (activities.isEmpty()) {
            FarmCard(Modifier.fillMaxWidth()) { Text("Create a farm activity in My Farm before recording production measurements.", Modifier.padding(14.dp)) }
            return@Column
        }
        FarmCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("New production record", style = MaterialTheme.typography.titleMedium)
                Box { OutlinedButton(onClick = { activityMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedActivity?.name ?: "Choose enterprise") }; DropdownMenu(activityMenu, { activityMenu = false }) { activities.forEach { a -> DropdownMenuItem(text = { Text("${a.name} · ${a.type.label}") }, onClick = { selectedActivityId = a.id; activityMenu = false }) } } }
                Box { OutlinedButton(onClick = { metricMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(metricName.ifBlank { "Choose measurement" }) }; DropdownMenu(metricMenu, { metricMenu = false }) { options.forEach { m -> DropdownMenuItem(text = { Text("${m.name} (${m.unit})") }, onClick = { metricName = m.name; unit = m.unit; metricMenu = false }) } } }
                if (relevantBatches.isNotEmpty()) Box { OutlinedButton(onClick = { batchMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(relevantBatches.firstOrNull { it.id == selectedBatchId }?.name ?: "Choose batch / season") }; DropdownMenu(batchMenu, { batchMenu = false }) { relevantBatches.forEach { b -> DropdownMenuItem(text = { Text(b.name) }, onClick = { selectedBatchId = b.id; batchMenu = false }) } } }
                if (relevantUnits.isNotEmpty()) Box {
                    OutlinedButton(onClick = { unitMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(relevantUnits.firstOrNull { it.id == selectedUnitId }?.name ?: "Production location (optional)") }
                    DropdownMenu(unitMenu, { unitMenu = false }) { DropdownMenuItem(text = { Text("No specific location") }, onClick = { selectedUnitId = null; unitMenu = false }); relevantUnits.forEach { u -> DropdownMenuItem(text = { Text(u.name) }, onClick = { selectedUnitId = u.id; unitMenu = false }) } }
                }
                OutlinedTextField(quantity, { quantity = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Measured value") })
                OutlinedTextField(unit, { unit = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Unit") }, singleLine = true)
                OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Observation / notes (optional)") }, minLines = 2)
                Button(onClick = { val q = quantity.toDoubleOrNull(); if (q != null && q.isFinite() && q >= 0 && unit.isNotBlank() && metricName.isNotBlank()) { vm.addProductionLog(ProductionLog(activityId = selectedActivityId, batchId = selectedBatchId, productionUnitId = selectedUnitId, metric = metricName, quantity = q, unit = unit.trim(), notes = notes.trim())); quantity = ""; notes = "" } }, enabled = quantity.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true && unit.isNotBlank() && selectedActivity != null) { Text("Save production record") }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Reporting period", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { exportReport() }, enabled = filteredLogs.isNotEmpty()) { Text("Export CSV") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "All", 7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                FilterChip(selected = rangeDays == days, onClick = { rangeDays = days }, label = { Text(label) })
            }
        }
        Text("${filteredLogs.size} production entries in ${if (rangeDays == 0) "all time" else "the last $rangeDays days"} for ${selectedActivity?.name ?: "this enterprise"}.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("Enterprise performance indicators", style = MaterialTheme.typography.titleMedium)
        val activeBatchRecords = records.filter { it.batchId == selectedBatchId }
        val indicators = selectedActivity?.let { calculateEnterpriseIndicators(it.type, selectedBatchLogs, activeBatchRecords, relevantUnits) }.orEmpty()
        if (indicators.isEmpty()) Text("Record the required production measurements and opening stock or production-area details to unlock performance indicators. Indicators are shown only when their inputs are available.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else indicators.forEach { indicator -> FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(indicator.title, style = MaterialTheme.typography.titleSmall); Text(indicator.value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary); Text(indicator.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }

        Text("Performance summaries", style = MaterialTheme.typography.titleMedium)
        val grouped = filteredLogs.groupBy { ProductionSummaryKey(it.activityId, it.batchId, it.productionUnitId, it.metric, it.unit) }
        if (grouped.isEmpty()) Text("Performance summaries will appear after you record production measurements.", style = MaterialTheme.typography.bodySmall)
        grouped.entries.sortedBy { activities.firstOrNull { a -> a.id == it.key.activityId }?.name.orEmpty() + it.key.metric }.forEach { (key, rows) ->
            val activityName = activities.firstOrNull { it.id == key.activityId }?.name ?: "Farm activity"
            val batchName = batches.firstOrNull { it.id == key.batchId }?.name
            val productionUnitName = units.firstOrNull { it.id == key.productionUnitId }?.name
            FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text(listOfNotNull(activityName, batchName, productionUnitName).joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(key.metric, style = MaterialTheme.typography.titleSmall); Text("${fmt(rows.sumOf { it.quantity })} ${key.unit} recorded · ${rows.size} entries"); Text("Latest: ${df.format(Date(rows.maxOf { it.recordedAt }))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        }

        Text("Production entries", style = MaterialTheme.typography.titleMedium)
        if (filteredLogs.isEmpty()) Text("No production entries in this period.", style = MaterialTheme.typography.bodySmall)
        filteredLogs.sortedByDescending { it.recordedAt }.forEach { log ->
            val activityName = activities.firstOrNull { it.id == log.activityId }?.name ?: "Farm activity"
            val batchName = batches.firstOrNull { it.id == log.batchId }?.name
            val productionUnitName = units.firstOrNull { it.id == log.productionUnitId }?.name
            FarmCard(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) { Text(log.metric, style = MaterialTheme.typography.titleSmall); Text("${listOfNotNull(activityName, batchName, productionUnitName).joinToString(" · ")} · ${fmt(log.quantity)} ${log.unit}"); Text(df.format(Date(log.recordedAt)) + if (log.notes.isNotBlank()) " · ${log.notes}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Column { TextButton(onClick = { editing = log; editQuantity = log.quantity.toString(); editUnit = log.unit; editNotes = log.notes }) { Text("Edit") }; TextButton(onClick = { vm.deleteProductionLog(log) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
            } }
        }

        Text("Farm intelligence", style = MaterialTheme.typography.titleMedium)
        val upcomingTasks by vm.tasks.collectAsStateWithLifecycle()
        val pending = upcomingTasks.filter { !it.completed }.sortedBy { it.dueDate }
        val lowStock by vm.inventory.collectAsStateWithLifecycle()
        val low = lowStock.filter { it.reorderLevel > 0 && it.quantity <= it.reorderLevel }
        InsightCard("Upcoming work", if (pending.isEmpty()) "No pending tasks are scheduled. Add tasks for time-sensitive farm activities." else "${pending.size} pending task(s). Next: ${pending.first().title} on ${df.format(Date(pending.first().dueDate))}.")
        InsightCard("Farm supplies", if (low.isEmpty()) "No items are currently at or below their recorded reorder level." else "${low.size} item(s) are at or below reorder level: ${low.take(3).joinToString { it.name }}.")
        val recentCutoff = System.currentTimeMillis() - 30L * 86_400_000L
        val recentEnterpriseLogs = logs.filter { it.activityId == selectedActivityId && it.recordedAt >= recentCutoff }
        val riskSignals = buildList {
            val mortalityNames = setOf("Bird mortality", "Animal mortality", "Fish mortality")
            val mortality = recentEnterpriseLogs.filter { it.metric in mortalityNames && it.quantity > 0 }
            if (mortality.isNotEmpty()) add("Mortality has been recorded in the last 30 days (${mortality.joinToString { "${fmt(it.quantity)} ${it.unit}" }}). Review the affected batch, dates and health records; contact a qualified veterinary or aquaculture professional where appropriate.")
            val cropLoss = recentEnterpriseLogs.filter { it.metric == "Crop loss" && it.quantity > 0 }
            if (cropLoss.isNotEmpty()) add("Crop losses have been recorded in the last 30 days. Add the cause and affected plot to the notes where known, and seek local extension advice if the cause is uncertain.")
            if (selectedActivity?.type == ActivityType.FISH) {
                val waterReadings = recentEnterpriseLogs.filter { it.metric in setOf("Water temperature", "Water pH", "Dissolved oxygen") }
                if (waterReadings.isNotEmpty()) add("Water-quality observations are available for this enterprise. Compare readings with guidance for the specific fish species and production system; do not rely on a universal threshold.")
            }
            val lastFeed = recentEnterpriseLogs.filter { it.metric == "Feed consumed" }.maxOfOrNull { it.recordedAt }
            if (selectedActivity?.type in setOf(ActivityType.POULTRY, ActivityType.LIVESTOCK, ActivityType.FISH) && (lastFeed == null || System.currentTimeMillis() - lastFeed > 7L * 86_400_000L)) add("No feed-consumption entry has been recorded in the last seven days. If feeding occurred, update the record so feed use and cost reports remain useful.")
        }
        riskSignals.forEachIndexed { index, message -> InsightCard("Review needed ${index + 1}", message) }
        InsightCard("Enterprise guidance", when (selectedActivity?.type) {
            ActivityType.CROPS, ActivityType.GARDEN -> "Keep planting dates, crop stages, rainfall, input use and harvest weights up to date. Confirm pest and disease responses with a local agricultural extension officer before applying treatments."
            ActivityType.POULTRY -> "Record feed and water use consistently, monitor daily mortality and weight trends, and follow a vaccination plan prepared with a qualified veterinary professional."
            ActivityType.LIVESTOCK -> "Keep individual animal health, breeding, feed and weight histories. Seek veterinary guidance for illness, medicines and vaccination schedules."
            ActivityType.FISH -> "Track feeding, mortality, water temperature, pH and dissolved oxygen where possible. Use species-appropriate water-quality guidance and seek aquaculture extension support when readings or fish behaviour change."
            else -> "Record regular measurements and link them to the correct batch, season or production location to make comparisons more useful."
        })
        InsightCard("Record quality", "Production summaries use only measurements entered by you. Keep units and batch assignments consistent. These summaries are not veterinary diagnoses or guaranteed yield forecasts. Production measurements complement stock and financial records; they do not automatically change them.")
    }

    editing?.let { log ->
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Edit production record") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(log.metric, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(editQuantity, { editQuantity = it }, label = { Text("Quantity") }, singleLine = true)
                OutlinedTextField(editUnit, { editUnit = it }, label = { Text("Unit") }, singleLine = true)
                OutlinedTextField(editNotes, { editNotes = it }, label = { Text("Notes") }, minLines = 2)
            }
        }, confirmButton = { TextButton(onClick = { val q = editQuantity.toDoubleOrNull(); if (q != null && q.isFinite() && q >= 0 && editUnit.isNotBlank()) { vm.updateProductionLog(log.copy(quantity = q, unit = editUnit.trim(), notes = editNotes.trim())); editing = null } }) { Text("Save changes") } }, dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } })
    }
}

@Composable
private fun InsightCard(title: String, message: String) {
    FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(title, style = MaterialTheme.typography.titleSmall); Text(message, style = MaterialTheme.typography.bodyMedium) }
    }
}


@Composable
private fun FarmProductionDashboard(
    activities: List<FarmActivity>,
    batches: List<Batch>,
    units: List<ProductionUnit>,
    logs: List<ProductionLog>,
    dateFormat: SimpleDateFormat
) {
    val now = System.currentTimeMillis()
    val thirtyDays = 30L * 86_400_000L
    val recent = logs.filter { it.recordedAt >= now - thirtyDays }
    val previous = logs.filter { it.recordedAt in (now - 2L * thirtyDays) until (now - thirtyDays) }
    val latest = logs.maxByOrNull { it.recordedAt }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Farm production dashboard", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardNumberCard("Enterprises", activities.size.toString(), Modifier.weight(1f))
            DashboardNumberCard("Entries · 30 days", recent.size.toString(), Modifier.weight(1f))
            DashboardNumberCard("Total records", logs.size.toString(), Modifier.weight(1f))
        }
        FarmCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Latest recorded measurement", style = MaterialTheme.typography.titleSmall)
                if (latest == null) Text("No production measurements have been recorded yet.", style = MaterialTheme.typography.bodySmall)
                else {
                    val enterprise = activities.firstOrNull { it.id == latest.activityId }?.name ?: "Farm enterprise"
                    Text("${latest.metric}: ${fmt(latest.quantity)} ${latest.unit}", style = MaterialTheme.typography.titleMedium)
                    Text("$enterprise · ${dateFormat.format(Date(latest.recordedAt))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("Enterprise activity · last 30 days", style = MaterialTheme.typography.titleSmall)
        activities.forEach { activity ->
            val entries = recent.filter { it.activityId == activity.id }
            val latestForActivity = logs.filter { it.activityId == activity.id }.maxByOrNull { it.recordedAt }
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(activity.name, style = MaterialTheme.typography.titleSmall)
                    Text("${activity.type.label} · ${entries.size} new record(s) in the last 30 days", style = MaterialTheme.typography.bodyMedium)
                    Text(latestForActivity?.let { "Last recorded: ${dateFormat.format(Date(it.recordedAt))}" } ?: "No production records yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val comparableMetrics = setOf("Harvest collected", "Eggs collected", "Milk produced", "Fish harvested", "Feed consumed", "Bird mortality", "Animal mortality", "Fish mortality", "Crop loss")
        val comparisons = recent.filter { it.metric in comparableMetrics }
            .groupBy { DashboardComparisonKey(it.activityId, it.batchId, it.productionUnitId, it.metric, it.unit) }
            .mapNotNull { (key, currentRows) ->
                val previousRows = previous.filter { it.activityId == key.activityId && it.batchId == key.batchId && it.productionUnitId == key.productionUnitId && it.metric == key.metric && it.unit == key.unit }
                if (previousRows.isEmpty()) null else Triple(key, currentRows.sumOf { it.quantity }, previousRows.sumOf { it.quantity })
            }
        if (comparisons.isNotEmpty()) {
            Text("Recent period comparison", style = MaterialTheme.typography.titleSmall)
            Text("Totals compare the last 30 days with the preceding 30 days for the same enterprise, batch, production unit, measurement and unit. A rise or fall is descriptive, not automatically good or bad.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            comparisons.forEach { (key, currentTotal, previousTotal) ->
                val name = activities.firstOrNull { it.id == key.activityId }?.name ?: "Farm enterprise"
                val metric = key.metric
                val unit = key.unit
                val batchName = batches.firstOrNull { it.id == key.batchId }?.name
                val productionUnitName = units.firstOrNull { it.id == key.productionUnitId }?.name
                val change = if (previousTotal == 0.0) null else ((currentTotal - previousTotal) / previousTotal) * 100.0
                val comparisonText = change?.let { "${if (it > 0) "+" else ""}${String.format(Locale.getDefault(), "%.1f", it)}%" } ?: "No previous baseline"
                FarmCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(listOfNotNull(name, batchName, productionUnitName, metric).joinToString(" · "), style = MaterialTheme.typography.titleSmall)
                        Text("${fmt(currentTotal)} $unit vs ${fmt(previousTotal)} $unit")
                        Text(comparisonText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Text("Dashboard figures depend on the completeness and consistency of recorded observations. Different units and measurement types are never combined.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DashboardNumberCard(label: String, value: String, modifier: Modifier = Modifier) {
    FarmCard(modifier) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
