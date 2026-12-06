package com.farmdecor.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 30-second first-run setup: what are you raising, how many, and is it only for home. Everything can be changed later. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Onboarding(vm: FarmViewModel, onDone: (UiMode) -> Unit) {
    var type by remember { mutableStateOf(ActivityType.POULTRY) }
    var name by remember { mutableStateOf("") }; var count by remember { mutableStateOf("") }; var sells by remember { mutableStateOf(false) }
    val countVal = count.toDoubleOrNull()
    val countOk = count.isBlank() || (countVal != null && countVal.isFinite() && countVal >= 0)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("🌱", fontSize = 48.sp)
            Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.onboarding_sub))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActivityType.entries.filter { it != ActivityType.OTHER }.forEach { t ->
                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text("${t.emoji} ${t.label}", style = MaterialTheme.typography.titleMedium) }) } }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.onboarding_name)) })
            if (hasStock(type)) OutlinedTextField(count, { count = it }, Modifier.fillMaxWidth(), singleLine = true, isError = !countOk,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(stringResource(R.string.onboarding_count)) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !sells, onClick = { sells = false }, label = { Text(stringResource(R.string.onboarding_home)) })
                FilterChip(selected = sells, onClick = { sells = true }, label = { Text(stringResource(R.string.onboarding_sell)) }) }
            Button(onClick = {
                vm.addActivityWithStock(name.trim().ifBlank { "My ${type.label.lowercase()}" }, type, countVal ?: 0.0)
                onDone(if (sells) UiMode.BUSINESS else UiMode.HOME) }, modifier = Modifier.fillMaxWidth(), enabled = countOk) { Text(stringResource(R.string.onboarding_start)) }
            TextButton(onClick = { onDone(UiMode.HOME) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_skip)) }
        }
    }
}
