package com.digitalroom.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

// =====================================================================
// Change #17 — curated document / Nepal / Gulf tools (inspired by
// docsample.com's catalogue, non-duplicates only). This file is the
// pure logic: Gulf calculators, Preeti <-> Unicode, Nepal postal data,
// business-document configs, template-library data. UI lives in
// DocSuite.kt / PdfExtras.kt. All on-device, white/black minimal.
// =====================================================================

// ---------- Gulf / UAE calculators (pure, unit-tested) ----------
// Formulas researched Dec 2026 against the labour laws summarised in
// docs-v2/CHANGE17.md. Estimates only — contract/employer/ministry decide.

data class GratuityResult(val amount: Double, val monthsOfWage: Double, val note: String)

fun gratuity(country: String, monthlyWage: Double, years: Double,
             resigned: Boolean, omanOldLawYears: Double = 0.0): GratuityResult {
    require(monthlyWage > 0) { "Enter the monthly wage/salary" }
    require(years > 0) { "Enter years of service" }
    val w = monthlyWage; val y = years
    val (amount, note) = when (country) {
        "UAE" -> {
            if (y < 1) 0.0 to "UAE: no gratuity under 1 year of continuous service."
            else {
                val days = 21 * min(y, 5.0) + 30 * maxOf(y - 5, 0.0)
                min(w / 30 * days, 24 * w) to
                    "UAE (Decree-Law 33/2021 Art. 51): 21 days' basic/yr for first 5 yrs, " +
                    "30 days/yr after, daily = basic/30, capped at 24 months' basic. " +
                    "Use LAST BASIC salary (no allowances). No cut for resigning."
            }
        }
        "Saudi Arabia" -> {
            val base = 0.5 * w * min(y, 5.0) + w * maxOf(y - 5, 0.0)
            val factor = if (!resigned) 1.0 else when {
                y < 2 -> 0.0; y < 5 -> 1.0 / 3; y < 10 -> 2.0 / 3; else -> 1.0 }
            base * factor to
                "Saudi (Labor Law Art. 84/85): half month/yr first 5 yrs, one month/yr after, " +
                "on last wage incl. fixed allowances." +
                if (resigned) " Resignation factor applied: " +
                    when { y < 2 -> "none under 2 yrs."; y < 5 -> "one-third (2–5 yrs)."
                           y < 10 -> "two-thirds (5–10 yrs)."; else -> "full (10+ yrs)." }
                else " Full amount (not a resignation)."
        }
        "Kuwait" -> {
            val base = w / 26 * 15 * min(y, 5.0) + w * maxOf(y - 5, 0.0)
            val capped = min(base, 18 * w)
            val factor = if (!resigned) 1.0 else when {
                y < 3 -> 0.0; y < 5 -> 0.5; y < 10 -> 2.0 / 3; else -> 1.0 }
            capped * factor to
                "Kuwait (Law 6/2010 Art. 51/53, monthly-paid): 15 days/yr first 5 yrs " +
                "(daily = wage/26), one month/yr after, capped at 18 months' wage incl. " +
                "regular allowances." +
                if (resigned) " Resignation factor: " +
                    when { y < 3 -> "none under 3 yrs."; y < 5 -> "half (3–5 yrs)."
                           y < 10 -> "two-thirds (5–10 yrs)."; else -> "full (10+ yrs)." }
                else ""
        }
        "Qatar" -> {
            if (y < 1) 0.0 to "Qatar: gratuity starts after 1 year of service."
            else w / 30 * 21 * y to
                "Qatar (Law 14/2004 Art. 54): at least 3 weeks' (21 days) last BASIC wage " +
                "per year, part-years pro rata. Contract may pay more."
        }
        "Oman" -> {
            val old = omanOldLawYears.coerceIn(0.0, y)
            val oldPart = 0.5 * w * min(old, 3.0) + w * maxOf(old - 3, 0.0)
            val newPart = w * (y - old)
            (oldPart + newPart) to
                "Oman (RD 53/2023 Art. 61): at least one month's BASIC wage per year for " +
                "service from 31 Jul 2023; earlier service 15 days/yr first 3 yrs then one " +
                "month/yr (enter those years separately). A savings scheme replaces this " +
                "for later service — check your contract."
        }
        "Bahrain" -> {
            (0.5 * w * min(y, 3.0) + w * maxOf(y - 3, 0.0)) to
                "Bahrain (Law 36/2012 Art. 116): half month/yr first 3 yrs, one month/yr " +
                "after, on last wage. Since Mar 2024 paid via SIO contributions for new " +
                "service — actual payout follows SIO records."
        }
        else -> throw IllegalArgumentException("Pick a country")
    }
    return GratuityResult(round2(amount), if (w > 0) round2(amount / w) else 0.0, note)
}

fun vatAdd(amount: Double, ratePct: Double): Pair<Double, Double> {
    val vat = round2(amount * ratePct / 100); return vat to round2(amount + vat)
}
fun vatRemove(inclusive: Double, ratePct: Double): Pair<Double, Double> {
    val net = round2(inclusive / (1 + ratePct / 100)); return net to round2(inclusive - net)
}

fun leaveSalary(monthlyWage: Double, leaveDays: Double, divisor: Double): Double {
    require(divisor > 0) { "Divisor must be more than 0" }
    return round2(monthlyWage / divisor * leaveDays)
}

fun goldValue(weight: Double, unit: String, karat: Double,
              pricePerGram24k: Double, makingPct: Double): Triple<Double, Double, Double> {
    val grams = weight * when (unit) {
        "Tola" -> 11.6638; "Ounce (troy)" -> 31.1035; else -> 1.0 }
    val pureGrams = grams * (karat.coerceIn(0.0, 24.0) / 24.0)
    val metal = pureGrams * pricePerGram24k
    val making = metal * makingPct / 100
    return Triple(round2(grams), round2(metal), round2(metal + making))
}

fun zakatDue(assets: Double, debts: Double, nisab: Double, hawlComplete: Boolean): Pair<Double, Double> {
    val net = round2((assets - debts).coerceAtLeast(0.0))
    val due = if (hawlComplete && nisab > 0 && net >= nisab) round2(net * 0.025) else 0.0
    return net to due
}

// Tabular (arithmetic) Islamic calendar — deterministic, may differ by a
// day from moon-sighting / Umm al-Qura dates. Labelled as such in the UI.
fun gregorianToJdn(y: Int, m: Int, d: Int): Long {
    val a = (14 - m) / 12; val yy = y + 4800 - a; val mm = m + 12 * a - 3
    return d + (153L * mm + 2) / 5 + 365L * yy + yy / 4 - yy / 100 + yy / 400 - 32045
}
fun islamicToJdn(y: Int, m: Int, d: Int): Long =
    d + ceil(29.5 * (m - 1)).toLong() + (y - 1) * 354L + floor((3 + 11.0 * y) / 30).toLong() + 1948440
