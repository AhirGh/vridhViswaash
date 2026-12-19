package app.saathi.elder.live

import kotlin.math.sqrt

/**
 * Decides which microphone chunks (40 ms each) are worth sending to Saathi. It learns how loud the room is and only
 * sends sound clearly above that, with a little sound before it and 0.6 s after it, so words are not clipped.
 * Quiet background voices and noise are not sent (which also saves AI cost). After a second of quiet, [Result.pause]
 * is true once, so the server can tell Gemini the turn is over.
 *
 * It follows loudness only: it cannot tell WHO is speaking. A loud second speaker next to the phone still gets through.
 */
class NoiseGate(
    private val preRollChunks: Int = 3,
    private val hangoverChunks: Int = 15,
    private val pauseAfterQuietChunks: Int = 25,
    private val minThreshold: Double = 180.0,
    private val factor: Double = 2.5,
) {
    class Result(val send: List<ByteArray>, val pause: Boolean)

    private var floor = -1.0
    private var open = false
    private var hang = 0
    private var quiet = 0
    private var pauseSent = true
    private val preRoll = ArrayDeque<ByteArray>()

    fun process(chunk: ByteArray): Result {
        val level = rms(chunk)
        if (floor < 0) floor = minOf(level, 1500.0)
        val speech = level > maxOf(minThreshold, floor * factor)
        if (!speech) floor = floor * 0.97 + level * 0.03 // follow the room's noise slowly

        if (speech) {
            val out = ArrayList<ByteArray>()
            if (!open) {
                out.addAll(preRoll)
                preRoll.clear()
                open = true
            }
            out.add(chunk)
            hang = hangoverChunks
            quiet = 0
            pauseSent = false
            return Result(out, false)
        }
        if (open) {
            hang--
            if (hang <= 0) open = false
            return Result(listOf(chunk), false)
        }
        preRoll.addLast(chunk)
        while (preRoll.size > preRollChunks) preRoll.removeFirst()
        quiet++
        if (!pauseSent && quiet >= pauseAfterQuietChunks) {
            pauseSent = true
            return Result(emptyList(), true)
        }
        return Result(emptyList(), false)
    }

    private fun rms(b: ByteArray): Double {
        var sum = 0.0
        var n = 0
        var i = 0
        while (i + 1 < b.size) {
            val s = (b[i].toInt() and 0xFF) or (b[i + 1].toInt() shl 8)
            sum += s.toDouble() * s
            n++
            i += 2
        }
        return if (n == 0) 0.0 else sqrt(sum / n)
    }
}
