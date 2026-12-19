package com.mobismish.app.detect

import java.text.Normalizer

/**
 * Scam wording in English, Hindi, Tamil and Telugu. "latin" patterns also cover romanized text
 * (Hinglish, Tanglish, Tenglish). Patterns are matched against text cleaned by [clean].
 */
object ScamPhrases {
    private val invisible = Regex("[\\u200B-\\u200F\\u2060\\uFEFF\\u00AD]")
    private val spaces = Regex("\\s+")

    /**
     * Same letters, same form: undoes "fancy" Unicode letters and removes invisible characters that
     * scammers insert to split words.
     */
    fun clean(text: String): String =
        unify(text).lowercase().replace('’', '\'').replace(spaces, " ").trim()

    private fun unify(text: String) =
        Normalizer.normalize(text, Normalizer.Form.NFKC).replace(invisible, "")

    /** Whole words only. */
    private fun latin(vararg patterns: String) =
        Regex("(?<![a-z0-9])(?:${patterns.joinToString("|")})(?![a-z0-9])")

    /** Anywhere in a word, because Indian languages add endings to words. */
    private fun indic(vararg patterns: String) = Regex(unify(patterns.joinToString("|")))

    private const val MOBILE = "(?<!\\d)(?:\\+?91[- ]?)?[6-9]\\d{4}[- ]?\\d{5}(?!\\d)"