fun jdnToGregorian(jdn: Long): LocalDate {
    var l = jdn + 68569; val n = 4 * l / 146097; l -= (146097 * n + 3) / 4
    val i = 4000 * (l + 1) / 1461001; l = l - 1461 * i / 4 + 31
    val j = 80 * l / 2447; val day = (l - 2447 * j / 80).toInt()
    l = j / 11; val month = (j + 2 - 12 * l).toInt(); val year = (100 * (n - 49) + i + l).toInt()
    return LocalDate.of(year, month, day)
}
fun jdnToIslamic(jdn: Long): Triple<Int, Int, Int> {
    val y = (floor((30.0 * (jdn - 1948440)) / 10631).toInt() + 1).coerceAtLeast(1)
    val m = min(12, (ceil((jdn - (29 + islamicToJdn(y, 1, 1))).toDouble() / 29.5) + 1).toInt())
        .coerceAtLeast(1)
    val d = (jdn - islamicToJdn(y, m, 1) + 1).toInt()
    return Triple(y, m, d)
}
val HIJRI_MONTHS = listOf("Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
    "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban", "Ramadan",
    "Shawwal", "Dhul-Qa'dah", "Dhul-Hijjah")

fun gregorianToHijri(date: LocalDate): Triple<Int, Int, Int> =
    jdnToIslamic(gregorianToJdn(date.year, date.monthValue, date.dayOfMonth))
fun hijriToGregorian(y: Int, m: Int, d: Int): LocalDate {
    require(m in 1..12 && d in 1..30 && y > 0) { "Enter a valid Hijri date (YYYY-MM-DD)" }
    return jdnToGregorian(islamicToJdn(y, m, d))
}

// ---------- Gulf calculator definitions (registry via AllCalcTools) ----------
private fun numField(key: String, label: String, def: String) = CalcField(key, label, def)
private fun choiceField(key: String, label: String, options: List<String>) =
    CalcField(key, label, options.first(), CalcFieldKind.Choice, options)

val GulfCalcTools: List<CalcDef> = listOf(
    CalcDef("calc-gratuity", "Gratuity (Gulf)", "Calculators",
        "gratuity end of service uae saudi kuwait qatar oman bahrain eosb",
        Icons.Filled.Savings,
        "End-of-service gratuity estimate for UAE, Saudi Arabia, Kuwait, Qatar, Oman and Bahrain.",
        listOf(
            choiceField("country", "Country",
                listOf("UAE", "Saudi Arabia", "Kuwait", "Qatar", "Oman", "Bahrain")),
            numField("wage", "Monthly wage (basic for UAE/Qatar/Oman; incl. allowances Saudi/Kuwait/Bahrain)", "5000"),
            numField("years", "Years of service (e.g. 3.5)", "3.5"),
            choiceField("leaving", "How service ends", listOf("Terminated / contract ended", "Resigned")),
            numField("omanOld", "Oman only: years before 31 Jul 2023 (0 if none)", "0")
        )) { m ->
        val country = m["country"] ?: "UAE"
        val r = gratuity(country, reqNum(m, "wage", "monthly wage"),
            reqNum(m, "years", "years of service"),
            (m["leaving"] ?: "").startsWith("Resigned"), optNum(m, "omanOld"))
        "Estimated gratuity: ${money(r.amount)}\n" +
            "≈ ${trimNum(r.monthsOfWage)} months of the wage entered\n\n${r.note}\n\n" +
            "Estimate only, not legal advice. Unpaid leave, deductions, free-zone rules " +
            "(DIFC/ADGM), nationals' pension schemes and your contract can change the final amount."
    },
    CalcDef("calc-uae-vat", "UAE VAT", "Calculators",
        "uae vat 5 percent tax add remove dubai",
        Icons.Filled.Percent, "Add or remove UAE VAT (standard rate 5%).",
        listOf(numField("amount", "Amount (AED)", "1000"),
            numField("rate", "VAT rate %", "5"),
            choiceField("mode", "Mode", listOf("Add VAT", "Remove VAT (amount includes VAT)")))) { m ->
        val amount = reqNum(m, "amount", "amount"); val rate = optNum(m, "rate", 5.0)
        if ((m["mode"] ?: "").startsWith("Add")) {
            val (vat, total) = vatAdd(amount, rate)
            "Net: AED ${money(amount)}\nVAT (${trimNum(rate)}%): AED ${money(vat)}\nTotal: AED ${money(total)}"
        } else {
            val (net, vat) = vatRemove(amount, rate)
            "Total incl. VAT: AED ${money(amount)}\nNet: AED ${money(net)}\nVAT (${trimNum(rate)}%): AED ${money(vat)}"
        } + "\n\nUAE standard VAT rate is 5%; some supplies are zero-rated or exempt — check FTA guidance."
    },
    CalcDef("calc-hijri", "Hijri Converter", "Calculators",
        "hijri islamic date converter gregorian ramadan",
        Icons.Filled.CalendarMonth, "Convert Gregorian <-> Hijri (tabular calendar).",
        listOf(choiceField("mode", "Direction",
                listOf("Gregorian to Hijri", "Hijri to Gregorian")),
            CalcField("date", "Date (YYYY-MM-DD)", "2026-12-19", CalcFieldKind.Date))) { m ->
        val raw = reqText(m, "date", "a date")
        if ((m["mode"] ?: "").startsWith("Gregorian")) {
            val g = parseDate(raw, "Date"); val (y, mo, d) = gregorianToHijri(g)
            "$g = $d ${HIJRI_MONTHS[mo - 1]} $y AH\n(${y}-${mo.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')} AH)"
        } else {
            val parts = raw.trim().split("-").map { it.toIntOrNull() }
            if (parts.size != 3 || parts.any { it == null })
                throw IllegalArgumentException("Hijri date must be YYYY-MM-DD")
            val g = hijriToGregorian(parts[0]!!, parts[1]!!, parts[2]!!)
            "${parts[2]} ${HIJRI_MONTHS[parts[1]!! - 1]} ${parts[0]} AH = $g"
        } + "\n\nTabular (arithmetic) calendar — official dates follow moon sighting / " +
            "Umm al-Qura and can differ by a day."
    },
    CalcDef("calc-leave-salary", "Leave Salary", "Calculators",
        "leave salary annual leave encashment uae gulf",
        Icons.Filled.BeachAccess, "Pay for unused / taken leave days.",
        listOf(numField("wage", "Monthly wage", "5000"),
            numField("days", "Leave days", "30"),
            choiceField("divisor", "Daily rate divisor",
                listOf("30 (UAE basic/30)", "26 (some Gulf payrolls)", "365/12 ≈ 30.42")))) { m ->
        val divisor = when { (m["divisor"] ?: "").startsWith("26") -> 26.0
            (m["divisor"] ?: "").startsWith("365") -> 365.0 / 12; else -> 30.0 }
        val wage = reqNum(m, "wage", "monthly wage"); val days = reqNum(m, "days", "leave days")
        "Daily rate: ${money(wage / divisor)}\nLeave salary for ${trimNum(days)} days: " +
            money(leaveSalary(wage, days, divisor)) +
            "\n\nWhich wage counts (basic vs basic+allowances) and the divisor depend on " +
            "country, contract and company policy — confirm with HR."
    },
    CalcDef("calc-gold", "Gold Calculator", "Calculators",
        "gold price gram tola karat 24k 22k jewellery value",
        Icons.Filled.Diamond, "Gold value by weight, karat and today's price per gram.",
        listOf(numField("weight", "Weight", "10"),
            choiceField("unit", "Unit", listOf("Gram", "Tola", "Ounce (troy)")),
            choiceField("karat", "Karat", listOf("24", "22", "21", "18", "14")),
            numField("price", "Price per gram of 24K gold (your currency)", "300"),
            numField("making", "Making charge % (optional)", "0"))) { m ->
        val (grams, metal, total) = goldValue(reqNum(m, "weight", "weight"),
            m["unit"] ?: "Gram", (m["karat"] ?: "24").toDouble(),
            reqNum(m, "price", "price per gram"), optNum(m, "making"))
        "Weight: ${trimNum(grams)} g\nMetal value: ${money(metal)}\n" +
            "Total incl. making: ${money(total)}\n\nEnter today's local 24K price per gram; " +
            "shops add making charges, VAT and buy-back spreads."
    },
    CalcDef("calc-zakat", "Zakat Calculator", "Calculators",
        "zakat nisab 2.5 percent islamic charity gold cash",
        Icons.Filled.VolunteerActivism, "Zakat at 2.5% of net zakatable wealth above nisab.",
        listOf(numField("cash", "Cash + bank balances", "50000"),
            numField("gold", "Gold & silver value", "0"),
            numField("business", "Business goods / receivables", "0"),
            numField("debts", "Debts due now (subtract)", "0"),
            numField("nisab", "Nisab threshold in your currency", "20000"),
            choiceField("hawl", "Held for one lunar year (hawl)?", listOf("Yes", "No")))) { m ->
        val assets = optNum(m, "cash") + optNum(m, "gold") + optNum(m, "business")
        val nisab = reqNum(m, "nisab", "nisab")
        val (net, due) = zakatDue(assets, optNum(m, "debts"), nisab,
            (m["hawl"] ?: "Yes") == "Yes")
        "Net zakatable wealth: ${money(net)}\nNisab: ${money(nisab)}\n" +
            if (due > 0) "Zakat due (2.5%): ${money(due)}"
            else "No zakat due on these figures (below nisab or hawl incomplete)." +
            "\n\nNisab ≈ 87.48 g of gold (or 612.36 g silver) at today's price. " +
            "Schools differ on details — confirm with a scholar you trust."
    }
)

