package com.mobismish.app.detect

/** Finds web links in a message and says what is wrong with them, if anything. */
object Links {
    private const val BARE_TLDS =
        "com|in|org|net|co|io|me|ly|gl|gd|gy|to|xyz|top|click|icu|vip|cc|buzz|live|online|site|" +
            "shop|store|club|info|link|work|life|fun|win|pw|tk|ml|ga|cf|gq|app|dev|bank|sbi"

    // Either starts with http/www, or is a bare domain such as "bit.ly/abc" in lower case. The
    // lower case rule avoids reading "...your account.In case of" as a link.
    private val link = Regex(
        "(?:[hH][tT][tT][pP][sS]?://|[wW][wW][wW]\\.)[^\\s<>\"']+" +
            "|(?<![@\\w.-])(?:[A-Za-z0-9-]+\\.)+(?:$BARE_TLDS)(?![\\w-])(?:/[^\\s<>\"']*)?",
    )

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "goo.gl", "t.co", "is.gd", "cutt.ly", "rb.gy", "ow.ly", "shorturl.at",
        "tiny.cc", "rebrand.ly", "t.ly", "v.gd", "s.id", "bitly.ws", "short.gy", "surl.li", "qrco.de",
    )
    private val chatHosts = setOf("wa.me", "t.me", "chat.whatsapp.com", "api.whatsapp.com", "telegram.me")
    private val riskyEndings = setOf(
        "xyz", "top", "click", "icu", "vip", "cc", "buzz", "live", "online", "site", "shop", "store",
        "club", "link", "work", "life", "fun", "win", "pw", "tk", "ml", "ga", "cf", "gq",
    )

    /** Endings that only banks or the government can register. */
    private val restrictedEndings = listOf(".bank.in", ".gov.in", ".nic.in", ".sbi")
    private val officialDomains = setOf(
        "sbi.co.in", "onlinesbi.com", "sbicard.com", "hdfcbank.com", "hdfcbk.io", "icicibank.com",
        "axisbank.com", "kotak.com", "pnbindia.in", "canarabank.com", "indianbank.in", "iob.in",
        "bankofbaroda.in", "unionbankofindia.co.in", "idfcfirstbank.com", "yesbank.in",
        "paytm.com", "paytm.me", "p-y.tm", "phonepe.com", "phon.pe", "google.com", "gpay.app",
        "amazon.in", "amazon.com", "amazon.jobs", "amzn.in", "amzn.to", "flipkart.com", "fkrt.it",
        "irctc.co.in", "licindia.in", "netflix.com",
        // Mobile operators and their own apps, whose names would otherwise look like copies.
        "jio.com", "jiocinema.com", "jiohotstar.com", "jiosaavn.com", "jiomart.com", "jiotv.com",
        "jiogames.com", "jiobp.com", "ajio.com", "hotstar.com", "airtel.in", "airtel.com",
        "airtelxstream.in", "myvi.in", "bsnl.co.in",
        "whatsapp.com", "npci.org.in", "fedex.com", "dhl.com", "bluedart.com", "delhivery.com",
    )

    // Brands copied by scam sites. Long names are matched anywhere in the address; short ones only
    // at the start or end of a word, because "sbi" or "lic" also occur inside ordinary words.
    private val longBrands = listOf(
        "hdfc", "icici", "axisbank", "kotak", "canarabank", "paytm", "phonepe", "amazon", "flipkart",
        "indiapost", "aadhaar", "aadhar", "uidai", "epfo", "incometax", "parivahan", "echallan",
        "fastag", "irctc", "netflix", "whatsapp", "bluedart", "fedex",
    )
    private val shortBrands = listOf("sbi", "yono", "pnb", "jio", "airtel")
    private val wholeWordBrands = setOf("lic", "rbi", "npci", "upi", "kyc")

    /** Accented, Greek and Cyrillic letters, some of which look exactly like English ones. */
    private val foreignLetters = '\u0080'..'\u052F'

    /** Digits and letter pairs used in place of similar-looking letters, as in "amaz0n". */
    private val lookalikes = listOf(
        "rn" to "m", "vv" to "w", "0" to "o", "1" to "l", "3" to "e", "4" to "a", "5" to "s", "7" to "t",
    )

    private val ipAddress = Regex("\\d{1,3}(?:\\.\\d{1,3}){3}")
    private val secondLevel = setOf("co", "gov", "nic", "net", "org", "ac", "bank", "gen", "firm", "ind", "com")

    fun find(text: String): List<String> = spans(text).map { it.second }.distinct()

    /** Each link and where it is in the text, so the screen can make it tappable. */
    fun spans(text: String): List<Pair<IntRange, String>> =
        link.findAll(text).map { match ->
            val value = match.value.trimEnd('.', ',', ')', ';', ':', '!', '?', '।')
            match.range.first until match.range.first + value.length to value
        }.toList()

    /** The address a browser needs: "bit.ly/a" becomes "https://bit.ly/a". */
    fun openable(link: String): String =
        if (link.contains("://")) link else "https://$link"

    /** The site the link really goes to, as shown to the user before opening it. */
    fun host(link: String): String =
        link.lowercase().substringAfter("://").substringBefore('/').substringBefore('?')
            .substringBefore('#').substringAfterLast('@').substringBefore(':').removePrefix("www.")

    /** The worst problem with this link, or null if it goes to a known official site. */
    fun inspect(link: String): Signal? {
        val address = link.lowercase().substringAfter("://")
        // In "https://sbi.co.in@evil.com" the real host is the part after '@'.
        val host = address.substringBefore('/').substringBefore('?').substringBefore('#')
            .substringAfterLast('@').substringBefore(':').removePrefix("www.")
        val path = address.substringAfter('/', "").substringBefore('?')
        val domain = registeredDomain(host)
        val official = domain in officialDomains || restrictedEndings.any { host.endsWith(it) }
        return when {
            path.endsWith(".apk") -> Signal.APK_LINK
            host in chatHosts -> Signal.CHAT_LINK
            official -> null
            ipAddress.matches(host) || "xn--" in host || host.any { it in foreignLetters } ||
                '@' in address.substringBefore('/') ->
                Signal.HIDDEN_ADDRESS_LINK
            copiesBrand(host) -> Signal.LOOKALIKE_LINK
            domain in shorteners -> Signal.SHORT_LINK
            host.substringAfterLast('.') in riskyEndings -> Signal.RISKY_LINK
            else -> Signal.UNKNOWN_LINK
        }
    }

    private fun copiesBrand(host: String): Boolean {
        val words = host.split('.', '-')
        return longBrands.any { it in host } || words.any(::misspellsBrand) ||
            words.any { word ->
                word in wholeWordBrands ||
                    shortBrands.any { word.startsWith(it) || word.endsWith(it) }
            }
    }

    /** True for "amaz0n" and "paytrn" (swapped shapes) and "flipkrt" (one letter wrong). */
    private fun misspellsBrand(word: String): Boolean {
        val shape = shapeOf(word)
        return longBrands.any { brand ->
            shapeOf(brand) in shape ||
                // Short names are skipped: too many ordinary words are one letter away from them.
                (brand.length >= 6 && oneLetterApart(word, brand))
        }
    }

    private fun shapeOf(word: String): String =
        lookalikes.fold(word) { text, (from, to) -> text.replace(from, to) }

    /** One letter changed, added or left out, or two neighbours swapped. */
    private fun oneLetterApart(a: String, b: String): Boolean {
        val start = a.commonPrefixWith(b).length
        val restA = a.substring(start)
        val restB = b.substring(start)
        return when (a.length - b.length) {
            0 -> restA.drop(1) == restB.drop(1) ||
                (restA.length >= 2 && restA[0] == restB[1] && restA[1] == restB[0] &&
                    restA.drop(2) == restB.drop(2))
            1 -> restA.drop(1) == restB
            -1 -> restA == restB.drop(1)
            else -> false
        }
    }

    private fun registeredDomain(host: String): String {
        val labels = host.split('.')
        val size = if (labels.size > 2 && labels[labels.size - 2] in secondLevel) 3 else 2
        return labels.takeLast(size).joinToString(".")
    }
}
