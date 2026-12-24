package com.z4gauges.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.ui.AlertScreen
import com.z4gauges.app.ui.BoardsScreen
import com.z4gauges.app.ui.ConnectScreen
import com.z4gauges.app.ui.DailyScreen
import com.z4gauges.app.ui.DataScreen
import com.z4gauges.app.ui.EngineScreen
import com.z4gauges.app.ui.LocalCompact
import com.z4gauges.app.ui.NameScreen
import com.z4gauges.app.ui.PickScreen
import com.z4gauges.app.ui.ReportScreen
import com.z4gauges.app.ui.SettingsScreen
import com.z4gauges.app.ui.SportScreen
import com.z4gauges.app.ui.carbon

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { GaugeApp() }
    }

    /** Hides the system bars again after the notification shade or another app was shown. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/**
 * Screens are drawn for 1280x800 (tablet) or 915x412 (phone) and scaled to fit the display,
 * so one design unit is one dp here whatever the device's own density is.
 */
@Composable
fun GaugeApp(vm: GaugeViewModel = viewModel()) {
    BoxWithConstraints(Modifier.fillMaxSize().carbon()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // By shape and not by dp, so the screen zoom setting cannot switch a small tablet to the phone layout.
        val compact = minOf(w, h) / maxOf(w, h) < 0.58f
        val scale = if (compact) minOf(w / 915f, h / 412f) else minOf(w / 1280f, h / 800f)
        CompositionLocalProvider(LocalDensity provides Density(scale, 1f), LocalCompact provides compact) {
            Screens(vm)
        }
    }
}

private val BLUETOOTH = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

@Composable
private fun Screens(vm: GaugeViewModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val active = vm.active
    LaunchedEffect(active, vm.connection.attempt, owner) {
        if (active) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.run() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.editor.keepSafe() }
    // Without the permission the connection screen explains what is missing.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.connect(simulate = false) }
    val connectCar = {
        if (BLUETOOTH.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) vm.connect(simulate = false)
        else permission.launch(BLUETOOTH)
    }
    BackHandler(vm.alert || vm.report != null || vm.screen != Screen.ENGINE) {
        when {
            vm.alert -> vm.dismissAlert()
            vm.report != null -> vm.closeReport()
            vm.editor.step != null -> vm.editor.back()
            vm.screen == Screen.SETTINGS -> vm.closeSettings()
            vm.screen == Screen.CONNECT -> vm.open(Screen.ENGINE)
            vm.screen == Screen.DAILY -> vm.open(Screen.CONNECT)
            else -> vm.open(Screen.DAILY)
        }
    }
    val live = if (vm.screen == Screen.SPORT) vm.live else vm.calm
    val report = vm.report
    val step = vm.editor.step
    val safe = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)
    when {
        vm.screen == Screen.ENGINE -> EngineScreen(safe, onSettings = vm::openSettings, onConnect = connectCar)
        // The oil alert and the car check report come before settings and the connection screen.
        vm.screen == Screen.SETTINGS && !vm.alert && report == null -> SettingsScreen(safe, vm.car, vm::choose, vm::closeSettings)
        vm.screen == Screen.CONNECT && !vm.alert && report == null -> ConnectScreen(
            safe, vm.car, vm.connection, vm.opened, onSettings = vm::openSettings, onRetry = { if (vm.simulated) vm.connect(simulate = true) else connectCar() },
            onSimulate = { vm.connect(simulate = true) }, onOpen = vm::openGauges,
        )
        live == null -> Unit
        vm.alert -> AlertScreen(live.now, onDismiss = vm::dismissAlert)
        report != null -> ReportScreen(report, safe, onShare = { share(context, report) }, onClose = vm::closeReport)
        step is EditStep.Pick -> PickScreen(live, vm.editor, step.slot, safe)
        step is EditStep.Boards -> BoardsScreen(vm.editor, step, safe)
        step is EditStep.Name -> NameScreen(vm.editor, step, safe)
        vm.screen == Screen.DAILY -> DailyScreen(live, vm.editor, vm.sourceName, vm.connection.problem, safe, vm::open)
        vm.screen == Screen.SPORT -> SportScreen(live, safe, vm::resetPeaks, vm::open)
        vm.simulated -> DataScreen(live, safe, "Test alert", vm::testAlert, vm::open)
        else -> DataScreen(live, safe, if (vm.checking) "Checking" else "Car check", vm::askCheck, vm::open)
    }
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share car check"))
}
