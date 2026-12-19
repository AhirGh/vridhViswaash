package app.saathi.elder.ui.pages

import app.saathi.elder.data.Lang

/** Multilingual copy for Modules C2–C5 (respectful "apni" in Bangla, "aap" in Hindi). */
enum class PS(val en: String, val hi: String, val bn: String) {
    // Login & Pairing (C2)
    LOGIN_WELCOME("Welcome to Saathi", "साथी में आपका स्वागत है", "সাথীতে আপনাকে স্বাগত"),
    LOGIN_SUB("A warm voice companion for elders and peace of mind for family.", "बुज़ुर्गों के लिए एक भरोसेमंद साथी, और परिवार के लिए निश्चिंतता।", "বয়স্কদের জন্য বিশ্বস্ত সাথী, আর পরিবারের জন্য নিশ্চিন্ততা।"),
    ROLE_ELDER("For Myself (Elder)", "मेरे लिए (बुज़ुर्ग)", "আমার নিজের জন্য"),
    ROLE_FAMILY("Family Setup", "परिवार सेटअप", "পরিবারের সেটআপ"),
    PHONE_LABEL("Mobile number", "मोबाइल नंबर", "মোবাইল নম্বর"),
    PHONE_HINT("+91 98300 00001", "+91 98300 00001", "+91 98300 00001"),
    SEND_OTP("Send 6-digit code", "6 अंकों का कोड भेजें", "৬ সংখ্যার কোড পাঠান"),
    OTP_LABEL("Enter 6-digit code", "6 अंकों का कोड लिखें", "৬ সংখ্যার কোড লিখুন"),
    OTP_HINT("Demo code: 123456", "डेमो कोड: 123456", "ডেমো কোড: 123456"),
    VERIFY_LOGIN("Verify & Sign In", "सत्यापित करें और आगे बढ़ें", "যাচাই করে প্রবেশ করুন"),
    RESEND_OTP("Change number", "नंबर बदलें", "নম্বর বদলান"),
    OR_FAMILY("Family abroad or email login", "विदेश में परिवार या ईमेल लॉगिन", "বিদেশের পরিবার বা ইমেইল লগইন"),
    GOOGLE_SIGN_IN("Continue with Google", "Google से जारी रखें", "Google দিয়ে এগিয়ে যান"),
    PAIR_TITLE("Family Link Code", "परिवार लिंक कोड", "পরিবার লিঙ্ক কোড"),
    PAIR_DESC("Connect this phone to the family dashboard using a 6-digit code.", "6 अंकों के कोड से इस फ़ोन को परिवार डैशबोर्ड से जोड़ें।", "৬ সংখ্যার কোড দিয়ে এই ফোনটি পরিবারের ড্যাशবোর্ডের সাথে যুক্ত করুন।"),
    PAIR_HINT("Enter 6-digit code (e.g. 482 910)", "6 अंकों का कोड लिखें", "৬ সংখ্যার কোড লিখুন"),
    PAIR_CONNECT("Link Family", "परिवार जोड़ें", "পরিবার যুক্ত করুন"),
    PAIR_GENERATE("Generate Code", "नया कोड बनाएँ", "নতুন কোড তৈরি করুন"),
    PAIR_SUCCESS("Linked code: {code}", "जुड़ा हुआ कोड: {code}", "যুক্ত কোড: {code}"),
    SKIP_DEMO("Continue offline (Demo mode)", "बिना लॉगिन डेमो देखें", "অফলাইন ডেমো দেখুন"),

