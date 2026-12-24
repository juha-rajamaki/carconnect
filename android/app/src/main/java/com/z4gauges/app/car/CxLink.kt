package com.z4gauges.app.car

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Bluetooth LE connection to an OBDLink CX, used as a serial line: text goes to FFF2 and answers
 * arrive as notifications on FFF1. One command at a time; the dongle ends each answer with '>'.
 * The caller checks the Bluetooth permissions first.
 */
@SuppressLint("MissingPermission")
class CxLink private constructor(private val device: BluetoothDevice, private val onPairing: () -> Unit) : BluetoothGattCallback(), Link {
    private lateinit var gatt: BluetoothGatt
    private val incoming = Channel<ByteArray>(Channel.UNLIMITED)
    private enum class Step { CONNECT, SERVICES, MTU, NOTIFY, WRITE }
    @Volatile private var pending: Pair<Step, CompletableDeferred<Int>>? = null
    @Volatile private var mtu = 23
    @Volatile private var lost = false
    private lateinit var input: BluetoothGattCharacteristic

    fun close() {
        if (!::gatt.isInitialized) return
        gatt.disconnect()
        gatt.close()
    }

    // Bluetooth answers, called on a system thread

    override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
        if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) { done(Step.CONNECT, status); return }
        lost = true
        pending?.second?.completeExceptionally(gone())
        incoming.close(gone())
    }
    override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = done(Step.SERVICES, status)
    override fun onMtuChanged(g: BluetoothGatt, size: Int, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS) mtu = minOf(size, 247)
        done(Step.MTU, status)
    }
    override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = done(Step.NOTIFY, status)
    override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) = done(Step.WRITE, status)
    override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) { incoming.trySend(value) }
    @Deprecated("Used by Android 12 and older")
    @Suppress("DEPRECATION")
    override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
        if (Build.VERSION.SDK_INT < 33) incoming.trySend(c.value.copyOf())
    }

    /** Ignores an answer that arrives after its operation was given up. */
    private fun done(step: Step, status: Int) { pending?.takeIf { it.first == step }?.second?.complete(status) }

    private fun gone() = CarProblem("Lost the connection to the dongle")

    /** Starts one Bluetooth operation and waits for its result; null when it took too long. */
    private suspend fun operate(step: Step, timeoutMs: Long, start: () -> Boolean): Int? {
        if (lost) throw gone()
        val result = CompletableDeferred<Int>()
        pending = step to result
        if (!start()) return BluetoothGatt.GATT_FAILURE
        return withTimeoutOrNull(timeoutMs) { result.await() }
    }

    private suspend fun connect(context: Context) {
        val connected = operate(Step.CONNECT, 12_000) {
            device.connectGatt(context, false, this, BluetoothDevice.TRANSPORT_LE)?.let { gatt = it } != null
        }
        if (connected != BluetoothGatt.GATT_SUCCESS) throw CarProblem("The dongle did not answer")
        if (operate(Step.SERVICES, 10_000) { gatt.discoverServices() } != BluetoothGatt.GATT_SUCCESS) throw CarProblem("The dongle did not answer")
        val service = gatt.getService(SERVICE)
        val output = service?.getCharacteristic(OUTPUT)
        val ready = output?.getDescriptor(NOTIFY)
        input = service?.getCharacteristic(INPUT) ?: throw notCx()
        if (output == null || ready == null) throw notCx()
        operate(Step.MTU, 5_000) { gatt.requestMtu(247) }
        gatt.setCharacteristicNotification(output, true)
        pairing(Step.NOTIFY) { write(ready) }
        // An empty line wakes the dongle. Some dongles ask to pair only at this point.
        pairing(Step.WRITE) { write(byteArrayOf(13)) }
        delay(300)
    }

    private fun notCx() = CarProblem("This is not an OBDLink CX")

    /** The first protected request makes Android ask to pair, so this may wait for the user. */
    private suspend fun pairing(step: Step, request: () -> Boolean) = coroutineScope {
        // Also covers a dongle that has forgotten this device, where Android starts pairing again by itself.
        val watch = launch {
            while (device.bondState == BluetoothDevice.BOND_BONDED) delay(300)
            onPairing()
        }
        try {
            repeat(3) {
                if (operate(step, 45_000, request) == BluetoothGatt.GATT_SUCCESS) return@coroutineScope
                withTimeoutOrNull(30_000) { while (device.bondState == BluetoothDevice.BOND_BONDING) delay(300) }
                delay(500)
            }
        } finally {
            watch.cancel()
        }
        throw CarProblem("Pairing failed. Unplug the dongle, plug it back in and try within 5 minutes", needsUser = true)
    }

    @Suppress("DEPRECATION")
    private fun write(d: BluetoothGattDescriptor): Boolean {
        val on = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (Build.VERSION.SDK_INT >= 33) return gatt.writeDescriptor(d, on) == BluetoothStatusCodes.SUCCESS
        d.value = on
        return gatt.writeDescriptor(d)
    }

    @Suppress("DEPRECATION")
    private fun write(data: ByteArray): Boolean {
        val type = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        if (Build.VERSION.SDK_INT >= 33) return gatt.writeCharacteristic(input, data, type) == BluetoothStatusCodes.SUCCESS
        input.writeType = type
        input.value = data
        return gatt.writeCharacteristic(input)
    }

    override suspend fun command(text: String, timeoutMs: Long): String {
        while (incoming.tryReceive().isSuccess) Unit
        for (part in (text + "\r").toByteArray(Charsets.US_ASCII).toList().chunked(mtu - 3)) {
            if (operate(Step.WRITE, 3_000) { write(part.toByteArray()) } != BluetoothGatt.GATT_SUCCESS) throw gone()
        }
        val reply = StringBuilder()
        return withTimeoutOrNull(timeoutMs) {
            while (reply.length < 8_192) {
                reply.append(String(incoming.receive(), Charsets.US_ASCII))
                val end = reply.indexOf(">")
                if (end >= 0) return@withTimeoutOrNull reply.substring(0, end)
            }
            null
        } ?: throw CarProblem("The dongle stopped answering")
    }

    companion object {
        private fun uuid(short: String) = UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")
        private val SERVICE = uuid("fff0")
        private val OUTPUT = uuid("fff1")
        private val INPUT = uuid("fff2")
        private val NOTIFY = uuid("2902")
        private const val NAME = "OBDLink"

        /** Connects to a paired CX, or looks for one nearby. [onPairing] is called when the user has to accept pairing. Close the link when done. */
        suspend fun open(context: Context, onPairing: () -> Unit): CxLink {
            // Android 11 and older hide Bluetooth devices from apps without location.
            if (Build.VERSION.SDK_INT < 31) {
                if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    throw CarProblem("Allow the location permission, Android needs it to find the dongle", needsUser = true)
                }
                if (context.getSystemService(LocationManager::class.java)?.isLocationEnabled == false) {
                    throw CarProblem("Turn on location, Android needs it to find the dongle", needsUser = true)
                }
            }
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                ?: throw CarProblem("This device has no Bluetooth", needsUser = true)
            if (!adapter.isEnabled) throw CarProblem("Turn on Bluetooth and try again", needsUser = true)
            val paired = adapter.bondedDevices.orEmpty().filter { it.name?.startsWith(NAME) == true && it.type != BluetoothDevice.DEVICE_TYPE_CLASSIC }
            for (device in paired) try { return open(context, device, onPairing) } catch (e: CarProblem) { if (e.needsUser) throw e }
            val found = scan(context) ?: throw CarProblem("No OBDLink CX found. Check that it is plugged in and no other app is using it")
            return open(context, found, onPairing)
        }

        private suspend fun open(context: Context, device: BluetoothDevice, onPairing: () -> Unit): CxLink {
            var problem: CarProblem? = null
            // Android often fails the first attempt for no reason.
            repeat(2) {
                val link = CxLink(device, onPairing)
                var done = false
                try {
                    link.connect(context.applicationContext)
                    done = true
                    return link
                } catch (e: CarProblem) {
                    if (e.needsUser) throw e
                    problem = e
                } finally {
                    if (!done) link.close()
                }
                delay(500)
            }
            throw problem!!
        }

        private suspend fun scan(context: Context): BluetoothDevice? {
            val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner ?: return null
            val found = CompletableDeferred<BluetoothDevice?>()
            val callback = object : ScanCallback() {
                override fun onScanResult(type: Int, result: ScanResult) {
                    val name = result.scanRecord?.deviceName ?: result.device.name
                    if (name?.startsWith(NAME) == true) found.complete(result.device)
                }
                override fun onScanFailed(code: Int) { found.complete(null) }
            }
            scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
            try { return withTimeoutOrNull(12_000) { found.await() } } finally {
                try { scanner.stopScan(callback) } catch (_: IllegalStateException) { /* Bluetooth was turned off */ }
            }
        }
    }
}
