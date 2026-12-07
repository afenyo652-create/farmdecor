package com.farmdecor.app
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.*

enum class Req { NONE, OPTIONAL, REQUIRED }
/** A one-tap daily entry. Label, kind and unit come from the template, so they can never drift from the full form. */
data class QuickAction(val templateId: String, val emoji: String, val qty: Req, val amount: Req)

private val NO = Req.NONE; private val OPT = Req.OPTIONAL; private val REQ = Req.REQUIRED
private fun qa(id: String, e: String, q: Req, a: Req) = QuickAction(id, e, q, a)
val QUICK_ACTIONS: Map<ActivityType, List<QuickAction>> = mapOf(
    ActivityType.POULTRY to listOf(qa("poultry_eggs", "🥚", REQ, NO), qa("poultry_died", "⚠️", REQ, NO), qa("poultry_eggs_sold", "💰", REQ, OPT),
        qa("poultry_sold", "🐔", REQ, OPT), qa("poultry_feed", "🌾", OPT, REQ), qa("poultry_eggs_home", "🍳", REQ, NO)),
    ActivityType.CROPS to listOf(qa("crop_harvest", "🧺", REQ, NO), qa("crop_sold", "💰", REQ, OPT), qa("crop_home", "🍽️", REQ, NO),
        qa("crop_seed", "🌱", OPT, REQ), qa("crop_fert", "🛒", OPT, REQ), qa("crop_labour", "👷", NO, REQ)),
    ActivityType.GARDEN to listOf(qa("garden_harvest", "🧺", REQ, NO), qa("garden_sold", "💰", REQ, OPT), qa("garden_home", "🍽️", REQ, NO),
        qa("garden_seed", "🌱", OPT, REQ), qa("garden_compost", "🛒", OPT, REQ)),
    ActivityType.LIVESTOCK to listOf(qa("live_died", "⚠️", REQ, NO), qa("live_sold", "💰", REQ, OPT), qa("live_home", "🍽️", REQ, NO),
        qa("live_feed", "🌾", OPT, REQ), qa("live_vet", "💊", NO, REQ), qa("live_count", "🔢", REQ, NO)),
    ActivityType.FISH to listOf(qa("fish_died", "⚠️", REQ, NO), qa("fish_sold", "💰", REQ, OPT), qa("fish_home", "🍽️", REQ, NO),
        qa("fish_feed", "🌾", OPT, REQ), qa("fish_count", "🔢", REQ, NO)))