    // Settings Hub (C3)
    SETTINGS_TITLE("Settings & Care", "सेटिंग्स और देखभाल", "সেটিংস ও যত্ন"),
    SETTINGS_SUB("Manage language, alarms, battery, and privacy.", "भाषा, अलार्म, बैटरी और निजता संभालें।", "ভাষা, অ্যালার্ম, ব্যাটারি ও গোপনীয়তা দেখুন।"),
    LANG_DIGNITY("Language & Respect", "भाषा और सम्मान", "ভাষা ও সম্মান"),
    ADDRESS_LABEL("How Saathi addresses you", "साथी आपको कैसे बुलाए", "সাথী আপনাকে কীভাবে ডাকবে"),
    ADDRESS_RESPECTFUL("Respectful (Apni / Aap)", "सम्मानपूर्वक (आप / আপনি)", "সম্মানজনক (আপনি)"),
    ADDRESS_WARM("Warm first name", "स्नेह से नाम लेकर", "আদরের নামে"),
    SPEECH_RATE("Voice pace", "बोलने की गति", "কথার গতি"),
    PACE_NORMAL("Normal", "सामान्य", "স্বাভাবিক"),
    PACE_SLOWER("Calm & slower", "धीरे और स्पष्ट", "ধীরে ও স্পষ্ট"),
    CARE_CIRCLE_TITLE("Care Circle", "केयर सर्कल", "কেয়ার সার্কেল"),
    TELEGRAM_LINKED("Telegram Linked", "टेलीग्राम जुड़ा है", "টেলিগ্রাম যুক্ত"),
    TELEGRAM_NOT_LINKED("Not linked", "जुड़ा नहीं है", "যুক্ত নয়"),
    ALARMS_BATTERY("Medicine Alarms & Battery", "दवा अलार्म और बैटरी", "ওষুধের অ্যালার্ম ও ব্যাটারি"),
    REARM_ALARMS("Test & Re-arm Medicine Alarms", "दवा अलार्म जाँचें और सेट करें", "ওষুধের অ্যালার্ম পরীক্ষা করুন"),
    OPEN_BATTERY_SETTINGS("Open Battery Settings", "बैटरी सेटिंग खोलें", "ব্যাটারি সেটিংস খুলুন"),
    BATTERY_FALLBACK("Open Phone Settings > Apps > Saathi > Battery > Unrestricted.", "फ़ोन सेटिंग > ऐप्स > Saathi > बैटरी > Unrestricted चुनें।", "ফোন সেটিংস > Apps > Saathi > Battery > Unrestricted দিন।"),
    SERVER_SETUP("Server & Voice Diagnostics", "सर्वर और आवाज़ सेटअप", "সার্ভার ও ভয়েস সেটআপ"),
    SHOW("Show", "दिखाएँ", "দেখুন"),
    HIDE("Hide", "छिपाएँ", "লুকান"),
    SERVER_URL("Server address", "सर्वर पता", "সার্ভার ঠিকানা"),
    SAVE_TEST("Save & Test Connection", "सेव करें और जाँचें", "সেভ করে পরীক্ষা করুন"),
    MORE_PAGES("Safety, Medical ID & Help", "सुरक्षा, मेडिकल आईडी और मदद", "সুরক্ষা, মেডিকেল আইডি ও সাহায্য"),
    OPEN_PRIVACY("Privacy & Family Sharing", "निजता और परिवार साझाकरण", "গোপনীয়তা ও পরিবার শেয়ারিং"),
    OPEN_MEDICAL_ID("Emergency Medical ID", "आपातकालीन मेडिकल आईडी", "জরুরি মেডিকেল আইডি"),
    OPEN_A11Y("Assisted & Large Text Mode", "बड़ा अक्षर और सरल मोड", "বড় লেখা ও সহজ মোড"),
    OPEN_HELP("Help, Guide & Safety Notice", "मदद, गाइड और सुरक्षा सूचना", "সাহায্য, গাইড ও সুরক্ষা তথ্য"),
    SIGN_OUT("Sign Out", "साइन आउट", "সাইন আউট"),