// ---------- Preeti <-> Unicode (pure, unit-tested) ----------
// Preeti is a legacy font encoding: Nepali glyphs stored as Latin keys.
// Mapping below follows the standard Preeti keyboard (cross-checked
// Dec 2026); i-matra is typed BEFORE its consonant and reph (र्) AFTER
// its syllable, so both are reordered. Rare alt-code glyphs that are
// not on a normal keyboard are left as-is rather than guessed.

private val PREETI_MULTI = listOf(
    "cf]" to "ओ", "cf}" to "औ", "cf" to "आ", "O{" to "ई", "P]" to "ऐ",
    "pm" to "ऊ", "km" to "फ", "em" to "झ", "0f" to "ण", "If" to "क्ष",
    "qm" to "क्र"
)
private val PREETI_SINGLE: Map<Char, String> = mapOf(
    'a' to "ब", 'b' to "द", 'c' to "अ", 'd' to "म", 'e' to "भ", 'f' to "ा",
    'g' to "न", 'h' to "ज", 'i' to "ष्", 'j' to "व", 'k' to "प", 'l' to "ि",
    'n' to "ल", 'o' to "य", 'p' to "उ", 'q' to "त्र", 'r' to "च", 's' to "क",
    't' to "त", 'u' to "ग", 'v' to "ख", 'w' to "ध", 'x' to "ह", 'y' to "थ",
    'z' to "श", ';' to "स", '/' to "र", '\'' to "ु", '"' to "ू",
    ']' to "े", '}' to "ै", '[' to "ृ", '\\' to "्", '|' to "्र",
    '+' to "ं", 'F' to "ँ", 'M' to "ः", '.' to "।", '=' to ".",
    '<' to "?", '-' to "(", '_' to ")", '>' to "श्र", '?' to "रु",
    ':' to "स्", '`' to "ञ",
    '0' to "ण्", '1' to "ज्ञ", '2' to "द्द", '3' to "घ", '4' to "द्ध",
    '5' to "छ", '6' to "ट", '7' to "ठ", '8' to "ड", '9' to "ढ",
    '!' to "१", '@' to "२", '#' to "३", '$' to "४", '%' to "५",
    '^' to "६", '&' to "७", '*' to "८", '(' to "९", ')' to "०",
    'A' to "ब्", 'B' to "द्य", 'C' to "ऋ", 'D' to "म्", 'E' to "भ्",
    'G' to "न्", 'H' to "ज्", 'I' to "क्ष्", 'J' to "व्", 'K' to "प्",
    'L' to "ी", 'N' to "ल्", 'O' to "इ", 'P' to "ए", 'Q' to "त्त",
    'R' to "च्", 'S' to "क्", 'T' to "त्", 'U' to "ग्", 'V' to "ख्",
    'W' to "ध्", 'X' to "ह्", 'Y' to "थ्", 'Z' to "श्"
)
private const val CONS = "[\\u0915-\\u0939\\u0958-\\u095F]"
private const val REPH_MARK = "\uE000"

fun preetiToUnicode(input: String): String {
    val sb = StringBuilder(); var i = 0
    while (i < input.length) {
        val multi = PREETI_MULTI.firstOrNull { input.startsWith(it.first, i) }
        when {
            multi != null -> { sb.append(multi.second); i += multi.first.length }
            input[i] == '{' -> { sb.append(REPH_MARK); i++ }
            else -> { sb.append(PREETI_SINGLE[input[i]] ?: input[i].toString()); i++ }
        }
    }
    var out = sb.toString()
    // Vowel combinations typed as separate keys.
    out = out.replace("अा", "आ").replace("आे", "ओ").replace("आै", "औ")
        .replace("अे", "ए").replace("अै", "ऐ").replace("एे", "ऐ")
    // Matra typed after a half-form makes the full letter (क् + ा = का),
    // and ा + े / ा + ै typed separately are ो / ौ (आफ्नो = cfkm\\gf]).
    out = Regex("($CONS)\\u094D([\\u093E-\\u094C])").replace(out) {
        it.groupValues[1] + it.groupValues[2] }
    out = out.replace("ाे", "ो").replace("ाै", "ौ").replace("ाा", "ा")
    // i-matra: typed before its consonant cluster, stored after it.
    out = Regex("ि((?:$CONS\\u094D)*$CONS)").replace(out) { it.groupValues[1] + "ि" }
    // Reph: typed after its syllable, stored before it.
    out = Regex("((?:$CONS\\u094D)+$CONS[\\u093E-\\u094C\\u0901-\\u0903]*|" +
        "$CONS[\\u093E-\\u094C\\u0901-\\u0903]*)$REPH_MARK")
        .replace(out) { "र्" + it.groupValues[1] }
    return out.replace(REPH_MARK, "र्")
}

