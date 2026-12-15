package com.farmdecor.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val MANAGEMENT_SECTIONS = listOf("Farm profile", "Production units", "Tasks & calendar", "Inventory", "Production & insights", "Livestock registry", "Finance & trade")

@Composable
fun FarmManagement(vm: FarmViewModel, simple: Boolean = false) {
    if (simple) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(androidx.compose.ui.res.stringResource(R.string.tab_reminders), style = MaterialTheme.typography.headlineSmall)
            TasksEditor(vm)
        }
        return
    }
    var section by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Farm management", style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MANAGEMENT_SECTIONS.forEachIndexed { i, label ->
                FilterChip(selected = section == i, onClick = { section = i }, label = { Text(label) })
            }
        }
        when (section) {
            0 -> FarmProfileEditor(vm)
            1 -> ProductionUnitsEditor(vm)
            2 -> TasksEditor(vm)
            3 -> InventoryEditor(vm)
            4 -> ProductionManagement(vm)
            5 -> LivestockRegistry(vm)
            else -> FinanceAndTrade(vm)
        }
    }
}

@Composable
private fun FarmProfileEditor(vm: FarmViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var name by remember(profile) { mutableStateOf(profile?.farmName.orEmpty()) }
    var owner by remember(profile) { mutableStateOf(profile?.ownerName.orEmpty()) }
    var location by remember(profile) { mutableStateOf(profile?.location.orEmpty()) }
    var description by remember(profile) { mutableStateOf(profile?.description.orEmpty()) }
    var saved by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Tell us about your farm", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Farm name") }, singleLine = true)
        OutlinedTextField(owner, { owner = it }, Modifier.fillMaxWidth(), label = { Text("Farmer / owner") }, singleLine = true)
        OutlinedTextField(location, { location = it }, Modifier.fillMaxWidth(), label = { Text("Location (community, district, region)") })
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description (optional)") }, minLines = 3)
        Button(onClick = {
            vm.saveProfile(FarmProfile(farmName = name.trim(), ownerName = owner.trim(), location = location.trim(), description = description.trim()))
            saved = true
        }, enabled = name.isNotBlank()) { Text("Save farm profile") }
        if (saved) Text("Farm profile saved on this device.", color = MaterialTheme.colorScheme.primary)
        Text("Your farm profile is stored locally. Cloud backup and synchronisation will be addressed in a later stage.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProductionUnitsEditor(vm: FarmViewModel) {
    val acts by vm.activities.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    var editingUnit by remember { mutableStateOf<ProductionUnit?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Production locations", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { show = true }, enabled = acts.isNotEmpty()) { Text("+ Add unit") }
        }
        if (acts.isEmpty()) Text("Create a farm activity in My Farm before adding a production unit.")
        if (units.isEmpty()) Text("No production units yet. Add a field, poultry house, pond, tank or other production location.")
        units.forEach { unit ->
            val activity = acts.find { it.id == unit.activityId }
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(unit.name, style = MaterialTheme.typography.titleMedium)
                    Text("${unit.unitType} · ${activity?.name ?: "Unassigned activity"}")
                    if (unit.varietySpeciesBreed.isNotBlank()) Text("Variety / species / breed: ${unit.varietySpeciesBreed}")
                    if (unit.size > 0) Text("${unit.size} ${unit.sizeUnit}")
                    if (unit.locationNote.isNotBlank()) Text(unit.locationNote)
                    if (unit.notes.isNotBlank()) Text(unit.notes, style = MaterialTheme.typography.bodySmall)
                    Row { TextButton(onClick = { editingUnit = unit; show = true }) { Text("Edit") }; TextButton(onClick = { vm.deleteUnit(unit) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
                }
            }
        }
    }
    if (show) {
        val existing = editingUnit
        var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }; var type by remember(existing) { mutableStateOf(existing?.unitType ?: "Field / plot") }
        var size by remember(existing) { mutableStateOf(existing?.size?.takeIf { it > 0 }?.toString().orEmpty()) }; var sizeUnit by remember(existing) { mutableStateOf(existing?.sizeUnit ?: "acres") }
        var location by remember(existing) { mutableStateOf(existing?.locationNote.orEmpty()) }; var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
        var varietySpeciesBreed by remember(existing) { mutableStateOf(existing?.varietySpeciesBreed.orEmpty()) }
        var selected by remember(existing, acts) { mutableLongStateOf(existing?.activityId ?: acts.firstOrNull()?.id ?: 0L) }
        var activityMenu by remember { mutableStateOf(false) }; var typeMenu by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { show = false; editingUnit = null }, title = { Text(if (existing == null) "Add production unit" else "Edit production unit") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Box { OutlinedButton(onClick = { activityMenu = true }) { Text(acts.find { it.id == selected }?.name ?: "Choose activity") }; DropdownMenu(activityMenu, { activityMenu = false }) { acts.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { selected = a.id; activityMenu = false }) } } }
                Box { OutlinedButton(onClick = { typeMenu = true }) { Text(type) }; DropdownMenu(typeMenu, { typeMenu = false }) { listOf("Field / plot", "Poultry house", "Livestock pen", "Fish pond", "Fish tank", "Garden", "Greenhouse", "Other").forEach { v -> DropdownMenuItem(text = { Text(v) }, onClick = { type = v; typeMenu = false }) } } }
                OutlinedTextField(size, { size = it }, label = { Text("Size (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(sizeUnit, { sizeUnit = it }, label = { Text("Size unit (e.g. acres, m²)") })
                OutlinedTextField(varietySpeciesBreed, { varietySpeciesBreed = it }, label = { Text("Crop variety / fish species / breed") })
                OutlinedTextField(location, { location = it }, label = { Text("Location note") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
            } }, confirmButton = { TextButton(enabled = name.isNotBlank() && (size.isBlank() || (size.toDoubleOrNull()?.let { it.isFinite() && it >= 0.0 } == true)), onClick = {
                val unit = ProductionUnit(id = existing?.id ?: 0, activityId = selected, name = name.trim(), unitType = type, varietySpeciesBreed = varietySpeciesBreed.trim(), size = size.toDoubleOrNull() ?: 0.0, sizeUnit = sizeUnit.trim(), locationNote = location.trim(), notes = notes.trim()); if (existing == null) vm.addUnit(unit) else vm.updateUnit(unit); show = false; editingUnit = null
            }) { Text("Save") } }, dismissButton = { TextButton(onClick = { show = false; editingUnit = null }) { Text("Cancel") } })
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TasksEditor(vm: FarmViewModel) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val cropCycles by vm.cropProductionCycles.collectAsStateWithLifecycle()
    val acts by vm.activities.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<FarmTask?>(null) }
    val df = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Tasks & crop calendar", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { show = true }) { Text("+ Add task") }
        }
        Text("Use tasks to plan farm work. Crop stages can be recorded here and linked to an enterprise or production unit.", style = MaterialTheme.typography.bodySmall)
        if (tasks.isEmpty()) Text("No tasks scheduled yet.")
        taskListOrder(tasks).forEach { task ->
            FarmCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = task.completed, onCheckedChange = { vm.completeTask(task, it) })
                    Column(Modifier.weight(1f)) {
                        Text(
                            task.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (task.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else androidx.compose.ui.text.style.TextDecoration.None
                        )
                        Text("${task.category} · ${df.format(Date(task.dueDate))}${if (task.reminderEnabled) "" else " · reminder off"}", style = MaterialTheme.typography.bodySmall)
                        val linked = acts.find { it.id == task.activityId }?.name
                        if (linked != null) Text(linked, style = MaterialTheme.typography.bodySmall)
                        task.cropProductionCycleId?.let { cycleId ->
                            cropCycles.firstOrNull { it.id == cycleId }?.let { cycle ->
                                Text("Crop cycle: ${cycle.cropName} · ${cycle.varietyName.ifBlank { "No variety" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (task.repeatRule != "NONE") Text("Repeats ${task.repeatRule.lowercase()}", style = MaterialTheme.typography.bodySmall)
                        if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { editingTask = task; show = true }) { Text("Edit") }
                    TextButton(onClick = { vm.deleteTask(task) }) { Text("Delete") }
                }
            }
        }
    }
    if (show) {
        val existing = editingTask
        var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }; var category by remember(existing) { mutableStateOf(existing?.category ?: "General") }
        var due by remember(existing) { mutableLongStateOf(existing?.dueDate ?: defaultDueMillis()) }; var reminderOn by remember(existing) { mutableStateOf(existing?.reminderEnabled ?: true) }
        var showDate by remember { mutableStateOf(false) }; var showTime by remember { mutableStateOf(false) }; var saving by remember(existing, show) { mutableStateOf(false) }
        var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }; var taskError by remember(existing) { mutableStateOf<String?>(null) }; var selected by remember(existing) { mutableLongStateOf(existing?.activityId ?: 0L) }; var selectedUnit by remember(existing) { mutableLongStateOf(existing?.productionUnitId ?: 0L) }
        var menu by remember { mutableStateOf(false) }; var unitMenu by remember { mutableStateOf(false) }; var categoryMenu by remember { mutableStateOf(false) }; var repeatMenu by remember { mutableStateOf(false) }; var repeatRule by remember(existing) { mutableStateOf(existing?.repeatRule ?: "NONE") }
        val categories = listOf("General", "Land preparation", "Planting", "Watering / irrigation", "Fertilising", "Weeding", "Pest / disease check", "Vaccination", "Treatment", "Feeding", "Harvesting", "Maintenance")
        if (showDate) { val ds = rememberDatePickerState(initialSelectedDateMillis = localDateToPickerMillis(due))
            DatePickerDialog(onDismissRequest = { showDate = false }, confirmButton = { TextButton(onClick = { ds.selectedDateMillis?.let { due = withPickedDate(due, it) }; showDate = false }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } }) { DatePicker(state = ds) } }
        if (showTime) { val ts = rememberTimePickerState(initialHour = hourOf(due), initialMinute = minuteOf(due), is24Hour = true)
            AlertDialog(onDismissRequest = { showTime = false }, text = { TimePicker(state = ts) },
                confirmButton = { TextButton(onClick = { due = withPickedTime(due, ts.hour, ts.minute); showTime = false }) { Text("OK") } },
                dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel") } }) }
        AlertDialog(onDismissRequest = { show = false; editingTask = null }, title = { Text(if (existing == null) "Schedule farm task" else "Edit farm task") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Task") }, singleLine = true)
                Box { OutlinedButton(onClick = { categoryMenu = true }) { Text(category) }; DropdownMenu(categoryMenu, { categoryMenu = false }) { categories.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { category = c; categoryMenu = false }) } } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showDate = true }, modifier = Modifier.weight(1f)) { Text(SimpleDateFormat("EEE d MMM yyyy", Locale.getDefault()).format(Date(due))) }
                    OutlinedButton(onClick = { showTime = true }) { Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(due))) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Remind me"); Text("Android may delay notifications, especially when battery saver is active.", style = MaterialTheme.typography.bodySmall) }
                    Switch(checked = reminderOn, onCheckedChange = { reminderOn = it }) }
                if (acts.isNotEmpty()) Box { OutlinedButton(onClick = { menu = true }) { Text(acts.find { it.id == selected }?.name ?: "No linked activity") }; DropdownMenu(menu, { menu = false }) { DropdownMenuItem(text = { Text("No linked activity") }, onClick = { selected = 0L; selectedUnit = 0L; menu = false }); acts.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { selected = a.id; selectedUnit = 0L; menu = false }) } } }
                Box { OutlinedButton(onClick = { repeatMenu = true }) { Text(if (repeatRule == "NONE") "Does not repeat" else "Repeats ${repeatRule.lowercase()}") }; DropdownMenu(repeatMenu, { repeatMenu = false }) { listOf("NONE", "DAILY", "WEEKLY", "MONTHLY").forEach { r -> DropdownMenuItem(text = { Text(if (r == "NONE") "Does not repeat" else "Every ${r.lowercase().replaceFirstChar { it.uppercase() }}") }, onClick = { repeatRule = r; repeatMenu = false }) } } }
                val relatedUnits = units.filter { it.activityId == selected }
                if (relatedUnits.isNotEmpty()) Box { OutlinedButton(onClick = { unitMenu = true }) { Text(relatedUnits.find { it.id == selectedUnit }?.name ?: "No production unit") }; DropdownMenu(unitMenu, { unitMenu = false }) { DropdownMenuItem(text = { Text("No production unit") }, onClick = { selectedUnit = 0L; unitMenu = false }); relatedUnits.forEach { u -> DropdownMenuItem(text = { Text(u.name) }, onClick = { selectedUnit = u.id; unitMenu = false }) } } }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
                taskError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            } }, confirmButton = { TextButton(enabled = title.isNotBlank() && !saving, onClick = {
                saving = true
                val task = FarmTask(id = existing?.id ?: 0, title = title.trim(), category = category, dueDate = due, activityId = selected.takeIf { it > 0 }, productionUnitId = selectedUnit.takeIf { it > 0 }, completed = existing?.completed ?: false, repeatRule = repeatRule, notes = notes.trim(), reminderEnabled = reminderOn, cropProductionCycleId = existing?.cropProductionCycleId)
                val onDone = { show = false; editingTask = null }
                val onError: (String) -> Unit = { message -> taskError = message; saving = false }
                if (existing == null) vm.addTask(task, onDone = onDone, onError = onError)
                else vm.updateTask(task, onDone = onDone, onError = onError)
            }) { Text("Save task") } }, dismissButton = { TextButton(onClick = { show = false; editingTask = null }) { Text("Cancel") } })
    }
}