    // Privacy & DPDP Consent (C4)
    PRIVACY_TITLE("Privacy & Consent", "निजता और सहमति", "গোপনীয়তা ও সম্মতি"),
    PRIVACY_SUB("You control what is saved and what family sees.", "आप तय करती हैं कि क्या सहेजा जाए और परिवार क्या देखे।", "কী সংরক্ষণ হবে আর পরিবার কী দেখবে তা আপনিই ঠিক করেন।"),
    DPDP_BADGE("India DPDP Protected · No voice audio stored", "भारत DPDP सुरक्षित · कोई ऑडियो रिकॉर्डिंग नहीं", "ভারত DPDP সুরক্ষিত · কোনো ভয়েস রেকর্ড রাখা হয় না"),
    DPDP_WHAT("What Saathi saves: daily check-in notes, medicine timings, booked doctor visits, and emergency contacts.", "साथी क्या सहेजती है: दैनिक जाँच नोट्स, दवा समय, डॉक्टर बुकिंग और आपातकालीन संपर्क।", "সাথী যা সংরক্ষণ করে: দৈনিক খোঁজখবরের নোট, ওষুধের সময়, ডাক্তারের অ্যাপয়েন্টমেন্ট ও জরুরি যোগাযোগ।"),
    DPDP_WHERE("Where it lives: India region server. Your spoken audio is never saved; only short text notes are kept.", "डेटा कहाँ रहता है: भारत सर्वर में। आपकी आवाज़ की रिकॉर्डिंग कभी नहीं रखी जाती, केवल छोटे नोट्स सहेजे जाते हैं।", "তথ্য কোথায় থাকে: ভারতের সার্ভারে। আপনার কথার অডিও কখনোই রাখা হয় না, শুধু ছোট টেক্সট নোট থাকে।"),
    DPDP_AI("AI processors: Gemini and ElevenLabs turn your speech into actions without storing personal voice history.", "AI सेवा: Gemini और ElevenLabs बिना आवाज़ सहेजे आपकी बात को कार्य में बदलते हैं।", "AI প্রসেসিং: Gemini ও ElevenLabs আপনার কথা কাজে রূপান্তর করে, কিন্তু ভয়েস জমা রাখে না।"),
    ACCEPT_CONSENT("I Understand & Agree", "मैं समझती हूँ और सहमत हूँ", "আমি বুঝেছি এবং সম্মত"),
    CONSENT_ACCEPTED("Consent recorded", "सहमति दर्ज है", "সম্মতি সংরক্ষিত হয়েছে"),
    ASSISTED_CONSENT("Family member helped explain this", "परिवार के सदस्य ने समझाया", "পরিবারের সদস্য বুঝিয়ে দিয়েছেন"),
    SHARING_HEADER("What Family Can See", "परिवार क्या देख सकता है", "পরিবার যা দেখতে পাবে"),
    SHARE_MOOD("Daily Mood & Check-in", "दैनिक जाँच और मूड", "দৈনিক মন ও খোঁজখবর"),
    SHARE_MOOD_DESC("Sleep, pain, and how you felt today.", "नींद, दर्द और आज कैसा महसूस हुआ।", "ঘুম, ব্যথা ও আজ কেমন আছেন।"),
    SHARE_MEDS("Medicine Schedule & Doses", "दवा की सूची और समय", "ওষুধের তালিকা ও সময়"),
    SHARE_MEDS_DESC("Whether scheduled tablets were marked Taken or Later.", "दवा ली गई या बाद में टाली गई।", "সময়মতো ওষুধ খাওয়া হয়েছে কিনা।"),
    SHARE_APPTS("Booked Appointments", "डॉक्टर बुकिंग", "ডাক্তারের অ্যাপয়েন্টমেন্ট"),
    SHARE_APPTS_DESC("Doctor name, clinic, and appointment time.", "डॉक्टर का नाम, क्लिनिक और समय।", "ডাক্তারের নাম, ক্লিনিক ও সময়।"),
    SHARE_SOS("SOS Emergency Alert", "SOS आपातकालीन अलर्ट", "SOS জরুরি সতর্কতা"),
    SHARE_SOS_DESC("Immediately alerts your Care Circle with location.", "तुरंत आपके केयर सर्कल को सूचना भेजता है।", "জরুরি অবস্থায় সাথে সাথে পরিবারকে জানায়।"),
    ALWAYS_ACTIVE("Always Active", "हमेशा चालू", "সবসময় চালু"),
    DELETE_BTN("Delete all my health notes & history", "मेरे सभी स्वास्थ्य नोट्स हटाएँ", "আমার সব স্বাস্থ্য তথ্য মুছে ফেলুন"),
    DELETE_TITLE("Delete all health notes?", "क्या सभी स्वास्थ्य नोट्स हटा दें?", "সব স্বাস্থ্য নোট মুছে ফেলবেন?"),
    DELETE_BODY("This removes your saved check-in notes, privacy preferences, and local health history from this phone.", "इससे इस फ़ोन से आपके दैनिक नोट्स और निजता सेटिंग्स हट जाएँगी।", "এতে এই ফোন থেকে আপনার দৈনিক নোট ও গোপনীয়তা সেটিংস মুছে যাবে।"),
    DELETE_CONFIRM("Yes, delete everything", "हाँ, सब हटा दें", "হ্যাঁ, সব মুছে দিন"),
    CANCEL("Cancel", "रद्द करें", "বাতিল করুন"),
    DELETED_DONE("Local health notes and preferences were cleared.", "स्वास्थ्य नोट्स और सेटिंग्स हटा दी गईं।", "স্বাস্থ্য নোট ও সেটিংস মুছে ফেলা হয়েছে।"),