private const val DAY_MS = 86_400_000L
private fun dayStart(): Long = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Today(vm: FarmViewModel, openReminders: Boolean = false, onRemindersOpened: () -> Unit = {}) {
    val acts by vm.activities.collectAsStateWithLifecycle(); val batches by vm.batches.collectAsStateWithLifecycle()
    val recs by vm.records.collectAsStateWithLifecycle(); val tasks by vm.tasks.collectAsStateWithLifecycle(); val stock by vm.inventory.collectAsStateWithLifecycle()
    var selAct by rememberSaveable { mutableLongStateOf(-1L) }; var sub by rememberSaveable { mutableIntStateOf(0) }
    var action by remember { mutableStateOf<QuickAction?>(null) }; var form by remember { mutableStateOf(false) }; var useStock by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<FarmRecord?>(null) }; var toDelete by remember { mutableStateOf<FarmRecord?>(null) }
    val ctx = LocalContext.current
    var hint by remember { mutableStateOf(!AppSettings.todayHintSeen(ctx)) }
    LaunchedEffect(openReminders) { if (openReminders) { sub = 2; onRemindersOpened() } }
    BackHandler(enabled = sub != 0) { sub = 0 }
    if (sub != 0) {
        Column { TextButton(onClick = { sub = 0 }) { Text("← " + stringResource(R.string.today_back)) }
            when (sub) { 1 -> Records(vm); 3 -> Box(Modifier.verticalScroll(rememberScrollState())) { LivestockRegistry(vm) }; else -> FarmManagement(vm, simple = true) } }
        return
    }
    val act = acts.find { it.id == selAct } ?: acts.firstOrNull()
    val bl = batches.filter { act != null && it.activityId == act.id }
    val batch = bl.lastOrNull { !it.closed } ?: bl.lastOrNull()
    val list = if (batch == null) emptyList() else recs.filter { it.batchId == batch.id }
    val start = dayStart(); val due = tasks.filter { !it.completed && it.dueDate < start + DAY_MS }.sortedBy { it.dueDate }
    val dfShort = SimpleDateFormat("d MMM", Locale.getDefault())
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.today_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date())) }
        if (hint && act != null && batch != null) item { FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.today_hint_title), fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.today_hint_body))
                TextButton(onClick = { AppSettings.dismissTodayHint(ctx); hint = false }) { Text(stringResource(R.string.today_hint_ok)) } } } }
        if (due.isNotEmpty()) {
            item { Text(stringResource(R.string.today_reminders), style = MaterialTheme.typography.titleMedium) }
            items(due) { t -> FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = false, onCheckedChange = { vm.completeTask(t, true) })
                    Column { Text(t.title, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(if (t.dueDate < start) R.string.today_overdue else R.string.today_due_today), style = MaterialTheme.typography.bodySmall) } } } } }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = { sub = 1 }) { Text(stringResource(R.string.today_all_records)) }
            OutlinedButton(onClick = { sub = 2 }) { Text(stringResource(R.string.today_all_reminders)) }
            if (acts.any { it.type == ActivityType.LIVESTOCK }) OutlinedButton(onClick = { sub = 3 }) { Text(stringResource(R.string.today_my_animals)) } } }
        if (act == null || batch == null) { item { EmptyState("🌱", stringResource(R.string.today_no_activity)) } }
        else {
            if (acts.size > 1) item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                acts.forEach { a -> FilterChip(selected = a.id == act.id, onClick = { selAct = a.id }, label = { Text("${a.type.emoji} ${a.name}") }) } } }
            item { FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val s = stockResult(list)
                    if (hasStock(act.type)) { val unit = templatesFor(act.type).firstOrNull { it.effect == StockEffect.ADD }?.unit.orEmpty()
                        Text(stringResource(R.string.today_stock, fmt(s.count), unit), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    if (s.count < 0) Text(stringResource(R.string.today_check_count), color = MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.today_money, money(spent(list)), money(earned(list))))
                    if (batch.closed) Text(stringResource(R.string.today_closed), style = MaterialTheme.typography.bodySmall) } } }
            item { Text(stringResource(R.string.today_add), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QUICK_ACTIONS[act.type].orEmpty().forEach { q -> val t = templateById(q.templateId); if (t != null) Tile(q.emoji, t.label) { action = q } }
                    if (stock.any { (it.activityId == null || it.activityId == act.id) && it.quantity > 0 }) Tile("📦", stringResource(R.string.today_use_stock)) { useStock = true }
                    Tile("➕", stringResource(R.string.today_more)) { editing = null; form = true } } }
            item { Text(stringResource(R.string.today_recent), style = MaterialTheme.typography.titleMedium) }
            items(list.sortedWith(RECORD_ORDER.reversed()).take(5)) { r -> ListItem(modifier = Modifier.clickable { editing = r; form = true },
                leadingContent = { Text(kindEmoji(r.kind), fontSize = 24.sp) }, headlineContent = { Text(r.label) },
                supportingContent = { Text(dfShort.format(Date(r.date)) + (if (r.quantity != 0.0) " · ${fmt(r.quantity)} ${r.unit}" else "") + (if (r.amountPesewas != 0L) " · ${money(r.amountPesewas)}" else "")) },
                trailingContent = { TextButton(onClick = { toDelete = r }) { Text(stringResource(R.string.today_delete)) } }) }
        }
    }
    action?.let { a -> if (batch != null) QuickEntryDialog(a, batch.id, { action = null }) { vm.saveRecord(it); Toast.makeText(ctx, ctx.getString(R.string.today_saved), Toast.LENGTH_SHORT).show(); action = null } }
    if (form && act != null && batch != null) RecordDialog(act.type, editing?.batchId ?: batch.id, editing, { form = false }) { vm.saveRecord(it); form = false }
    if (useStock && act != null) {
        val choices = stock.filter { (it.activityId == null || it.activityId == act.id) && it.quantity > 0 }
        UseStockDialog(choices, { useStock = false }) { item, qty, note ->
            vm.adjustInventory(item, -qty, note.ifBlank { "Used on ${act.name}" }, act.id)
            Toast.makeText(ctx, ctx.getString(R.string.today_saved), Toast.LENGTH_SHORT).show(); useStock = false }
    }
    toDelete?.let { r -> AlertDialog(onDismissRequest = { toDelete = null }, title = { Text(stringResource(R.string.today_delete_q)) }, text = { Text(r.label) },
        confirmButton = { TextButton(onClick = { vm.deleteRecord(r); toDelete = null }) { Text(stringResource(R.string.today_delete)) } },
        dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.today_cancel)) } }) }
}

