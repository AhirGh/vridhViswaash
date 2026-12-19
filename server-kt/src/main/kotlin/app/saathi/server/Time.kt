package app.saathi.server

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val IST: ZoneId = ZoneId.of("Asia/Kolkata")

private fun locale(lang: Lang) = Locale.forLanguageTag(lang.locale)

/** IST calendar date "YYYY-MM-DD" */
fun istDateKey(at: Instant): String = at.atZone(IST).toLocalDate().toString()

/** IST clock time "HH:MM" (24h) */
fun istTime(at: Instant): String = at.atZone(IST).format(DateTimeFormatter.ofPattern("HH:mm"))

/** The instant at IST date [dateKey] and time [hhmm]. */
fun fromIst(dateKey: String, hhmm: String): Instant =
    ZonedDateTime.of(LocalDate.parse(dateKey), LocalTime.parse(hhmm), IST).toInstant()

/** IST date key [days] days after [at]. */
fun addDaysKey(at: Instant, days: Int): String = at.atZone(IST).toLocalDate().plusDays(days.toLong()).toString()

/** "Sat, 19 Dec, 11:00 am" in the elder's language. */
fun formatSlot(iso: String, lang: Lang = Lang.EN): String =
    Instant.parse(iso).atZone(IST).format(DateTimeFormatter.ofPattern("EEE, d MMM, h:mm a", locale(lang)))

/** "8:00 pm" from "20:00". */
fun formatClock(hhmm: String, lang: Lang = Lang.EN): String =
    LocalTime.parse(hhmm).format(DateTimeFormatter.ofPattern("h:mm a", locale(lang)))

/** "Friday, 18 December 2026, 8:05 pm" for the model's context. */
fun describeNow(at: Instant): String =
    at.atZone(IST).format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, h:mm a", Locale.forLanguageTag("en-IN")))
