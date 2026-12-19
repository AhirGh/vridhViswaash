package app.saathi.elder

import app.saathi.elder.live.NoiseGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseGateTest {
    private fun chunk(amp: Int): ByteArray {
        val b = ByteArray(1280)
        for (i in 0 until 640) {
            b[2 * i] = (amp and 0xFF).toByte()
            b[2 * i + 1] = (amp shr 8).toByte()
        }
        return b
    }

    @Test
    fun a_quiet_room_sends_nothing() {
        val g = NoiseGate()
        repeat(10) { assertTrue(g.process(chunk(50)).send.isEmpty()) }
    }

    @Test
    fun speech_sends_a_little_sound_from_before_it_plus_the_chunk() {
        val g = NoiseGate()
        repeat(5) { g.process(chunk(50)) }
        assertEquals(4, g.process(chunk(3000)).send.size)
    }

    @Test
    fun it_keeps_sending_for_15_chunks_after_speech_then_stops() {
        val g = NoiseGate()
        repeat(5) { g.process(chunk(50)) }
        g.process(chunk(3000))
        repeat(15) { assertEquals(1, g.process(chunk(50)).send.size) }
        assertTrue(g.process(chunk(50)).send.isEmpty())
    }

    @Test
    fun it_says_pause_once_after_a_second_of_quiet() {
        val g = NoiseGate()
        repeat(5) { g.process(chunk(50)) }
        g.process(chunk(3000))
        repeat(15) { g.process(chunk(50)) }
        var pauses = 0
        repeat(60) { if (g.process(chunk(50)).pause) pauses++ }
        assertEquals(1, pauses)
    }

    @Test
    fun a_noisy_room_raises_the_bar_so_steady_noise_is_not_speech() {
        val g = NoiseGate()
        repeat(40) { g.process(chunk(400)) }
        assertFalse(g.process(chunk(450)).send.isNotEmpty())
        assertTrue(g.process(chunk(4000)).send.isNotEmpty())
    }
}