@Composable
private fun InventoryEditor(vm: FarmViewModel) {
    val acts by vm.activities.collectAsStateWithLifecycle()
    val invUnits by vm.units.collectAsStateWithLifecycle()
    val items by vm.inventory.collectAsStateWithLifecycle()
    val archivedItems by vm.archivedInventory.collectAsStateWithLifecycle()
    val movements by vm.inventoryMovements.collectAsStateWithLifecycle()
    var historyFor by remember { mutableStateOf<InventoryItem?>(null) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<InventoryItem?>(null) }
    var adjusting by remember { mutableStateOf<InventoryItem?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Farm supplies", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { adding = true }) { Text("+ Add item") }
        }
        Text("Record stock received, used, damaged or lost. Every adjustment updates the balance and is recorded in the stock history.", style = MaterialTheme.typography.bodySmall)
        if (items.isEmpty()) Text("No inventory items yet.")
        items.forEach { item ->
            val low = item.reorderLevel > 0 && item.quantity <= item.reorderLevel
            FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = if (low) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                    Text("${item.category} · ${item.quantity} ${item.unit}")
                    if (item.reorderLevel > 0) Text("Reorder level: ${item.reorderLevel} ${item.unit}", style = MaterialTheme.typography.bodySmall)
                    if (low) Text("Low stock — consider replenishing", color = MaterialTheme.colorScheme.error)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { adjusting = item }) { Text("Adjust stock") }
                        TextButton(onClick = { historyFor = item }) { Text("History") }
                        TextButton(onClick = { editing = item }) { Text("Edit") }
                        TextButton(onClick = { vm.archiveInventory(item) }) { Text("Archive") }
                    }
                }
            }
        }
        if (archivedItems.isNotEmpty()) {
            Text("Archived items (${archivedItems.size})", style = MaterialTheme.typography.titleSmall)
            Text("Archived supplies are hidden from active stock and low-stock views. Their balances and movement history are retained.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            archivedItems.forEach { item ->
                FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall)
                        Text("${item.category} · ${item.quantity} ${item.unit}")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { historyFor = item }) { Text("History") }
                            TextButton(onClick = { vm.restoreInventory(item) }) { Text("Restore") }
                        }
                    }
                }
            }
        }
    }
    historyFor?.let { item ->
        val entries = movements.filter { it.inventoryItemId == item.id }
        val dateFormat = remember { SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()) }
        AlertDialog(onDismissRequest = { historyFor = null }, title = { Text("${item.name} · Stock history") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Current balance: ${item.quantity} ${item.unit}")
                if (entries.isEmpty()) Text("No stock movements recorded.")
                entries.forEach { entry ->
                    Text("${entry.movementType.replace('_', ' ')} · ${entry.quantity} ${item.unit}", style = MaterialTheme.typography.bodyMedium)
                    Text("${dateFormat.format(Date(entry.date))} · ${entry.reason}${entry.activityId?.let { id -> acts.find { a -> a.id == id }?.name?.let { n -> " · $n" } }.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } }, confirmButton = { TextButton(onClick = { historyFor = null }) { Text("Close") } })
    }
    if (adding || editing != null) {
        val existing = editing
        var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
        var category by remember(existing) { mutableStateOf(existing?.category ?: "Feed") }
        var quantity by remember(existing) { mutableStateOf(existing?.quantity?.toString().orEmpty()) }
        var unit by remember(existing) { mutableStateOf(existing?.unit ?: "bags") }
        var reorder by remember(existing) { mutableStateOf(existing?.reorderLevel?.takeIf { it > 0 }?.toString().orEmpty()) }
        var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
        var linkedActivity by remember(existing) { mutableStateOf(existing?.activityId) }
        var linkedUnit by remember(existing) { mutableStateOf(existing?.productionUnitId) }
        var menu by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { adding = false; editing = null }, title = { Text(if (existing == null) "Add inventory item" else "Edit inventory item") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Item name") }, singleLine = true)
                Box { OutlinedButton(onClick = { menu = true }) { Text(category) }; DropdownMenu(menu, { menu = false }) { listOf("Feed", "Seeds", "Fertiliser", "Veterinary medicine", "Crop protection", "Fuel", "Equipment", "Other").forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { category = c; menu = false }) } } }
                OutlinedTextField(quantity, { quantity = it }, enabled = existing == null, label = { Text("${if (existing == null) "Opening" else "Current"} quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unit, { unit = it }, label = { Text("Unit (bags, kg, litres, pieces)") })
                OutlinedTextField(reorder, { reorder = it }, label = { Text("Low-stock alert level (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Text("Used for (optional)", style = MaterialTheme.typography.labelMedium)
                OptionPicker(acts.find { it.id == linkedActivity }?.name ?: "Any activity", listOf<Pair<Long?, String>>(null to "Any activity") + acts.map { Pair<Long?, String>(it.id, it.name) }) { id ->
                    linkedActivity = id; if (invUnits.none { u -> u.id == linkedUnit && u.activityId == id }) linkedUnit = null }
                val unitChoices = invUnits.filter { it.activityId == linkedActivity }
                if (linkedActivity != null && unitChoices.isNotEmpty()) OptionPicker(unitChoices.find { it.id == linkedUnit }?.name ?: "Any production unit",
                    listOf<Pair<Long?, String>>(null to "Any production unit") + unitChoices.map { Pair<Long?, String>(it.id, it.name) }) { linkedUnit = it }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
            } }, confirmButton = { TextButton(enabled = name.isNotBlank() && quantity.toDoubleOrNull()?.let { it.isFinite() && it >= 0.0 } == true && unit.isNotBlank() && (reorder.isBlank() || reorder.toDoubleOrNull()?.let { it.isFinite() && it >= 0.0 } == true), onClick = {
                val item = InventoryItem(id = existing?.id ?: 0, name = name.trim(), category = category, quantity = quantity.toDouble(), unit = unit.trim(), reorderLevel = reorder.toDoubleOrNull() ?: 0.0, activityId = linkedActivity, productionUnitId = linkedUnit, notes = notes.trim())
                if (existing == null) vm.addInventory(item) else vm.updateInventory(item)
                adding = false; editing = null
            }) { Text("Save") } }, dismissButton = { TextButton(onClick = { adding = false; editing = null }) { Text("Cancel") } })
    }
    adjusting?.let { item ->
        var amount by remember(item) { mutableStateOf("") }
        var direction by remember(item) { mutableStateOf("Stock received (+)") }
        var reason by remember(item) { mutableStateOf("") }
        var useActivity by remember(item) { mutableStateOf(item.activityId) }
        var menu by remember { mutableStateOf(false) }
        val delta = amount.toDoubleOrNull()?.takeIf { it.isFinite() }?.let { if (direction.startsWith("Stock used")) -it else it }
        AlertDialog(onDismissRequest = { adjusting = null }, title = { Text("Adjust ${item.name}") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current balance: ${item.quantity} ${item.unit}")
                Box { OutlinedButton(onClick = { menu = true }) { Text(direction) }; DropdownMenu(menu, { menu = false }) {
                    listOf("Stock received (+)", "Stock used / lost (-)").forEach { choice -> DropdownMenuItem(text = { Text(choice) }, onClick = { direction = choice; menu = false }) }
                } }
                if (direction.startsWith("Stock used")) OptionPicker(acts.find { it.id == useActivity }?.name ?: "Not linked to an activity",
                    listOf<Pair<Long?, String>>(null to "Not linked to an activity") + acts.map { Pair<Long?, String>(it.id, it.name) }) { useActivity = it }
                OutlinedTextField(amount, { amount = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(reason, { reason = it }, label = { Text("Reason (e.g. purchase, feeding, damage)") })
                if (delta != null && item.quantity + delta < 0) Text("Adjustment exceeds available stock.", color = MaterialTheme.colorScheme.error)
            } }, confirmButton = { TextButton(enabled = delta != null && delta != 0.0 && item.quantity + delta >= 0 && reason.isNotBlank(), onClick = {
                val d = delta!!; vm.adjustInventory(item, d, reason, if (d < 0) useActivity else null); adjusting = null
            }) { Text("Save adjustment") } }, dismissButton = { TextButton(onClick = { adjusting = null }) { Text("Cancel") } })
    }
}


private fun ghs(pesewas: Long): String = "GH₵ " + String.format(Locale.US, "%,.2f", java.math.BigDecimal.valueOf(pesewas, 2))
private fun ghsPerUnit(pesewas: Double): String = "GH₵ " + String.format(Locale.US, "%,.2f", java.math.BigDecimal.valueOf(pesewas).movePointLeft(2))
private fun moneyToPesewas(value: String, allowZero: Boolean = false): Long? = runCatching {
    val amount = java.math.BigDecimal(value.trim().replace(",", ""))
        .setScale(2, java.math.RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
    amount.takeIf { if (allowZero) it >= 0 else it > 0 }
}.getOrNull()

private fun currentCostCategories(entries: List<FinanceEntry>, from: Long, to: Long): List<Pair<String, Long>> =
    entries.asSequence().filter { it.date >= from && it.date < to && it.entryType in listOf("PURCHASE", "EXPENSE") }
        .groupBy { it.category }.map { (category, rows) -> category to rows.sumOf { it.amountPesewas } }
        .sortedByDescending { it.second }

@Composable
private fun FinanceAndTrade(vm: FarmViewModel) {
    val entries by vm.financeEntries.collectAsStateWithLifecycle()
    val parties by vm.parties.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val prices by vm.marketPrices.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val batches by vm.batches.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val productionLogs by vm.productionLogs.collectAsStateWithLifecycle()
    var showEntry by remember { mutableStateOf(false) }
    var showParty by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    var showPrice by remember { mutableStateOf(false) }
    var payingEntry by remember { mutableStateOf<FinanceEntry?>(null) }
    var selectedOutputByBatch by remember { mutableStateOf<Map<Long, Pair<String, String>>>(emptyMap()) }
    var outputMenuBatchId by remember { mutableLongStateOf(0L) }
    var filter by rememberSaveable { mutableStateOf("ALL") }
    val month = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    val monthStart = remember(month) { SimpleDateFormat("yyyy-MM", Locale.US).parse(month)?.time ?: 0L }
    val monthEnd = remember(monthStart) { java.util.Calendar.getInstance().apply { timeInMillis = monthStart; add(java.util.Calendar.MONTH, 1) }.timeInMillis }
    val monthSummary = summarizeFinance(entries, monthStart, monthEnd)
    val received = monthSummary.moneyReceivedPesewas
    val paid = monthSummary.moneyPaidPesewas
    val receivable = entries.filter { it.entryType in listOf("SALE", "INCOME") }.sumOf { (it.amountPesewas - it.paidPesewas).coerceAtLeast(0) }
    val payable = entries.filter { it.entryType in listOf("PURCHASE", "EXPENSE") }.sumOf { (it.amountPesewas - it.paidPesewas).coerceAtLeast(0) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Finance & trade", style = MaterialTheme.typography.titleLarge)
        Text("Track farm sales, costs, buyers, suppliers, budgets and local market observations.", style = MaterialTheme.typography.bodySmall)
        FarmCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Cash movement · $month", style = MaterialTheme.typography.titleMedium)
                Text("Sales recorded: ${ghs(monthSummary.salesValuePesewas)} · Other income: ${ghs(monthSummary.incomeValuePesewas)}")
                Text("Purchases recorded: ${ghs(monthSummary.purchasesValuePesewas)} · Other expenses: ${ghs(monthSummary.expenseValuePesewas)}")
                Text("Money received: ${ghs(received)}")
                Text("Money paid: ${ghs(paid)}")
                Text("Net cash movement: ${ghs(received - paid)}", style = MaterialTheme.typography.titleSmall)
                HorizontalDivider()
                Text("Outstanding to collect: ${ghs(receivable)}")
                Text("Outstanding to pay: ${ghs(payable)}")
                Text("These are ledger totals, not audited profit. Add all relevant costs and sales before assessing profitability.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { showEntry = true }) { Text("+ Transaction") }
            OutlinedButton(onClick = { showParty = true }) { Text("+ Contact") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { showBudget = true }) { Text("+ Budget") }
            OutlinedButton(onClick = { showPrice = true }) { Text("+ Market price") }
        }
        Text("Transactions", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL", "SALE", "PURCHASE", "INCOME", "EXPENSE").forEach { type ->
                FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(if (type == "ALL") "All" else type.lowercase().replaceFirstChar { it.uppercase() }) })
            }
        }
        val visible = entries.filter { filter == "ALL" || it.entryType == filter }.sortedByDescending { it.date }
        if (visible.isEmpty()) Text("No transactions recorded yet.")
        visible.forEach { e ->
            val party = parties.firstOrNull { it.id == e.partyId }
            val outstanding = (e.amountPesewas - e.paidPesewas).coerceAtLeast(0)
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(e.description.ifBlank { e.category }, style = MaterialTheme.typography.titleSmall)
                    Text("${e.entryType} · ${e.category} · ${SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(e.date))}", style = MaterialTheme.typography.bodySmall)
                    Text("Value ${ghs(e.amountPesewas)} · Paid ${ghs(e.paidPesewas)}")
                    if (outstanding > 0) Text("Balance outstanding: ${ghs(outstanding)}", color = MaterialTheme.colorScheme.error)
                    if (party != null) Text("${party.role.lowercase()}: ${party.name}", style = MaterialTheme.typography.bodySmall)
                    if (e.activityId != null) Text("Enterprise: ${activities.firstOrNull { it.id == e.activityId }?.name ?: "Unassigned"}", style = MaterialTheme.typography.bodySmall)
                    if (e.batchId != null) Text("Batch / season: ${batches.firstOrNull { it.id == e.batchId }?.name ?: "Unassigned"}", style = MaterialTheme.typography.bodySmall)
                    if (e.notes.isNotBlank()) Text(e.notes, style = MaterialTheme.typography.bodySmall)
                    if (e.entryType in listOf("PURCHASE", "EXPENSE") && e.batchId != null) {
                        Text(if (e.includeInProfitability) "Included in batch production costs" else "Not included in batch production costs", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (outstanding > 0) TextButton(onClick = { payingEntry = e }) { Text("Record payment") }
                        if (e.entryType in listOf("PURCHASE", "EXPENSE") && e.batchId != null) TextButton(onClick = { vm.saveFinanceEntry(e.copy(includeInProfitability = !e.includeInProfitability)) }) { Text(if (e.includeInProfitability) "Exclude cost" else "Include as cost") }
                        TextButton(onClick = { vm.deleteFinanceEntry(e) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        Text("Cost summary by category · $month", style = MaterialTheme.typography.titleMedium)
        val costCategories = currentCostCategories(entries, monthStart, monthEnd)
        if (costCategories.isEmpty()) Text("No purchase or expense entries in this month.")
        costCategories.forEach { (category, amount) -> Text("$category: ${ghs(amount)}") }
        Text("Recorded trading balance by enterprise", style = MaterialTheme.typography.titleMedium)
        activities.forEach { activity ->
            val linked = entries.filter { it.activityId == activity.id }
            val salesValue = linked.filter { it.entryType in listOf("SALE", "INCOME") }.sumOf { it.amountPesewas }
            val costValue = linked.filter { it.entryType in listOf("PURCHASE", "EXPENSE") }.sumOf { it.amountPesewas }
            if (linked.isNotEmpty()) FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) {
                Text(activity.name, style = MaterialTheme.typography.titleSmall)
                Text("Recorded sales / income: ${ghs(salesValue)}")
                Text("Recorded purchases / expenses: ${ghs(costValue)}")
                Text("Recorded balance: ${ghs(salesValue - costValue)}")
                val activityBatches = batches.filter { it.activityId == activity.id }
                activityBatches.forEach { batch ->
                    val batchRows = linked.filter { it.batchId == batch.id }
                    if (batchRows.isNotEmpty()) {
                        val batchSales = batchRows.filter { it.entryType in listOf("SALE", "INCOME") }.sumOf { it.amountPesewas }
                        val batchCosts = batchRows.filter { it.entryType in listOf("PURCHASE", "EXPENSE") }.sumOf { it.amountPesewas }
                        Text("${batch.name}: ${ghs(batchSales - batchCosts)} recorded balance", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } }
        }
        Text("Recorded balances above are not profit. The batch report below uses sale values and only costs you explicitly mark for production costing. It still excludes costs you have not entered and is not an audited net-profit statement.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Batch margin & cost per output unit", style = MaterialTheme.typography.titleMedium)
        batches.forEach { batch ->
            val measures = productionLogs.filter { it.batchId == batch.id && it.metric.isNotBlank() && it.unit.isNotBlank() && it.quantity.isFinite() && it.quantity > 0.0 }
                .map { it.metric.trim() to it.unit.trim() }.distinct().sortedWith(compareBy<Pair<String, String>> { it.first }.thenBy { it.second })
            val selected = selectedOutputByBatch[batch.id]
            val reports = if (selected != null) batchProfitabilityReports(batch.id, entries, productionLogs, selected.first, selected.second) else emptyList()
            FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(batch.name, style = MaterialTheme.typography.titleSmall)
                Box {
                    OutlinedButton(onClick = { outputMenuBatchId = if (outputMenuBatchId == batch.id) 0L else batch.id }, enabled = measures.isNotEmpty()) {
                        Text(selected?.let { "${it.first} · ${it.second}" } ?: if (measures.isEmpty()) "Record production output first" else "Select output measure")
                    }
                    DropdownMenu(expanded = outputMenuBatchId == batch.id, onDismissRequest = { outputMenuBatchId = 0L }) {
                        measures.forEach { measure -> DropdownMenuItem(text = { Text("${measure.first} · ${measure.second}") }, onClick = { selectedOutputByBatch = selectedOutputByBatch + (batch.id to measure); outputMenuBatchId = 0L }) }
                    }
                }
                reports.forEach { report ->
                    Text("Output: ${report.outputMetric} · ${String.format(Locale.US, "%,.2f", report.outputQuantity)} ${report.outputUnit}")
                    Text("Sales ${ghs(report.salesPesewas)} · Recognised costs ${ghs(report.recognisedCostsPesewas)}")
                    if (report.recordedMarginPesewas != null) Text("Recorded batch margin: ${ghs(report.recordedMarginPesewas!!)}")
                    else Text("Recorded margin unavailable: link at least one sale and one recognised production cost to this batch.", style = MaterialTheme.typography.bodySmall)
                    val costPerUnit = report.costPerOutputUnitPesewas?.let { ghsPerUnit(it) } ?: "Not available (no recognised costs)"
                    val marginPerUnit = report.marginPerOutputUnitPesewas?.let { ghsPerUnit(it) } ?: "Not available"
                    Text("Cost per ${report.outputUnit}: $costPerUnit · Sales per ${report.outputUnit}: ${ghsPerUnit(report.salesPerOutputUnitPesewas)} · Margin per ${report.outputUnit}: $marginPerUnit", style = MaterialTheme.typography.bodySmall)
                }
                if (selected != null && reports.isEmpty()) Text("No valid output quantity is recorded for this measure.", style = MaterialTheme.typography.bodySmall)
            } }
        }
        if (batches.isEmpty()) Text("Create a batch or season to begin batch-level reporting.", style = MaterialTheme.typography.bodySmall)
        Text("For reliable results, link every sale and relevant cost to the same batch, mark only consumed/recognised costs, and select an additive output measure (for example kg harvested or eggs collected). Do not select averages, per-animal weights, feed used or water-quality readings as total output. Purchases are excluded by default because stock purchases are not necessarily costs consumed in that batch.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Buyers & suppliers (${parties.size})", style = MaterialTheme.typography.titleMedium)
        parties.forEach { party ->
            FarmCard(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(party.name, style = MaterialTheme.typography.titleSmall); Text("${party.role} · ${party.phone} · ${party.location}", style = MaterialTheme.typography.bodySmall) }
                TextButton(onClick = { vm.deleteParty(party) }) { Text("Delete") }
            } }
        }
        Text("Budgets", style = MaterialTheme.typography.titleMedium)
        budgets.sortedByDescending { it.month }.forEach { b ->
            val actual = entries.filter { it.entryType in listOf("PURCHASE", "EXPENSE") && it.category.equals(b.category, true) && SimpleDateFormat("yyyy-MM", Locale.US).format(Date(it.date)) == b.month }.sumOf { it.amountPesewas }
            FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) {
                Text("${b.category} · ${b.month}", style = MaterialTheme.typography.titleSmall)
                Text("Budget ${ghs(b.budgetPesewas)} · Recorded costs ${ghs(actual)}")
                Text("Remaining ${ghs(b.budgetPesewas - actual)}")
                TextButton(onClick = { vm.deleteBudget(b) }) { Text("Delete budget") }
            } }
        }
        Text("Market price observations", style = MaterialTheme.typography.titleMedium)
        prices.sortedByDescending { it.observedAt }.forEach { price ->
            FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(10.dp)) {
                Text(price.commodity, style = MaterialTheme.typography.titleSmall)
                Text("${ghs(price.pricePesewas)} / ${price.unit} · ${price.market}")
                Text("Source: ${price.source} · ${SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(price.observedAt))}", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { vm.deleteMarketPrice(price) }) { Text("Delete observation") }
            } }
        }
        Text("Market prices are entered by the farmer with their source and observation date. They are not live market feeds or verified quotations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (showEntry) {
        var type by remember { mutableStateOf("SALE") }
        var category by remember { mutableStateOf("Produce sales") }
        var description by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var paidValue by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("") }
        var unit by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("Cash") }
        var reference by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var includeInProfitability by remember { mutableStateOf(false) }
        var dateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
        var partyId by remember { mutableLongStateOf(0L) }
        var activityId by remember { mutableLongStateOf(0L) }
        var batchId by remember { mutableLongStateOf(0L) }
        var unitId by remember { mutableLongStateOf(0L) }
        var partyMenu by remember { mutableStateOf(false) }
        var activityMenu by remember { mutableStateOf(false) }
        var batchMenu by remember { mutableStateOf(false) }
        var unitMenu by remember { mutableStateOf(false) }
        val amountPesewas = moneyToPesewas(amount)
        val quantityValue = if (qty.isBlank()) 0.0 else qty.toDoubleOrNull() ?: Double.NaN
        val quantityOk = quantityValue.isFinite() && quantityValue >= 0.0
        val paidPesewas = if (paidValue.isBlank()) 0L else moneyToPesewas(paidValue, allowZero = true) ?: -1L
        val transactionDate = parseIsoDateAtNoon(dateText)
        AlertDialog(onDismissRequest = { showEntry = false }, title = { Text("Record transaction") },
            text = { Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("Choose the transaction type")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("SALE", "PURCHASE", "INCOME", "EXPENSE").forEach { FilterChip(selected = type == it, onClick = { type = it; partyId = 0L; if (it !in listOf("PURCHASE", "EXPENSE")) includeInProfitability = false }, label = { Text(it.lowercase().replaceFirstChar { c -> c.uppercase() }) }) } }
                OutlinedTextField(description, { description = it }, label = { Text("Description / produce") }, singleLine = true)
                OutlinedTextField(dateText, { dateText = it }, label = { Text("Transaction date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Full transaction value (GH₵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(paidValue, { paidValue = it }, label = { Text("Amount received / paid (GH₵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(qty, { qty = it }, label = { Text("Quantity (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unit, { unit = it }, label = { Text("Unit (optional)") })
                if ((type == "PURCHASE" || type == "EXPENSE") && batchId > 0) Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = includeInProfitability, onCheckedChange = { includeInProfitability = it }); Text("Count this as a production cost for batch margin and unit-cost reports", style = MaterialTheme.typography.bodySmall) }
                else if (type == "PURCHASE" || type == "EXPENSE") Text("Link a batch / season above to assign this cost to a production cost report.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box { OutlinedButton(onClick = { partyMenu = true }) { Text(parties.find { it.id == partyId }?.name ?: "Link buyer / supplier (optional)") }; DropdownMenu(partyMenu, { partyMenu = false }) { DropdownMenuItem(text = { Text("No contact") }, onClick = { partyId = 0; partyMenu = false }); parties.filter { type in listOf("SALE", "INCOME") && it.role in listOf("BUYER", "BOTH") || type in listOf("PURCHASE", "EXPENSE") && it.role in listOf("SUPPLIER", "BOTH") }.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { partyId = a.id; partyMenu = false }) } } }
                Box { OutlinedButton(onClick = { activityMenu = true }) { Text(activities.find { it.id == activityId }?.name ?: "Link enterprise (optional)") }; DropdownMenu(activityMenu, { activityMenu = false }) { DropdownMenuItem(text = { Text("No enterprise") }, onClick = { activityId = 0; batchId = 0; unitId = 0; activityMenu = false }); activities.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { activityId = a.id; batchId = 0; unitId = 0; activityMenu = false }) } } }
                val relatedBatches = batches.filter { it.activityId == activityId }
                if (relatedBatches.isNotEmpty()) Box { OutlinedButton(onClick = { batchMenu = true }) { Text(relatedBatches.find { it.id == batchId }?.name ?: "Link batch / season (optional)") }; DropdownMenu(batchMenu, { batchMenu = false }) { relatedBatches.forEach { b -> DropdownMenuItem(text = { Text(b.name) }, onClick = { batchId = b.id; batchMenu = false }) } } }
                val relatedUnits = units.filter { it.activityId == activityId }
                if (relatedUnits.isNotEmpty()) Box { OutlinedButton(onClick = { unitMenu = true }) { Text(relatedUnits.find { it.id == unitId }?.name ?: "Link production unit (optional)") }; DropdownMenu(unitMenu, { unitMenu = false }) { DropdownMenuItem(text = { Text("No production unit") }, onClick = { unitId = 0; unitMenu = false }); relatedUnits.forEach { u -> DropdownMenuItem(text = { Text(u.name) }, onClick = { unitId = u.id; unitMenu = false }) } } }
                OutlinedTextField(method, { method = it }, label = { Text("Payment method") })
                OutlinedTextField(reference, { reference = it }, label = { Text("Receipt / reference") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
                if (activityId > 0 && units.none { it.activityId == activityId }) Text("No production unit is set up for this enterprise yet.", style = MaterialTheme.typography.bodySmall)
            } },
            confirmButton = { TextButton(enabled = description.isNotBlank() && category.isNotBlank() && transactionDate != null && amountPesewas != null && quantityOk && paidPesewas in 0..(amountPesewas ?: 0L), onClick = {
                vm.saveFinanceEntry(FinanceEntry(entryType = type, category = category.trim(), description = description.trim(), amountPesewas = amountPesewas!!, paidPesewas = paidPesewas, date = transactionDate!!, quantity = quantityValue, unit = unit.trim(), partyId = partyId.takeIf { it > 0 }, activityId = activityId.takeIf { it > 0 }, batchId = batchId.takeIf { it > 0 }, productionUnitId = unitId.takeIf { it > 0 }, paymentMethod = method.trim().ifBlank { "Cash" }, reference = reference.trim(), notes = notes.trim(), includeInProfitability = includeInProfitability && batchId > 0))
                showEntry = false
            }) { Text("Save transaction") } },
            dismissButton = { TextButton(onClick = { showEntry = false }) { Text("Cancel") } })
    }
    payingEntry?.let { entry ->
        var payment by remember(entry) { mutableStateOf("") }
        var paymentMethod by remember(entry) { mutableStateOf(entry.paymentMethod) }
        val paymentPesewas = moneyToPesewas(payment)
        val remaining = entry.amountPesewas - entry.paidPesewas
        AlertDialog(onDismissRequest = { payingEntry = null }, title = { Text("Record payment received / made") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("${entry.description}: outstanding ${ghs(remaining)}")
                OutlinedTextField(payment, { payment = it }, label = { Text("Payment amount (GH₵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(paymentMethod, { paymentMethod = it }, label = { Text("Payment method") })
            } },
            confirmButton = { TextButton(enabled = paymentPesewas != null && paymentPesewas <= remaining, onClick = {
                vm.saveFinanceEntry(entry.copy(paidPesewas = entry.paidPesewas + paymentPesewas!!, paymentMethod = paymentMethod.trim().ifBlank { entry.paymentMethod }))
                payingEntry = null
            }) { Text("Save payment") } },
            dismissButton = { TextButton(onClick = { payingEntry = null }) { Text("Cancel") } })
    }
    if (showParty) {
        var name by remember { mutableStateOf("") }; var role by remember { mutableStateOf("BUYER") }; var phone by remember { mutableStateOf("") }; var location by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showParty = false }, title = { Text("Add buyer or supplier") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") })
                Row { listOf("BUYER", "SUPPLIER", "BOTH").forEach { FilterChip(selected = role == it, onClick = { role = it }, label = { Text(it) }) } }
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone (optional)") })
                OutlinedTextField(location, { location = it }, label = { Text("Location (optional)") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
            } },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.saveParty(TradingParty(name = name.trim(), role = role, phone = phone.trim(), location = location.trim(), notes = notes.trim())); showParty = false }) { Text("Save contact") } },
            dismissButton = { TextButton(onClick = { showParty = false }) { Text("Cancel") } })
    }
    if (showBudget) {
        var monthText by remember { mutableStateOf(month) }; var category by remember { mutableStateOf("Feed") }; var value by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }
        val amount = moneyToPesewas(value)
        AlertDialog(onDismissRequest = { showBudget = false }, title = { Text("Set monthly budget") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(monthText, { monthText = it }, label = { Text("Month (YYYY-MM)") })
                OutlinedTextField(category, { category = it }, label = { Text("Cost category") })
                OutlinedTextField(value, { value = it }, label = { Text("Budget (GH₵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
            } },
            confirmButton = { TextButton(enabled = monthText.matches(Regex("\\d{4}-\\d{2}")) && (monthText.substringAfter("-").toIntOrNull()?.let { it in 1..12 } == true) && category.isNotBlank() && amount != null, onClick = { vm.saveBudget(FarmBudget(month = monthText, category = category.trim(), budgetPesewas = amount!!, notes = notes)); showBudget = false }) { Text("Save budget") } },
            dismissButton = { TextButton(onClick = { showBudget = false }) { Text("Cancel") } })
    }
    if (showPrice) {
        var commodity by remember { mutableStateOf("") }; var value by remember { mutableStateOf("") }; var unit by remember { mutableStateOf("kg") }; var market by remember { mutableStateOf("") }; var source by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("") }
        val amount = moneyToPesewas(value)
        AlertDialog(onDismissRequest = { showPrice = false }, title = { Text("Record market price") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(commodity, { commodity = it }, label = { Text("Commodity") })
                OutlinedTextField(value, { value = it }, label = { Text("Price (GH₵)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(unit, { unit = it }, label = { Text("Selling unit (e.g. kg, crate, bag)") })
                OutlinedTextField(market, { market = it }, label = { Text("Market / location") })
                OutlinedTextField(source, { source = it }, label = { Text("Source / person / publication") })
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") })
            } },
            confirmButton = { TextButton(enabled = commodity.isNotBlank() && amount != null && unit.isNotBlank() && market.isNotBlank() && source.isNotBlank(), onClick = { vm.addMarketPrice(MarketPrice(commodity = commodity.trim(), pricePesewas = amount!!, unit = unit.trim(), market = market.trim(), source = source.trim(), notes = notes.trim())); showPrice = false }) { Text("Save price") } },
            dismissButton = { TextButton(onClick = { showPrice = false }) { Text("Cancel") } })
    }
}
