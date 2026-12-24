package com.z4gauges.app

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.location.LocationManagerCompat
import com.z4gauges.app.data.Weather
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume

/** Weather for the rough position of the device, from Open-Meteo. [changed] is called when there is news. */
class WeatherSource(private val app: Context, private val settings: SharedPreferences, private val changed: () -> Unit) {
    private var last: Weather? = null
    private var lastAt = 0L
    /** Why there is no weather, in words for the screen. */
    var note by mutableStateOf<String?>(null)
        private set
    /** Asked separately, because on Android 10 and 11 Bluetooth needs the location permission too. */
    val allowed get() = settings.getBoolean("weather", false) && app.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    /** The latest weather, or null when it is too old to show. */
    val now get() = last?.takeIf { SystemClock.elapsedRealtime() - lastAt < TOO_OLD_MS }

    /** The user has asked for weather by tapping the gauge. */
    fun accept() = settings.edit().putBoolean("weather", true).apply()

    /** Keeps the weather up to date until cancelled. Run it only while weather is on screen. */
    suspend fun run() {
        changed() // what was on screen may have become too old meanwhile
        while (true) {
            val age = SystemClock.elapsedRealtime() - lastAt
            if (last != null && age < REFRESH_MS) { delay(REFRESH_MS - age); continue }
            if (!allowed) { note = ALLOW; return }
            if (last == null && (note == null || note == ALLOW)) note = "Finding weather"
            val place = position()
            val found = place?.let { withContext(Dispatchers.IO) { fetch(it) } }
            if (found != null) { last = found; lastAt = SystemClock.elapsedRealtime() }
            note = if (found != null) null else if (place == null) "No location found" else NO_NET
            changed()
            if (found == null) delay(RETRY_MS)
        }
    }

    private suspend fun position(): Location? = try {
        val manager = app.getSystemService(LocationManager::class.java)
        val known = manager.getProviders(true).mapNotNull { try { manager.getLastKnownLocation(it) } catch (_: SecurityException) { null } }.maxByOrNull { it.elapsedRealtimeNanos }
        fun age(l: Location) = SystemClock.elapsedRealtime() - l.elapsedRealtimeNanos / 1_000_000
        if (known != null && age(known) < REFRESH_MS) known
        else {
            val wanted = if (Build.VERSION.SDK_INT >= 31) listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER) else listOf(LocationManager.NETWORK_PROVIDER)
            val provider = wanted.firstOrNull { manager.isProviderEnabled(it) }
            val fresh = provider?.let { withTimeoutOrNull(20_000) { ask(manager, it) } }
            fresh ?: known?.takeIf { age(it) < 2 * TOO_OLD_MS }
        }
    } catch (e: CancellationException) { throw e } catch (_: Exception) { null } // weather must never stop the gauges

    private suspend fun ask(manager: LocationManager, provider: String): Location? = suspendCancellableCoroutine { wait ->
        val cancel = CancellationSignal()
        wait.invokeOnCancellation { cancel.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, cancel, app.mainExecutor) { if (wait.isActive) wait.resume(it) }
        } catch (_: SecurityException) { if (wait.isActive) wait.resume(null) }
    }

    private fun fetch(place: Location): Weather? = try {
        val link = URL(Weather.address(place.latitude, place.longitude)).openConnection() as HttpsURLConnection
        try {
            link.connectTimeout = 8_000; link.readTimeout = 8_000; link.instanceFollowRedirects = false
            if (link.responseCode != 200) null
            else {
                // A normal answer is well under 1 kB.
                val buffer = CharArray(8_192)
                var size = 0
                link.inputStream.reader().use { while (size < buffer.size) { val n = it.read(buffer, size, buffer.size - size); if (n < 0) break; size += n } }
                Weather.parse(String(buffer, 0, size))
            }
        } finally { link.disconnect() }
    } catch (_: Exception) { null }

    companion object {
        const val ALLOW = "Tap to allow location"
        private const val NO_NET = "No internet"
        private const val REFRESH_MS = 15 * 60_000L
        private const val RETRY_MS = 60_000L
        private const val TOO_OLD_MS = 60 * 60_000L
    }
}