    // Medical ID (C5)
    MED_ID_TITLE("Emergency Medical ID", "आपातकालीन मेडिकल आईडी", "জরুরি মেডিকেল আইডি"),
    MED_ID_SUB("Available offline for doctors and paramedics.", "डॉक्टर और आपात सेवा के लिए बिना इंटरनेट भी उपलब्ध।", "ডাক্তার ও জরুরি কর্মীদের জন্য অফলাইনেও দেখা যাবে।"),
    READ_ALOUD("Read Aloud", "पढ़कर सुनाएँ", "পড়ে শোনাও"),
    EDIT("Edit", "बदलें", "সম্পাদনা"),
    SAVE("Save", "सहेजें", "সেভ করুন"),
    BLOOD_GROUP("Blood group", "ब्लड ग्रुप", "রক্তের গ্রুপ"),
    ALLERGIES("Allergies", "एलर्जी", "অ্যালার্জি"),
    CONDITIONS("Health conditions", "स्वास्थ्य स्थितियाँ", "স্বাস্থ্য সমস্যা"),
    REGULAR_MEDS("Regular medicines", "नियमित दवाइयाँ", "নিয়মিত ওষুধ"),
    EMERGENCY_CONTACT("Emergency contact", "आपातकालीन संपर्क", "জরুরি যোগাযোগ"),
    CALL_NOW("Call", "फ़ोन करें", "ফোন করুন"),

    // Accessibility Mode (C5)
    A11Y_TITLE("Assisted & Large Mode", "बड़ा अक्षर और सरल मोड", "সহজ ও বড় লেখা মোড"),
    A11Y_SUB("Extra-comfortable reading, slower voice, and gentle confirmations.", "बड़े अक्षर, धीमी आवाज़ और स्पष्ट पुष्टि।", "বড় অক্ষর, ধীর কথা ও নিশ্চিতকরণ।"),
    A11Y_XL("Extra-Large Text", "अतिरिक्त बड़ा अक्षर", "আরও বড় লেখা"),
    A11Y_XL_DESC("Increases button and reading sizes across pages.", "सभी पेजों पर अक्षर और बटन बड़े करता है।", "সব পেজে লেখা ও বোতাম আরও বড় করে।"),
    A11Y_SLOW("Slower Voice Replies", "धीमी और स्पष्ट आवाज़", "ধীরে কথা বলো"),
    A11Y_SLOW_DESC("Speaks instructions calmly at a slower pace.", "आराम से धीमी गति में बोलती है।", "ধীর ও স্পষ্ট গতিতে কথা বলে।"),
    A11Y_GENTLE("Gentle Confirmations", "स्पष्ट हाँ / ना पुष्टि", "সহজ হ্যাঁ/না যাচাই"),
    A11Y_GENTLE_DESC("Always repeats names and asks before saving.", "कुछ भी सेव करने से पहले दोबारा पूछती है।", "কোনো কিছু সেভ করার আগে দুবার জিজ্ঞেস করে।"),
    A11Y_GUARD("Prevent Accidental Taps", "गलती से टच रोकें", "ভুল চাপ এড়ান"),
    A11Y_GUARD_DESC("Ignores rapid double-taps on important buttons.", "गलती से दो बार दबने से बचाता है।", "হঠাৎ দুবার চাপ লেগে যাওয়া আটকায়।"),
    A11Y_PREVIEW("Sample reading card", "पढ़ने का नमूना कार्ड", "পড়ার নমুনা কার্ড"),
    A11Y_PREVIEW_BODY("“Good morning Kamala. Take Amlodipine 5 mg after breakfast.”", "“सुप्रभात कमला जी। नाश्ते के बाद Amlodipine 5 mg लें।”", "“সুপ্রভাত কমলা। সকালের খাবারের পর Amlodipine 5 mg খাবেন।”"),

