package com.farmdecor.app
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val ActivityType.emoji: String get() = when (this) {
    ActivityType.CROPS -> "🌾"; ActivityType.POULTRY -> "🐔"; ActivityType.LIVESTOCK -> "🐄"
    ActivityType.FISH -> "🐟"; ActivityType.GARDEN -> "🌱"; ActivityType.OTHER -> "🌿" }
fun kindEmoji(k: RecordKind) = when (k) {
    RecordKind.EXPENSE -> "💸"; RecordKind.INCOME -> "💰"; RecordKind.PRODUCTION -> "🧺"; RecordKind.STOCK -> "📦"; RecordKind.EVENT -> "📝"; RecordKind.HOME_USE -> "🍽️" }
fun weatherEmoji(d: Day) = if (d.chance >= 60 || d.rain >= 10) "🌧️" else if (d.max >= 33) "☀️" else "⛅"

@Composable fun ActivityAvatar(type: ActivityType) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(type.emoji, fontSize = 22.sp) } }

@Composable private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(label, style = MaterialTheme.typography.labelMedium) } }

@Composable fun SummaryCard(count: Int, spentP: Long, earnedP: Long) {
    FarmCard(Modifier.fillMaxWidth(), colors = FarmCardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Stat("$count", stringResource(R.string.activities)); Stat(money(spentP), stringResource(R.string.spent)); Stat(money(earnedP), stringResource(R.string.income)) } } }

@Composable fun EmptyState(emoji: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 56.sp); Spacer(Modifier.height(8.dp)); Text(text, style = MaterialTheme.typography.bodyLarge) } }

/** A button that opens a menu of choices. Ids are nullable so "none" can be one of the options. */
@Composable fun OptionPicker(current: String, options: List<Pair<Long?, String>>, onPick: (Long?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text(current) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { options.forEach { (id, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { onPick(id); open = false }) } }
    }
}