private val UNICODE_TO_PREETI: List<Pair<String, String>> = listOf(
    "क्ष" to "If", "त्र" to "q", "ज्ञ" to "1", "श्र" to ">", "क्र" to "qm",
    "द्ध" to "4", "द्द" to "2", "द्य" to "B", "त्त" to "Q",
    "क्" to "S", "ख्" to "V", "ग्" to "U", "च्" to "R", "ज्" to "H",
    "त्" to "T", "थ्" to "Y", "द्" to "b\\", "ध्" to "W", "न्" to "G",
    "प्" to "K", "ब्" to "A", "भ्" to "E", "म्" to "D", "य्" to "o\\",
    "ल्" to "N", "व्" to "J", "श्" to "Z", "ष्" to "i", "स्" to ":",
    "ह्" to "X", "ण्" to "0", "फ्" to "km\\", "झ्" to "em\\",
    "आ" to "cf", "इ" to "O", "ई" to "O{", "उ" to "p", "ऊ" to "pm",
    "ऋ" to "C", "ए" to "P", "ऐ" to "P]", "ओ" to "cf]", "औ" to "cf}",
    "अ" to "c", "क" to "s", "ख" to "v", "ग" to "u", "घ" to "3",
    "ङ" to "ª", "च" to "r", "छ" to "5", "ज" to "h", "झ" to "em",
    "ञ" to "`", "ट" to "6", "ठ" to "7", "ड" to "8", "ढ" to "9",
    "ण" to "0f", "त" to "t", "थ" to "y", "द" to "b", "ध" to "w",
    "न" to "g", "प" to "k", "फ" to "km", "ब" to "a", "भ" to "e",
    "म" to "d", "य" to "o", "र" to "/", "ल" to "n", "व" to "j",
    "श" to "z", "ष" to "if", "स" to ";", "ह" to "x",
    "ा" to "f", "ी" to "L", "ु" to "'", "ू" to "\"", "ृ" to "[",
    "े" to "]", "ै" to "}", "ो" to "f]", "ौ" to "f}", "ं" to "+",
    "ँ" to "F", "ः" to "M", "्र" to "|", "्" to "\\", "।" to ".",
    "०" to ")", "१" to "!", "२" to "@", "३" to "#", "४" to "$",
    "५" to "%", "६" to "^", "७" to "&", "८" to "*", "९" to "("
)

fun unicodeToPreeti(input: String): String {
    var s = input
    // Reph र् + cluster -> cluster + { ; i-matra cluster + ि -> l + cluster.
    s = Regex("र्((?:$CONS\\u094D)*$CONS)").replace(s) { "\uE001" + it.groupValues[1] + "\uE002" }
    s = Regex("((?:$CONS\\u094D)*$CONS)ि").replace(s) { "\uE003" + it.groupValues[1] }
    val sb = StringBuilder(); var i = 0
    while (i < s.length) {
        val hit = UNICODE_TO_PREETI.firstOrNull { s.startsWith(it.first, i) }
        when {
            s[i] == '\uE001' -> i++
            s[i] == '\uE002' -> { sb.append('{'); i++ }
            s[i] == '\uE003' -> { sb.append('l'); i++ }
            hit != null -> { sb.append(hit.second); i += hit.first.length }
            else -> { sb.append(s[i]); i++ }
        }
    }
    return sb.toString()
}

// ---------- Nepal postal codes (small verified embedded set) ----------
// New local-level codes + legacy post-office codes for major cities /
// district HQs, cross-checked Dec 2026 (see docs-v2/CHANGE17.md).
// NOT the full 753-palika directory — labelled as such in the UI.
data class NepalPostal(val place: String, val district: String, val province: String,
                       val newCode: String, val legacyCode: String)

val NEPAL_POSTAL: List<NepalPostal> = listOf(
    NepalPostal("Kathmandu Metropolitan City", "Kathmandu", "Bagmati", "30608", "44600"),
    NepalPostal("Kirtipur Municipality", "Kathmandu", "Bagmati", "30609", ""),
    NepalPostal("Sankhu", "Kathmandu", "Bagmati", "", "44601"),
    NepalPostal("Chabahil / Bouddha", "Kathmandu", "Bagmati", "", "44602"),
    NepalPostal("Bansbari / Maharajgunj", "Kathmandu", "Bagmati", "", "44606"),
    NepalPostal("Lalitpur Metropolitan City (Patan)", "Lalitpur", "Bagmati", "30802", "44700"),
    NepalPostal("Bhaktapur Municipality", "Bhaktapur", "Bagmati", "30702", "44800"),
    NepalPostal("Pokhara Metropolitan City", "Kaski", "Gandaki", "40504", "33700"),
    NepalPostal("Bharatpur Metropolitan City", "Chitwan", "Bagmati", "31304", "44200"),
    NepalPostal("Biratnagar Metropolitan City", "Morang", "Koshi", "11214", "56600"),
    NepalPostal("Dharan Sub-Metropolitan City", "Sunsari", "Koshi", "11301", "56700"),
    NepalPostal("Damak Municipality", "Jhapa", "Koshi", "11107", "57200"),
    NepalPostal("Ilam Municipality", "Ilam", "Koshi", "11003", "57300"),
    NepalPostal("Janakpurdham Sub-Metropolitan City", "Dhanusha", "Madhesh", "20315", "45600"),
    NepalPostal("Kalaiya (district HQ)", "Bara", "Madhesh", "", "44400"),
    NepalPostal("Birgunj (district HQ)", "Parsa", "Madhesh", "", "44300"),
    NepalPostal("Dhulikhel (district HQ)", "Kavrepalanchok", "Bagmati", "", "45200"),
    NepalPostal("Diktel (district HQ)", "Khotang", "Koshi", "", "56200"),
    NepalPostal("Hetauda", "Makwanpur", "Bagmati", "", "44107")
)

fun searchNepalPostal(query: String): List<NepalPostal> {
    val q = query.trim()
    if (q.isBlank()) return NEPAL_POSTAL
    return NEPAL_POSTAL.filter {
        it.place.contains(q, true) || it.district.contains(q, true) ||
            it.province.contains(q, true) || it.newCode == q || it.legacyCode == q ||
            it.newCode.startsWith(q) || it.legacyCode.startsWith(q)
    }
}

// ---------- Business document generators (configs + pure text) ----------
data class DocFieldDef(val key: String, val label: String, val multiline: Boolean = false)
data class DocTypeDef(
    val id: String, val title: String, val prefix: String, val partyLabel: String,
    val showItems: Boolean = true, val showTotals: Boolean = true,
    val itemLabel: String = "Description", val qtyLabel: String = "Qty",
    val rateLabel: String = "Rate", val extraFields: List<DocFieldDef> = emptyList(),
    val blurb: String
)