@Composable private fun Tile(emoji: String, label: String, onClick: () -> Unit) {
    FarmCard(onClick, Modifier.width(104.dp).height(96.dp)) { Column(Modifier.fillMaxSize().padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(emoji, fontSize = 28.sp); Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 3) } }
}

/** One or two number fields, numeric keypad, keyboard opens immediately: the whole daily habit in a few taps. */
@Composable fun QuickEntryDialog(a: QuickAction, batchId: Long, onDismiss: () -> Unit, onSave: (FarmRecord) -> Unit) {
    val t = templateById(a.templateId) ?: return
    var q by remember { mutableStateOf("") }; var m by remember { mutableStateOf("") }
    val qv = q.toDoubleOrNull(); val mv = if (m.isBlank()) 0L else toPesewas(m)
    val qOk = when (a.qty) { Req.NONE -> true; Req.OPTIONAL -> q.isBlank() || (qv != null && qv.isFinite() && qv >= 0)
        Req.REQUIRED -> qv != null && qv.isFinite() && (qv > 0 || (t.effect == StockEffect.SET && qv >= 0)) }
    val aOk = when (a.amount) { Req.NONE -> true; Req.OPTIONAL -> m.isBlank() || mv != null; Req.REQUIRED -> m.isNotBlank() && mv != null && mv > 0 }
    val fr = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
    val dec = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("${a.emoji} ${t.label}") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (a.qty != Req.NONE) OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().focusRequester(fr), singleLine = true, keyboardOptions = dec, isError = !qOk,
                label = { Text(stringResource(if (a.qty == Req.REQUIRED) R.string.today_qty else R.string.today_qty_opt) + if (t.unit.isNotBlank()) " (${t.unit})" else "") })
            if (a.amount != Req.NONE) OutlinedTextField(m, { m = it }, Modifier.fillMaxWidth().let { if (a.qty == Req.NONE) it.focusRequester(fr) else it }, singleLine = true, keyboardOptions = dec, isError = !aOk,
                label = { Text(stringResource(if (a.amount == Req.REQUIRED) R.string.today_amount else R.string.today_amount_opt)) }) } },
        confirmButton = { TextButton(enabled = qOk && aOk, onClick = {
            onSave(FarmRecord(batchId = batchId, kind = t.kind, templateId = t.id, label = t.label, amountPesewas = mv ?: 0L, quantity = qv ?: 0.0,
                unit = t.unit, note = "", date = System.currentTimeMillis())) }) { Text(stringResource(R.string.today_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.today_cancel)) } })
}

/** Explicit choice of item and quantity: stock is never deducted automatically. Writes one tagged stock movement, nothing else. */
@Composable fun UseStockDialog(items: List<InventoryItem>, onDismiss: () -> Unit, onSave: (InventoryItem, Double, String) -> Unit) {
    var selected by remember { mutableStateOf(items.firstOrNull()?.id) }
    var q by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    val item = items.find { it.id == selected }; val qv = q.toDoubleOrNull()
    val tooMuch = item != null && qv != null && qv > item.quantity
    AlertDialog(onDismissRequest = onDismiss, title = { Text("📦 " + stringResource(R.string.today_use_stock)) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionPicker(item?.let { "${it.name} (${fmt(it.quantity)} ${it.unit})" } ?: "", items.map { Pair<Long?, String>(it.id, "${it.name} (${fmt(it.quantity)} ${it.unit})") }) { selected = it }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, isError = tooMuch, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                label = { Text(stringResource(R.string.today_qty) + (item?.unit?.let { " ($it)" } ?: "")) }, supportingText = { if (tooMuch) Text(stringResource(R.string.today_not_enough)) })
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.today_use_note)) }) } },
        confirmButton = { TextButton(enabled = item != null && canUseStock(item.quantity, qv), onClick = { onSave(item!!, qv!!, note.trim()) }) { Text(stringResource(R.string.today_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.today_cancel)) } })
}
