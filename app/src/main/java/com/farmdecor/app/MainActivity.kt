package com.farmdecor.app

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val openTask = mutableStateOf<Long?>(null)
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        lifecycleScope.launch { refreshTaskReminders(this@MainActivity) }
        openTask.value = intent.taskIdOrNull()
        setContent { FarmTheme { FarmApp(openTaskId = openTask.value, onOpenHandled = { openTask.value = null; intent.removeExtra(EXTRA_OPEN_TASK_ID) }) } }
    }
    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); openTask.value = intent.taskIdOrNull() }
}
private fun android.content.Intent.taskIdOrNull(): Long? = getLongExtra(EXTRA_OPEN_TASK_ID, -1L).takeIf { it > 0 }

@Composable fun FarmApp(vm: FarmViewModel = viewModel(), openTaskId: Long? = null, onOpenHandled: () -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val has by vm.hasActivities.collectAsStateWithLifecycle()
    var onboarded by remember { mutableStateOf(AppSettings.onboarded(context)) }
    var mode by remember { mutableStateOf(AppSettings.mode(context)) }
    // Someone who already has farm data (from an earlier version) skips setup and keeps every tool.
    LaunchedEffect(has) { if (has == true && !onboarded) { AppSettings.finishOnboarding(context, UiMode.BUSINESS); mode = UiMode.BUSINESS; onboarded = true } }
    if (has == null) return
    if (!onboarded) { Onboarding(vm) { m -> AppSettings.finishOnboarding(context, m); mode = m; onboarded = true }; return }
    val items = if (mode == UiMode.BUSINESS) listOf(Dest.TODAY, Dest.MY_FARM, Dest.MANAGE, Dest.WEATHER, Dest.GUIDE)
                else listOf(Dest.TODAY, Dest.MY_FARM, Dest.WEATHER, Dest.GUIDE)
    var tab by remember { mutableStateOf(Dest.TODAY) }
    val dest = if (tab in items) tab else Dest.TODAY
    var openReminders by remember { mutableStateOf(false) }
    LaunchedEffect(openTaskId, onboarded) { if (openTaskId != null && onboarded) { tab = Dest.TODAY; openReminders = true; onOpenHandled() } }
    val focusManager = LocalFocusManager.current
    Scaffold(bottomBar = { FarmBottomBar(items, dest) { tab = it } }) { pad ->
        Box(Modifier.padding(pad).padding(16.dp).pointerInput(focusManager) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Final)
                if (!down.isConsumed) focusManager.clearFocus()
            }
        }) {
            when (dest) {
                Dest.MY_FARM -> Box(Modifier.fillMaxSize()) {
                    MyFarm(vm, mode == UiMode.BUSINESS) { full -> val nm = if (full) UiMode.BUSINESS else UiMode.HOME; AppSettings.setMode(context, nm); mode = nm }
                    Box(Modifier.align(androidx.compose.ui.Alignment.BottomEnd).padding(end = 12.dp, bottom = 76.dp)) { LandMeasurementSection(vm) }
                }
                Dest.TODAY -> Today(vm, openReminders) { openReminders = false }
                Dest.MANAGE -> FarmManagement(vm)
                Dest.WEATHER -> Weather(vm)
                Dest.GUIDE -> GrowAssistantScreen(vm)
            }
        }
    }
}

@Composable fun <T> Chips(options: List<T>, sel: T, label: (T) -> String, on: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { FilterChip(selected = it == sel, onClick = { on(it) }, label = { Text(label(it), maxLines = 1) }) } }
}
