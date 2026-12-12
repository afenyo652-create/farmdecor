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

/** First-run setup records the farm's purpose separately from the app's simple/full-tools display mode. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun Onboarding(vm: FarmViewModel, onDone: (UiMode) -> Unit) {
    var type by remember { mutableStateOf(ActivityType.POULTRY) }
    var name by remember { mutableStateOf("") }; var count by remember { mutableStateOf("") }; var farmType by remember { mutableStateOf(FarmType.HOME_BASED) }
    var setupError by remember { mutableStateOf<String?>(null) }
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
            Text("How do you currently use your farm?", fontWeight = FontWeight.SemiBold)
            Text("You can change this later. Selling occasional surplus does not make a home farm commercial.", style = MaterialTheme.typography.bodySmall)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FarmType.entries.filter { it != FarmType.UNSPECIFIED }.forEach { option ->
                    FilterChip(selected = farmType == option, onClick = { farmType = option }, label = { Text(option.label) })
                }
            }
            setupError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = {
                setupError = null
                vm.completeOnboarding(name.trim(), type, countVal ?: 0.0, farmType,
                    onDone = { onDone(if (farmType == FarmType.HOME_BASED) UiMode.HOME else UiMode.BUSINESS) },
                    onError = { setupError = it })
            }, modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank() && countOk) { Text(stringResource(R.string.onboarding_start)) }
            TextButton(onClick = {
                setupError = null
                vm.saveFarmType(FarmType.HOME_BASED, onDone = { onDone(UiMode.HOME) }, onError = { setupError = it })
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboarding_skip)) }
        }
    }
}
