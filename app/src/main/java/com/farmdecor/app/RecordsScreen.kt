package com.farmdecor.app
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.*

@Composable fun Records(vm: FarmViewModel) {
    val acts by vm.activities.collectAsStateWithLifecycle(); val batches by vm.batches.collectAsStateWithLifecycle(); val recs by vm.records.collectAsStateWithLifecycle()
    var selAct by rememberSaveable { mutableLongStateOf(-1L) }; var selBatch by rememberSaveable { mutableLongStateOf(-1L) }
    var show by remember { mutableStateOf(false) }; var newBatch by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FarmRecord?>(null) }; var toDelete by remember { mutableStateOf<FarmRecord?>(null) }
    val act = acts.find { it.id == selAct } ?: acts.firstOrNull()
    if (act == null) { Text(stringResource(R.string.create_a_farm_activity)); return }
    val bl = batches.filter { it.activityId == act.id }
    val batch = bl.find { it.id == selBatch } ?: bl.lastOrNull()
    if (batch == null) { Text("No ${batchWord(act.type).lowercase()} yet."); return }
    val list = recs.filter { it.batchId == batch.id }
    Column {
        Text(stringResource(R.string.records), style = MaterialTheme.typography.headlineSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            acts.forEach { FilterChip(selected = it.id == act.id, onClick = { selAct = it.id; selBatch = -1L }, label = { Text(it.name) }) } }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            bl.forEach { FilterChip(selected = it.id == batch.id, onClick = { selBatch = it.id }, label = { Text(if (it.closed) "✓ ${it.name}" else it.name) }) }
            AssistChip(onClick = { newBatch = true }, label = { Text("+ New ${batchWord(act.type).lowercase()}") }) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { editing = null; show = true }) { Text(stringResource(R.string.add_record)) }
        OutlinedButton(onClick = { vm.setBatchClosed(batch, !batch.closed) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)) { Text(if (batch.closed) stringResource(R.string.reopen) else stringResource(R.string.close_batch)) } }
        FarmCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val s = stockResult(list); val warn = MaterialTheme.colorScheme.error
            Text((if (batch.closed) "✅ " else "🟢 ") + (if (batch.closed) stringResource(R.string.closed) else stringResource(R.string.in_progress)), fontWeight = FontWeight.SemiBold)
            if (hasStock(act.type)) Text(stringResource(R.string.current_stock_1_s_lost, fmt(s.count), fmt(lossCount(list))))
            if (s.count < 0) Text(stringResource(R.string.stock_is_below_zero), color = warn)
            if (s.unrecorded > 0) Text(stringResource(R.string.recounts_found_1_s_missing, fmt(s.unrecorded)), color = warn)
            if (s.unrecorded < 0) Text(stringResource(R.string.recounts_found_1_s_more, fmt(-s.unrecorded)), color = warn)
            if (batch.closed && s.count > 0) Text(stringResource(R.string.this_batch_is_closed_but, fmt(s.count)), color = warn)
            produced(list).forEach { Text(it) }
            homeUsed(list).forEach { Text("🍽️ $it") }
            Text(stringResource(R.string.spent_1_s_income_2, money(spent(list)), money(earned(list))))
            if (ownLabour(list) > 0) Text(stringResource(R.string.includes_1_s_of_your, money(ownLabour(list))), style = MaterialTheme.typography.bodySmall)
            Text(if (batch.closed) stringResource(R.string.recorded_balance_1_s_closed, money(earned(list) - spent(list))) else stringResource(R.string.balance_so_far_1_s, money(earned(list) - spent(list))), style = MaterialTheme.typography.bodySmall) } }
        Text(stringResource(R.string.tap_a_record_to), style = MaterialTheme.typography.bodySmall)
        val df = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
        LazyColumn { items(list) { r -> ListItem(modifier = Modifier.clickable { editing = r; show = true },
            leadingContent = { Text(kindEmoji(r.kind), fontSize = 24.sp) },
            headlineContent = { Text("${r.kind.label}: ${r.label}") },
            supportingContent = { Text(df.format(Date(r.date)) + (if (r.amountPesewas != 0L) " · ${money(r.amountPesewas)}" else "") +
                (if (r.quantity != 0.0) " · ${fmt(r.quantity)} ${r.unit}" else "") + (if (r.note.isNotBlank()) "\n${r.note}" else "")) },
            trailingContent = { TextButton(onClick = { toDelete = r }) { Text(stringResource(R.string.delete)) } }) } }
    }
    toDelete?.let { r -> AlertDialog(onDismissRequest = { toDelete = null }, title = { Text(stringResource(R.string.delete_this_record)) }, text = { Text("${r.kind.label}: ${r.label}") },
        confirmButton = { TextButton(onClick = { vm.deleteRecord(r); toDelete = null }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } }) }
    if (newBatch) { var n by remember { mutableStateOf("${batchWord(act.type)} ${bl.size + 1}") }
        AlertDialog(onDismissRequest = { newBatch = false }, title = { Text("New ${batchWord(act.type).lowercase()}") },
            text = { OutlinedTextField(n, { n = it }, label = { Text(stringResource(R.string.name)) }) },
            confirmButton = { TextButton(enabled = n.isNotBlank(), onClick = { vm.addBatch(act.id, n.trim()); selBatch = -1L; newBatch = false }) { Text(stringResource(R.string.create)) } },
            dismissButton = { TextButton(onClick = { newBatch = false }) { Text(stringResource(R.string.cancel)) } }) }
    if (show) RecordDialog(act.type, batch.id, editing, { show = false }) { vm.saveRecord(it); show = false }
}

