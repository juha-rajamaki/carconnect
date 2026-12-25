package com.z4gauges.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.z4gauges.app.car.BmwReader
import com.z4gauges.app.car.CarProblem
import com.z4gauges.app.car.CarReader
import com.z4gauges.app.car.CxLink
import com.z4gauges.app.car.EngineReader
import com.z4gauges.app.car.MhdLink
import com.z4gauges.app.car.MotionSensor
import com.z4gauges.app.data.Car
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Dashboard
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Engine
import com.z4gauges.app.data.FuelAlarm
import com.z4gauges.app.data.FuelUnit
import com.z4gauges.app.data.LaunchTimer
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.OilAlarm
import com.z4gauges.app.data.OilLimits
import com.z4gauges.app.data.Page
import com.z4gauges.app.data.Peaks
import com.z4gauges.app.data.Range
import com.z4gauges.app.data.Readings
import com.z4gauges.app.data.SimulatedDrive
import com.z4gauges.app.data.Trip
import com.z4gauges.app.data.TripMeter
import com.z4gauges.app.data.Units
import com.z4gauges.app.data.Weather
import com.z4gauges.app.ui.SettingsTab
import com.z4gauges.app.ui.Theme
import com.z4gauges.app.ui.Z4
import kotlin.math.hypot
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val PAIRING = "Accept the pairing request. If you don't see it, swipe down from the top"
private const val IGNITION = "Turn the ignition on"

enum class Screen { ENGINE, SETTINGS, CONNECT, DAILY, SPORT, TRACK, DATA }

data class Live(
    val now: Readings,
    val ranges: Map<Channel, Range>,
    val peaks: Peaks,
    /** Seconds from standstill to 100 km/h, or 60 mph when miles are in use: running, or the last result. */
    val timer: Float?,
    val timerDone: Boolean,
    val trail: List<Pair<Float, Float>>,
    val trip: Trip = Trip(),
    val weather: Weather? = null,
    /** The fuel level, in percent, at which the car is running low. */
    val lowFuel: Float = 15f,
) {
    val fuelIsLow get() = now.fuelLevel.let { it != null && it <= lowFuel }
}

/** How far the connection is: 0 looking for the dongle, 1 the engine computer, 2 the sensors, 3 connected. */
data class Connection(
    val step: Int = 0,
    val problem: String? = null,
    val failed: Boolean = false,
    val dongle: String = "OBDLink CX",
    val engine: String = "Connected",
    val sensors: Int = 0,
    val attempt: Int = 0,
)

/** The adapters the app can use. */
enum class Adapter(val title: String, val short: String, val step: String) {
    CX("OBDLink CX", "CX", "Bluetooth dongle"),
    MHD("MHD Wi-Fi", "MHD", "MHD adapter"),
}

