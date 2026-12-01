package app.kuvo

/**
 * Turns Urdu (Arabic script) and Hindi (Devanagari) text into Roman letters ("Roman Urdu").
 * Speech models write Urdu and Hindi in their own scripts; most creators want Roman captions.
 * Approximate by design: common words come from a dictionary, the rest from letter rules.
 */
object RomanUrdu {
    private val words: Map<String, String> = mapOf(
        "میں" to "main", "ہے" to "hai", "ہیں" to "hain", "کی" to "ki", "کے" to "ke", "کا" to "ka", "کو" to "ko",
        "سے" to "se", "نے" to "ne", "پر" to "par", "اور" to "aur", "یہ" to "yeh", "وہ" to "woh", "ہم" to "hum",
        "تم" to "tum", "آپ" to "aap", "میرا" to "mera", "میری" to "meri", "میرے" to "mere", "تمہارا" to "tumhara",
        "تمہاری" to "tumhari", "ہمارا" to "hamara", "ہماری" to "hamari", "آپکا" to "aapka", "آپ کا" to "aap ka",
        "کیا" to "kya", "کیوں" to "kyun", "کیسے" to "kaise", "کب" to "kab", "کہاں" to "kahan", "کون" to "kaun",
        "نہیں" to "nahi", "ہاں" to "haan", "بھی" to "bhi", "تو" to "to", "لیکن" to "lekin", "مگر" to "magar",
        "اگر" to "agar", "جب" to "jab", "تب" to "tab", "ابھی" to "abhi", "آج" to "aaj", "کل" to "kal",
        "بہت" to "bohat", "اچھا" to "acha", "اچھی" to "achi", "اچھے" to "ache", "برا" to "bura", "ساتھ" to "saath",
        "لیے" to "liye", "لئے" to "liye", "ہوا" to "hua", "ہوتا" to "hota", "ہوتی" to "hoti", "ہو" to "ho",
        "تھا" to "tha", "تھی" to "thi", "تھے" to "the", "گا" to "ga", "گی" to "gi", "گے" to "ge", "کر" to "kar",
        "کرنا" to "karna", "کرو" to "karo", "کریں" to "karein", "کرتا" to "karta", "کرتی" to "karti",
        "دیکھو" to "dekho", "دیکھیں" to "dekhein", "سنو" to "suno", "بات" to "baat", "دوست" to "dost",
        "ویڈیو" to "video", "لوگ" to "log", "وقت" to "waqt", "دن" to "din", "رات" to "raat", "پہلے" to "pehle",
        "بعد" to "baad", "ایک" to "ek", "دو" to "do", "تین" to "teen", "چار" to "chaar", "پانچ" to "paanch",
        "چھ" to "chhe", "سات" to "saat", "آٹھ" to "aath", "نو" to "nau", "دس" to "das", "سب" to "sab",
        "کچھ" to "kuch", "کوئی" to "koi", "جو" to "jo", "جس" to "jis", "اس" to "is", "اُس" to "us", "ان" to "in",
        "اب" to "ab", "پھر" to "phir", "یہاں" to "yahan", "وہاں" to "wahan", "اچھا" to "acha", "ٹھیک" to "theek",
        "جی" to "ji", "یار" to "yaar", "بھائی" to "bhai", "بہن" to "behan", "ماں" to "maa", "باپ" to "baap",
        "گھر" to "ghar", "کام" to "kaam", "پیسے" to "paise", "زندگی" to "zindagi", "محبت" to "mohabbat",
        "دل" to "dil", "نام" to "naam", "سوال" to "sawal", "جواب" to "jawab", "سیکھو" to "seekho",
        "بنانا" to "banana", "بناؤ" to "banao", "بتاؤ" to "batao", "بتاتا" to "bataata", "چاہیے" to "chahiye",
        "چاہتا" to "chahta", "چاہتی" to "chahti", "سکتا" to "sakta", "سکتی" to "sakti", "سکتے" to "sakte",
        "رہا" to "raha", "رہی" to "rahi", "رہے" to "rahe", "والا" to "wala", "والی" to "wali", "والے" to "wale",
        "جانا" to "jana", "آنا" to "aana", "دینا" to "dena", "لینا" to "lena", "ہونا" to "hona",
        "سمجھ" to "samajh", "اللہ" to "Allah", "السلام" to "Assalam", "علیکم" to "alaikum", "شکریہ" to "shukriya",
        "مبارک" to "mubarak", "کمپیوٹر" to "computer", "موبائل" to "mobile", "فون" to "phone", "انٹرنیٹ" to "internet",
        "ایپ" to "app", "کیپشن" to "caption", "ایڈیٹنگ" to "editing", "سبسکرائب" to "subscribe", "چینل" to "channel",
        "لائک" to "like", "شیئر" to "share", "کمنٹ" to "comment", "فالو" to "follow", "ٹپس" to "tips",
        "آئیڈیا" to "idea", "پروجیکٹ" to "project", "ہوں" to "hoon", "تمہیں" to "tumhein", "مجھے" to "mujhe",
        "تمہارے" to "tumhare", "ہمیں" to "humein", "انہیں" to "unhein", "اسے" to "ise", "اپنا" to "apna",
        "اپنی" to "apni", "اپنے" to "apne", "حال" to "haal", "کتنا" to "kitna", "کتنی" to "kitni", "ایسا" to "aisa",
        "ایسے" to "aise", "جیسے" to "jaise", "کیونکہ" to "kyunke", "تاکہ" to "taake", "یعنی" to "yaani", "خوش" to "khush", "دنیا" to "duniya", "سچ" to "sach", "جھوٹ" to "jhoot",
    )