    val bySignal: Map<Signal, List<Regex>> = mapOf(
        Signal.ASKS_FOR_SECRET to listOf(
            latin(
                "(?:share|send|tell|give|forward|reply with|submit|bhejo|bhejen|batao)\\b.{0,30}\\b" +
                    "(?:otp|(?:upi |atm )?pin(?! ?code)|cvv|password|card (?:number|details))",
                "(?:otp|(?:upi |atm )pin|cvv|password|card (?:number|details))\\b.{0,30}\\b" +
                    "(?:share|send|bhejo|bhejen|bhej|batao|bataye|bataiye|bataen|sollunga|anuppunga|" +
                    "kudunga|cheppandi|pampandi|ivvandi)",
            ),
            indic(
                "(?:ओटीपी|otp|पिन नंबर|सीवीवी|पासवर्ड).{0,30}(?:भेजें|भेजो|बताएं|बताओ|बताइए|साझा करें|शेयर करें)",
                "(?:ஓடிபி|ஒடிபி|otp|பின் நம்பர்|பின் எண்|கடவுச்சொல்|cvv).{0,30}" +
                    "(?:அனுப்ப|சொல்லுங்க|பகிரவும்|பகிருங்கள்|தெரிவிக்க|கொடுங்க)",
                "(?:ఓటీపీ|ఓటిపి|otp|పిన్ నంబర్|పాస్వర్డ్|cvv).{0,30}(?:పంపండి|చెప్పండి|షేర్ చేయండి|పంచుకోండి|ఇవ్వండి)",
            ),
        ),
        Signal.REMOTE_APP to listOf(
            latin(
                "any ?desk", "team ?viewer", "quick ?support", "rust ?desk", "screen ?shar(?:e|ing) app",
                "(?:install|download)\\b.{0,30}\\bapk", "apk (?:file|download|install)",
            ),
        ),
        Signal.LEGAL_THREAT to listOf(
            latin(
                "arrest warrant", "digital arrest",
                "(?:cbi|police|customs|narcotics|ncb|court|cyber ?crime)\\b.{0,50}\\b" +
                    "(?:case|arrest(?:ed)?|warrant|legal action|fir|seized|summons?)",
                "legal action\\b.{0,30}\\b(?:taken|against)",
                "(?:parcel|package|courier)\\b.{0,50}\\b(?:illegal|drugs|seized)",
                "giraftar\\w*", "kaithu sei\\w*",
            ),
            indic(
                "गिरफ़?्तार", "वारंट", "कानूनी कार्रवाई", "पुलिस.{0,30}(?:केस|मामला)",
                "கைது", "வாரண்ட்", "சட்ட நடவடிக்கை", "டிஜிட்டல் அரெஸ்ட்",
                "అరెస్ట్", "వారెంట్", "చట్టపరమైన చర్య",
            ),
        ),
        Signal.PRIZE to listOf(
            latin(
                "you(?:'ve| have)? won(?!'t)", "lucky (?:draw|winner)", "lottery", "jackpot",
                "claim your (?:prize|reward|gift)", "selected as (?:a |the )?winner",
                "ina+m (?:jeet\\w*|mila)", "parisu (?:vizhund\\w*|kidaith\\w*|kidaich\\w*)",
                "bahumathi (?:gelich\\w*|vachi\\w*)",
            ),
            indic(
                "लॉटरी", "लकी ड्रा", "इनाम.{0,20}(?:जीत|मिल)",
                "லாட்டரி", "பரிசு.{0,20}(?:வென்ற|விழுந்|கிடைத்)", "அதிர்ஷ்டசாலி",
                "లాటరీ", "లక్కీ డ్రా", "బహుమతి.{0,20}(?:గెలు|వచ్చ)",
            ),
        ),
        Signal.ACCOUNT_THREAT to listOf(
            latin(
                "(?:account|a/c|acct|card|sim|upi|wallet|yono|net ?banking|khata|kanakku|khatha)\\b" +
                    ".{0,50}\\b(?:block(?:ed)?|suspend(?:ed)?|deactivat(?:e|ed)|frozen|closed|" +
                    "band (?:ho|kar)\\w*|mudakk?\\w*)",
            ),
            indic(
                "(?:खाता|खाते|अकाउंट|कार्ड|सिम).{0,40}(?:बंद|ब्लॉक|निलंबित)",
                "(?:கணக்கு|கார்டு|சிம்|அட்டை).{0,40}(?:முடக்க|பிளாக்|நிறுத்த|தடை)",
                "(?:ఖాతా|అకౌంట్|కార్డ్|సిమ్).{0,40}(?:బ్లాక్|నిలిపి|మూసి|స్తంభ|నిలిచి)",
            ),
        ),
        Signal.UTILITY_THREAT to listOf(
            latin(
                "(?:electricity|power|current|light|bijli|eb|gas|water)\\b.{0,60}\\b" +
                    "(?:disconnect(?:ed|ion)?|(?:will|to) be cut|cut off|ka(?:a)?t (?:di )?jayeg[ai]|" +
                    "thundik\\w*|cut aagi\\w*|cut chest\\w*)",
            ),
            indic(
                "बिजली.{0,40}(?:काट|कट जाए)",
                "(?:மின்சார|மின் ?இணைப்பு|கரண்ட்).{0,40}(?:துண்டிக்க|நிறுத்த)",
                "(?:విద్యుత్|కరెంట్|కరెంటు).{0,40}(?:నిలిపివే|కట్ చే|తొలగి)",
            ),
        ),
        Signal.EASY_MONEY_JOB to listOf(
            latin(
                "part[- ]?time (?:job|work|income)",
                "work from home\\b.{0,60}\\b(?:earn|salary|job|income|rs)",
                "(?:earn|kama(?:o|ye|iye|en)|sambh?adi\\w*|sampadin\\w*)\\b.{0,30}" +
                    "\\b(?:per day|daily|day|roz|rozana|weekly|week)",
                "(?:daily|rozana|roz|dh?inamum|rojuki)\\b.{0,25}\\b(?:earn|income|kama\\w*|sambh?adi\\w*|sampadin\\w*)",
                "ghar baithe\\b.{0,20}\\b(?:kama\\w*|paise)",
                "like (?:youtube )?videos\\b.{0,30}\\b(?:earn|rs|paid)",
            ),
            indic(
                "(?:घर बैठे|रोज|प्रतिदिन).{0,30}कमा", "पार्ट ?टाइम (?:जॉब|नौकरी|काम)",
                "(?:தினமும்|வீட்டில் இருந்தே|வீட்டிலிருந்தே).{0,40}(?:சம்பாதி|வருமானம்)", "பகுதி ?நேர வேலை",
                "(?:రోజుకు|ఇంటి నుండి|ఇంటి నుంచి|ప్రతిరోజూ).{0,40}సంపాది", "పార్ట్ ?టైమ్ (?:జాబ్|ఉద్యోగం)",
            ),
        ),
        Signal.INVESTMENT to listOf(
            latin(
                "guaranteed (?:returns?|profits?)", "double your money",
                "(?:stock|share market|crypto|trading|ipo)\\b.{0,40}\\b" +
                    "(?:tips|guaranteed|profits?|vip group|whatsapp group)",
                "paisa (?:double|dugna)", "panam irattippu",
            ),
            indic(
                "पैसा.{0,10}(?:डबल|दोगुना)", "गारंटी.{0,10}(?:रिटर्न|मुनाफा)",
                "பணம்.{0,15}இரட்டிப்பு", "உத்தரவாத.{0,15}லாபம்",
                "డబ్బు.{0,15}(?:రెట్టింపు|డబుల్)",
            ),
        ),
        Signal.KYC_UPDATE to listOf(
            latin(
                "(?:update|complete|verify|pending|submit|upload|link)\\b.{0,30}\\b(?:kyc|pan(?: card)?|aadhaa?r)",
                "(?:k\\W?y\\W?c|pan card|aadhaa?r)\\b.{0,40}\\b(?:update|expired?|pending|verify|verification|" +
                    "suspended|incomplete|not updated)",
            ),
            indic(
                "(?:केवाईसी|kyc|पैन कार्ड|आधार).{0,40}(?:अपडेट|सत्यापित|समाप्त|पूरा|लिंक)",
                "(?:கேஒய்சி|kyc|பான் கார்டு|ஆதார்).{0,40}(?:புதுப்பி|அப்டேட்|சரிபார்|காலாவதி|இணைக்க)",
                "(?:కేవైసీ|kyc|పాన్ కార్డ్|ఆధార్).{0,40}(?:అప్డేట్|నవీకరి|ధృవీకరి|గడువు|లింక్)",
            ),
        ),
        Signal.PARCEL_PROBLEM to listOf(
            latin(
                "(?:parcel|package|shipment|courier|delivery)\\b.{0,60}\\b" +
                    "(?:(?:incomplete|wrong|update|confirm|incorrect)\\b.{0,15}\\baddress|" +
                    "could not be delivered|undeliver\\w*|on hold|re-?deliver\\w*)",
            ),
            indic(
                "(?:पार्सल|पैकेज|कूरियर).{0,40}(?:पता|रोक|असफल)",
                "(?:பார்சல்|கூரியர்).{0,40}(?:முகவரி|நிறுத்த|தோல்வி)",
                "(?:పార్సిల్|పార్శిల్|కొరియర్).{0,40}(?:చిరునామా|అడ్రస్|నిలిచి|విఫల)",
            ),
        ),
        Signal.REFUND to listOf(
            latin(
                "(?:refund|cashback|subsidy)\\b.{0,50}\\b(?:approved|claim|pending)",
                "reward points?\\b.{0,50}\\b(?:expir\\w*|redeem)",
                "(?:claim|redeem)\\b.{0,30}\\b(?:refund|cashback|points)",
            ),
            indic(
                "(?:रिफंड|कैशबैक|सब्सिडी).{0,40}(?:क्लेम|प्राप्त करें|मंजूर)",
                "(?:ரீஃபண்ட்|கேஷ்பேக்|மானியம்).{0,40}(?:பெற|கிளைம்)",
                "(?:రీఫండ్|క్యాష్బ్యాక్|సబ్సిడీ).{0,40}(?:పొంద|క్లెయిమ్)",
            ),
        ),
        Signal.LOAN to listOf(
            latin(
                "(?:instant|pre-?approved|urgent) (?:personal )?loan",
                "loan\\b.{0,30}\\b(?:approved|without documents|no cibil)", "(?:turant|udane|ventane) loan",
            ),
            indic(
                "लोन.{0,30}(?:मंजूर|तुरंत|अप्रूव)", "तुरंत लोन",
                "உடனடி.{0,10}(?:கடன்|லோன்)", "(?:తక్షణ|వెంటనే).{0,10}(?:లోన్|రుణ)",
            ),
        ),
        Signal.URGENCY to listOf(
            latin(
                "immediately", "urgent(?:ly)?", "within \\d+ ?(?:hours?|hrs?|minutes?|mins?)", "tonight",
                "last (?:chance|warning)", "today only", "final (?:notice|reminder|warning)",
                "turant", "aaj (?:hi|raat)", "udane", "udanadiya\\w*", "ventane", "ippude",
            ),
            indic(
                "तुरंत", "आज रात", "अंतिम (?:चेतावनी|सूचना)", "घंटे (?:में|के भीतर|के अंदर)",
                "உடனடியாக", "உடனே", "இன்று இரவு", "மணி ?நேரத்தி",
                "వెంటనే", "తక్షణమే", "ఈరోజు రాత్రి", "గంటల్లో",
            ),
        ),
        Signal.CALL_NUMBER to listOf(
            Regex("(?<![a-z])(?:call|contact|whatsapp|dial|phone)(?![a-z]).{0,40}?$MOBILE"),
            Regex("(?:कॉल|संपर्क|அழைக்க|தொடர்பு|కాల్|సంప్రదించ).{0,40}?$MOBILE"),
            Regex("$MOBILE.{0,20}?(?:कॉल|संपर्क|அழைக்க|தொடர்பு|కాల్|సంప్రదించ|call)"),
        ),
    )

