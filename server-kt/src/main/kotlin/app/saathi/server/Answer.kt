package app.saathi.server

enum class Answer { YES, NO, UNCLEAR }

private val YES = setOf("yes", "yeah", "yep", "ok", "okay", "haan", "haa", "han", "ha", "ji", "jee", "theek", "thik", "sure", "hya", "hyan",
    "হ্যাঁ", "হ্যা", "হাঁ", "হুঁ", "ঠিক", "আচ্ছা", "हाँ", "हां", "हा", "जी", "ठीक")
private val NO = setOf("no", "nope", "nahi", "nahin", "na", "naa", "mat", "cancel", "না", "নাহ", "নেহি", "নাহি", "नहीं", "नही", "ना", "मत")
private val WEAK_NO = setOf("na", "naa", "ना")

private fun answerTokens(text: String) = text.lowercase().trim().split(Regex("[\\s,.!?।]+")).filter { it.isNotEmpty() }

/** Longest reply still treated as a plain yes or no. Longer ones may carry a question or a change of mind. */
private const val MAX_ANSWER_WORDS = 5

/**
 * Reads her reply to a waiting booking or order card.
 * Only short, clear replies count; anything with a question, a mix of yes and no, or many words is UNCLEAR
 * so the AI decides.
 */
fun interpretAnswer(text: String): Answer {
    if (text.contains('?') || text.contains('？')) return Answer.UNCLEAR
    val toks = answerTokens(text)
    if (toks.isEmpty() || toks.size > MAX_ANSWER_WORDS) return Answer.UNCLEAR
    val yes = toks.any { it in YES }
    // A trailing "na" in Hindi is often emphasis ("haan kar do na" = "yes, please do"),
    // so a weak "na" only counts as no when there is no yes word.
    val strongNo = toks.any { it in NO && it !in WEAK_NO }
    val weakNo = toks.any { it in WEAK_NO }
    return when {
        yes && strongNo -> Answer.UNCLEAR
        strongNo -> Answer.NO
        weakNo && !yes -> Answer.NO
        yes -> Answer.YES
        else -> Answer.UNCLEAR
    }
}
