package app.saathi.elder.alarms

import android.content.Intent
import java.time.LocalDate
import java.time.ZoneId

/** Everything the ringing screen and its buttons need to know about one dose. Travels inside intents. */
data class RingInfo(
    val time: String,
    val names: List<String>,
    val ids: List<String>,
    val date: String = RingClock.today(),
    val level: Int = 0,
) {
    fun putInto(intent: Intent): Intent = intent
        .putExtra(EXTRA_TIME, time)
        .putStringArrayListExtra(EXTRA_NAMES, ArrayList(names))
        .putStringArrayListExtra(EXTRA_IDS, ArrayList(ids))
        .putExtra(EXTRA_DATE, date)
        .putExtra(EXTRA_LEVEL, level)

    companion object {
        const val EXTRA_TIME = "time"
        const val EXTRA_NAMES = "names"
        const val EXTRA_IDS = "ids"
        const val EXTRA_DATE = "date"
        const val EXTRA_LEVEL = "level"

        fun from(intent: Intent): RingInfo? {
            val time = intent.getStringExtra(EXTRA_TIME)?.takeIf { it.isNotBlank() } ?: return null
            return RingInfo(
                time = time,
                names = intent.getStringArrayListExtra(EXTRA_NAMES) ?: emptyList(),
                ids = intent.getStringArrayListExtra(EXTRA_IDS) ?: emptyList(),
                date = intent.getStringExtra(EXTRA_DATE) ?: RingClock.today(),
                level = intent.getIntExtra(EXTRA_LEVEL, 0),
            )
        }
    }
}

/** India time, the same clock the server uses for "today". */
object RingClock {
    private val IST = ZoneId.of("Asia/Kolkata")
    fun today(): String = LocalDate.now(IST).toString()
}
