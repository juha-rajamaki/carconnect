package com.z4gauges.app

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.z4gauges.app.car.CarProblem
import com.z4gauges.app.car.CarReader
import com.z4gauges.app.car.CxLink
import com.z4gauges.app.car.MotionSensor
import com.z4gauges.app.data.Car
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.LaunchTimer
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.OilAlarm
import com.z4gauges.app.data.OilLimits
import com.z4gauges.app.data.Peaks
import com.z4gauges.app.data.Range
import com.z4gauges.app.data.Readings
import com.z4gauges.app.data.SimulatedDrive
import com.z4gauges.app.data.Trip
import com.z4gauges.app.data.TripMeter
import com.z4gauges.app.data.number
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlin.math.hypot

private const val PAIRING = "Accept the pairing request. If you don't see it, swipe down from the top"
private const val IGNITION = "Turn the ignition on"

enum class Screen { ENGINE, SETTINGS, CONNECT, DAILY, SPORT, DATA }

data class Live(
    val now: Readings,
    val ranges: Map<Channel, Range>,
    val peaks: Peaks,
    val timer: String,
    val timerDone: Boolean,
    val trail: List<Pair<Float, Float>>,
    val trip: Trip = Trip(),
)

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

class GaugeViewModel(private val app: Application) : AndroidViewModel(app) {
    private val drive = SimulatedDrive()
    private val motion = MotionSensor(app)
    private var alarm = OilAlarm()
    private var launch = LaunchTimer()
    private var trip = TripMeter()
    private var checkAsked = false
    private var fuelWanted = false
    private val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var screen by mutableStateOf(Screen.ENGINE)
        private set
    /** The screen that settings go back to. */
    private var beforeSettings = Screen.ENGINE
    /** True when the car should be connected. Opening settings from the connection screen keeps the connection. */
    val active get() = (if (screen == Screen.SETTINGS) beforeSettings else screen) != Screen.ENGINE
    /** The car shown while connecting. Remembered between starts. */
    var car by mutableStateOf(Car.named(settings.getString("car", null)))
        private set
    /** The saved dashboards for the Daily screen, and changes to them. */
    val editor = DashboardEditor(settings.getString("dashboards", null)) { settings.edit().putString("dashboards", it).apply() }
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
    /** Result of the last car check, while it is on screen. */
    var report by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    val sourceName get() = if (simulated) "Simulated drive" else "OBDLink CX"

    fun open(target: Screen) {
        editor.done()
        if (target == Screen.ENGINE) opened = false
        screen = target
    }

    fun openSettings() { if (screen != Screen.SETTINGS) beforeSettings = screen; open(Screen.SETTINGS) }
    fun closeSettings() = open(beforeSettings)

    fun choose(choice: Car) {
        car = choice
        settings.edit().putString("car", choice.name).apply()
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
        drive.restart(); alarm = OilAlarm(); launch = LaunchTimer(); trip = TripMeter(); fuelWanted = false
        live = null; calm = null; alert = false; report = null
        screen = Screen.DAILY
        if (!simulated) accept(nothing())
    }

    /** Stays connected and collects readings until cancelled; call while any screen after the engine choice is visible. */
    suspend fun run() {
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
            var link: CxLink? = null
            try {
                connection = connection.copy(step = 0, failed = false, problem = if (opened) connection.problem ?: "Connecting to the dongle" else null)
                link = CxLink.open(app) { connection = connection.copy(problem = PAIRING) }
                readCar(link)
            } catch (e: CarProblem) {
                problem(e.message)
            } catch (_: SecurityException) {
                problem("Allow the Nearby devices permission in Android settings")
            } catch (_: IllegalStateException) {
                // Android throws this when Bluetooth is turned off halfway. A cancelled run ends here too.
                currentCoroutineContext().ensureActive()
                problem("Turn on Bluetooth and try again")
            } finally {
                link?.close()
            }
            if (connection.failed) return
            delay(2_000)
        }
    }

    private suspend fun readCar(link: CxLink) {
        val reader = CarReader(link, SystemClock::elapsedRealtime, { motion.force }) { wantFuel() }
        reader.setUpDongle()
        connection = connection.copy(step = 1, problem = null)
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
        if (Metric.FUEL_USE in editor.shown.gauges || editor.step is EditStep.Pick) fuelWanted = true
        return fuelWanted
    }

    /** Before the gauges have been opened the user decides what to do next; after that the app keeps trying. */
    private fun problem(message: String?) {
        connection = connection.copy(problem = message, failed = !opened)
        if (checking) { checking = false; checkAsked = false; report = "The connection was lost during the check. Try again." }
        accept(nothing())
    }

    private fun nothing() = Readings(SystemClock.elapsedRealtime(), null, null, 0f, 0f, null, emptyMap())

    fun askCheck() { if (!checking) { checking = true; checkAsked = true } }
    fun closeReport() { report = null }

    private fun accept(r: Readings) {
        if (!opened) return
        r.speed?.let { launch.update(it, r.timeMs) }
        val old = live
        val peak = peaksOf(r)
        live = Live(
            now = r,
            ranges = old?.ranges.orEmpty() + r.channels.mapValues { (c, v) -> old?.ranges?.get(c)?.with(v) ?: Range(v, v) },
            peaks = old?.peaks?.with(peak) ?: peak,
            timer = launch.seconds?.let { number(it, 1) } ?: "–",
            timerDone = launch.finished,
            trail = (old?.trail.orEmpty() + (r.gLateral to r.gForward)).takeLast(30),
            trip = trip.update(r),
        )
        if (calm.let { it == null || r.channels.isEmpty() || r.timeMs - it.now.timeMs >= 100 }) calm = live
        r[Channel.OIL]?.let { if (alarm.update(it)) alert = true }
    }

    fun resetPeaks() { live = live?.let { it.copy(peaks = peaksOf(it.now)) } }
    /** Ignored until the oil has cooled, because the alarm cannot raise again before that. */
    fun testAlert() {
        val oil = live?.now?.get(Channel.OIL) ?: return
        if (oil < OilLimits.COOLED) drive.overheat()
    }
    fun dismissAlert() { alert = false; drive.coolDown() }

    private fun peaksOf(r: Readings) = Peaks(r[Channel.BOOST], r.rpm, hypot(r.gLateral, r.gForward))
}
