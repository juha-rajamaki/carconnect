package com.z4gauges.app.car

import java.io.ByteArrayOutputStream

/** Sends one request to the engine computer and gives the answer's bytes, or null when none came. Throws [CarProblem] when the connection is gone. */
interface BmwBus {
    suspend fun ask(request: ByteArray, timeoutMs: Int = 1_000): ByteArray?
}

/**
 * BMW's own message format: a byte with the length, who it is to, who it is from, the data and a checksum.
 * Longer messages have the length in a byte of its own. The adapter turns these into CAN messages.
 */
object Telegram {
    const val ENGINE = 0x12
    const val TESTER = 0xF1

    fun build(data: ByteArray, to: Int = ENGINE, from: Int = TESTER): ByteArray {
        require(data.size in 1..255)
        val head = if (data.size < 0x40) byteArrayOf((0x80 or data.size).toByte(), to.toByte(), from.toByte())
        else byteArrayOf(0x80.toByte(), to.toByte(), from.toByte(), data.size.toByte())
        val body = head + data
        return body + body.sum().toByte()
    }

    /** Puts answers together from the pieces they arrive in. Leaves out other traffic, such as an echo of the request. */
    class Reader {
        private var kept = ByteArray(0)

        fun clear() { kept = ByteArray(0) }

        /** The data of each complete message from the engine computer, after [size] new bytes of [piece]. */
        fun add(piece: ByteArray, size: Int = piece.size): List<ByteArray> {
            val all = ByteArrayOutputStream().apply { write(kept); write(piece, 0, size) }.toByteArray()
            val out = mutableListOf<ByteArray>()
            var at = 0
            while (at < all.size) {
                val first = all[at].toInt() and 0xFF
                if (first and 0x80 == 0) { at++; continue }
                if (all.size - at < 4) break
                val short = first and 0x3F
                val start = if (short > 0) 3 else 4
                val length = if (short > 0) short else all[at + 3].toInt() and 0xFF
                val end = at + start + length
                // Only a message to or from this app can be a real beginning. Anything else is skipped a byte at a time.
                val to = all[at + 1].toInt() and 0xFF
                val from = all[at + 2].toInt() and 0xFF
                if (length == 0 || to != TESTER && from != TESTER) { at++; continue }
                if (end >= all.size) break
                if ((at until end).sumOf { all[it].toInt() }.toByte() != all[end]) { at++; continue }
                if (to == TESTER && from == ENGINE) out += all.copyOfRange(at + start, end)
                at = end + 1
            }
            kept = all.copyOfRange(at, all.size)
            return out
        }
    }

    /** True when [data] answers [request]: the same service, and the same reading when it has one. */
    fun answers(request: ByteArray, data: ByteArray): Boolean = when {
        data.isEmpty() -> false
        data[0] == REFUSED -> data.size >= 3 && data[1] == request[0]
        data[0] != (request[0] + 0x40).toByte() -> false
        request[0].toInt() in listOf(0x01, 0x21) -> data.size > 1 && request.size > 1 && data[1] == request[1]
        else -> true
    }

    const val REFUSED: Byte = 0x7F
    /** Reasons in a refusal: busy, so ask again; and still working, so keep waiting. */
    const val BUSY: Byte = 0x21
    const val WORKING: Byte = 0x78
}

/** Lets [CarReader] use standard OBD requests over the BMW bus. The adapter has no settings, so those commands do nothing. */
class ObdOverBmw(private val bus: BmwBus) : Link {
    override suspend fun command(text: String, timeoutMs: Long): String {
        if (!text.startsWith("01") && text !in CHECKS) return ""
        val bytes = text.chunked(2).map { it.toInt(16).toByte() }
        // Several readings in one request are not sure to work over this bus, so each is asked by itself.
        val requests = if (bytes[0].toInt() == 1) bytes.drop(1).map { byteArrayOf(1, it) } else listOf(bytes.toByteArray())
        return requests.mapNotNull { r -> bus.ask(r, minOf(timeoutMs, 1_000L).toInt())?.joinToString("") { "%02X".format(it) } }
            .joinToString("\r").ifEmpty { "NO DATA" }
    }

    private companion object {
        /** The state reports of the car check. No other request of service 30 may pass, because it can also operate things. */
        val CHECKS = setOf("300E01", "301A01", "303F01")
    }
}
