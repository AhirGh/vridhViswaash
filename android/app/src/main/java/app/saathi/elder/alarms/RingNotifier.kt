package app.saathi.elder.alarms

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.saathi.elder.data.Lang
import app.saathi.elder.data.ServerSettings

/**
 * The notification side of the alarm. The loud one keeps ringing until it is answered and asks Android to open the big screen.
 * If the big screen cannot open (phone in use, permission off) the loud notification still rings and has Taken and Later buttons.
 * The quiet one stays after she silences the screen, so the buttons are still one tap away.
 */
object RingNotifier {
    private const val LOUD = "medicine_alarm"
    private const val QUIET = "medicine_quiet"

    fun notifId(time: String) = 20_000 + RingPolicy.minuteOfDay(time)

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(LOUD) == null) {
            val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            nm.createNotificationChannel(
                NotificationChannel(LOUD, "Medicine alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Rings until you answer when it is time for a medicine"
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), sound)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 700, 500, 700)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
        }
        if (nm.getNotificationChannel(QUIET) == null) {
            nm.createNotificationChannel(
                NotificationChannel(QUIET, "Medicine waiting", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Stays until you answer a medicine reminder"
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
        }
    }

    fun showLoud(context: Context, info: RingInfo) = post(context, info, loud = true)

    fun showQuiet(context: Context, info: RingInfo) = post(context, info, loud = false)

    fun cancel(context: Context, time: String) = NotificationManagerCompat.from(context).cancel(notifId(time))

    private fun post(context: Context, info: RingInfo, loud: Boolean) {
        ensureChannels(context)
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        val text = RingTexts.of(Lang.from(ServerSettings(context).langCode))
        val ledger = RingLedger(context)
        val canSnooze = RingPolicy.canSnooze(ledger.snoozes(ledger.key(info.date, info.time)))
        val names = info.names.joinToString(", ")
        val open = PendingIntent.getActivity(
            context, 12_000 + RingPolicy.minuteOfDay(info.time),
            info.putInto(Intent(context, RingActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = "${text.title} · ${info.time}"
        val b = NotificationCompat.Builder(context, if (loud) LOUD else QUIET)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(names)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$names\n${text.quietBody}"))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setTimeoutAfter(45 * 60_000L)
            .setContentIntent(open)
            .addAction(0, text.taken, button(context, RingActionReceiver.ACTION_TAKEN, info, 14_000))
        if (canSnooze) b.addAction(0, text.later, button(context, RingActionReceiver.ACTION_LATER, info, 16_000))
        if (loud) {
            b.setPriority(NotificationCompat.PRIORITY_MAX)
                .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), android.media.AudioManager.STREAM_ALARM)
                .setVibrate(RingPolicy.vibrationPattern(info.level))
                .setFullScreenIntent(open, true)
        } else {
            b.setPriority(NotificationCompat.PRIORITY_LOW).setOnlyAlertOnce(true)
        }
        val n = b.build()
        if (loud) n.flags = n.flags or Notification.FLAG_INSISTENT // keeps ringing until it is answered or the screen takes over
        NotificationManagerCompat.from(context).notify(notifId(info.time), n)
    }

    private fun button(context: Context, action: String, info: RingInfo, base: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, base + RingPolicy.minuteOfDay(info.time),
            info.putInto(Intent(context, RingActionReceiver::class.java).setAction(action)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