val DOC_TYPES: List<DocTypeDef> = listOf(
    DocTypeDef("receipt", "Receipt", "REC", "Received from",
        extraFields = listOf(DocFieldDef("method", "Payment method (cash / bank / eSewa…)"),
            DocFieldDef("against", "Against invoice no. (optional)")),
        blurb = "Payment receipt for money received."),
    DocTypeDef("estimate", "Estimate", "EST", "Prepared for",
        extraFields = listOf(DocFieldDef("validity", "Valid for (e.g. 15 days)")),
        blurb = "Cost estimate before work starts."),
    DocTypeDef("credit-note", "Credit Note", "CN", "Credited to",
        extraFields = listOf(DocFieldDef("against", "Against invoice no."),
            DocFieldDef("reason", "Reason for credit", true)),
        blurb = "Credit / refund note against an invoice."),
    DocTypeDef("purchase-order", "Purchase Order", "PO", "Supplier",
        extraFields = listOf(DocFieldDef("delivery", "Delivery address / date", true)),
        blurb = "Order you send to a supplier."),
    DocTypeDef("sales-order", "Sales Order", "SO", "Customer",
        extraFields = listOf(DocFieldDef("delivery", "Delivery address / date", true)),
        blurb = "Confirmed customer order before invoicing."),
    DocTypeDef("proforma", "Proforma Invoice", "PI", "Billed to",
        extraFields = listOf(DocFieldDef("validity", "Valid for (e.g. 30 days)")),
        blurb = "Proforma invoice for advance / customs."),
    DocTypeDef("work-order", "Work Order", "WO", "Assigned to",
        extraFields = listOf(DocFieldDef("site", "Site / location"),
            DocFieldDef("scope", "Scope of work", true),
            DocFieldDef("deadline", "Deadline")),
        blurb = "Assign work with scope and deadline."),
    DocTypeDef("account-statement", "Account Statement", "STMT", "Account of",
        itemLabel = "Transaction", qtyLabel = "Qty", rateLabel = "Amount",
        extraFields = listOf(DocFieldDef("period", "Period (e.g. Jan–Mar 2026)"),
            DocFieldDef("opening", "Opening balance"),
            DocFieldDef("payments", "Payments received in period")),
        blurb = "Statement of account with running balance."),
    DocTypeDef("packing-slip", "Packing Slip", "PS", "Ship to",
        showTotals = false, itemLabel = "Item packed", rateLabel = "Rate (optional)",
        extraFields = listOf(DocFieldDef("orderRef", "Order / invoice ref."),
            DocFieldDef("carrier", "Carrier / tracking")),
        blurb = "What is inside the shipment."),
    DocTypeDef("timesheet", "Timesheet", "TS", "Employee / contractor",
        itemLabel = "Day / task", qtyLabel = "Hours", rateLabel = "Rate per hour",
        extraFields = listOf(DocFieldDef("period", "Period (e.g. 1–7 Dec 2026)")),
        blurb = "Hours worked, with pay total."),
    DocTypeDef("attendance", "Attendance Sheet", "ATT", "Employee / class",
        showItems = false, showTotals = false,
        extraFields = listOf(DocFieldDef("period", "Month / period"),
            DocFieldDef("workingDays", "Total working days"),
            DocFieldDef("present", "Days present"),
            DocFieldDef("absent", "Days absent"),
            DocFieldDef("leave", "Leave days"),
            DocFieldDef("remarks", "Remarks", true)),
        blurb = "Monthly attendance summary."),
    DocTypeDef("certificate", "Certificate", "CERT", "Awarded to",
        showItems = false, showTotals = false,
        extraFields = listOf(DocFieldDef("achievement", "For (achievement / course)", true),
            DocFieldDef("issuer", "Issued by (name / organisation)"),
            DocFieldDef("signatory", "Signatory name & title")),
        blurb = "Certificate of achievement / completion."),
    DocTypeDef("business-card", "Business Card Maker", "CARD", "Your name",
        showItems = false, showTotals = false,
        extraFields = listOf(DocFieldDef("role", "Job title"),
            DocFieldDef("company", "Company"),
            DocFieldDef("phone", "Phone"), DocFieldDef("email", "Email"),
            DocFieldDef("website", "Website"), DocFieldDef("address", "Address")),
        blurb = "Print-ready business card sheet (PDF)."),
    DocTypeDef("letterhead", "Letterhead Maker", "LH", "Company / your name",
        showItems = false, showTotals = false,
        extraFields = listOf(DocFieldDef("tagline", "Tagline"),
            DocFieldDef("contact", "Address · phone · email", true),
            DocFieldDef("letter", "Letter text (optional — blank = blank letterhead)", true)),
        blurb = "Letterhead page, blank or with a letter."),
    DocTypeDef("site-visit", "Job / Site Visit Report", "SVR", "Client / site contact",
        itemLabel = "Work / material", qtyLabel = "Qty / hrs", rateLabel = "Rate (optional)",
        extraFields = listOf(DocFieldDef("site", "Site address"),
            DocFieldDef("findings", "Findings / work done", true),
            DocFieldDef("nextSteps", "Next steps", true)),
        blurb = "Site visit findings and next steps.")
)

fun docTypeById(id: String): DocTypeDef? = DOC_TYPES.firstOrNull { it.id == id }

/** Attendance percentage, or null when inputs are not usable numbers. */
fun attendancePercent(workingDays: Double, present: Double): Double? =
    if (workingDays <= 0) null else round2(present / workingDays * 100)

/** Statement closing balance = opening + charges − payments. */
fun statementBalance(opening: Double, charges: Double, payments: Double): Double =
    round2(opening + charges - payments)