class GaugeViewModel(private val app: Application) : AndroidViewModel(app) {
    private val drive = SimulatedDrive()
    private val motion = MotionSensor(app)
    private var alarm = OilAlarm()
    private var fuelAlarm = FuelAlarm(15f)
    /** Both are timed all the time, so that changing the units shows the right one. */
    private var launches = newLaunches()
    private val launch get() = launches.getValue(units.miles)
    private var trip = TripMeter()
    private var checkAsked = false
    private val running = Mutex()
    private var fuelWanted = false
    private val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var screen by mutableStateOf(Screen.ENGINE)
        private set
    /** The screen that settings go back to. */
    private var beforeSettings = Screen.ENGINE
    /** Kept here, because a warning replaces the settings for a while. */
    var settingsTab by mutableStateOf(SettingsTab.GAUGES)
    /** True when the car should be connected. Opening settings from the connection screen keeps the connection. */
    val active get() = (if (screen == Screen.SETTINGS) beforeSettings else screen) != Screen.ENGINE
    /** The Z4 chosen in the settings. Remembered between starts. */
    var car by mutableStateOf(Car.named(settings.getString("car", null)))
        private set
    /** The engine chosen on the first screen. Saved, because Android may restart the app while it asks for a permission. */
    var engine by mutableStateOf(Engine.named(settings.getString("engine", null)))
        private set
    /** The car shown while connecting. */
    val shownCar get() = cars.let { if (car in it) car else it.first() }
    /** The cars to choose from in the settings. */
    val cars get() = Car.with(engine)
    /** The units on screen. Remembered between starts. */
    var units by mutableStateOf(Units(
        settings.getBoolean("miles", false), settings.getBoolean("fahrenheit", false), settings.getBoolean("psi", false),
        FuelUnit.entries.find { it.name == settings.getString("fuel", null) } ?: FuelUnit.LITRES,
    ))
        private set
    /** What the user has written for the gauge pages, or null when nothing yet. Remembered between starts. */
    private var written by mutableStateOf(settings.getString("text", null)?.let { Dashboard.cleanName(it).trim() })
    /** The text on the gauge pages: the engine until the user writes another. */
    val ownText get() = written ?: engine.code
    /** The adapter in the car. Remembered between starts. */
    var adapter by mutableStateOf(Adapter.entries.find { it.name == settings.getString("adapter", null) } ?: Adapter.CX)
        private set
    init { Z4.theme = Theme.named(settings.getString("theme", null)) }
    private val editors = Page.entries.associateWith { p ->
        DashboardEditor(p, settings.getString(p.key, null)) { settings.edit().putString(p.key, it).apply() }
    }
    /** The page whose gauges were last changed from the settings. */
    private var editPage by mutableStateOf(Page.DAILY)
    /** The dashboards of the screen that is open, and changes to them. */
    val editor get() = editors.getValue(when (screen) { Screen.SPORT -> Page.SPORT; Screen.TRACK -> Page.TRACK; Screen.SETTINGS -> editPage; else -> Page.DAILY })
    val music = Music(app)
    val weather: WeatherSource = WeatherSource(app, settings) { live = live?.copy(weather = weatherNow()); calm = calm?.copy(weather = weatherNow()) }
    val weatherShown get() = (inGauges() || editor.step != null) && (Metric.WEATHER in editor.shown.gauges || editor.step is EditStep.Pick)
    var simulated by mutableStateOf(false)
        private set
    /** True from the first time the gauges are opened. Measuring goes on in the car view and over a reconnection. */
    var opened by mutableStateOf(false)
        private set
    var connection by mutableStateOf(Connection())
        private set
    var live by mutableStateOf<Live?>(null)
        private set
    /** The same as [live] but refreshed ten times a second, for screens that are mostly text. */
    var calm by mutableStateOf<Live?>(null)
        private set
    var alert by mutableStateOf(false)
        private set
    /** True from the moment the fuel gets low until the user has seen it. */
    var fuelAlert by mutableStateOf(false)
        private set
    /** Result of the last car check, while it is on screen. */
    var report by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    val sourceName get() = if (simulated) "Simulated drive" else adapter.title

    fun open(target: Screen) {
        editor.done()
        if (target == Screen.ENGINE) opened = false
        screen = target
    }

    fun openSettings() { if (screen != Screen.SETTINGS) beforeSettings = screen; open(Screen.SETTINGS) }
    fun closeSettings() = open(beforeSettings)
    /** Changes the gauges of [page] on top of the settings, which come back when it is done. */
    fun gridOf(page: Page) = editors.getValue(page).shown.grid
    fun editGauges(page: Page) { editPage = page; editor.edit() }
    /** Gauges without values, for changing them before the car is connected. */
    fun empty() = Live(nothing(), emptyMap(), Peaks(null, null, 0f), null, false, emptyList(), weather = weatherNow(), lowFuel = engine.lowFuel)

