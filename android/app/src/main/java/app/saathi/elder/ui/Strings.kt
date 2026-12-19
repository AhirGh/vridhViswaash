package app.saathi.elder.ui

import app.saathi.elder.data.Lang

/** Elder-facing text in three languages. Needs a native speaker's review before real users. */
enum class S(val en: String, val hi: String, val bn: String) {
    MORNING("Good morning,", "सुप्रभात,", "সুপ্রভাত,"),
    AFTERNOON("Good afternoon,", "नमस्ते,", "নমস্কার,"),
    EVENING("Good evening,", "शुभ संध्या,", "শুভ সন্ধ্যা,"),
    TAP_SPEAK("Tap and speak", "दबाइए और बोलिए", "চাপুন আর বলুন"),
    TRY_HINT("Try: “Call {family}” or “Book a doctor”", "बोलिए: “{family} को फ़ोन करो” या “डॉक्टर बुक करो”", "বলুন: “{family}-কে ফোন করো” বা “ডাক্তার দেখাতে চাই”"),
    NEXT("Next", "अगली दवा", "পরের ওষুধ"),
    DUE_NOW("Due now", "अभी लेनी है", "এখন খাওয়ার সময়"),
    TAKEN("Taken", "ले ली", "খেয়েছি"),
    LATER("Later", "बाद में", "পরে"),
    ALL_DONE("All medicines done for today", "आज की सारी दवाइयाँ हो गईं", "আজকের সব ওষুধ খাওয়া হয়ে গেছে"),
    CALL("Call {name}", "{name} को फ़ोन", "{name}-কে ফোন"),
    BOOK_DOCTOR("Book a doctor", "डॉक्टर बुक करें", "ডাক্তার দেখান"),
    ASK_DOCTOR("I want to see a doctor", "मुझे डॉक्टर को दिखाना है", "আমি ডাক্তার দেখাতে চাই"),
    SOS_HOLD("SOS · hold for 3 seconds", "SOS · 3 सेकंड दबाकर रखें", "SOS · ৩ সেকেন্ড চেপে ধরুন"),
    SOS_KEEP("Keep holding…", "दबाए रखें…", "চেপে ধরে থাকুন…"),
    SOS_SENT("Help is on the way. Calling {name} now.", "मदद आ रही है। {name} को फ़ोन लगा रहे हैं।", "সাহায্য আসছে। {name}-কে ফোন করা হচ্ছে।"),
    SOS_FAILED("Could not reach Saathi. Calling {name} directly.", "साथी से जुड़ नहीं पाए। सीधे {name} को फ़ोन लगा रहे हैं।", "সাথীর সঙ্গে যোগাযোগ হল না। সরাসরি {name}-কে ফোন করা হচ্ছে।"),
    CLOSE("Close", "बंद करें", "বন্ধ করুন"),
    TALK_TITLE("Talk to Saathi", "साथी से बात", "সাথীর সঙ্গে কথা"),
    LISTENING("Saathi is listening", "साथी सुन रही है", "সাথী শুনছে"),
    THINKING("Saathi is thinking", "साथी सोच रही है", "সাথী ভাবছে"),
    SPEAKING("Saathi is speaking", "साथी बोल रही है", "সাথী বলছে"),
    TAP_MIC("Tap the mic and speak", "माइक दबाकर बोलिए", "মাইক চেপে কথা বলুন"),
    SPEAK_SLOWER("Speak slower", "धीरे बोलो", "আস্তে বলো"),
    SPEAK_NORMAL("Normal speed", "सामान्य गति", "স্বাভাবিক গতি"),
    TALK_PERSON("Talk to a person", "इंसान से बात", "মানুষের সঙ্গে কথা"),
    TYPE_HERE("Or type here", "या यहाँ लिखिए", "অথবা এখানে লিখুন"),
    GREETING("Namaste {name}. How can I help you?", "नमस्ते {name} जी। मैं आपकी क्या मदद करूँ?", "নমস্কার {name}। আমি আপনার কী সাহায্য করতে পারি?"),
    NO_SPEECH("Voice is not available on this phone. Please type below.", "इस फ़ोन पर आवाज़ नहीं चलती। नीचे लिखिए।", "এই ফোনে ভয়েস চলে না। নিচে লিখুন।"),
    MIC_BLOCKED("The microphone is blocked. Allow it in Settings, or type below.", "माइक बंद है। सेटिंग में अनुमति दीजिए, या नीचे लिखिए।", "মাইক বন্ধ আছে। সেটিংসে অনুমতি দিন, অথবা নিচে লিখুন।"),
    CONFIRM_TITLE("Shall I do this?", "क्या मैं यह कर दूँ?", "এটা করে দেব?"),
    YES_DO_IT("Yes, do it", "हाँ, कर दो", "হ্যাঁ, করো"),
    NO("No", "नहीं", "না"),
    DONE_BOOKED("Done. It is booked.", "हो गया। बुकिंग हो गई।", "হয়ে গেছে। বুক করা হয়েছে।"),
    DONE_ORDERED("Done. Your medicines are ordered.", "हो गया। दवाइयाँ मँगा दी हैं।", "হয়ে গেছে। ওষুধ অর্ডার করা হয়েছে।"),
    CANCELLED("Okay, I have not done it.", "ठीक है, रद्द कर दिया।", "ঠিক আছে, বাতিল করলাম।"),
    COULD_NOT("Sorry, that could not be done.", "माफ़ कीजिए, यह नहीं हो पाया।", "দুঃখিত, এটা করা গেল না।"),
    SERVER_DOWN("Cannot reach Saathi. Check the internet.", "साथी से जुड़ नहीं पा रहे। इंटरनेट देखिए।", "সাথীর সঙ্গে যোগাযোগ হচ্ছে না। ইন্টারনেট দেখুন।"),
    SETTINGS("Settings", "सेटिंग", "সেটিংস"),
    HOME("Home", "होम", "হোম"),
    SEND("Send", "भेजें", "পাঠান");

    fun text(lang: Lang, vars: Map<String, String> = emptyMap()): String {
        var s = when (lang) { Lang.EN -> en; Lang.HI -> hi; Lang.BN -> bn }
        vars.forEach { (k, v) -> s = s.replace("{$k}", v) }
        return s
    }
}