/** Plain-text body for a saved business document (share + simple PDF). */
fun businessDocText(doc: BusinessDoc, brandName: String,
                    profile: BusinessProfile = BusinessProfile()): String {
    val def = docTypeById(doc.type)
    val sb = StringBuilder()
    sb.appendLine("${doc.title.uppercase()} ${doc.number}".trim())
    sb.appendLine("From: ${profile.name.ifBlank { brandName }}")
    if (profile.address.isNotBlank()) sb.appendLine(profile.address)
    if (profile.contact.isNotBlank()) sb.appendLine(profile.contact)
    if (doc.party.isNotBlank())
        sb.appendLine("${def?.partyLabel ?: "To"}: ${doc.party}")
    sb.appendLine("Date: ${doc.dateText}")
    def?.extraFields?.forEach { f ->
        val v = doc.fields[f.key]?.trim().orEmpty()
        if (v.isNotBlank()) sb.appendLine("${f.label}: $v")
    }
    if (doc.items.isNotEmpty()) {
        sb.appendLine()
        doc.items.forEach {
            sb.appendLine("• ${it.description} — ${trimNum(it.qty)} × " +
                "${money(it.rate, doc.currency)} = ${money(it.qty * it.rate, doc.currency)}")
        }
    }
    if (def?.showTotals == true && doc.items.isNotEmpty()) {
        val t = invoiceTotals(doc.items, doc.taxPercent, doc.discount, doc.shipping)
        sb.appendLine()
        sb.appendLine("Subtotal: ${money(t.subtotal, doc.currency)}")
        if (doc.discount > 0) sb.appendLine("Discount: -${money(doc.discount, doc.currency)}")
        if (doc.taxPercent > 0)
            sb.appendLine("Tax (${trimNum(doc.taxPercent)}%): ${money(t.tax, doc.currency)}")
        if (doc.shipping > 0) sb.appendLine("Shipping: ${money(t.shipping, doc.currency)}")
        sb.appendLine("TOTAL: ${money(t.total, doc.currency)}")
        if (doc.paidAmount > 0) {
            sb.appendLine("Paid: ${money(doc.paidAmount, doc.currency)}")
            sb.appendLine("BALANCE: ${money(round2(t.total - doc.paidAmount), doc.currency)}")
        }
    }
    // Derived lines for the summary-style documents.
    when (doc.type) {
        "timesheet" -> sb.appendLine("\nTotal hours: " +
            trimNum(doc.items.sumOf { it.qty }))
        "attendance" -> {
            val pct = attendancePercent(
                doc.fields["workingDays"]?.toDoubleOrNull() ?: 0.0,
                doc.fields["present"]?.toDoubleOrNull() ?: 0.0)
            if (pct != null) sb.appendLine("\nAttendance: ${trimNum(pct)}%")
        }
        "account-statement" -> {
            val charges = invoiceTotals(doc.items, doc.taxPercent, doc.discount,
                doc.shipping).total
            val bal = statementBalance(
                doc.fields["opening"]?.toDoubleOrNull() ?: 0.0, charges,
                doc.fields["payments"]?.toDoubleOrNull() ?: 0.0)
            sb.appendLine("\nClosing balance: ${money(bal, doc.currency)}")
        }
    }
    if (doc.body.isNotBlank()) { sb.appendLine(); sb.appendLine(doc.body) }
    return sb.toString().trim()
}

// ---------- Barcode helpers (pure) ----------
/** EAN-13 check digit for the first 12 digits; null if not 12 digits. */
fun ean13CheckDigit(first12: String): Int? {
    if (first12.length != 12 || !first12.all { it.isDigit() }) return null
    val sum = first12.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
    return (10 - sum % 10) % 10
}
fun upcaCheckDigit(first11: String): Int? {
    if (first11.length != 11 || !first11.all { it.isDigit() }) return null
    val sum = first11.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 3 else 1 }.sum()
    return (10 - sum % 10) % 10
}

// ---------- Expiry reminders (pure) ----------
fun daysUntil(dateIso: String, today: LocalDate = LocalDate.now()): Long? = try {
    ChronoUnit.DAYS.between(today, LocalDate.parse(dateIso.trim()))
} catch (_: Exception) { null }

fun expiryStatusLabel(days: Long?): String = when {
    days == null -> "No date"
    days < 0 -> "Expired ${-days} day${if (days == -1L) "" else "s"} ago"
    days == 0L -> "Expires today"
    days == 1L -> "Expires tomorrow"
    else -> "$days days left"
}

// ---------- Template Library (country x category samples) ----------
data class DocTemplate(val id: String, val title: String, val country: String,
                       val category: String, val body: String)

val TEMPLATE_COUNTRIES = listOf("Nepal", "UAE", "USA", "UK", "Australia", "Canada", "International")
val TEMPLATE_CATEGORIES = listOf("Business", "HR", "Legal", "Letters", "Education")

private data class CountryStyle(val currency: String, val dateHint: String,
                                val addressHint: String, val signOff: String,
                                val note: String)
private val COUNTRY_STYLES = mapOf(
    "Nepal" to CountryStyle("NPR", "2083-01-15 BS / 2026-04-28 AD",
        "Ward No. __, Municipality, District", "Dhanyabad sahit,",
        "Nepal: add PAN/VAT no. for business letters; government offices often prefer Nepali (see Nepali templates)."),
    "UAE" to CountryStyle("AED", "28 April 2026",
        "Office __, Building, Emirate, UAE", "Kind regards,",
        "UAE: add TRN for VAT documents; Arabic translation may be required for official use."),
    "USA" to CountryStyle("USD", "April 28, 2026",
        "Street, City, ST ZIP", "Sincerely,",
        "USA: state law varies — have legal documents reviewed locally."),
    "UK" to CountryStyle("GBP", "28 April 2026",
        "Street, Town, Postcode", "Yours faithfully,",
        "UK: use \"Yours faithfully\" when you don't know the name, \"Yours sincerely\" when you do."),
    "Australia" to CountryStyle("AUD", "28 April 2026",
        "Street, Suburb STATE Postcode", "Kind regards,",
        "Australia: add ABN for business documents."),
    "Canada" to CountryStyle("CAD", "April 28, 2026",
        "Street, City, Province Postal Code", "Sincerely,",
        "Canada: French version may be needed in Quebec / federal contexts."),
    "International" to CountryStyle("USD", "28 April 2026",
        "Street, City, Country", "Kind regards,",
        "International: adapt currency, date format and legal references to your country.")
)

private fun templateBody(country: String, category: String): Pair<String, String> {
    val s = COUNTRY_STYLES[country] ?: COUNTRY_STYLES.getValue("International")
    val head = "{{Your Name}}\n{{Your Address — ${s.addressHint}}}\n{{Phone}} · {{Email}}\n\n" +
        "Date: {{Date — e.g. ${s.dateHint}}}\n\n"
    val foot = "\n\n${s.signOff}\n{{Your Name}}\n{{Title / Company}}\n\n— ${s.note}"
    return when (category) {
        "Business" -> "Business Proposal / Quotation Letter" to head +
            "To: {{Client Name}}, {{Client Company}}\n\nSubject: Proposal for {{Service / Product}}\n\n" +
            "Dear {{Client Name}},\n\nThank you for considering {{Your Company}}. We propose " +
            "{{scope of work}} for a total of ${s.currency} {{Amount}}, valid until {{Validity Date}}. " +
            "Payment terms: {{e.g. 50% advance, 50% on delivery}}. Delivery timeline: {{Timeline}}.\n\n" +
            "Please confirm acceptance by replying to this letter." + foot
        "HR" -> "Job Offer / Employment Letter" to head +
            "To: {{Candidate Name}}\n\nSubject: Offer of Employment — {{Job Title}}\n\n" +
            "Dear {{Candidate Name}},\n\nWe are pleased to offer you the position of {{Job Title}} " +
            "at {{Company}}, starting {{Start Date}}. Salary: ${s.currency} {{Salary}} per month. " +
            "Working hours: {{Hours}}. Probation period: {{Probation}}.\n\n" +
            "Please sign and return a copy to accept." + foot
        "Legal" -> "Simple Agreement / Undertaking" to head +
            "AGREEMENT between {{Party A}} and {{Party B}}, dated {{Date}}.\n\n" +
            "1. {{Party A}} agrees to {{obligation A}}.\n2. {{Party B}} agrees to {{obligation B}}.\n" +
            "3. Amount / consideration: ${s.currency} {{Amount}}.\n4. This agreement ends on {{End Date}}.\n\n" +
            "Signed: {{Party A}} __________    {{Party B}} __________\n" +
            "Witness: {{Witness Name}} __________" + foot +
            "\nSample only — not legal advice; get agreements reviewed before signing."
        "Letters" -> "Formal Request Letter" to head +
            "To: {{Recipient Name / Office}}\n{{Recipient Address}}\n\nSubject: {{Subject}}\n\n" +
            "Dear {{Sir/Madam}},\n\nI am writing to request {{your request}}. " +
            "{{Reason / background in 2–3 sentences.}}\n\nI would be grateful for your " +
            "consideration and am happy to provide any further information." + foot
        else -> "School / College Application Letter" to head +
            "To: The Principal, {{School / College Name}}\n\nSubject: Application for {{Admission / Leave / Certificate}}\n\n" +
            "Respected Sir/Madam,\n\nI, {{Student Name}}, of {{Class / Course}}, respectfully " +
            "request {{your request}}. {{Reason in 2–3 sentences.}}\n\n" +
            "I shall be thankful for your kind approval." + foot
    }
}