    fun use(choice: Units) {
        units = choice
        settings.edit().putBoolean("miles", choice.miles).putBoolean("fahrenheit", choice.fahrenheit)
            .putBoolean("psi", choice.psi).putString("fuel", choice.fuel.name).apply()
        live = live?.copy(timer = launch.seconds, timerDone = launch.finished)
        calm = calm?.copy(timer = launch.seconds, timerDone = launch.finished)
    }

    fun choose(choice: Engine) {
        engine = choice
        settings.edit().putString("engine", choice.name).apply()
    }

    fun choose(choice: Car) {
        // The G20 is the only one with its engine, so there is nothing to save. The chosen Z4 stays as it was.
        if (cars.size == 1) return
        car = choice
        settings.edit().putString("car", choice.name).apply()
    }

    fun write(text: String) {
        // The name of the engine is the default, which follows the choice of the engine.
        written = Dashboard.cleanName(text).trim().takeIf { it != engine.code }
        settings.edit().putString("text", written).apply()
    }

    fun use(choice: Theme) {
        Z4.theme = choice
        settings.edit().putString("theme", choice.name).apply()
    }

    fun use(choice: Adapter) {
        if (choice == adapter) return
        adapter = choice
        settings.edit().putString("adapter", choice.name).apply()
        // A connection through the other adapter ends here and starts again.
        if (active && !simulated) connection = Connection(attempt = connection.attempt + 1)
    }

    /** Starts a new connection to the car, or a simulated one. [run] does the work. */
    fun connect(simulate: Boolean) {
        if (simulate != simulated) opened = false
        simulated = simulate
        connection = Connection(attempt = connection.attempt + 1)
        screen = Screen.CONNECT
    }

    /** Shows the gauges, with fresh measurements the first time after connecting. */
    fun openGauges() {
        if (opened) { screen = Screen.DAILY; return }
        opened = true
        drive.restart(); alarm = OilAlarm(); fuelAlarm = FuelAlarm(engine.lowFuel); launches = newLaunches(); trip = TripMeter(); fuelWanted = false
        live = null; calm = null; alert = false; fuelAlert = false; report = null
        screen = Screen.DAILY
        if (!simulated) accept(nothing())
    }

    /** Stays connected and collects readings until cancelled; call while any screen after the engine choice is visible. */
    suspend fun run() = running.withLock {
        // A run that was just cancelled may still be closing its connection, so wait for it.
        if (simulated) {
            connection = connection.copy(step = 3, dongle = "Simulated", engine = "Simulated", sensors = Channel.entries.size)
            drive.readings().collect(::accept)
        } else {
            motion.start()
            try { stayConnected() } finally { motion.stop(); checkAsked = false; checking = false; accept(nothing()) }
        }
    }

    private suspend fun stayConnected() {
        while (true) {
            var close = {}
            try {
                connection = connection.copy(step = 0, failed = false, problem = if (opened) connection.problem ?: "Connecting to the adapter" else null)
                val clock = SystemClock::elapsedRealtime
                readCar(when (adapter) {
                    Adapter.CX -> {
                        val link = CxLink.open(app) { connection = connection.copy(problem = PAIRING) }
                        close = link::close
                        CarReader(link, clock, { motion.force }, ::wantFuel, engine, { wants(Metric.GEAR, Metric.GEAR_MODE) }, { wants(Metric.DRIVE_MODE) })
                    }
                    Adapter.MHD -> {
                        if (!engine.bmwRequests) throw CarProblem("The MHD adapter works only with the N54. Choose CX in Settings")
                        val link = MhdLink.open(app)
                        close = link::close
                        BmwReader(link, clock, { motion.force }) { wantFuel() }
                    }
                })
            } catch (e: CarProblem) {
                problem(e.message)
            } catch (_: SecurityException) {
                problem("Allow the Nearby devices permission in Android settings")
            } catch (_: IllegalStateException) {
                // Android throws this when Bluetooth is turned off halfway. A cancelled run ends here too.
                currentCoroutineContext().ensureActive()
                problem("Turn on Bluetooth and try again")
            } finally {
                close()
            }
            if (connection.failed) return
            delay(2_000)
        }
    }

