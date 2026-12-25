package com.z4gauges.app.car

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** BMW messages over an open [socket]. One request at a time. */
class SocketBus(private val socket: Socket) : BmwBus, Closeable {
    private val reader = Telegram.Reader()
    private val piece = ByteArray(1024)

    override suspend fun ask(request: ByteArray, timeoutMs: Int): ByteArray? {
        repeat(3) {
            val answer = withContext(Dispatchers.IO) { once(request, timeoutMs) }
            val busy = answer != null && answer[0] == Telegram.REFUSED && answer[2] == Telegram.BUSY
            if (!busy) return answer
            delay(100)
        }
        return null
    }

    private fun once(request: ByteArray, timeoutMs: Int): ByteArray? = try {
        // Late answers to an earlier request are of no use.
        val input = socket.getInputStream()
        var old = 0
        while (input.available() > 0) {
            val size = input.read(piece)
            old += size
            // An adapter that never stops talking is not one.
            if (size < 0 || old > 65_536) throw IOException()
        }
        reader.clear()
        socket.getOutputStream().run { write(Telegram.build(request)); flush() }
        val start = System.nanoTime()
        var limit = timeoutMs.toLong()
        var answer: ByteArray? = null
        while (answer == null) {
            val left = limit - (System.nanoTime() - start) / 1_000_000
            if (left <= 0) break
            socket.soTimeout = left.toInt()
            val size = try { input.read(piece) } catch (_: SocketTimeoutException) { break }
            if (size < 0) throw IOException()
            for (data in reader.add(piece, size)) {
                if (!Telegram.answers(request, data)) continue
                if (data[0] == Telegram.REFUSED && data[2] == Telegram.WORKING) limit = 5_000 else answer = data
            }
        }
        answer
    } catch (_: IOException) {
        throw CarProblem("Lost the connection to the adapter")
    }

    override fun close() { try { socket.close() } catch (_: IOException) { /* already gone */ } }
}

/**
 * Wi-Fi connection to an MHD adapter. The device has to be on the adapter's own network, whose name starts with
 * MHD. That network has no internet, so Android would send the traffic elsewhere unless it is told to use Wi-Fi.
 */
class MhdLink private constructor(private val bus: SocketBus, private val release: () -> Unit) : BmwBus by bus, Closeable {
    override fun close() { bus.close(); release() }

    companion object {
        private const val ADDRESS = "192.168.4.1"
        private const val PORT = 23
        private const val JOIN = "Join the adapter's Wi-Fi, its name starts with MHD"

        suspend fun open(context: Context): MhdLink {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: throw CarProblem("This device has no Wi-Fi", needsUser = true)
            val found = CompletableDeferred<Pair<Network, LinkProperties>>()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) { found.complete(network to link) }
            }
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            manager.requestNetwork(request, callback)
            val release = { try { manager.unregisterNetworkCallback(callback) } catch (_: IllegalArgumentException) { /* already released */ } }
            var socket: Socket? = null
            var done = false
            try {
                val (network, link) = withTimeoutOrNull(8_000) { found.await() } ?: throw CarProblem(JOIN)
                val address = link.routes.firstNotNullOfOrNull { r -> r.gateway?.takeIf { r.isDefaultRoute && it is Inet4Address && !it.isAnyLocalAddress } } ?: InetAddress.getByName(ADDRESS)
                // A network with internet is somebody's router and not the adapter: send it nothing.
                val internet = manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
                if (internet || !address.isSiteLocalAddress) throw CarProblem(JOIN)
                val made = withContext(Dispatchers.IO) {
                    // Making the socket fails too, for example when a VPN does not let the app choose the network.
                    try {
                        network.socketFactory.createSocket().also { socket = it }.apply { tcpNoDelay = true; connect(InetSocketAddress(address, PORT), 4_000) }
                    } catch (_: IOException) {
                        throw CarProblem("No answer. Check the adapter, and turn off any VPN and the MHD app")
                    }
                }
                delay(300)
                done = true
                return MhdLink(SocketBus(made), release)
            } finally {
                if (!done) { try { socket?.close() } catch (_: IOException) { /* never opened */ }; release() }
            }
        }
    }
}
