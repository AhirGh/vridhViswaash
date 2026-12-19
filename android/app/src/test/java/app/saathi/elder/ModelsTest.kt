package app.saathi.elder

import app.saathi.elder.data.AppState
import app.saathi.elder.data.SaathiJson
import app.saathi.elder.data.TalkReply
import app.saathi.elder.data.nextDose
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {
    // A trimmed copy of what GET /api/state returns from the Saathi server (extra keys must be ignored).
    private val stateJson = """
    {"mode":"offline","today":"2026-12-18","now":"2026-12-18T14:30:00Z",
     "elder":{"id":"elder_kamala","name":"Kamala Roy","age":72,"language":"bn","area":"Salt Lake","city":"Kolkata"},
     "contacts":[{"id":"c_arjun","name":"Arjun","relation":"son","phone":"+910000000001","role":"family","notifyOrder":1}],
     "medicinesToday":[
       {"id":"m_metf","name":"Metformin 500 mg","purpose":"sugar","dose":"1 tablet","times":["08:00","20:00"],"instructions":"after food","stockDays":20,"productId":"p_metf","pills":40,
        "doses":[{"time":"08:00","status":"taken"},{"time":"20:00","status":"due"}]},
       {"id":"m_calc","name":"Calcium","times":["13:00"],"doses":[{"time":"13:00","status":"upcoming"}]}],
     "appointments":[],"orders":[{"id":"o_1","items":[{"productId":"p_amlo","name":"Amlodipine","pack":"strip of 15","qty":2,"price":45}],"total":90,"pharmacy":"Salt Lake Medicals","status":"placed","eta":"tomorrow by 7 pm","createdAt":"2026-12-18T10:00:00Z"}],"feed":[],"alerts":[],"checkins":[],"pending":[]}
    """.trimIndent()

    @Test
    fun parsesStateAndIgnoresUnknownKeys() {
        val s = SaathiJson.decodeFromString<AppState>(stateJson)
        assertEquals("Kamala Roy", s.elder.name)
        assertEquals(1, s.contacts.size)
        assertEquals("Arjun", s.contacts[0].name)
        assertEquals(2, s.medicinesToday.size)
        assertEquals(40, s.medicinesToday[0].pills)
        assertEquals(1, s.orders.size)
    }

    @Test
    fun nextDosePrefersDueOverUpcoming() {
        val s = SaathiJson.decodeFromString<AppState>(stateJson)
        val next = s.nextDose()
        assertNotNull(next)
        assertEquals("20:00", next!!.time)
        assertTrue(next.isDue)
        assertEquals("Metformin 500 mg", next.items[0].first.name)
    }

    @Test
    fun parsesTalkReplyWithConfirmAction() {
        val body = """
        {"conversationId":"conv_1","reply":"Shall I book?","mode":"gemini",
         "actions":[{"type":"confirm","pending":{"id":"pa_1","kind":"book_appointment","summary":"Book Dr. Sen","payload":{"fee":500},"status":"awaiting"}}]}
        """.trimIndent()
        val r = SaathiJson.decodeFromString<TalkReply>(body)
        assertEquals("pa_1", r.actions[0].pending!!.id)
        assertEquals("gemini", r.mode)
    }
}