    /** Banks, utilities and authorities that do not write from a personal mobile number. */
    val organisation = listOf(
        latin(
            "bank", "sbi", "yono", "hdfc", "icici", "kotak", "pnb", "rbi", "paytm", "phonepe", "google pay",
            "k\\W?y\\W?c", "aadhaa?r", "electricity", "eb office", "tneb", "tangedco", "bescom", "bijli",
            "income tax", "customs", "cbi", "police", "courier", "fedex", "dhl", "india post", "amazon",
            "flipkart", "kbc", "trai", "jio", "airtel", "customer care", "e-?challan",
        ),
        indic(
            "बैंक", "बिजली", "पुलिस", "सीबीआई", "आधार", "केवाईसी", "आयकर",
            "வங்கி", "மின்சார", "மின் ?இணைப்பு", "காவல்", "போலீஸ்", "ஆதார்", "சுங்க",
            "బ్యాంక్", "విద్యుత్", "కరెంట్", "పోలీస్", "ఆధార్", "కస్టమ్స్",
        ),
    )

    /**
     * Honest bank messages say "do NOT share your OTP". These clauses are removed before looking
     * for a request to share one.
     */
    /** Sentences that warn about scams, as banks and shops send. Their words are not a scam. */
    val safetyTips = listOf(
        Regex(
            "[^.!]*(?<![a-z])(?:will never|never (?:ask|call|request|send|message)|" +
                "beware of|be aware of)(?![a-z])[^.!]*",
        ),
        indic("[^।.!]*कभी (?:भी )?नहीं (?:मांग|पूछ|कॉल)[^।.!]*"),
    )

