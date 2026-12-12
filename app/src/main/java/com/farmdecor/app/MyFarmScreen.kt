package com.farmdecor.app
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalLayoutApi::class)
@Composable fun MyFarm(vm: FarmViewModel, fullTools: Boolean = true, onFullTools: (Boolean) -> Unit = {}) {
    val profile by vm.profile.collectAsStateWithLifecycle(initialValue = null)
    val acts by vm.activities.collectAsStateWithLifecycle(); val batches by vm.batches.collectAsStateWithLifecycle(); val recs by vm.records.collectAsStateWithLifecycle()
    var show by remember { mutableStateOf(false) }; var confirmDel by remember { mutableStateOf<FarmActivity?>(null) }; var editingActivity by remember { mutableStateOf<FarmActivity?>(null) }
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val t = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            if (t == null) Toast.makeText(ctx, "Could not read that file", Toast.LENGTH_LONG).show()
            else vm.importCsv(t, { a, s -> Toast.makeText(ctx, "Restored $a entries ($s skipped or already present)", Toast.LENGTH_LONG).show() }, { message -> Toast.makeText(ctx, "Restore failed: $message", Toast.LENGTH_LONG).show() }) } }
    Column {
        Text(stringResource(R.string.farm_decor), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.grow_manage_learn), color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Farm setup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("This describes your farm, not which app tools are currently visible.", style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FarmType.entries.filter { it != FarmType.UNSPECIFIED }.forEach { option ->
                FilterChip(selected = profile?.farmType == option.name, onClick = {
                    vm.saveProfile((profile ?: FarmProfile()).copy(farmType = option.name))
                }, label = { Text(option.label) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { show = true }) { Text(stringResource(R.string.add_farm_activity)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.exportFullBackup { exportBackup(ctx, it) } }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)) { Text(stringResource(R.string.export_backup)) }
            OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)) { Text(stringResource(R.string.restore_backup)) } }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(stringResource(R.string.mode_full_tools)); Text(stringResource(R.string.mode_full_tools_hint), style = MaterialTheme.typography.bodySmall) }
            Switch(checked = fullTools, onCheckedChange = onFullTools) }
        Spacer(Modifier.height(8.dp))
        CropProductionSection(vm)
        Spacer(Modifier.height(12.dp))
        if (acts.isEmpty()) EmptyState("🌱", stringResource(R.string.add_what_you_are)) else { SummaryCard(acts.size, spent(recs), earned(recs)); Spacer(Modifier.height(8.dp)) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(acts) { a ->
            val bl = batches.filter { it.activityId == a.id }; val ids = bl.map { it.id }.toSet(); val r = recs.filter { it.batchId in ids }
            FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { ActivityAvatar(a.type)
                    Column { Text(a.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold); Text("${a.type.label} · ${bl.size} ${batchWord(a.type).lowercase()}(s)") } }
                val stock = bl.sumOf { b -> stockCount(r.filter { it.batchId == b.id }) }
                if (fullTools) {
                    if (hasStock(a.type)) Text("Current stock: ${fmt(stock)} · Lost: ${fmt(lossCount(r))}")
                    produced(r).forEach { Text(it) }
                    homeUsed(r).forEach { Text("🍽️ $it") }
                    Text("Spent: ${money(spent(r))}"); Text("Income: ${money(earned(r))}")
                    Text("Recorded balance: ${money(earned(r) - spent(r))}", color = MaterialTheme.colorScheme.primary)
                } else {
                    if (hasStock(a.type)) { val unit = templatesFor(a.type).firstOrNull { it.effect == StockEffect.ADD }?.unit.orEmpty()
                        Text(stringResource(R.string.today_stock, fmt(stock), unit), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (lossCount(r) > 0) Text(stringResource(R.string.home_lost, fmt(lossCount(r)), unit)) }
                    produced(r).forEach { Text(it) }
                    homeUsed(r).forEach { Text("🍽️ $it") }
                    Text(stringResource(R.string.today_money, money(spent(r)), money(earned(r))))
                }
                Text(stringResource(R.string.based_only_on_what), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { editingActivity = a }) { Text("Edit") }
                    TextButton(onClick = { confirmDel = a }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete_activity)) }
                }
            } } } }
    }
    confirmDel?.let { a -> AlertDialog(onDismissRequest = { confirmDel = null }, title = { Text("Delete ${a.name}?") },
        text = { Text(stringResource(R.string.this_also_deletes_all)) },
        confirmButton = { TextButton(onClick = { vm.deleteActivity(a.id); confirmDel = null }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDel = null }) { Text(stringResource(R.string.cancel)) } }) }
    editingActivity?.let { activity ->
        var name by remember(activity.id) { mutableStateOf(activity.name) }
        AlertDialog(onDismissRequest = { editingActivity = null }, title = { Text("Edit activity") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Activity name") }, singleLine = true) },
            confirmButton = { TextButton(enabled = name.isNotBlank() && name.trim() != activity.name, onClick = { vm.updateActivity(activity.copy(name = name.trim())); editingActivity = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { editingActivity = null }) { Text(stringResource(R.string.cancel)) } })
    }
    if (show) { var n by remember { mutableStateOf("") }; var t by remember { mutableStateOf(ActivityType.CROPS) }
        AlertDialog(onDismissRequest = { show = false }, title = { Text(stringResource(R.string.new_activity)) },
            text = { Column { OutlinedTextField(n, { n = it }, label = { Text(stringResource(R.string.name_e_g_backyard)) })
                Spacer(Modifier.height(8.dp)); ActivityType.entries.chunked(3).forEach { Chips(it, t, { x -> x.label }) { v -> t = v } } } },
            confirmButton = { TextButton(enabled = n.isNotBlank(), onClick = { vm.addActivity(n.trim(), t); show = false }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel)) } }) }
}
