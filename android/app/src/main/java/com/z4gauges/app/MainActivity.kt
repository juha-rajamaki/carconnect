package com.z4gauges.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Page
import com.z4gauges.app.ui.AlertScreen
import com.z4gauges.app.ui.BoardsScreen
import com.z4gauges.app.ui.ConnectScreen
import com.z4gauges.app.ui.DataScreen
import com.z4gauges.app.ui.EngineScreen
import com.z4gauges.app.ui.Extras
import com.z4gauges.app.ui.FuelBanner
import com.z4gauges.app.ui.GaugeScreen
import com.z4gauges.app.ui.GridScreen
import com.z4gauges.app.ui.IntroScreen
import com.z4gauges.app.ui.LocalCar
import com.z4gauges.app.ui.LocalCompact
import com.z4gauges.app.ui.LocalExtras
import com.z4gauges.app.ui.LocalOwnText
import com.z4gauges.app.ui.LocalUnits
import com.z4gauges.app.ui.NameScreen
import com.z4gauges.app.ui.PageBackdrop
import com.z4gauges.app.ui.PickScreen
import com.z4gauges.app.ui.ReportScreen
import com.z4gauges.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    private var splashGone by mutableStateOf(Build.VERSION.SDK_INT < 31)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Taken away at once instead of faded: the intro starts from the very same picture.
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove(); splashGone = true }
        if (savedInstanceState != null) splashGone = true // a rebuilt screen has no system start screen
        setContent {
            // Saved, so the intro does not play again when Android brings the app back from the background.
            var intro by rememberSaveable { mutableStateOf(true) }
            GaugeApp()
            if (intro) IntroScreen({ splashGone }) { intro = false }
        }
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        PageBackdrop()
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
    var weatherTry by remember { mutableIntStateOf(0) }
    var refused by remember { mutableStateOf(false) }
    LaunchedEffect(vm.weatherShown, weatherTry, owner) {
        if (vm.weatherShown) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.weather.run() }
    }
    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refused = !it; weatherTry++ }
    // After a refusal Android may not ask again, so the next tap opens the app's settings.
    val extras = remember(vm, context, location) { Extras(vm.music, vm.weather, onWeather = {
        vm.weather.accept()
        if (vm.weather.allowed) weatherTry++
        else if (refused) openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        else location.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }) }
    // Without the permission the connection screen explains what is missing.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.connect(simulate = false) }
    val connectCar = {
        if (vm.adapter == Adapter.MHD || BLUETOOTH.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) vm.connect(simulate = false)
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
    val report = vm.report
    val step = vm.editor.step
    val live = if (step != null && !vm.opened) remember(vm.weather.now, vm.weather.note) { vm.empty() } else if (vm.screen == Screen.TRACK) vm.live else vm.calm
    val safe = Modifier.fillMaxSize().then(if (smallHole()) Modifier else Modifier.windowInsetsPadding(WindowInsets.displayCutout))
    CompositionLocalProvider(LocalExtras provides extras, LocalUnits provides vm.units, LocalCar provides vm.shownCar, LocalOwnText provides vm.ownText) { when {
        vm.screen == Screen.ENGINE -> EngineScreen(safe, onSettings = vm::openSettings, onConnect = { vm.choose(it); connectCar() })
        // The oil alert and the car check report come before settings and the connection screen.
        vm.screen == Screen.SETTINGS && step == null && !vm.alert && report == null -> SettingsScreen(safe, vm.settingsTab, { vm.settingsTab = it }, vm.cars, vm.shownCar, vm::choose, vm.units, vm::use, vm.adapter, vm::use, vm::use, vm.ownText, vm::write, vm::gridOf, vm::editGauges, vm::closeSettings)
        vm.screen == Screen.CONNECT && !vm.alert && report == null -> ConnectScreen(
            safe, vm.engine, vm.shownCar, vm.adapter, vm.connection, vm.opened, onSettings = vm::openSettings, onRetry = { if (vm.simulated) vm.connect(simulate = true) else connectCar() },
            onSimulate = { vm.connect(simulate = true) }, onOpen = vm::openGauges,
        )
        live == null -> Unit
        vm.alert -> AlertScreen(live.now, onDismiss = vm::dismissAlert)
        report != null -> ReportScreen(report, safe, onShare = { share(context, report) }, onClose = vm::closeReport)
        step is EditStep.Pick -> PickScreen(live, vm.editor, step.slot, safe)
        step is EditStep.Boards -> BoardsScreen(vm.editor, step, safe)
        step is EditStep.Name -> NameScreen(vm.editor, step, safe)
        step == EditStep.Grids -> GridScreen(vm.editor, safe)
        step != null || vm.screen != Screen.DATA -> GaugeScreen(
            live, when (vm.editor.page) { Page.DAILY -> Screen.DAILY; Page.SPORT -> Screen.SPORT; Page.TRACK -> Screen.TRACK },
            vm.editor, vm.sourceName, vm.connection.problem, safe, vm::resetPeaks, vm::open,
        )
        vm.simulated -> DataScreen(live, safe, "Test alert", vm::testAlert, vm::open)
        else -> DataScreen(live, safe, if (vm.checking) "Checking" else "Car check", vm::askCheck, vm::open)
    }
        val inGauges = vm.screen != Screen.ENGINE && vm.screen != Screen.SETTINGS && vm.screen != Screen.CONNECT
        if (vm.fuelAlert && inGauges && !vm.alert && report == null && live != null) FuelBanner(live.now.fuelLevel, safe.wrapContentHeight(Alignment.Top), vm::dismissFuel)
    }
}

/** True on a phone whose camera hole is so small that the pages can go around it and use the whole screen. A wide notch would hide text. */
@Composable
private fun smallHole(): Boolean {
    val view = LocalView.current
    // Read here, so that this is checked again when the phone is turned.
    val insets = WindowInsets.displayCutout.asPaddingValues()
    return LocalCompact.current && remember(insets.calculateLeftPadding(LayoutDirection.Ltr), insets.calculateRightPadding(LayoutDirection.Ltr), view) {
        view.rootWindowInsets?.displayCutout?.boundingRects.orEmpty().all { it.height() < view.rootView.height * 0.2f }
    }
}

private fun openSettings(context: Context, page: String, data: Uri? = null) {
    try { context.startActivity(Intent(page, data)) } catch (_: ActivityNotFoundException) { /* this device has no such page */ }
}

private fun share(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, "Share car check"))
}
