package com.farmdecor.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ANIMAL_SEX = listOf("Female", "Male", "Unknown")
private val ANIMAL_STATUS = listOf("Active", "Sold", "Deceased", "Culled")
private val COMMON_SPECIES = listOf("Cattle", "Goat", "Sheep", "Pig", "Rabbit", "Grasscutter")
private val ANIMAL_EVENT_TYPES = listOf("Weight", "Feeding", "Vaccination", "Treatment", "Breeding", "Pregnancy check", "Confirmed pregnancy", "Birth", "Sale", "Death", "Other")
private fun parseOptionalDate(value: String): Long? = if (value.isBlank()) null else parseIsoDateAtNoon(value)

@Composable
fun LivestockRegistry(vm: FarmViewModel) {
    val activities by vm.activities.collectAsStateWithLifecycle()
    val units by vm.units.collectAsStateWithLifecycle()
    val animals by vm.animals.collectAsStateWithLifecycle()
    val archivedAnimals by vm.archivedAnimals.collectAsStateWithLifecycle()
    val events by vm.animalEvents.collectAsStateWithLifecycle()
    val livestockActivities = activities.filter { it.type == ActivityType.LIVESTOCK }
    var selectedActivityId by remember(livestockActivities) { mutableLongStateOf(livestockActivities.firstOrNull()?.id ?: 0L) }
    val selectedActivity = livestockActivities.firstOrNull { it.id == selectedActivityId }
    val selectedAnimals = animals.filter { it.activityId == selectedActivityId }
    var activityMenu by remember { mutableStateOf(false) }
    var editingAnimal by remember { mutableStateOf<LivestockAnimal?>(null) }
    var showAnimalForm by remember { mutableStateOf(false) }
    var eventAnimal by remember { mutableStateOf<LivestockAnimal?>(null) }
    var eventToDelete by remember { mutableStateOf<AnimalEvent?>(null) }
    val dateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Individual livestock records", style = MaterialTheme.typography.titleLarge)
        Text("Give each animal a unique tag and keep its own identity, location and dated history. This is separate from batch-level production totals.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (livestockActivities.isEmpty()) {
            FarmCard(Modifier.fillMaxWidth()) { Text("The animal register is for livestock such as cattle, goats, sheep and pigs. Add an activity of type Livestock in My Farm first.", Modifier.padding(14.dp)) }
            return@Column
        }
        Box {
            OutlinedButton(onClick = { activityMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedActivity?.name ?: "Choose livestock enterprise") }
            DropdownMenu(activityMenu, { activityMenu = false }) {
                livestockActivities.forEach { activity -> DropdownMenuItem(text = { Text(activity.name) }, onClick = { selectedActivityId = activity.id; activityMenu = false }) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Animals · ${selectedAnimals.size}", style = MaterialTheme.typography.titleMedium)
            Button(onClick = { editingAnimal = null; showAnimalForm = true }) { Text("+ Add animal") }
        }
        if (selectedAnimals.isEmpty()) Text("No animals registered in this enterprise yet.", style = MaterialTheme.typography.bodySmall)
        selectedAnimals.forEach { animal ->
            val unitName = units.firstOrNull { it.id == animal.productionUnitId }?.name
            val animalEvents = events.filter { it.animalId == animal.id }.sortedByDescending { it.date }
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${animal.tag}${animal.name.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.titleMedium)
                    Text(listOfNotNull(animal.species.takeIf { it.isNotBlank() }, animal.sex, animal.status, unitName).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    animal.birthDate?.let { Text("Birth date: ${dateFormat.format(Date(it))}", style = MaterialTheme.typography.bodySmall) }
                    if (animal.notes.isNotBlank()) Text(animal.notes, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { editingAnimal = animal; showAnimalForm = true }) { Text("Edit") }
                        TextButton(onClick = { eventAnimal = animal }) { Text("Add event") }
                        TextButton(onClick = { vm.archiveAnimal(animal) }) { Text("Archive") }
                    }
                    if (animalEvents.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Recent history", style = MaterialTheme.typography.labelLarge)
                        animalEvents.take(5).forEach { event ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${event.eventType} · ${dateFormat.format(Date(event.date))}", style = MaterialTheme.typography.bodyMedium)
                                    val measure = if (event.quantity > 0.0) " · ${fmt(event.quantity)} ${event.unit}" else ""
                                    Text(event.details + measure + if (event.notes.isNotBlank()) " · ${event.notes}" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { eventToDelete = event }) { Text("Remove") }
                            }
                        }
                    }
                }
            }
        }
        val selectedArchivedAnimals = archivedAnimals.filter { it.activityId == selectedActivityId }
        if (selectedArchivedAnimals.isNotEmpty()) {
            Text("Archived animals · ${selectedArchivedAnimals.size}", style = MaterialTheme.typography.titleMedium)
            Text("Archived records are hidden from the active register. Their event history remains saved.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            selectedArchivedAnimals.forEach { animal ->
                FarmCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${animal.tag}${animal.name.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.titleSmall)
                            Text("${animal.species} · ${animal.status}", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { vm.restoreAnimal(animal) }) { Text("Restore") }
                    }
                }
            }
        }
    }

    if (showAnimalForm) {
        val existing = editingAnimal
        var tag by remember(existing) { mutableStateOf(existing?.tag.orEmpty()) }
        var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
        var species by remember(existing) { mutableStateOf(existing?.species.orEmpty()) }
        var sex by remember(existing) { mutableStateOf(existing?.sex ?: "Unknown") }
        var status by remember(existing) { mutableStateOf(existing?.status ?: "Active") }
        var birthDate by remember(existing) { mutableStateOf(existing?.birthDate?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(it)) }.orEmpty()) }
        var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
        var acquired by remember(existing) { mutableLongStateOf(existing?.acquiredDate ?: System.currentTimeMillis()) }
        var unitId by remember(existing, units) { mutableStateOf(existing?.productionUnitId) }
        var unitMenu by remember { mutableStateOf(false) }
        val enterpriseUnits = units.filter { it.activityId == selectedActivityId }
        val duplicateTag = animals.any { it.activityId == selectedActivityId && it.tag.equals(tag.trim(), true) && it.id != existing?.id }
        AlertDialog(onDismissRequest = { showAnimalForm = false }, title = { Text(if (existing == null) "Register animal" else "Edit animal") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(tag, { tag = it }, label = { Text("Unique animal tag / ID") }, singleLine = true, isError = duplicateTag)
                if (duplicateTag) Text("This tag is already used in this livestock enterprise.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true)
                ChipRow("Species", COMMON_SPECIES, species, showCustom = false) { species = it }
                OutlinedTextField(species, { species = it }, label = { Text("Species / breed (you can type your own)") }, singleLine = true)
                ChipRow("Sex", ANIMAL_SEX, sex) { sex = it }
                ChipRow("Status", ANIMAL_STATUS, status) { status = it }
                DateField("Birth date", parseOptionalDate(birthDate), { birthDate = it?.let { v -> SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(v)) }.orEmpty() }, optional = true)
                DateField("Acquired", acquired, { acquired = it ?: acquired }, optional = false)
                Box { OutlinedButton(onClick = { unitMenu = true }) { Text(enterpriseUnits.firstOrNull { it.id == unitId }?.name ?: "No production unit") }; DropdownMenu(unitMenu, { unitMenu = false }) {
                    DropdownMenuItem(text = { Text("No production unit") }, onClick = { unitId = null; unitMenu = false })
                    enterpriseUnits.forEach { u -> DropdownMenuItem(text = { Text(u.name) }, onClick = { unitId = u.id; unitMenu = false }) }
                } }
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, minLines = 2)
            }
        }, confirmButton = { TextButton(enabled = tag.isNotBlank() && !duplicateTag && (birthDate.isBlank() || parseOptionalDate(birthDate) != null), onClick = {
            val animal = LivestockAnimal(id = existing?.id ?: 0, activityId = selectedActivityId, productionUnitId = unitId, tag = tag.trim(), name = name.trim(), species = species.trim(), sex = sex.trim().ifBlank { "Unknown" }, birthDate = parseOptionalDate(birthDate), acquiredDate = acquired, status = status.trim().ifBlank { "Active" }, notes = notes.trim())
            if (existing == null) vm.addAnimal(animal) else vm.updateAnimal(animal)
            showAnimalForm = false
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showAnimalForm = false }) { Text("Cancel") } })
    }

    eventAnimal?.let { animal ->
        var type by remember(animal) { mutableStateOf(ANIMAL_EVENT_TYPES.first()) }
        var typeMenu by remember { mutableStateOf(false) }
        var eventDate by remember(animal) { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
        var quantity by remember(animal) { mutableStateOf("") }
        var unit by remember(animal) { mutableStateOf("") }
        var details by remember(animal) { mutableStateOf("") }
        var notes by remember(animal) { mutableStateOf("") }
        AlertDialog(onDismissRequest = { eventAnimal = null }, title = { Text("Add history · ${animal.tag}") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box { OutlinedButton(onClick = { typeMenu = true }) { Text(type) }; DropdownMenu(typeMenu, { typeMenu = false }) { ANIMAL_EVENT_TYPES.forEach { value -> DropdownMenuItem(text = { Text(value) }, onClick = { type = value; typeMenu = false }) } } }
                DateField("Event date", parseOptionalDate(eventDate), { eventDate = it?.let { v -> SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(v)) }.orEmpty() }, optional = false)
                OutlinedTextField(quantity, { quantity = it }, label = { Text("Measurement (optional)") }, singleLine = true)
                OutlinedTextField(unit, { unit = it }, label = { Text("Unit (e.g. kg, litres, doses)") }, singleLine = true)
                OutlinedTextField(details, { details = it }, label = { Text("Details") }, minLines = 2)
                OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, minLines = 2)
            }
        }, confirmButton = { TextButton(enabled = parseOptionalDate(eventDate) != null && (quantity.isBlank() || (quantity.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true)), onClick = {
            vm.addAnimalEvent(AnimalEvent(animalId = animal.id, eventType = type, date = parseOptionalDate(eventDate) ?: System.currentTimeMillis(), quantity = quantity.toDoubleOrNull() ?: 0.0, unit = unit.trim(), details = details.trim(), notes = notes.trim()))
            eventAnimal = null
        }) { Text("Save event") } }, dismissButton = { TextButton(onClick = { eventAnimal = null }) { Text("Cancel") } })
    }

    eventToDelete?.let { event ->
        AlertDialog(
            onDismissRequest = { eventToDelete = null },
            title = { Text("Remove livestock event?") },
            text = { Text("This permanently removes the ${event.eventType.lowercase()} entry from this animal's history.") },
            confirmButton = { TextButton(onClick = { vm.deleteAnimalEvent(event); eventToDelete = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { eventToDelete = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ChipRow(label: String, options: List<String>, selected: String, showCustom: Boolean = true, onSelect: (String) -> Unit) {
    val all = if (!showCustom || selected.isBlank() || selected in options) options else options + selected
    Text(label, style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { all.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(o) }) } }
}

/** Tap-to-pick date, so nobody has to type YYYY-MM-DD. Optional dates can be cleared. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun DateField(label: String, value: Long?, onChange: (Long?) -> Unit, optional: Boolean) {
    var show by remember { mutableStateOf(false) }
    val shown = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { show = true }, modifier = Modifier.weight(1f)) { Text("$label: " + (value?.let { shown.format(Date(it)) } ?: "Not set")) }
        if (optional && value != null) TextButton(onClick = { onChange(null) }) { Text("Clear") }
    }
    if (show) {
        val base = value ?: System.currentTimeMillis()
        val ds = rememberDatePickerState(initialSelectedDateMillis = localDateToPickerMillis(base))
        DatePickerDialog(onDismissRequest = { show = false },
            confirmButton = { TextButton(onClick = { ds.selectedDateMillis?.let { onChange(withPickedDate(withPickedTime(base, 12, 0), it)) }; show = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }) { DatePicker(state = ds) }
    }
}