    // Help & About (C5)
    HELP_TITLE("Help & Safety Guide", "मदद और सुरक्षा गाइड", "সাহায্য ও সুরক্ষা গাইড"),
    HELP_SUB("Three simple things Saathi does every day.", "तीन सरल काम जो साथी रोज़ करती है।", "প্রতিদিন সাথী যে তিনটি সহজ কাজ করে।"),
    HELP_STEP1_TITLE("1. Talk naturally in your language", "1. अपनी भाषा में आराम से बात करें", "১. নিজের ভাষায় সহজে কথা বলুন"),
    HELP_STEP1_BODY("Tap the mic and ask in Bangla, Hindi, or English to book a doctor, check medicines, or call family. Saathi always asks Yes/No before booking or ordering.", "बांग्ला, हिंदी या अंग्रेज़ी में बोलें। बुकिंग या ऑर्डर से पहले साथी हमेशा आपकी 'हाँ' लेती है।", "বাংলা, হিন্দি বা ইংরেজিতে কথা বলুন। বুকিং বা অর্ডারের আগে সাথী সবসময় আপনার 'হ্যাঁ' জেনে নেয়।"),
    HELP_STEP2_TITLE("2. Medicine reminders that ring", "2. समय पर दवा की घंटी", "২. সময়মতো ওষুধের অ্যালার্ম"),
    HELP_STEP2_BODY("Reminders ring at your scheduled dose time even if the app is closed. Tap Taken or Later.", "ऐप बंद होने पर भी दवा के समय घंटी बजती है। 'ले ली' या 'बाद में' दबाएँ।", "অ্যাপ বন্ধ থাকলেও ওষুধের সময় অ্যালার্ম বাজবে। খেয়েছি বা পরে চাপুন।"),
    HELP_STEP3_TITLE("3. Hold SOS for 3 seconds", "3. आपात में SOS 3 सेकंड दबाएँ", "৩. বিপদে SOS ৩ সেকেন্ড ধরে রাখুন"),
    HELP_STEP3_BODY("Holding the SOS bar dials your first family contact directly and sends an alert—even without internet or AI.", "SOS दबाए रखने पर सीधे परिवार को फ़ोन लगता है, इंटरनेट न होने पर भी।", "SOS বোতাম ৩ সেকেন্ড চেপে ধরলে সরাসরি পরিবারকে ফোন যায়—ইন্টারনেট না থাকলেও।"),
    DISCLAIMER_TITLE("Safety & Medical Disclaimer", "सुरक्षा और चिकित्सा सूचना", "সুরক্ষা ও চিকিৎসা সংক্রান্ত তথ্য"),
    DISCLAIMER_BODY("Saathi is not a doctor and never diagnoses or gives medical advice. Always consult your physician before changing any medicine or dose.", "साथी डॉक्टर नहीं है और कभी भी चिकित्सीय सलाह या दवा बदलने की राय नहीं देती।", "সাথী কোনো ডাক্তার নয় এবং কখনোই চিকিৎসা পরামর্শ বা ওষুধ পরিবর্তনের নির্দেশ দেয় না।"),
    APP_VERSION("Saathi Elder App · Version 0.1.0", "साथी एल्डर ऐप · संस्करण 0.1.0", "সাথী এল্ডার অ্যাপ · সংস্করণ ০.১.০");

