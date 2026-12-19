package app.saathi.elder.live

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.NoiseSuppressor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/*
 * Live voice module (phone side), part 1: the microphone and the speaker.
 * Nothing here knows about the rest of the app. If the audio cannot start, start() returns false.
 */

/** Streams the microphone as raw PCM: 16 bit, 16 kHz, mono, in chunks of 40 ms. */
class MicStreamer(private val onChunk: (ByteArray) -> Unit) {
    @Volatile private var running = false
    private val effects = mutableListOf<AudioEffect>()

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, CHUNK * 4),
            )
        } catch (e: Exception) {
            return false
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            return false
        }
        // Echo cancelling and noise suppression, where the phone has them: so Saathi does not hear herself.
        runCatching { if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId)?.let { it.enabled = true; effects += it } }
        runCatching { if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId)?.let { it.enabled = true; effects += it } }
        running = true
        rec.startRecording()
        thread(name = "saathi-mic", isDaemon = true) {
            val buf = ByteArray(CHUNK)
            try {
                while (running) {
                    val n = rec.read(buf, 0, buf.size)
                    if (n > 0) onChunk(buf.copyOf(n)) else if (n < 0) break
                }
            } catch (_: Exception) {
            } finally {
                runCatching { rec.stop() }
                rec.release()
                effects.forEach { runCatching { it.release() } }
                effects.clear()
            }
        }
        return true
    }

    fun stop() { running = false }

    companion object {
        const val RATE = 16_000
        const val CHUNK = 1_280 // 40 ms of 16 bit mono
        fun hasEchoCancelling(): Boolean = AcousticEchoCanceler.isAvailable()
    }
}

/** Plays Saathi's voice: raw PCM, 16 bit, 24 kHz, mono. Chunks queue up; clear() drops them when she interrupts. */
class SpeakerPlayer {
    private val queue = LinkedBlockingQueue<ByteArray>()
    @Volatile private var running = false
    private var track: AudioTrack? = null

    fun start(): Boolean {
        if (running) return true
        return try {
            val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(min, RATE / 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            t.play()
            track = t
            running = true
            thread(name = "saathi-speaker", isDaemon = true) {
                while (running) {
                    val chunk = queue.poll(100, TimeUnit.MILLISECONDS) ?: continue
                    try { t.write(chunk, 0, chunk.size) } catch (_: Exception) { break }
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun enqueue(pcm: ByteArray) { queue.offer(pcm) }

    /** She spoke over Saathi: drop what has not played yet. */
    fun clear() {
        queue.clear()
        runCatching { track?.pause(); track?.flush(); track?.play() }
    }

    fun stop() {
        running = false
        queue.clear()
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
    }

    companion object { const val RATE = 24_000 }
}