    private suspend fun readCar(reader: EngineReader) {
        reader.setUpDongle()
        connection = connection.copy(step = 1, dongle = adapter.title, problem = null)
        var tries = 0
        while (!reader.findEngine()) {
            connection = connection.copy(problem = IGNITION)
            delay(CarReader.pause(tries++))
        }
        connection = connection.copy(step = 3, problem = null, sensors = reader.sensorCount)
        while (true) {
            accept(reader.read())
            connection = connection.copy(problem = if (reader.answering) null else IGNITION)
            if (checkAsked) {
                checkAsked = false
                // The gauges stand still during the check, so they show nothing instead.
                accept(nothing())
                report = reader.check()
                checking = false
            }
        }
    }

    /** Once asked for, fuel is read for the rest of the trip, so that the average covers all of it. */
    private fun wantFuel(): Boolean {
        if (editors.values.any { Metric.FUEL_USE in it.shown.gauges } || editor.step is EditStep.Pick) fuelWanted = true
        return fuelWanted
    }

    /** Whether one of [metrics] is on the screen, where the list of gauges shows them all. */
    private fun wants(vararg metrics: Metric) = (inGauges() || editor.step != null) && editor.shown.gauges.any { it in metrics } || editor.step is EditStep.Pick

    /** Before the gauges have been opened the user decides what to do next; after that the app keeps trying. */
    private fun problem(message: String?) {
        connection = connection.copy(problem = message, failed = !opened)
        if (checking) { checking = false; checkAsked = false; report = "The connection was lost during the check. Try again." }
        accept(nothing())
    }

    private fun newLaunches() = listOf(false, true).associateWith { LaunchTimer(Units(miles = it).launchSpeed) }
    private fun inGauges() = screen == Screen.DAILY || screen == Screen.SPORT || screen == Screen.TRACK
    private fun weatherNow(): Weather? = weather.now
    private fun nothing() = Readings(SystemClock.elapsedRealtime(), null, null, 0f, 0f, null, emptyMap())

    fun askCheck() { if (!checking) { checking = true; checkAsked = true } }
    fun closeReport() { report = null }

    private fun accept(r: Readings) {
        if (!opened) return
        r.speed?.let { speed -> launches.values.forEach { it.update(speed, r.timeMs) } }
        val old = live
        val peak = peaksOf(r)
        live = Live(
            now = r,
            ranges = old?.ranges.orEmpty() + r.channels.mapValues { (c, v) -> old?.ranges?.get(c)?.with(v) ?: Range(v, v) },
            peaks = old?.peaks?.with(peak) ?: peak,
            timer = launch.seconds,
            timerDone = launch.finished,
            trail = (old?.trail.orEmpty() + (r.gLateral to r.gForward)).takeLast(30),
            trip = trip.update(r),
            weather = weatherNow(),
            lowFuel = engine.lowFuel,
        )
        if (calm.let { it == null || r.channels.isEmpty() || r.timeMs - it.now.timeMs >= 100 }) calm = live
        if (fuelAlarm.update(r.fuelLevel, r.timeMs)) fuelAlert = true
        r[Channel.OIL]?.let { if (alarm.update(it)) alert = true }
    }

    fun resetPeaks() { live = live?.let { it.copy(peaks = peaksOf(it.now)) } }
    /** Ignored until the oil has cooled, because the alarm cannot raise again before that. */
    fun testAlert() {
        val oil = live?.now?.get(Channel.OIL) ?: return
        if (oil < OilLimits.COOLED) drive.overheat()
    }
    fun dismissFuel() { fuelAlert = false }
    fun dismissAlert() { alert = false; drive.coolDown() }

    private fun peaksOf(r: Readings) = Peaks(r[Channel.BOOST], r.rpm, hypot(r.gLateral, r.gForward))
}