val TEMPLATE_LIBRARY: List<DocTemplate> = buildList {
    for (country in TEMPLATE_COUNTRIES) for (category in TEMPLATE_CATEGORIES) {
        val (title, body) = templateBody(country, category)
        add(DocTemplate("tpl-${country.lowercase()}-${category.lowercase()}",
            title, country, category, body))
    }
    // Nepali-language samples (Unicode — convert with the Preeti tool if a
    // government office asks for Preeti font text).
    add(DocTemplate("tpl-nepal-nibedan", "निवेदन (Application — Nepali)", "Nepal", "Letters",
        "मिति: {{मिति}}\n\nश्री {{कार्यालय प्रमुख}},\n{{कार्यालयको नाम}}, {{ठेगाना}}\n\n" +
        "विषय: {{विषय}} सम्बन्धमा ।\n\nमहोदय,\n\nम {{तपाईंको नाम}}, {{ठेगाना}} निवासी, " +
        "{{अनुरोधको विवरण}} का लागि यो निवेदन पेश गर्दछु । {{कारण छोटकरीमा ।}}\n\n" +
        "अतः आवश्यक सहयोग गरिदिनुहुन अनुरोध गर्दछु ।\n\nनिवेदक:\n{{तपाईंको नाम}}\n{{फोन नं.}}"))
    add(DocTemplate("tpl-nepal-sifaris", "सिफारिस पत्र (Recommendation — Nepali)", "Nepal", "Letters",
        "मिति: {{मिति}}\n\nविषय: सिफारिस सम्बन्धमा ।\n\n{{नाम}} {{ठेगाना}} निवासी हुनुहुन्छ । " +
        "उहाँले {{संस्था}} मा {{पद / काम}} गर्नुभएको छ । उहाँको काम सन्तोषजनक रहेकोले " +
        "{{प्रयोजन}} का लागि सिफारिस गरिन्छ ।\n\n{{सिफारिस गर्नेको नाम}}\n{{पद}}, {{संस्था}}"))
    add(DocTemplate("tpl-nepal-bida", "बिदा निवेदन (Leave Application — Nepali)", "Nepal", "HR",
        "मिति: {{मिति}}\n\nश्री {{प्रमुख}},\n{{संस्था}}\n\nविषय: बिदा सम्बन्धमा ।\n\nमहोदय,\n\n" +
        "{{कारण}} का कारण मिति {{देखि}} देखि {{सम्म}} सम्म {{दिन}} दिन बिदा पाउँ भनी " +
        "अनुरोध गर्दछु ।\n\nनिवेदक:\n{{तपाईंको नाम}}\n{{पद}}"))
    add(DocTemplate("tpl-nepal-samjhauta", "सम्झौता पत्र (Agreement — Nepali)", "Nepal", "Legal",
        "सम्झौता पत्र\n\nमिति {{मिति}} मा {{पक्ष क}} र {{पक्ष ख}} बीच निम्न बमोजिम सम्झौता भयो:\n\n" +
        "१. {{पक्ष क}} ले {{दायित्व क}} गर्नेछ ।\n२. {{पक्ष ख}} ले {{दायित्व ख}} गर्नेछ ।\n" +
        "३. रकम: रु. {{रकम}} ।\n\n{{पक्ष क}} __________    {{पक्ष ख}} __________\n" +
        "साक्षी: {{साक्षीको नाम}} __________\n\nनमूना मात्र हो — कानुनी सल्लाह होइन ।"))
}

fun templatePlaceholders(body: String): List<String> =
    Regex("\\{\\{(.+?)\\}\\}").findAll(body).map { it.groupValues[1] }.distinct().toList()

fun fillTemplate(body: String, values: Map<String, String>): String =
    Regex("\\{\\{(.+?)\\}\\}").replace(body) { m ->
        values[m.groupValues[1]]?.takeIf { it.isNotBlank() } ?: m.value
    }

// ---------- Demo documents + AI fill (fullscreen template preview) ----------

/** Realistic demo value for a document-generator field key. */
fun demoDocFieldValue(key: String): String = when (key) {
    "method" -> "Bank transfer"
    "against" -> "INV-001"
    "validity" -> "15 days"
    "reason" -> "Returned 2 unused items in original packaging."
    "delivery" -> "Thamel, Kathmandu — within 3 working days"
    "site" -> "ABC Cafe, Thamel, Kathmandu"
    "scope" -> "Design and print menu boards, install signage, " +
        "photograph the new interior for social media."
    "deadline" -> "15 May 2026"
    "period" -> "1–30 April 2026"
    "opening" -> "10000"
    "payments" -> "15000"
    "orderRef" -> "INV-001"
    "carrier" -> "Pathao Courier · Tracking PK-12345"
    "workingDays" -> "26"
    "present" -> "24"
    "absent" -> "1"
    "leave" -> "1"
    "remarks" -> "Punctual; one approved leave day."
    "achievement" -> "successfully completing the Digital Marketing " +
        "Professional Course with distinction"
    "issuer" -> "Bright Agency"
    "signatory" -> "Sarah Thomas, Managing Director"
    "role" -> "Digital Marketer"
    "company" -> "Bright Agency"
    "phone" -> "+971 50 123 4567"
    "email" -> "aisha@mail.com"
    "website" -> "brightagency.example.com"
    "address" -> "Office 12, Business Bay, Dubai, UAE"
    "tagline" -> "Marketing that grows sales"
    "contact" -> "Office 12, Business Bay, Dubai, UAE\n" +
        "+971 50 123 4567 · hello@brightagency.example.com"
    "letter" -> "Dear ABC Cafe team,\n\nThank you for choosing Bright " +
        "Agency for your social media management. This letter confirms " +
        "our monthly package starting 1 May 2026.\n\nKind regards,\nAisha Khan"
    "findings" -> "Menu boards installed and level. Interior photos " +
        "taken (24 edited images). One spotlight near the counter is " +
        "flickering and needs an electrician."
    "nextSteps" -> "Client to confirm photo selection by Friday. " +
        "Electrician visit to be booked by the cafe."
    else -> "Sample ${key.replaceFirstChar { it.lowercase() }}"
}

