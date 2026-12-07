package com.farmdecor.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Full-screen form for adding or editing one record. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RecordDialog(type: ActivityType, batchId: Long, old: FarmRecord?, onDismiss: () -> Unit, onSave: (FarmRecord) -> Unit) {
    var k by remember { mutableStateOf(old?.kind ?: RecordKind.EXPENSE) }; var tid by remember { mutableStateOf(old?.let { record -> record.templateId?.takeIf { templateById(it)?.kind == record.kind } }) }
    var l by remember { mutableStateOf(old?.label ?: "") }; var u by remember { mutableStateOf(old?.unit ?: "") }; var note by remember { mutableStateOf(old?.note ?: "") }
    var a by remember { mutableStateOf(old?.amountPesewas?.takeIf { it != 0L }?.let { plainMoney(it) } ?: "") }
    var q by remember { mutableStateOf(old?.quantity?.takeIf { it != 0.0 }?.let { plain(it) } ?: "") }
    var d by remember { mutableStateOf(old?.let { ((System.currentTimeMillis() - it.date) / 86_400_000L).toString() } ?: "0") }
    val tpl = templateById(tid)
    val moneyOk = a.isBlank() || toPesewas(a) != null
    val qtyOk = q.isBlank() || q.toDoubleOrNull()?.let { it.isFinite() && it >= 0 } == true
    val qv = q.toDoubleOrNull()
    val needQty = tpl != null && ((tpl.effect == StockEffect.SET && qv == null) || ((tpl.effect == StockEffect.ADD || tpl.effect == StockEffect.REMOVE) && (qv ?: 0.0) <= 0.0))
    val customWarn = hasStock(type) && tid == null && l.isNotBlank() && k != RecordKind.EXPENSE && k != RecordKind.PRODUCTION
    val dec = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val full = Modifier.fillMaxWidth()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Row(full.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Text(if (old == null) stringResource(R.string.new_record) else stringResource(R.string.edit_record), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Button(enabled = l.isNotBlank() && moneyOk && qtyOk && !needQty, onClick = {
                        val days = d.toLongOrNull()?.coerceAtLeast(0) ?: 0
                        onSave(FarmRecord(id = old?.id ?: 0, batchId = batchId, kind = k, templateId = tid, label = l.trim(), amountPesewas = if (a.isBlank()) 0 else toPesewas(a) ?: 0,
                            quantity = q.toDoubleOrNull() ?: 0.0, unit = u.trim(), note = note.trim(), date = System.currentTimeMillis() - days * 86_400_000L)) }) { Text(stringResource(R.string.save)) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val tpls = templatesFor(type)
                    if (tpls.isNotEmpty()) {
                        Text(stringResource(R.string.quick_pick), style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { tpls.forEach { t ->
                            FilterChip(selected = tid == t.id, onClick = { tid = t.id; l = t.label; k = t.kind; u = t.unit }, label = { Text("${kindEmoji(t.kind)} ${t.label}") }) } } }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { RecordKind.entries.forEach { x ->
                        FilterChip(selected = k == x, onClick = { k = x; if (templateById(tid)?.kind != x) tid = null }, label = { Text("${kindEmoji(x)} ${x.label}") }) } }
                    OutlinedTextField(l, { l = it; tid = null }, full, label = { Text(stringResource(R.string.what_or_type_your)) },
                        supportingText = { if (customWarn) Text(stringResource(R.string.this_custom_entry_will_not)) })
                    OutlinedTextField(a, { a = it }, full, label = { Text(stringResource(R.string.amount_gh_optional)) }, keyboardOptions = dec, isError = !moneyOk, supportingText = { if ((k == RecordKind.EVENT || k == RecordKind.HOME_USE) && a.isNotBlank()) Text(stringResource(R.string.amount_not_counted)) })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(q, { q = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.quantity)) }, keyboardOptions = dec, isError = !qtyOk || needQty,
                            supportingText = { if (needQty) Text(stringResource(R.string.enter_how_many_so)) })
                        OutlinedTextField(u, { u = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.unit_birds_kg_bags)) }) }
                    OutlinedTextField(d, { d = it }, full, label = { Text(stringResource(R.string.days_ago_0_today)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(note, { note = it }, full, label = { Text(stringResource(R.string.note_optional)) }) } } } }
}
