package com.farmdecor.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable fun Weather(vm: FarmViewModel) {
    val acts by vm.activities.collectAsStateWithLifecycle()
    val ctx = LocalContext.current; val prefs = remember { ctx.getSharedPreferences("weather", 0) }
    var loc by rememberSaveable { mutableStateOf(prefs.getString("loc", "Ho") ?: "Ho") }
    var fc by remember { mutableStateOf(prefs.getString("json", null)?.let { runCatching { parseForecast(it) }.getOrNull() }) }
    var ts by remember { mutableLongStateOf(prefs.getLong("ts", 0)) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun refresh() {
        val p = LOCATIONS[loc] ?: return; busy = true; err = null
        scope.launch {
            try { val raw = fetchRaw(p.first, p.second); fc = parseForecast(raw); ts = System.currentTimeMillis()
                prefs.edit().putString("json", raw).putString("loc", loc).putLong("ts", ts).apply()
            } catch (e: Exception) { err = "Could not update (no internet?). " + if (fc != null) "Showing your last saved forecast." else "Connect and try again." }
            busy = false }
    }
    LaunchedEffect(Unit) { if (fc == null || System.currentTimeMillis() - ts > 3 * 3600_000L) refresh() }
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.US); val out = SimpleDateFormat("EEE d MMM", Locale.getDefault())
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(stringResource(R.string.weather_assistant), style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box { OutlinedButton(onClick = { menu = true }) { Text("Location: $loc") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { LOCATIONS.keys.forEach { n ->
                        DropdownMenuItem(text = { Text(n) }, onClick = { menu = false; if (n != loc) { loc = n; fc = null; prefs.edit().remove("json").apply(); refresh() } }) } } }
                Button(enabled = !busy, onClick = { refresh() }) { Text(if (busy) "Updating..." else "Refresh") } }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (ts > 0 && fc != null) Text("Last updated ${SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(ts))}", style = MaterialTheme.typography.bodySmall) }
        fc?.let { f ->
            item { FarmCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                Text("Now in $loc: ${fmt(f.temp)}°C · humidity ${f.humidity}%", style = MaterialTheme.typography.titleMedium) } } }
            items(f.days) { d -> val label = runCatching { out.format(day.parse(d.date)!!) }.getOrDefault(d.date)
                ListItem(leadingContent = { Text(weatherEmoji(d), fontSize = 28.sp) }, headlineContent = { Text(label) },
                    supportingContent = { Text("${fmt(d.min)}–${fmt(d.max)}°C · rain ${fmt(d.rain)} mm · chance ${d.chance}%") }) }
            item { Text(stringResource(R.string.farm_advice), style = MaterialTheme.typography.titleMedium)
                if (acts.isEmpty()) Text(stringResource(R.string.add_a_farm_activity)) }
            items(advice(acts.map { it.type.label }, f)) { (t, s) -> FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = if (s.startsWith("No special")) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.tertiaryContainer, contentColor = if (s.startsWith("No special")) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onTertiaryContainer)) { Text("${ActivityType.entries.find { it.label == t }?.emoji.orEmpty()} $t: $s", Modifier.padding(12.dp)) } }
        }
        item { Text(stringResource(R.string.forecasts_are_not_guarantees), style = MaterialTheme.typography.bodySmall) }
    }
}
