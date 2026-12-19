package app.saathi.elder.alarms

import java.time.LocalTime

/**
 * The rules of the ringing alarm, with no Android in them so they can be tested on a laptop.
 *
 * What happens for one dose (for example 08:00):
 *   ring at 08:00, if nobody answers ring again after 3, 3 and 4 more minutes (about 10 minutes in all, louder each time);
 *   "Later" rings again after 10 minutes, at most twice;
 *   once the dose is marked taken everything stops;
 *   if she never answers, the server tells the family (DoseWatcher, 15 minutes after the dose or after her last "Later").
 */
object RingPolicy {
    /** Minutes to wait before ring 2, ring 3 and ring 4 when nobody answers. */
    val RE_RING_GAPS_MIN = listOf(3, 3, 4)
    const val SNOOZE_MIN = 10
    const val MAX_SNOOZES = 2

    /** A hard stop so a bug can never make the phone ring all day. */
    const val MAX_RINGS_PER_DOSE = 12

    /** How long the screen makes noise on each ring before it goes quiet and waits for the next one. */
    const val SCREEN_RING_SECONDS = 60

    /** The server's missed-dose wait (DoseWatcher default). The phone must finish asking before the family is told. */
    const val FAMILY_TOLD_AFTER_MIN = 15

    /** Minutes until the next ring after ring number [level] (0 is the first ring), or null when that was the last one. */
    fun gapAfter(level: Int): Int? = RE_RING_GAPS_MIN.getOrNull(level)

    fun isLastLevel(level: Int): Boolean = level >= RE_RING_GAPS_MIN.size

    fun canSnooze(snoozes: Int): Boolean = snoozes < MAX_SNOOZES

    fun shouldRing(taken: Boolean, ringsSoFar: Int): Boolean = !taken && ringsSoFar < MAX_RINGS_PER_DOSE

    /** Alarm volume 0..1 [secondsIn] seconds after a ring starts: the first ring eases in, later rings are full at once. */
    fun volume(level: Int, secondsIn: Int): Float {
        if (level >= 1) return 1f
        val ease = (secondsIn.coerceIn(0, 15)) / 15f
        return 0.5f + 0.5f * ease
    }

    /** Vibration: off, on, off, on ... in milliseconds. Later rings buzz longer. */
    fun vibrationPattern(level: Int): LongArray =
        if (level >= 1) longArrayOf(0, 1000, 300) else longArrayOf(0, 700, 500)

    /** "08:30" becomes 510. Used to give every dose time its own alarm and notification number. */
    fun minuteOfDay(time: String): Int = LocalTime.parse(time).let { it.hour * 60 + it.minute }

    /** A queued "taken" from an earlier day must not be sent: the server would write it on today's dose. */
    fun isStale(entryDate: String, today: String): Boolean = entryDate != today

    /** The server said no for good (bad id, wrong time). Retrying cannot help. Busy or slow (408, 429) is worth retrying. */
    fun isPermanentFailure(message: String?): Boolean {
        if (message == null || !message.startsWith("HTTP 4")) return false
        return !(message.startsWith("HTTP 401") || message.startsWith("HTTP 408") || message.startsWith("HTTP 429"))
    }
}