    fun text(lang: Lang, vars: Map<String, String> = emptyMap()): String {
        var out = when (lang) {
            Lang.EN -> en
            Lang.HI -> hi
            Lang.BN -> bn
        }
        vars.forEach { (k, v) -> out = out.replace("{$k}", v) }
        return out
    }
}

enum class OemFamily { XIAOMI, REALME, VIVO, OPPO, SAMSUNG, GENERIC }

data class OemBatteryAdvice(val oem: OemFamily, val brandLabel: String, val stepsEn: String, val stepsHi: String, val stepsBn: String) {
    fun steps(lang: Lang): String = when (lang) {
        Lang.EN -> stepsEn
        Lang.HI -> stepsHi
        Lang.BN -> stepsBn
    }
}

/** Pure manufacturer classifier for Feature G5 (OEM battery killers). */
object OemBatteryGuide {
    fun classify(manufacturer: String): OemFamily {
        val m = manufacturer.trim().lowercase()
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemFamily.XIAOMI
            m.contains("realme") -> OemFamily.REALME
            m.contains("vivo") || m.contains("iqoo") -> OemFamily.VIVO
            m.contains("oppo") || m.contains("oneplus") -> OemFamily.OPPO
            m.contains("samsung") -> OemFamily.SAMSUNG
            else -> OemFamily.GENERIC
        }
    }

    fun adviceFor(manufacturer: String): OemBatteryAdvice = when (classify(manufacturer)) {
        OemFamily.XIAOMI -> OemBatteryAdvice(
            OemFamily.XIAOMI,
            "Xiaomi / Redmi / Poco",
            "Turn on Autostart and set Battery Saver to 'No restrictions' so medicine alarms always ring.",
            "Autostart चालू करें और Battery Saver को 'No restrictions' पर रखें।",
            "Autostart চালু করুন এবং Battery Saver-এ 'No restrictions' নির্বাচন করুন।",
        )
        OemFamily.REALME -> OemBatteryAdvice(
            OemFamily.REALME,
            "Realme",
            "Allow Background Activity and Auto-launch in App Management > Battery usage.",
            "App Management > Battery usage में Background Activity और Auto-launch चालू करें।",
            "App Management > Battery usage-এ Background Activity ও Auto-launch চালু রাখুন।",
        )
        OemFamily.VIVO -> OemBatteryAdvice(
            OemFamily.VIVO,
            "Vivo / iQOO",
            "Set Background power consumption to 'High background power usage' for Saathi.",
            "Saathi के लिए 'High background power usage' अनुमति दें।",
            "Saathi-র জন্য 'High background power usage' অনুমতি দিন।",
        )
        OemFamily.OPPO -> OemBatteryAdvice(
            OemFamily.OPPO,
            "Oppo / OnePlus",
            "Enable 'Allow background activity' and 'Allow auto-launch' in App Battery settings.",
            "App Battery सेटिंग में 'Allow background activity' चालू करें।",
            "App Battery সেটিংসে 'Allow background activity' চালু করুন।",
        )
        OemFamily.SAMSUNG -> OemBatteryAdvice(
            OemFamily.SAMSUNG,
            "Samsung",
            "Go to App Info > Battery and select 'Unrestricted' so alarms ring when locked.",
            "App Info > Battery में 'Unrestricted' चुनें ताकि लॉक स्क्रीन पर भी अलार्म बजे।",
            "App Info > Battery-তে গিয়ে 'Unrestricted' নির্বাচন করুন।",
        )
        OemFamily.GENERIC -> OemBatteryAdvice(
            OemFamily.GENERIC,
            "Android Battery",
            "Disable battery optimization for Saathi so medicine reminders stay reliable.",
            "दवा अलार्म समय पर बजने के लिए Saathi के लिए बैटरी ऑप्टिमाइज़ेशन बंद रखें।",
            "সঠিক সময়ে ওষুধের অ্যালার্মের জন্য Saathi-র ব্যাটারি সেভার বন্ধ রাখুন।",
        )
    }
}
