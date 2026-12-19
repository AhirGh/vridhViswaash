package app.saathi.server

/*
 * Text the server writes that the elder reads on a yes card, in her language (English, Hindi or Bangla).
 * The language is her saved account language, or the one the phone sent with the request.
 */

fun bookingSummary(lang: Lang, doctor: String, specialty: String, slot: String, clinic: String, area: String, fee: Int): String {
    val whenText = formatSlot(slot, lang)
    return when (lang) {
        Lang.EN -> "Book $doctor ($specialty) on $whenText at $clinic, $area. Fee ₹$fee."
        Lang.HI -> "$doctor ($specialty) के साथ $whenText को $clinic, $area में अपॉइंटमेंट बुक करें। फ़ीस ₹$fee।"
        Lang.BN -> "$doctor ($specialty)-এর সঙ্গে $whenText, $clinic, $area-তে অ্যাপয়েন্টমেন্ট বুক করুন। ফি ₹$fee।"
    }
}

/** [items] is already a readable list such as "2 × Amlodipine (10 tablets)". */
fun orderSummary(lang: Lang, items: String, pharmacy: String, total: Int): String = when (lang) {
    Lang.EN -> "Order $items from $pharmacy. Total ₹$total, cash on delivery, arrives tomorrow by 7 pm."
    Lang.HI -> "$pharmacy से ऑर्डर करें: $items। कुल ₹$total, डिलीवरी पर नकद, कल शाम 7 बजे तक पहुँचेगा।"
    Lang.BN -> "$pharmacy থেকে অর্ডার করুন: $items। মোট ₹$total, ডেলিভারির সময় নগদ, আগামীকাল সন্ধ্যা ৭টার মধ্যে পৌঁছাবে।"
}

/**
 * Saves [lang] as this person's language (on the server, with the rest of their data) when it changed.
 * Talk, live talk and the language choice on the phone all call this, so the account always remembers the last choice.
 */
fun rememberLanguage(store: Store, lang: Lang) {
    val db = store.read()
    if (db.elder.language == lang && db.settings.language == lang) return
    store.update {
        it.elder = it.elder.copy(language = lang)
        it.settings = it.settings.copy(language = lang)
    }
}