/** Demo-filled document for [def] (preview / demo autofill). */
fun demoBusinessDoc(def: DocTypeDef): BusinessDoc {
    val party = when (def.id) {
        "certificate", "business-card", "timesheet" -> "Aisha Khan"
        "letterhead" -> "Bright Agency"
        "attendance" -> "Aisha Khan (Marketing)"
        "purchase-order" -> "Himalaya Print Suppliers"
        "work-order", "site-visit" -> "ABC Cafe, Thamel"
        else -> "ABC Cafe"
    }
    val items = if (!def.showItems) emptyList() else when (def.id) {
        "timesheet" -> listOf(
            InvoiceItem("Mon 27 Apr — Content planning", 8.0, 500.0),
            InvoiceItem("Tue 28 Apr — Reel shooting", 6.0, 500.0),
            InvoiceItem("Wed 29 Apr — Ad campaign setup", 4.0, 500.0))
        "packing-slip" -> listOf(
            InvoiceItem("Menu board (A3, framed)", 4.0, 0.0),
            InvoiceItem("Table tent cards (pack of 20)", 2.0, 0.0),
            InvoiceItem("Window sticker set", 1.0, 0.0))
        "account-statement" -> listOf(
            InvoiceItem("Invoice INV-001 — Social media (April)", 1.0, 20000.0),
            InvoiceItem("Invoice INV-002 — Reel editing", 1.0, 10000.0))
        "purchase-order" -> listOf(
            InvoiceItem("A3 photo paper (pack)", 10.0, 850.0),
            InvoiceItem("Ink cartridge set", 2.0, 4500.0))
        else -> listOf(
            InvoiceItem("Social media management (monthly)", 1.0, 20000.0),
            InvoiceItem("Reel editing", 4.0, 2500.0))
    }
    val tax = if (def.showTotals && def.id !in
        setOf("timesheet", "account-statement")) 13.0 else 0.0
    val total = invoiceTotals(items, tax, 0.0, 0.0).total
    return BusinessDoc(
        id = "demo", type = def.id, title = def.title,
        number = def.prefix + "-001", party = party,
        dateText = LocalDate.now().toString(), items = items,
        fields = def.extraFields.associate { it.key to demoDocFieldValue(it.key) },
        body = when (def.id) {
            "receipt" -> "Received with thanks."
            "estimate" -> "Prices include design and delivery within Kathmandu."
            else -> ""
        },
        currency = "NPR", taxPercent = tax,
        paidAmount = if (def.id == "receipt") total else 0.0,
        createdAt = System.currentTimeMillis())
}

/** Blank document skeleton for [def]. */
fun blankBusinessDoc(def: DocTypeDef): BusinessDoc = BusinessDoc(
    id = "blank", type = def.id, title = def.title,
    number = def.prefix + "-___", party = "",
    dateText = LocalDate.now().toString(),
    fields = def.extraFields.associate { it.key to "" },
    createdAt = System.currentTimeMillis())

/** Prompt: AI fills a whole document-generator template as JSON. */
fun docAiFillPrompt(def: DocTypeDef, details: String): String {
    val fieldKeys = def.extraFields.joinToString(", ") {
        "\"${it.key}\": \"${it.label}\"" }
    return """
        Fill this ${def.title} template from the user's details.
        Reply with ONLY a JSON object, no markdown, in exactly this shape:
        {"party":"${def.partyLabel} value or empty","currency":"NPR","taxPercent":0,"discount":0,"shipping":0,"note":"","fields":{$fieldKeys},"items":[{"description":"${def.itemLabel}","qty":1,"rate":0}]}
        Rules: use only facts/amounts stated by the user — never invent prices, names or dates; rate 0 and empty strings where unknown. Currency NPR unless another is stated (AED/USD/INR/EUR/GBP/AUD/CAD). ${if (!def.showItems) "items must be an empty list for this document." else ""}
        User details: $details
    """.trimIndent()
}

/** Parse the AI JSON reply into a document for [def]; null if unusable. */
fun parseAiBusinessDoc(text: String, def: DocTypeDef): BusinessDoc? {
    val start = text.indexOf('{'); val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    return try {
        val o = org.json.JSONObject(text.substring(start, end + 1))
        val fieldsObj = o.optJSONObject("fields")
        val fields = def.extraFields.associate { f ->
            f.key to (fieldsObj?.optString(f.key)?.trim() ?: "") }
        val arr = o.optJSONArray("items")
        val items = if (!def.showItems || arr == null) emptyList()
        else (0 until arr.length()).mapNotNull { i ->
            val it = arr.optJSONObject(i) ?: return@mapNotNull null
            val desc = it.optString("description").trim()
            if (desc.isBlank()) null
            else InvoiceItem(desc,
                it.optDouble("qty", 1.0).takeIf { q -> q > 0 } ?: 1.0,
                it.optDouble("rate", 0.0).coerceAtLeast(0.0))
        }
        val party = o.optString("party").trim()
        if (party.isBlank() && items.isEmpty() &&
            fields.values.all { it.isBlank() }) return null
        BusinessDoc(
            id = newId(), type = def.id, title = def.title, party = party,
            dateText = LocalDate.now().toString(), items = items,
            fields = fields, body = o.optString("note").trim(),
            currency = o.optString("currency", "NPR").uppercase().takeIf {
                it in listOf("NPR", "AED", "USD", "INR", "EUR", "GBP", "AUD", "CAD")
            } ?: "NPR",
            taxPercent = o.optDouble("taxPercent", 0.0).coerceIn(0.0, 100.0),
            discount = o.optDouble("discount", 0.0).coerceAtLeast(0.0),
            shipping = o.optDouble("shipping", 0.0).coerceAtLeast(0.0),
            createdAt = System.currentTimeMillis())
    } catch (_: Exception) { null }
}

/** Demo values for every {{placeholder}} in a template-library body. */
fun demoTemplateFills(tpl: DocTemplate): Map<String, String> =
    templatePlaceholders(tpl.body).associateWith { demoPlaceholderValue(it) }

/** Prompt: AI fills a whole template-library document from user details. */
fun templateAiFillPrompt(tpl: DocTemplate, details: String): String = """
    Fill this ${tpl.country} ${tpl.category} template ("${tpl.title}") using the user's details.
    Keep the template's structure, tone and language. Replace every {{placeholder}} you can from the details; keep {{placeholder}} only where a fact is truly missing. Never invent names, amounts, dates or legal facts the user did not provide.
    Output ONLY the completed document, no explanation.
    Template:
    ${tpl.body}
    User details: $details
""".trimIndent()
