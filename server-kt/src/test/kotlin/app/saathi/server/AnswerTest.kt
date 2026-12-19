package app.saathi.server

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerTest {
    @Test
    fun `clear yes in English, Hindi and Bangla`() {
        for (t in listOf("yes", "yes please", "okay", "haan", "haan kar do na", "ji theek hai", "হ্যাঁ", "হ্যা", "হ্যাঁ ঠিক আছে", "हाँ", "हाँ जी")) {
            assertEquals(Answer.YES, interpretAnswer(t), t)
        }
    }

    @Test
    fun `clear no in English, Hindi and Bangla`() {
        for (t in listOf("no", "no thanks", "cancel it", "nahi", "na rehne do", "না", "नहीं", "मत करो")) {
            assertEquals(Answer.NO, interpretAnswer(t), t)
        }
    }

    @Test
    fun `anything else is unclear so the AI decides`() {
        val unclear = listOf(
            "what is the fee?",
            "ok but what is the fee",
            "yes please book it for me tomorrow morning",
            "haan nahi",
            "no problem, yes",
            "maybe",
            "tell me more",
            "doctor",
            "",
        )
        for (t in unclear) assertEquals(Answer.UNCLEAR, interpretAnswer(t), "'$t'")
    }
}
