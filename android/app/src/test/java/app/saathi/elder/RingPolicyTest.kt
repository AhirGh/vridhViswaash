package app.saathi.elder

import app.saathi.elder.alarms.Alarms
import app.saathi.elder.alarms.RingPolicy
import app.saathi.elder.alarms.RingTexts
import app.saathi.elder.data.Dose
import app.saathi.elder.data.Lang
import app.saathi.elder.data.MedicineToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingPolicyTest {
    @Test
    fun unanswered_alarm_rings_again_three_times_then_stops() {
        assertEquals(3, RingPolicy.gapAfter(0))
        assertEquals(3, RingPolicy.gapAfter(1))
        assertEquals(4, RingPolicy.gapAfter(2))
        assertNull(RingPolicy.gapAfter(3))
        assertFalse(RingPolicy.isLastLevel(2))
        assertTrue(RingPolicy.isLastLevel(3))
    }

    @Test
    fun the_phone_finishes_asking_before_the_family_is_told() {
        assertTrue(RingPolicy.RE_RING_GAPS_MIN.sum() < RingPolicy.FAMILY_TOLD_AFTER_MIN)
        assertTrue(RingPolicy.SNOOZE_MIN < RingPolicy.FAMILY_TOLD_AFTER_MIN)
    }

    @Test
    fun the_worst_case_never_rings_past_the_hard_stop() {
        val worst = (RingPolicy.MAX_SNOOZES + 1) * (RingPolicy.RE_RING_GAPS_MIN.size + 1)
        assertTrue(worst <= RingPolicy.MAX_RINGS_PER_DOSE)
    }

    @Test
    fun later_is_allowed_twice() {
        assertTrue(RingPolicy.canSnooze(0))
        assertTrue(RingPolicy.canSnooze(1))
        assertFalse(RingPolicy.canSnooze(2))
    }

    @Test
    fun a_taken_dose_never_rings_and_neither_does_one_past_the_cap() {
        assertFalse(RingPolicy.shouldRing(taken = true, ringsSoFar = 0))
        assertTrue(RingPolicy.shouldRing(taken = false, ringsSoFar = 0))
        assertTrue(RingPolicy.shouldRing(taken = false, ringsSoFar = RingPolicy.MAX_RINGS_PER_DOSE - 1))
        assertFalse(RingPolicy.shouldRing(taken = false, ringsSoFar = RingPolicy.MAX_RINGS_PER_DOSE))
    }

    @Test
    fun first_ring_eases_in_and_reminders_are_full_volume() {
        assertEquals(0.5f, RingPolicy.volume(0, 0), 0.001f)
        assertEquals(0.7333f, RingPolicy.volume(0, 7), 0.001f)
        assertEquals(1f, RingPolicy.volume(0, 15), 0.001f)
        assertEquals(1f, RingPolicy.volume(0, 600), 0.001f)
        assertEquals(1f, RingPolicy.volume(1, 0), 0.001f)
        assertEquals(0.5f, RingPolicy.volume(0, -5), 0.001f)
    }

    @Test
    fun every_dose_time_gets_its_own_number() {
        assertEquals(510, RingPolicy.minuteOfDay("08:30"))
        assertEquals(0, RingPolicy.minuteOfDay("00:00"))
        assertEquals(1439, RingPolicy.minuteOfDay("23:59"))
        val times = listOf("08:00", "08:01", "13:30", "21:00")
        assertEquals(times.size, times.map { RingPolicy.minuteOfDay(it) }.toSet().size)
    }

    @Test
    fun an_answer_from_yesterday_is_not_sent_today() {
        assertTrue(RingPolicy.isStale("2026-12-19", "2026-12-20"))
        assertFalse(RingPolicy.isStale("2026-12-20", "2026-12-20"))
    }

    @Test
    fun only_a_final_no_from_the_server_drops_a_queued_answer() {
        assertTrue(RingPolicy.isPermanentFailure("HTTP 400: No medicine with id m9"))
        assertTrue(RingPolicy.isPermanentFailure("HTTP 404: not found"))
        assertFalse(RingPolicy.isPermanentFailure("HTTP 500: boom"))
        assertFalse(RingPolicy.isPermanentFailure("HTTP 503: busy"))
        assertFalse(RingPolicy.isPermanentFailure("HTTP 408: slow"))
        assertFalse(RingPolicy.isPermanentFailure("HTTP 429: wait"))
        assertFalse(RingPolicy.isPermanentFailure("HTTP 401: login"))
        assertFalse(RingPolicy.isPermanentFailure(null))
        assertFalse(RingPolicy.isPermanentFailure("timeout"))
    }

    @Test
    fun the_screen_has_words_in_every_language() {
        for (lang in Lang.entries) {
            val t = RingTexts.of(lang)
            listOf(t.title, t.taken, t.later, t.laterNote, t.lastWarning, t.thanks, t.snoozed, t.quietBody, t.reminderOf(2))
                .forEach { assertTrue("$lang has an empty text", it.isNotBlank()) }
            assertTrue(t.reminderOf(2).contains("2"))
        }
    }

    @Test
    fun a_dose_time_keeps_its_medicine_ids_so_taken_can_reach_the_server() {
        fun med(id: String, name: String, vararg times: String) =
            MedicineToday(id, name, times = times.toList(), doses = times.map { Dose(it, "upcoming") })
        val slots = Alarms.slotsFor(listOf(med("m1", "Metformin", "08:00", "20:00"), med("m2", "Amlodipine", "08:00")))
        assertEquals(2, slots.size)
        val morning = slots.first { it.time == "08:00" }
        assertEquals(listOf("Metformin", "Amlodipine"), morning.names)
        assertEquals(listOf("m1", "m2"), morning.ids)
        assertEquals(listOf("m1"), slots.first { it.time == "20:00" }.ids)
        assertEquals(listOf("08:00", "20:00"), slots.map { it.time })
    }
}