    /** An OTP given to the delivery person at the door is how cash-on-delivery works. */
    val deliveryCode = listOf(
        Regex("[^.!]*delivery (?:boy|person|agent|executive|partner|associate)[^.!]*"),
        indic("[^।.!]*डिलीवरी (?:बॉय|पार्टनर|एजेंट)[^।.!]*"),
    )

    /** "Your card was blocked at your request" is a confirmation, not a threat. */
    val atYourRequest = listOf(
        Regex("[^.!]*(?:as per|on|at) your request[^.!]*"),
        indic(
            "[^।.!]*आपके अनुरोध (?:पर|के अनुसार)[^।.!]*",
            "[^.!]*உங்கள் கோரிக்கையின் ?படி[^.!]*",
            "[^.!]*మీ (?:అభ్యర్థన|విన్నపం) (?:మేరకు|ప్రకారం)[^.!]*",
        ),
    )

    /** Honest reminders point to the branch or the official app. */
    val officialChannel = listOf(
        Regex("(?<![a-z])(?:home )?branch(?![a-z])|official (?:mobile )?app"),
        indic("शाखा|ब्रांच|கிளை|బ్రాంచ్|శాఖ"),
    )

    val warningNotToShare = listOf(
        Regex(
            "(?<![a-z])(?:do not|don't|dont|never|not to) (?:[a-z]+ ){0,2}?" +
                "(?:share|disclose|reveal|tell|give|send|forward)(?![a-z])[^.!]*",
        ),
        Regex("[^.!]*(?<![a-z])(?:share|bataye?n?|batana) (?:na|mat|nahi)(?![a-z])[^.!]*"),
        // Bengali and Marathi typed in English letters.
        Regex("[^.!]*share (?:korben|korbe|korbo) na[^.!]*|[^.!]*share karu (?:naka|nako)[^.!]*"),
        Regex(
            "[^.!]*share (?:pannath\\w*|pannadh\\w*|panna ?vend\\w*|cheyakandi|cheyoddu|cheyavaddu)[^.!]*",
        ),
        indic(
            "[^।.!]*(?:साझा|शेयर|बताएं) (?:न|ना|मत|नहीं)(?: |\$)[^।.!]*",
            "[^।.!]* (?:न|ना|मत) (?:बताएं|बताए|साझा|शेयर|दें)[^।.!]*",
            "[^.!]*(?:பகிர ?வேண்டாம்|பகிராதீர்கள்|பகிரக்கூடாது|சொல்ல ?வேண்டாம்|கொடுக்க ?வேண்டாம்)[^.!]*",
            "[^.!]*(?:షేర్ చేయవద్దు|షేర్ చేయకండి|పంచుకోవద్దు|పంచుకోకండి|చెప్పవద్దు|చెప్పకండి|ఇవ్వవద్దు)[^.!]*",
        ),
    )
}