    private val urduLetters: Map<Char, String> = mapOf(
        'ب' to "b", 'پ' to "p", 'ت' to "t", 'ٹ' to "t", 'ث' to "s", 'ج' to "j", 'چ' to "ch", 'ح' to "h",
        'خ' to "kh", 'د' to "d", 'ڈ' to "d", 'ذ' to "z", 'ر' to "r", 'ڑ' to "r", 'ز' to "z", 'ژ' to "zh",
        'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "z", 'ط' to "t", 'ظ' to "z", 'غ' to "gh", 'ف' to "f",
        'ق' to "q", 'ک' to "k", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ں' to "n", 'ہ' to "h",
        'ھ' to "h", 'ء' to "", 'ع' to "a", 'ۃ' to "t", 'ة' to "t", '‌' to "", '‍' to "",
    )
    private const val ALIF = 'ا'
    private val vowelsRoman = setOf('a', 'e', 'i', 'o', 'u')
    private val marks = setOf('ً', 'ٌ', 'ٍ', 'َ', 'ُ', 'ِ', 'ّ', 'ْ', 'ٰ')

    private val devVowels = mapOf('अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo", 'ए' to "e",
        'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o", 'ऋ' to "ri")
    private val devMatras = mapOf('ा' to "aa", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "oo", 'े' to "e", 'ै' to "ai",
        'ो' to "o", 'ौ' to "au", 'ॉ' to "o", 'ृ' to "ri")
    private val devCons = mapOf('क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n", 'च' to "ch", 'छ' to "chh",
        'ज' to "j", 'झ' to "jh", 'ञ' to "n", 'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n", 'त' to "t",
        'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n", 'प' to "p", 'फ' to "f", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "w", 'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h", 'ळ' to "l")
    private val nukta = mapOf('क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z", 'ड' to "r", 'ढ' to "rh", 'फ' to "f")
    private const val VIRAMA = '्'

    fun isUrdu(c: Char) = c !in "\u060C\u061B\u061F\u06D4" && (c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFF')
    fun isDevanagari(c: Char) = c in 'ऀ'..'ॿ'

    /** Converts every Urdu or Hindi run in [text]; Latin text, numbers and punctuation stay as they are. */
    fun convert(text: String): String {
        if (text.none { isUrdu(it) || isDevanagari(it) }) return text
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                isUrdu(c) -> { val j = run(text, i, ::isUrdu); out.append(urduWord(text.substring(i, j))); i = j }
                isDevanagari(c) -> { val j = run(text, i, ::isDevanagari); out.append(hindiWord(text.substring(i, j))); i = j }
                c == '،' -> { out.append(','); i++ }
                c == '؟' -> { out.append('?'); i++ }
                c == '۔' -> { out.append('.'); i++ }
                c == '।' -> { out.append('.'); i++ }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }

    private fun run(text: String, from: Int, pred: (Char) -> Boolean): Int {
        var j = from
        while (j < text.length && (pred(text[j]) || text[j] in marks || text[j] == '‌' || text[j] == '‍')) j++
        return j
    }

    private fun clean(word: String) = word.filter { it !in marks && it != 'ـ' }

    fun urduWord(raw: String): String {
        val w = clean(raw)
        words[w]?.let { return it }
        val digits = w.map { digit(it) }
        if (digits.all { it != null }) return digits.joinToString("")
        val sb = StringBuilder()
        for ((i, c) in w.withIndex()) {
            val prevRoman = sb.lastOrNull()
            val next = w.getOrNull(i + 1)
            when {
                c == 'آ' -> sb.append("aa")
                c == ALIF -> if (i == 0) sb.append('a') else if (prevRoman != 'a') sb.append('a')
                c == 'و' -> sb.append(if (i == 0 || next == null) (if (next == null) "o" else "w") else if (next == ALIF) "w" else "o")
                c == 'ی' || c == 'ي' -> sb.append(if (next == null) "i" else if (i == 0 || next == ALIF) "y" else "i")
                c == 'ے' || c == 'ۓ' -> sb.append("e")
                c == 'ئ' -> sb.append("e")
                c == 'ہ' && next == null && sb.lastOrNull() in vowelsRoman -> sb.append("")
                else -> sb.append(urduLetters[c] ?: digit(c) ?: c.toString())
            }
        }
        return squeeze(sb.toString())
    }

    /** Urdu skips short vowels: add an "a" between two consonants so the word can be read. */
    private fun squeeze(s: String): String {
        val sb = StringBuilder()
        var run = 0
        for ((i, ch) in s.withIndex()) {
            val vowel = ch in vowelsRoman
            if (!vowel && ch.isLetter()) {
                run++
                val pair = ch == 'h' && sb.isNotEmpty() && sb.last() in "ckgstdz"
                if (run >= 2 && !pair && i < s.length - 0 && !(s.getOrNull(i - 1)?.let { prevDigraph(s, i) } ?: false) && i != s.length - 1) {
                    sb.append('a'); run = 1
                }
            } else run = 0
            sb.append(ch)
        }
        return sb.toString()
    }

    private fun prevDigraph(s: String, i: Int): Boolean {
        val pair = "" + s[i - 1] + s[i]
        return pair in setOf("kh", "gh", "sh", "ch", "zh", "th", "ph", "bh", "dh", "jh", "rh")
    }

    private fun digit(c: Char): String? = when (c) {
        in '٠'..'٩' -> (c - '٠').toString()
        in '۰'..'۹' -> (c - '۰').toString()
        else -> null
    }

    fun hindiWord(raw: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            val cons = devCons[c]
            when {
                devVowels.containsKey(c) -> { sb.append(devVowels[c]); i++ }
                cons != null -> {
                    i++
                    var roman: String = cons
                    if (raw.getOrNull(i) == '\u093C') { roman = nukta[c] ?: cons; i++ }
                    sb.append(roman)
                    val n = raw.getOrNull(i)
                    when {
                        n == VIRAMA -> i++
                        n != null && devMatras.containsKey(n) -> { sb.append(devMatras[n]); i++ }
                        n == null -> {}
                        else -> sb.append('a')
                    }
                }
                c == '\u0902' || c == '\u0901' -> { sb.append('n'); i++ }
                c == '\u0903' -> { sb.append('h'); i++ }
                c in '\u0966'..'\u096F' -> { sb.append(c - '\u0966'); i++ }
                else -> { sb.append(c); i++ }
            }
        }
        return sb.toString()
    }
}
