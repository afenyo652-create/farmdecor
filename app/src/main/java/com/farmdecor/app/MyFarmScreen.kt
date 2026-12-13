package com.farmdecor.app
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MyFarm(vm: FarmViewModel, fullTools: Boolean = true, onFullTools: (Boolean) -> Unit = {}) {
    val profile by vm.profile.collectAsStateWithLifecycle(initialValue = null)
    val acts by vm.activities.collectAsStateWithLifecycle()
    val batches by vm.batches.collectAsStateWithLifecycle()
    val recs by vm.records.collectAsStateWithLifecycle()
    var showActivity by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf<FarmActivity?>(null) }
    var editingActivity by remember { mutableStateOf<FarmActivity?>(null) }
    var pendingFarmType by remember { mutableStateOf(FarmType.HOME_BASED) }
    var pendingFullTools by remember { mutableStateOf(fullTools) }
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            if (content == null) Toast.makeText(ctx, "Could not read that file", Toast.LENGTH_LONG).show()
            else vm.importCsv(content,
                { a, s -> Toast.makeText(ctx, "Restored $a entries ($s skipped or already present)", Toast.LENGTH_LONG).show() },
                { message -> Toast.makeText(ctx, "Restore failed: $message", Toast.LENGTH_LONG).show() })
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.farm_decor), color = FarmColors.Green, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.grow_manage_learn), color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    pendingFarmType = profile?.farmType?.let { runCatching { FarmType.valueOf(it) }.getOrNull() }
                        ?.takeIf { it != FarmType.UNSPECIFIED } ?: FarmType.HOME_BASED
                    pendingFullTools = fullTools
                    showSettings = true
                }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = FarmColors.Green) }
            }
        }
        item { Button(onClick = { showActivity = true }) { Text("+ " + stringResource(R.string.add_farm_activity)) } }
        item { CropProductionSection(vm) }
        item {
            if (acts.isEmpty()) EmptyState("🌱", stringResource(R.string.add_what_you_are))
            else SummaryCard(acts.size, spent(recs), earned(recs))
        }
        items(acts, key = { it.id }) { activity ->
            val activityBatches = batches.filter { it.activityId == activity.id }
            val batchIds = activityBatches.map { it.id }.toSet()
            val records = recs.filter { it.batchId in batchIds }
            val stock = activityBatches.sumOf { batch -> stockCount(records.filter { it.batchId == batch.id }) }
            FarmCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ActivityAvatar(activity.type)
                        Column {
                            Text(activity.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${activity.type.label} · ${activityBatches.size} ${batchWord(activity.type).lowercase()}(s)")
                        }
                    }
                    if (fullTools) {
                        if (hasStock(activity.type)) Text("Current stock: ${fmt(stock)} · Lost: ${fmt(lossCount(records))}")
                        produced(records).forEach { Text(it) }
                        homeUsed(records).forEach { Text("🍽️ $it") }
                        Text("Spent: ${money(spent(records))}")
                        Text("Income: ${money(earned(records))}")
                        Text("Recorded balance: ${money(earned(records) - spent(records))}", color = MaterialTheme.colorScheme.primary)
                    } else {
                        if (hasStock(activity.type)) {
                            val unit = templatesFor(activity.type).firstOrNull { it.effect == StockEffect.ADD }?.unit.orEmpty()
                            Text(stringResource(R.string.today_stock, fmt(stock), unit), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            if (lossCount(records) > 0) Text(stringResource(R.string.home_lost, fmt(lossCount(records)), unit))
                        }
                        produced(records).forEach { Text(it) }
                        homeUsed(records).forEach { Text("🍽️ $it") }
                        Text(stringResource(R.string.today_money, money(spent(records)), money(earned(records))))
                    }
                    Text(stringResource(R.string.based_only_on_what), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editingActivity = activity }) { Text("Edit") }
                        TextButton(onClick = { confirmDel = activity }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                            Text(stringResource(R.string.delete_activity))
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        var farmTypeMenu by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Settings", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Farm setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("This describes your farm, not which app tools are currently visible.", style = MaterialTheme.typography.bodySmall)
                    ExposedDropdownMenuBox(expanded = farmTypeMenu, onExpandedChange = { farmTypeMenu = it }) {
                        OutlinedTextField(
                            value = pendingFarmType.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Farm type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = farmTypeMenu) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = farmTypeMenu, onDismissRequest = { farmTypeMenu = false }) {
                            listOf(FarmType.HOME_BASED, FarmType.COMMERCIAL, FarmType.MIXED).forEach { option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { pendingFarmType = option; farmTypeMenu = false })
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                            vm.exportFullBackup { exportBackup(ctx, it) }
                        }) { Text(stringResource(R.string.export_backup)) }
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { picker.launch(arrayOf("*/*")) }) {
                            Text(stringResource(R.string.restore_backup))
                        }
                    }
                    HorizontalDivider()
                    Text("Advanced tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Finance, inventory, budgets and other farm-management tools. Turn off for a simpler app.", style = MaterialTheme.typography.bodySmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (pendingFullTools) "On" else "Off", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Switch(checked = pendingFullTools, onCheckedChange = { pendingFullTools = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveFarmType(pendingFarmType)
                    onFullTools(pendingFullTools)
                    showSettings = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    confirmDel?.let { activity ->
        AlertDialog(onDismissRequest = { confirmDel = null }, title = { Text("Delete ${activity.name}?") },
            text = { Text(stringResource(R.string.this_also_deletes_all)) },
            confirmButton = { TextButton(onClick = { vm.deleteActivity(activity.id); confirmDel = null }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDel = null }) { Text(stringResource(R.string.cancel)) } })
    }
    editingActivity?.let { activity ->
        var name by remember(activity.id) { mutableStateOf(activity.name) }
        AlertDialog(onDismissRequest = { editingActivity = null }, title = { Text("Edit activity") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Activity name") }, singleLine = true) },
            confirmButton = { TextButton(enabled = name.isNotBlank() && name.trim() != activity.name, onClick = {
                vm.updateActivity(activity.copy(name = name.trim())); editingActivity = null
            }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { editingActivity = null }) { Text(stringResource(R.string.cancel)) } })
    }
    if (showActivity) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(ActivityType.CROPS) }
        AlertDialog(onDismissRequest = { showActivity = false }, title = { Text(stringResource(R.string.new_activity)) },
            text = { Column {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name_e_g_backyard)) })
                Spacer(Modifier.height(8.dp))
                ActivityType.entries.chunked(3).forEach { group -> Chips(group, type, { it.label }) { type = it } }
            } },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { vm.addActivity(name.trim(), type); showActivity = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { showActivity = false }) { Text(stringResource(R.string.cancel)) } })
    }
}
