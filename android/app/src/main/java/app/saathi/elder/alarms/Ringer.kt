package app.saathi.elder.alarms

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.VibrationEffect
import android.os.Vibrator

/** The sound and buzz of the ringing screen. Plays on the alarm volume, so a silent ringer switch does not mute it. */
class Ringer(private val context: Context) {
    private var player: MediaPlayer? = null
    private val vibrator: Vibrator? = (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.takeIf { it.hasVibrator() }

    fun start(level: Int) {
        stop()
        raiseAlarmVolume()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val v = RingPolicy.volume(level, 0)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                setDataSource(context, uri)
                isLooping = true
                setVolume(v, v)
                prepare()
                start()
            }
        }.getOrNull()
        vibrator?.vibrate(VibrationEffect.createWaveform(RingPolicy.vibrationPattern(level), 0))
    }

    fun setVolume(v: Float) {
        runCatching { player?.setVolume(v, v) }
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        vibrator?.cancel()
    }

    /** An alarm that she cannot hear is no alarm: lift the phone's alarm volume to at least 70% if it is lower. */
    private fun raiseAlarmVolume() {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val want = (max * 0.7f).toInt().coerceAtLeast(1)
            if (audio.getStreamVolume(AudioManager.STREAM_ALARM) < want) audio.setStreamVolume(AudioManager.STREAM_ALARM, want, 0)
        }
    }
}
