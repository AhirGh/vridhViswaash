package app.saathi.elder.alarms

import app.saathi.elder.data.Lang

/** Words on the ringing screen, in her language. Kept here so the alarm does not depend on the UI files. */
class RingText(
    val title: String,
    val taken: String,
    val later: String,
    val laterNote: String,
    val reminderOf: (Int) -> String,
    val lastWarning: String,
    val thanks: String,
    val snoozed: String,
    val quietBody: String,
)

object RingTexts {
    private val en = RingText(
        title = "Medicine time",
        taken = "Taken",
        later = "Later",
        laterNote = "Rings again in ${RingPolicy.SNOOZE_MIN} minutes",
        reminderOf = { "Reminder $it" },
        lastWarning = "Please take it now. If you do not answer, your family will be told.",
        thanks = "Thank you. Well done.",
        snoozed = "I will remind you in ${RingPolicy.SNOOZE_MIN} minutes.",
        quietBody = "Tap Taken when you have taken it.",
    )
    private val hi = RingText(
        title = "दवा का समय",
        taken = "ले ली",
        later = "बाद में",
        laterNote = "${RingPolicy.SNOOZE_MIN} मिनट बाद फिर बजेगा",
        reminderOf = { "याद दिलाना $it" },
        lastWarning = "कृपया अभी दवा लें। जवाब न मिला तो परिवार को बताया जाएगा।",
        thanks = "धन्यवाद। बहुत अच्छा।",
        snoozed = "मैं ${RingPolicy.SNOOZE_MIN} मिनट बाद याद दिलाऊँगा।",
        quietBody = "दवा लेने के बाद \"ले ली\" दबाइए।",
    )
    private val bn = RingText(
        title = "ওষুধের সময়",
        taken = "খেয়েছি",
        later = "পরে",
        laterNote = "${RingPolicy.SNOOZE_MIN} মিনিট পরে আবার বাজবে",
        reminderOf = { "মনে করানো $it" },
        lastWarning = "অনুগ্রহ করে এখনই ওষুধ খান। উত্তর না দিলে পরিবারকে জানানো হবে।",
        thanks = "ধন্যবাদ। খুব ভালো।",
        snoozed = "আমি ${RingPolicy.SNOOZE_MIN} মিনিট পরে মনে করাব।",
        quietBody = "ওষুধ খাওয়ার পর \"খেয়েছি\" চাপুন।",
    )

    fun of(lang: Lang): RingText = when (lang) {
        Lang.EN -> en
        Lang.HI -> hi
        Lang.BN -> bn
    }
}
