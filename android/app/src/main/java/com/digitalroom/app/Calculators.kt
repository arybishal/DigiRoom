package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.*

// =====================================================================
// Change #11 — Calculators / Converters / Developer / Text / SEO extra
// tools (curated from primefreetools.com, see docs-v2/CALCULATORS_PLAN.md).
// One generic framework: each tool declares fields + a pure compute
// function. No duplicates with existing tools (QR stays in UTM + QR,
// invoice tax stays in Invoices, SEO Toolkit unchanged). All on-device.
// =====================================================================

enum class CalcFieldKind { Number, Text, Date, Multiline, Choice }

data class CalcField(
    val key: String, val label: String, val default: String = "",
    val kind: CalcFieldKind = CalcFieldKind.Number,
    val options: List<String> = emptyList()
)

data class CalcDef(
    val id: String, val title: String, val category: String,
    val keywords: String, val icon: ImageVector, val description: String,
    val fields: List<CalcField>,
    val compute: (Map<String, String>) -> String
)

// ---------- Pure helpers (unit-tested) ----------
fun fmtNum(v: Double, decimals: Int = 2): String {
    if (v.isNaN() || v.isInfinite()) return "—"
    val s = String.format(Locale.US, "%,.${decimals}f", v)
    return if (decimals > 0) s.trimEnd('0').trimEnd('.') else s
}
fun money(v: Double): String = fmtNum(v, 2)
fun pct(v: Double): String = fmtNum(v, 2) + "%"

fun reqNum(m: Map<String, String>, key: String, label: String): Double {
    val raw = (m[key] ?: "").trim().replace(",", "")
    return raw.toDoubleOrNull()
        ?: throw IllegalArgumentException("Enter a valid number for $label")
}
fun optNum(m: Map<String, String>, key: String, default: Double = 0.0): Double =
    (m[key] ?: "").trim().replace(",", "").toDoubleOrNull() ?: default
fun reqText(m: Map<String, String>, key: String, label: String): String {
    val v = (m[key] ?: "")
    if (v.isBlank()) throw IllegalArgumentException("Enter $label")
    return v
}
fun parseDate(raw: String, label: String): LocalDate =
    try { LocalDate.parse(raw.trim()) }
    catch (e: Exception) { throw IllegalArgumentException("$label must be YYYY-MM-DD") }

// Finance math
fun emiPayment(principal: Double, annualRatePct: Double, months: Int): Double {
    if (months <= 0) throw IllegalArgumentException("Duration must be more than 0")
    val r = annualRatePct / 1200.0
    return if (r == 0.0) principal / months
    else principal * r * (1 + r).pow(months) / ((1 + r).pow(months) - 1)
}
fun compoundFutureValue(p: Double, annualRatePct: Double, years: Double,
                        compoundsPerYear: Int, monthlyAdd: Double): Double {
    val n = compoundsPerYear.coerceAtLeast(1)
    val r = annualRatePct / 100.0
    var fv = p * (1 + r / n).pow(n * years)
    if (monthlyAdd > 0) {
        val months = (years * 12).roundToInt()
        val mr = (1 + r / n).pow(n / 12.0) - 1
        fv += if (mr == 0.0) monthlyAdd * months
              else monthlyAdd * (((1 + mr).pow(months) - 1) / mr) * (1 + mr)
    }
    return fv
}
fun sipFutureValue(monthly: Double, annualReturnPct: Double, years: Double,
                   stepUpPct: Double): Pair<Double, Double> {
    val mr = annualReturnPct / 1200.0
    var fv = 0.0; var invested = 0.0; var amt = monthly
    val totalMonths = (years * 12).roundToInt()
    for (i in 1..totalMonths) {
        if (i > 1 && (i - 1) % 12 == 0) amt *= (1 + stepUpPct / 100.0)
        fv = (fv + amt) * (1 + mr); invested += amt
    }
    return fv to invested
}

// Health math
fun bmiValue(weightKg: Double, heightCm: Double): Double {
    if (heightCm <= 0) throw IllegalArgumentException("Height must be more than 0")
    val m = heightCm / 100.0; return weightKg / (m * m)
}
fun bmiCategory(bmi: Double): String = when {
    bmi < 18.5 -> "Underweight"; bmi < 25 -> "Normal"; bmi < 30 -> "Overweight"; else -> "Obese"
}
fun bmrValue(sex: String, weightKg: Double, heightCm: Double, age: Double): Double =
    10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == "Female") -161 else 5
fun bodyFatNavy(sex: String, heightCm: Double, neckCm: Double, waistCm: Double, hipCm: Double): Double {
    val h = heightCm / 2.54; val neck = neckCm / 2.54
    val waist = waistCm / 2.54; val hip = hipCm / 2.54
    val bf = if (sex == "Female") {
        if (waist + hip - neck <= 0) throw IllegalArgumentException("Check waist/hip/neck measurements")
        163.205 * log10(waist + hip - neck) - 97.684 * log10(h) - 78.387
    } else {
        if (waist - neck <= 0) throw IllegalArgumentException("Waist must be larger than neck")
        86.010 * log10(waist - neck) - 70.041 * log10(h) + 36.76
    }
    return bf.coerceIn(1.0, 70.0)
}
fun idealWeightDevine(sex: String, heightCm: Double): Double {
    val inchesOver5ft = heightCm / 2.54 - 60
    return (if (sex == "Female") 45.5 else 50.0) + 2.3 * inchesOver5ft
}
fun dogHumanAge(dogYears: Double): Double {
    if (dogYears <= 0) throw IllegalArgumentException("Dog age must be more than 0")
    return if (dogYears < 1) dogYears * 15 else 16 * ln(dogYears) + 31
}

// Unit conversion tables (factor to base unit)
val UNIT_TABLES: Map<String, Map<String, Double>> = mapOf(
    "length" to linkedMapOf("Millimetre" to 0.001, "Centimetre" to 0.01, "Metre" to 1.0,
        "Kilometre" to 1000.0, "Inch" to 0.0254, "Foot" to 0.3048, "Yard" to 0.9144, "Mile" to 1609.344),
    "weight" to linkedMapOf("Gram" to 0.001, "Kilogram" to 1.0, "Tonne" to 1000.0,
        "Ounce" to 0.028349523125, "Pound" to 0.45359237, "Stone" to 6.35029318),
    "area" to linkedMapOf("Square metre" to 1.0, "Square kilometre" to 1e6,
        "Square foot" to 0.09290304, "Square yard" to 0.83612736, "Acre" to 4046.8564224, "Hectare" to 10000.0),
    "volume" to linkedMapOf("Millilitre" to 0.001, "Litre" to 1.0, "Cubic metre" to 1000.0,
        "Teaspoon" to 0.00492892, "Tablespoon" to 0.0147868, "Cup" to 0.236588,
        "US gallon" to 3.78541, "UK gallon" to 4.54609),
    "speed" to linkedMapOf("Metre/second" to 1.0, "Kilometre/hour" to 1.0 / 3.6,
        "Mile/hour" to 0.44704, "Knot" to 0.514444, "Foot/second" to 0.3048),
    "data" to linkedMapOf("Byte" to 1.0, "Kilobyte (KB)" to 1000.0, "Megabyte (MB)" to 1e6,
        "Gigabyte (GB)" to 1e9, "Terabyte (TB)" to 1e12,
        "Kibibyte (KiB)" to 1024.0, "Mebibyte (MiB)" to 1048576.0,
        "Gibibyte (GiB)" to 1073741824.0, "Bit" to 0.125)
)
fun convertUnit(table: String, value: Double, from: String, to: String): Double {
    val t = UNIT_TABLES[table] ?: throw IllegalArgumentException("Unknown unit group")
    val f = t[from] ?: throw IllegalArgumentException("Unknown unit: $from")
    val tt = t[to] ?: throw IllegalArgumentException("Unknown unit: $to")
    return value * f / tt
}
fun convertTemp(value: Double, from: String, to: String): Double {
    val c = when (from) {
        "Celsius" -> value; "Fahrenheit" -> (value - 32) * 5 / 9; "Kelvin" -> value - 273.15
        else -> throw IllegalArgumentException("Unknown unit: $from")
    }
    return when (to) {
        "Celsius" -> c; "Fahrenheit" -> c * 9 / 5 + 32; "Kelvin" -> c + 273.15
        else -> throw IllegalArgumentException("Unknown unit: $to")
    }
}

// Roman numerals
fun toRoman(nIn: Int): String {
    if (nIn !in 1..3999) throw IllegalArgumentException("Roman numerals support 1 to 3999")
    var n = nIn; val sb = StringBuilder()
    val table = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C",
        90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
    for ((v, s) in table) while (n >= v) { sb.append(s); n -= v }
    return sb.toString()
}
fun fromRoman(sIn: String): Int {
    val s = sIn.trim().uppercase(Locale.US)
    if (s.isEmpty() || s.any { it !in "IVXLCDM" }) throw IllegalArgumentException("Not a Roman numeral")
    val vals = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)
    var total = 0; var prev = 0
    for (c in s.reversed()) {
        val v = vals[c]!!
        if (v < prev) total -= v else { total += v; prev = v }
    }
    if (toRoman(total) != s) throw IllegalArgumentException("Not a standard Roman numeral")
    return total
}

// Developer helpers
fun slugify(text: String): String = text.lowercase(Locale.US)
    .replace(Regex("[^a-z0-9]+"), "-").trim('-')
fun hashHex(text: String, algorithm: String): String =
    MessageDigest.getInstance(algorithm).digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
fun base64Encode(text: String): String =
    java.util.Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))
fun base64Decode(text: String): String = try {
    String(java.util.Base64.getMimeDecoder().decode(text.trim()), Charsets.UTF_8)
} catch (e: Exception) { throw IllegalArgumentException("Not valid Base64") }

fun formatJson(text: String): String {
    val t = text.trim()
    return try {
        when {
            t.startsWith("{") -> JSONObject(t).toString(2)
            t.startsWith("[") -> JSONArray(t).toString(2)
            else -> throw IllegalArgumentException("JSON must start with { or [")
        }
    } catch (e: IllegalArgumentException) { throw e }
    catch (e: Exception) { throw IllegalArgumentException("Invalid JSON: ${e.message}") }
}
fun csvEscape(v: String): String =
    if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
fun jsonArrayToCsv(text: String): String {
    val arr = try { JSONArray(text.trim()) }
        catch (e: Exception) { throw IllegalArgumentException("Paste a JSON array of objects") }
    if (arr.length() == 0) return "(empty array)"
    val keys = mutableListOf<String>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: throw IllegalArgumentException("Every item must be an object")
        o.keys().forEach { if (it !in keys) keys.add(it) }
    }
    val sb = StringBuilder(keys.joinToString(",") { csvEscape(it) })
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        sb.append("\n").append(keys.joinToString(",") { k ->
            csvEscape(if (o.isNull(k)) "" else o.opt(k)?.toString() ?: "") })
    }
    return sb.toString()
}
fun parseCsvRows(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>(); var row = mutableListOf<String>()
    var cell = StringBuilder(); var inQuotes = false; var i = 0
    val s = text.replace("\r\n", "\n")
    while (i < s.length) {
        val c = s[i]
        when {
            inQuotes && c == '"' && i + 1 < s.length && s[i + 1] == '"' -> { cell.append('"'); i++ }
            c == '"' -> inQuotes = !inQuotes
            !inQuotes && c == ',' -> { row.add(cell.toString()); cell = StringBuilder() }
            !inQuotes && c == '\n' -> { row.add(cell.toString()); cell = StringBuilder(); rows.add(row); row = mutableListOf() }
            else -> cell.append(c)
        }
        i++
    }
    row.add(cell.toString()); rows.add(row)
    return rows.filter { r -> r.any { it.isNotBlank() } }
}
fun csvToJsonArray(text: String): String {
    val rows = parseCsvRows(text)
    if (rows.size < 2) throw IllegalArgumentException("CSV needs a header row + at least one data row")
    val header = rows.first().map { it.trim() }
    val arr = JSONArray()
    for (r in rows.drop(1)) {
        val o = JSONObject()
        header.forEachIndexed { idx, h ->
            val v = r.getOrElse(idx) { "" }.trim()
            o.put(h, v.toDoubleOrNull()?.let { if (it % 1.0 == 0.0) it.toLong() else it } ?: v)
        }
        arr.put(o)
    }
    return arr.toString(2)
}
fun explainCron(expr: String): String {
    val parts = expr.trim().split(Regex("\\s+"))
    if (parts.size != 5) throw IllegalArgumentException("Cron needs 5 fields: minute hour day-of-month month day-of-week")
    val names = listOf("minute", "hour", "day of month", "month", "day of week")
    val dow = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    val months = listOf("", "January", "February", "March", "April", "May", "June", "July",
        "August", "September", "October", "November", "December")
    fun describe(idx: Int, v: String): String {
        fun label(x: String): String = when (idx) {
            3 -> months.getOrNull(x.toIntOrNull() ?: -1) ?: x
            4 -> dow.getOrNull(x.toIntOrNull() ?: -1) ?: x
            else -> x
        }
        return when {
            v == "*" -> "every ${names[idx]}"
            v.startsWith("*/") -> "every ${v.drop(2)} ${names[idx]}s"
            v.contains(",") -> "${names[idx]} in " + v.split(",").joinToString(", ") { label(it) }
            v.contains("-") -> "${names[idx]} ${label(v.substringBefore("-"))} to ${label(v.substringAfter("-"))}"
            v.contains("/") -> "${names[idx]} from ${label(v.substringBefore("/"))} every ${v.substringAfter("/")}"
            else -> "${names[idx]} = ${label(v)}"
        }
    }
    val lines = parts.mapIndexed { i, v -> "• ${names[i]}: $v — ${describe(i, v)}" }
    val time = if (parts[0].toIntOrNull() != null && parts[1].toIntOrNull() != null)
        "\nRuns at ${parts[1].padStart(2, '0')}:${parts[0].padStart(2, '0')}." else ""
    return "Cron: ${expr.trim()}\n" + lines.joinToString("\n") + time
}
fun hexToRgb(hexIn: String): Triple<Int, Int, Int> {
    var h = hexIn.trim().removePrefix("#")
    if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
    if (h.length != 6 || h.any { it !in "0123456789abcdefABCDEF" })
        throw IllegalArgumentException("HEX must look like #111111")
    return Triple(h.substring(0, 2).toInt(16), h.substring(2, 4).toInt(16), h.substring(4, 6).toInt(16))
}
fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Double, Double, Double> {
    val rf = r / 255.0; val gf = g / 255.0; val bf = b / 255.0
    val max = maxOf(rf, gf, bf); val min = minOf(rf, gf, bf); val l = (max + min) / 2
    if (max == min) return Triple(0.0, 0.0, l * 100)
    val d = max - min
    val s = if (l > 0.5) d / (2 - max - min) else d / (max + min)
    var h = when (max) {
        rf -> (gf - bf) / d + if (gf < bf) 6 else 0
        gf -> (bf - rf) / d + 2
        else -> (rf - gf) / d + 4
    }
    h *= 60
    return Triple(h, s * 100, l * 100)
}

// Text helpers
fun wordStats(text: String): Map<String, Int> {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return mapOf(
        "words" to words.size, "chars" to text.length,
        "charsNoSpaces" to text.count { !it.isWhitespace() },
        "sentences" to text.split(Regex("[.!?]+")).count { it.isNotBlank() },
        "lines" to if (text.isEmpty()) 0 else text.lines().size,
        "paragraphs" to text.split(Regex("\n\\s*\n")).count { it.isNotBlank() })
}
fun convertCase(text: String, mode: String): String = when (mode) {
    "UPPERCASE" -> text.uppercase(Locale.US)
    "lowercase" -> text.lowercase(Locale.US)
    "Title Case" -> text.lowercase(Locale.US).replace(Regex("(^|\\s)(\\S)")) {
        it.groupValues[1] + it.groupValues[2].uppercase(Locale.US) }
    "Sentence case" -> text.lowercase(Locale.US)
        .replace(Regex("(^|[.!?]\\s+)(\\S)")) { it.groupValues[1] + it.groupValues[2].uppercase(Locale.US) }
    "camelCase" -> slugify(text).split("-").filter { it.isNotEmpty() }
        .mapIndexed { i, w -> if (i == 0) w else w.replaceFirstChar { it.uppercaseChar() } }.joinToString("")
    "PascalCase" -> slugify(text).split("-").filter { it.isNotEmpty() }
        .joinToString("") { w -> w.replaceFirstChar { it.uppercaseChar() } }
    "snake_case" -> slugify(text).replace('-', '_')
    "kebab-case" -> slugify(text)
    "aLtErNaTiNg" -> text.mapIndexed { i, c -> if (i % 2 == 0) c.lowercaseChar() else c.uppercaseChar() }.joinToString("")
    else -> text
}
fun keywordDensity(text: String, keyword: String): Pair<Int, Double> {
    val words = text.lowercase(Locale.US).split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }
    val kw = keyword.trim().lowercase(Locale.US)
    if (kw.isBlank() || words.isEmpty()) return 0 to 0.0
    val kwWords = kw.split(Regex("\\s+")).size
    var count = 0
    if (kwWords == 1) count = words.count { it == kw }
    else for (i in 0..words.size - kwWords)
        if (words.subList(i, i + kwWords).joinToString(" ") == kw) count++
    return count to if (words.isEmpty()) 0.0 else count * kwWords * 100.0 / words.size
}
/** Rough Arial-like pixel width estimate for meta titles (labelled estimate). */
fun estimatePixelWidth(text: String, fontSizePx: Double = 20.0): Double {
    var w = 0.0
    for (c in text) w += when {
        c == ' ' -> 0.28; c in "iljtfI.,:;'|!" -> 0.30; c in "mwMW" -> 0.92
        c.isUpperCase() -> 0.68; c.isDigit() -> 0.56; else -> 0.52
    }
    return w * fontSizePx
}

// ---------- Field shorthands ----------
private fun nf(key: String, label: String, def: String = "") = CalcField(key, label, def)
private fun tf(key: String, label: String, def: String = "") =
    CalcField(key, label, def, CalcFieldKind.Text)
private fun mf(key: String, label: String, def: String = "") =
    CalcField(key, label, def, CalcFieldKind.Multiline)
private fun df(key: String, label: String, def: String) =
    CalcField(key, label, def, CalcFieldKind.Date)
private fun cf(key: String, label: String, options: List<String>) =
    CalcField(key, label, options.first(), CalcFieldKind.Choice, options)
private fun today(): String = LocalDate.now().toString()

private fun unitTool(id: String, title: String, table: String, icon: ImageVector): CalcDef {
    val units = UNIT_TABLES.getValue(table).keys.toList()
    return CalcDef(id, title, "Converters", "$title convert units", icon,
        "Convert $title units instantly.",
        listOf(nf("value", "Value", "1"), cf("from", "From", units),
            cf("to", "To", units.drop(1) + units.first()))) { m ->
        val v = reqNum(m, "value", "value")
        val from = m["from"] ?: units[0]; val to = m["to"] ?: units[1]
        val r = convertUnit(table, v, from, to)
        "${fmtNum(v, 6)} $from = ${fmtNum(r, 6)} $to\n\nAll units:\n" +
            units.joinToString("\n") { "• $it: ${fmtNum(convertUnit(table, v, from, it), 6)}" }
    }
}

// ---------- Calculators ----------
val CalculatorTools: List<CalcDef> = listOf(
    CalcDef("calc-percentage", "Percentage", "Calculators", "percentage percent increase decrease",
        Icons.Filled.Percent, "Percent of a number, increase/decrease, or what percent one number is of another.",
        listOf(cf("mode", "Mode", listOf("Percent of number", "Increase by %", "Decrease by %", "What percent?")),
            nf("a", "Number / percent", "20"), nf("b", "Of number / total", "500"))) { m ->
        val a = reqNum(m, "a", "first number"); val b = reqNum(m, "b", "second number")
        when (m["mode"]) {
            "Increase by %" -> "$b increased by ${pct(a)} = ${money(b * (1 + a / 100))}\nIncrease amount: ${money(b * a / 100)}"
            "Decrease by %" -> "$b decreased by ${pct(a)} = ${money(b * (1 - a / 100))}\nDecrease amount: ${money(b * a / 100)}"
            "What percent?" -> if (b == 0.0) throw IllegalArgumentException("Total cannot be 0")
                else "$a is ${pct(a * 100 / b)} of $b"
            else -> "${pct(a)} of $b = ${money(a * b / 100)}"
        }
    },
    CalcDef("calc-compound", "Compound Interest", "Calculators", "compound interest investment growth savings",
        Icons.Filled.TrendingUp, "Growth of savings/investment with compounding and optional monthly deposits.",
        listOf(nf("p", "Starting amount", "100000"), nf("r", "Annual rate %", "10"),
            nf("y", "Years", "10"), cf("n", "Compounds", listOf("Yearly", "Half-yearly", "Quarterly", "Monthly", "Daily")),
            nf("add", "Monthly deposit (optional)", "0"))) { m ->
        val p = reqNum(m, "p", "starting amount"); val r = reqNum(m, "r", "rate")
        val y = reqNum(m, "y", "years"); val add = optNum(m, "add")
        val n = mapOf("Yearly" to 1, "Half-yearly" to 2, "Quarterly" to 4, "Monthly" to 12, "Daily" to 365)[m["n"]] ?: 1
        val fv = compoundFutureValue(p, r, y, n, add)
        val deposited = p + add * (y * 12).roundToInt()
        "Future value: ${money(fv)}\nYou put in: ${money(deposited)}\nInterest earned: ${money(fv - deposited)}"
    },
    CalcDef("calc-simple-interest", "Simple Interest", "Calculators", "simple interest loan principal",
        Icons.Filled.Calculate, "Simple interest on a principal over time.",
        listOf(nf("p", "Principal", "50000"), nf("r", "Annual rate %", "12"), nf("y", "Years", "2"))) { m ->
        val p = reqNum(m, "p", "principal"); val r = reqNum(m, "r", "rate"); val y = reqNum(m, "y", "years")
        val i = p * r * y / 100
        "Interest: ${money(i)}\nTotal amount: ${money(p + i)}"
    },
    CalcDef("calc-loan-emi", "Loan EMI", "Calculators", "loan emi monthly payment interest bank",
        Icons.Filled.AccountBalance, "Monthly loan payment (EMI), total interest and total payable.",
        listOf(nf("p", "Loan amount", "500000"), nf("r", "Annual rate %", "12"), nf("y", "Years", "5"))) { m ->
        val p = reqNum(m, "p", "loan amount"); val r = reqNum(m, "r", "rate")
        val months = (reqNum(m, "y", "years") * 12).roundToInt()
        val emi = emiPayment(p, r, months)
        "Monthly EMI: ${money(emi)}\nMonths: $months\nTotal payable: ${money(emi * months)}\nTotal interest: ${money(emi * months - p)}"
    },
    CalcDef("calc-mortgage", "Mortgage", "Calculators", "mortgage home loan house down payment",
        Icons.Filled.Home, "Home loan payment with down payment and optional tax/insurance.",
        listOf(nf("price", "Home price", "8000000"), nf("down", "Down payment %", "20"),
            nf("r", "Annual rate %", "9"), nf("y", "Years", "20"),
            nf("extra", "Monthly tax + insurance (optional)", "0"))) { m ->
        val price = reqNum(m, "price", "home price"); val downPct = reqNum(m, "down", "down payment %")
        val loan = price * (1 - downPct / 100)
        val months = (reqNum(m, "y", "years") * 12).roundToInt()
        val pay = emiPayment(loan, reqNum(m, "r", "rate"), months)
        val extra = optNum(m, "extra")
        "Down payment: ${money(price * downPct / 100)}\nLoan amount: ${money(loan)}\n" +
            "Monthly principal + interest: ${money(pay)}\n" +
            if (extra > 0) "With tax/insurance: ${money(pay + extra)}\n" else "" +
            "Total interest: ${money(pay * months - loan)}"
    },
    CalcDef("calc-sip", "SIP / Investment", "Calculators", "sip investment mutual fund monthly returns",
        Icons.Filled.Savings, "Monthly investment (SIP) growth with optional yearly step-up.",
        listOf(nf("monthly", "Monthly investment", "10000"), nf("r", "Expected return % / year", "12"),
            nf("y", "Years", "10"), nf("step", "Yearly step-up % (optional)", "0"))) { m ->
        val (fv, invested) = sipFutureValue(reqNum(m, "monthly", "monthly investment"),
            reqNum(m, "r", "return"), reqNum(m, "y", "years"), optNum(m, "step"))
        "Future value: ${money(fv)}\nTotal invested: ${money(invested)}\nEstimated gains: ${money(fv - invested)}\n\nEstimate only — market returns are not guaranteed."
    },
    CalcDef("calc-profit-margin", "Profit Margin", "Calculators", "profit margin markup cost price business",
        Icons.Filled.Storefront, "Profit, margin % and markup % from cost and selling price.",
        listOf(nf("cost", "Cost price", "800"), nf("price", "Selling price", "1000"))) { m ->
        val cost = reqNum(m, "cost", "cost"); val price = reqNum(m, "price", "selling price")
        if (price == 0.0 || cost == 0.0) throw IllegalArgumentException("Prices cannot be 0")
        val profit = price - cost
        "Profit: ${money(profit)}\nMargin: ${pct(profit * 100 / price)}\nMarkup: ${pct(profit * 100 / cost)}"
    },
    CalcDef("calc-discount", "Discount", "Calculators", "discount sale offer price off",
        Icons.Filled.LocalOffer, "Sale price after discount, with quantity.",
        listOf(nf("price", "Original price", "2000"), nf("off", "Discount %", "25"), nf("qty", "Quantity", "1"))) { m ->
        val price = reqNum(m, "price", "price"); val off = reqNum(m, "off", "discount")
        val qty = optNum(m, "qty", 1.0)
        val each = price * (1 - off / 100)
        "Price each: ${money(each)}\nYou save each: ${money(price - each)}\nTotal for ${fmtNum(qty, 0)}: ${money(each * qty)}"
    },
    CalcDef("calc-gst-vat", "GST / VAT", "Calculators", "gst vat tax add remove inclusive",
        Icons.Filled.ReceiptLong, "Add tax to a price, or extract tax from a tax-inclusive price. Enter your local rate.",
        listOf(nf("amount", "Amount", "1000"), nf("rate", "Tax rate %", "13"),
            cf("mode", "Mode", listOf("Add tax", "Remove tax (inclusive)")))) { m ->
        val amt = reqNum(m, "amount", "amount"); val rate = reqNum(m, "rate", "tax rate")
        if (m["mode"] == "Remove tax (inclusive)") {
            val base = amt / (1 + rate / 100)
            "Base price: ${money(base)}\nTax inside: ${money(amt - base)}\nTotal: ${money(amt)}"
        } else "Tax: ${money(amt * rate / 100)}\nTotal with tax: ${money(amt * (1 + rate / 100))}"
    },
    CalcDef("calc-tip", "Tip", "Calculators", "tip restaurant bill split",
        Icons.Filled.Restaurant, "Tip amount and split per person.",
        listOf(nf("bill", "Bill amount", "2500"), nf("tip", "Tip %", "10"), nf("people", "People", "4"))) { m ->
        val bill = reqNum(m, "bill", "bill"); val tip = bill * reqNum(m, "tip", "tip %") / 100
        val people = optNum(m, "people", 1.0).coerceAtLeast(1.0)
        "Tip: ${money(tip)}\nTotal: ${money(bill + tip)}\nPer person (${fmtNum(people, 0)}): ${money((bill + tip) / people)}"
    },
    CalcDef("calc-salary", "Salary / Hourly", "Calculators", "salary hourly wage pay convert annual monthly",
        Icons.Filled.Payments, "Convert pay between hourly, daily, weekly, monthly and yearly.",
        listOf(nf("amount", "Pay amount", "60000"),
            cf("period", "This amount is", listOf("Per month", "Per year", "Per hour", "Per week")),
            nf("hours", "Hours per week", "40"))) { m ->
        val amt = reqNum(m, "amount", "pay amount"); val hpw = reqNum(m, "hours", "hours per week")
        if (hpw <= 0) throw IllegalArgumentException("Hours per week must be more than 0")
        val annual = when (m["period"]) {
            "Per year" -> amt; "Per hour" -> amt * hpw * 52; "Per week" -> amt * 52; else -> amt * 12
        }
        "Per hour: ${money(annual / (hpw * 52))}\nPer day (8h): ${money(annual / (hpw * 52) * 8)}\n" +
            "Per week: ${money(annual / 52)}\nPer month: ${money(annual / 12)}\nPer year: ${money(annual)}"
    },
    CalcDef("calc-overtime", "Overtime Pay", "Calculators", "overtime pay extra hours wage",
        Icons.Filled.Schedule, "Regular + overtime pay at your multiplier (e.g. 1.5x).",
        listOf(nf("rate", "Hourly rate", "300"), nf("reg", "Regular hours", "40"),
            nf("ot", "Overtime hours", "6"), nf("mult", "Overtime multiplier", "1.5"))) { m ->
        val rate = reqNum(m, "rate", "hourly rate")
        val regPay = rate * reqNum(m, "reg", "regular hours")
        val otPay = rate * reqNum(m, "mult", "multiplier") * reqNum(m, "ot", "overtime hours")
        "Regular pay: ${money(regPay)}\nOvertime pay: ${money(otPay)}\nTotal: ${money(regPay + otPay)}"
    },
    CalcDef("calc-bmi", "BMI", "Calculators", "bmi body mass index weight height health",
        Icons.Filled.MonitorWeight, "Body Mass Index and healthy weight range for your height.",
        listOf(nf("w", "Weight (kg)", "70"), nf("h", "Height (cm)", "170"))) { m ->
        val w = reqNum(m, "w", "weight"); val h = reqNum(m, "h", "height")
        val bmi = bmiValue(w, h); val hm = h / 100
        "BMI: ${fmtNum(bmi, 1)} (${bmiCategory(bmi)})\nHealthy weight range: ${fmtNum(18.5 * hm * hm, 1)}–${fmtNum(24.9 * hm * hm, 1)} kg"
    },
    CalcDef("calc-bmr-tdee", "BMR & TDEE", "Calculators", "bmr tdee calories metabolism maintenance",
        Icons.Filled.LocalFireDepartment, "Daily calories: BMR, maintenance (TDEE), lose/gain targets.",
        listOf(cf("sex", "Sex", listOf("Male", "Female")), nf("w", "Weight (kg)", "70"),
            nf("h", "Height (cm)", "170"), nf("age", "Age", "28"),
            cf("act", "Activity", listOf("Sedentary", "Light (1-3 days)", "Moderate (3-5 days)", "Active (6-7 days)", "Athlete")))) { m ->
        val bmr = bmrValue(m["sex"] ?: "Male", reqNum(m, "w", "weight"),
            reqNum(m, "h", "height"), reqNum(m, "age", "age"))
        val factor = mapOf("Sedentary" to 1.2, "Light (1-3 days)" to 1.375,
            "Moderate (3-5 days)" to 1.55, "Active (6-7 days)" to 1.725, "Athlete" to 1.9)[m["act"]] ?: 1.2
        val tdee = bmr * factor
        "BMR: ${fmtNum(bmr, 0)} kcal/day\nMaintenance (TDEE): ${fmtNum(tdee, 0)} kcal/day\n" +
            "Lose weight (-500): ${fmtNum(tdee - 500, 0)} kcal/day\nGain weight (+500): ${fmtNum(tdee + 500, 0)} kcal/day"
    },
    CalcDef("calc-body-fat", "Body Fat %", "Calculators", "body fat navy method percentage",
        Icons.Filled.FitnessCenter, "US Navy tape-measure body fat estimate (cm).",
        listOf(cf("sex", "Sex", listOf("Male", "Female")), nf("h", "Height (cm)", "170"),
            nf("neck", "Neck (cm)", "38"), nf("waist", "Waist (cm)", "85"),
            nf("hip", "Hip (cm, female only)", "95"))) { m ->
        val bf = bodyFatNavy(m["sex"] ?: "Male", reqNum(m, "h", "height"),
            reqNum(m, "neck", "neck"), reqNum(m, "waist", "waist"), optNum(m, "hip"))
        "Estimated body fat: ${pct(bf)}\n(Tape-measure estimate — not a medical measurement.)"
    },
    CalcDef("calc-ideal-weight", "Ideal Weight", "Calculators", "ideal weight healthy weight devine",
        Icons.Filled.Scale, "Ideal weight (Devine formula) and healthy BMI range.",
        listOf(cf("sex", "Sex", listOf("Male", "Female")), nf("h", "Height (cm)", "170"))) { m ->
        val h = reqNum(m, "h", "height"); val hm = h / 100
        "Ideal weight: ${fmtNum(idealWeightDevine(m["sex"] ?: "Male", h), 1)} kg\n" +
            "Healthy range (BMI 18.5–24.9): ${fmtNum(18.5 * hm * hm, 1)}–${fmtNum(24.9 * hm * hm, 1)} kg"
    },
    CalcDef("calc-age", "Age Calculator", "Calculators", "age date of birth years months days",
        Icons.Filled.Cake, "Exact age from date of birth, plus days lived and next birthday.",
        listOf(df("dob", "Date of birth", "2000-01-15"))) { m ->
        val dob = parseDate(reqText(m, "dob", "date of birth"), "Date of birth")
        val now = LocalDate.now()
        if (dob.isAfter(now)) throw IllegalArgumentException("Date of birth is in the future")
        val p = Period.between(dob, now)
        var next = dob.withYear(now.year)
        if (!next.isAfter(now)) next = next.plusYears(1)
        "Age: ${p.years} years, ${p.months} months, ${p.days} days\n" +
            "Total days lived: ${ChronoUnit.DAYS.between(dob, now)}\n" +
            "Next birthday: $next (in ${ChronoUnit.DAYS.between(now, next)} days)"
    },
    CalcDef("calc-date-diff", "Date Difference", "Calculators", "date difference days between dates duration",
        Icons.Filled.DateRange, "Days/weeks/months between two dates.",
        listOf(df("from", "From date", today()), df("to", "To date", today()))) { m ->
        val a = parseDate(reqText(m, "from", "from date"), "From date")
        val b = parseDate(reqText(m, "to", "to date"), "To date")
        val days = abs(ChronoUnit.DAYS.between(a, b))
        val p = Period.between(minOf(a, b), maxOf(a, b))
        "Difference: $days days\n= ${days / 7} weeks, ${days % 7} days\n" +
            "= ${p.years} years, ${p.months} months, ${p.days} days"
    },
    CalcDef("calc-pregnancy", "Pregnancy Due Date", "Calculators", "pregnancy due date ovulation fertile conception",
        Icons.Filled.ChildCare, "Due date and ovulation estimate from last period (Naegele rule).",
        listOf(df("lmp", "First day of last period", today()), nf("cycle", "Cycle length (days)", "28"))) { m ->
        val lmp = parseDate(reqText(m, "lmp", "last period date"), "Last period")
        val cycle = optNum(m, "cycle", 28.0).roundToInt().coerceIn(20, 45)
        val due = lmp.plusDays(280L + (cycle - 28))
        val ovulation = lmp.plusDays((cycle - 14).toLong())
        val weeks = ChronoUnit.DAYS.between(lmp, LocalDate.now()) / 7
        "Estimated due date: $due\nOvulation (this cycle): $ovulation\n" +
            "Fertile window: ${ovulation.minusDays(5)} to ${ovulation.plusDays(1)}\n" +
            "You are about week ${weeks.coerceAtLeast(0)} today.\n\n" +
            "Estimate only — not medical advice. Confirm dates with your clinician."
    },
    CalcDef("calc-gpa", "GPA", "Calculators", "gpa grade point average school college",
        Icons.Filled.School, "GPA from subjects: one per line as GRADE CREDITS (e.g. A 3, B+ 4).",
        listOf(mf("subjects", "Subjects (grade credits per line)", "A 3\nB+ 4\nA- 3\nB 2"))) { m ->
        val points = mapOf("A+" to 4.0, "A" to 4.0, "A-" to 3.7, "B+" to 3.3, "B" to 3.0,
            "B-" to 2.7, "C+" to 2.3, "C" to 2.0, "C-" to 1.7, "D+" to 1.3, "D" to 1.0, "F" to 0.0)
        var totalPoints = 0.0; var totalCredits = 0.0; var count = 0
        for (line in reqText(m, "subjects", "subjects").lines()) {
            val parts = line.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            if (parts.isEmpty()) continue
            if (parts.size < 2) throw IllegalArgumentException("Line \"$line\" needs grade + credits, e.g. A 3")
            val g = points[parts[0].uppercase(Locale.US)]
                ?: throw IllegalArgumentException("Unknown grade \"${parts[0]}\" (use A+ to F)")
            val c = parts[1].toDoubleOrNull() ?: throw IllegalArgumentException("Credits must be a number in \"$line\"")
            totalPoints += g * c; totalCredits += c; count++
        }
        if (totalCredits == 0.0) throw IllegalArgumentException("Add at least one subject")
        "GPA: ${fmtNum(totalPoints / totalCredits, 2)} / 4.0\nSubjects: $count\nTotal credits: ${fmtNum(totalCredits, 1)}"
    },
    CalcDef("calc-pizza", "Pizza / Party", "Calculators", "pizza party food order slices people",
        Icons.Filled.LocalPizza, "How many pizzas for your group, and cost split.",
        listOf(nf("people", "People", "8"), nf("slices", "Slices per person", "3"),
            nf("per", "Slices per pizza", "8"), nf("price", "Price per pizza (optional)", "0"))) { m ->
        val people = reqNum(m, "people", "people"); val each = reqNum(m, "slices", "slices per person")
        val per = reqNum(m, "per", "slices per pizza")
        if (per <= 0) throw IllegalArgumentException("Slices per pizza must be more than 0")
        val pizzas = ceil(people * each / per).toInt()
        val price = optNum(m, "price")
        "Order: $pizzas pizza(s) (${pizzas * per.toInt()} slices for ${fmtNum(people * each, 0)} needed)" +
            if (price > 0) "\nTotal: ${money(pizzas * price)}\nPer person: ${money(pizzas * price / people)}" else ""
    },
    CalcDef("calc-dog-age", "Dog Age", "Calculators", "dog age human years pet",
        Icons.Filled.Pets, "Dog age in human years (UC San Diego epigenetic formula).",
        listOf(nf("age", "Dog age (years)", "5"))) { m ->
        val age = reqNum(m, "age", "dog age")
        "Your dog is about ${fmtNum(dogHumanAge(age), 1)} human years old."
    }
)

// ---------- Converters ----------
val ConverterTools: List<CalcDef> = listOf(
    unitTool("conv-length", "Length Converter", "length", Icons.Filled.Straighten),
    unitTool("conv-weight", "Weight Converter", "weight", Icons.Filled.Scale),
    CalcDef("conv-temp", "Temperature", "Converters", "temperature celsius fahrenheit kelvin convert",
        Icons.Filled.Thermostat, "Celsius / Fahrenheit / Kelvin conversion.",
        listOf(nf("value", "Value", "37"),
            cf("from", "From", listOf("Celsius", "Fahrenheit", "Kelvin")),
            cf("to", "To", listOf("Fahrenheit", "Celsius", "Kelvin")))) { m ->
        val v = reqNum(m, "value", "value")
        "${fmtNum(v)}° ${m["from"]} = ${fmtNum(convertTemp(v, m["from"] ?: "Celsius", m["to"] ?: "Fahrenheit"))}° ${m["to"]}"
    },
    unitTool("conv-area", "Area Converter", "area", Icons.Filled.CropSquare),
    unitTool("conv-volume", "Volume Converter", "volume", Icons.Filled.LocalDrink),
    unitTool("conv-speed", "Speed Converter", "speed", Icons.Filled.Speed),
    unitTool("conv-data", "Data Storage", "data", Icons.Filled.Storage),
    CalcDef("conv-currency", "Currency (Manual Rate)", "Converters", "currency converter exchange rate money",
        Icons.Filled.CurrencyExchange, "Convert with a rate you enter (no fake live rates — check today's rate first).",
        listOf(nf("amount", "Amount", "100"), tf("from", "From currency", "USD"),
            tf("to", "To currency", "NPR"), nf("rate", "Rate: 1 From = ? To", "133"))) { m ->
        val amt = reqNum(m, "amount", "amount"); val rate = reqNum(m, "rate", "rate")
        val from = (m["from"] ?: "USD").uppercase(Locale.US); val to = (m["to"] ?: "NPR").uppercase(Locale.US)
        "${money(amt)} $from = ${money(amt * rate)} $to\n(at your entered rate 1 $from = ${fmtNum(rate, 4)} $to)"
    },
    CalcDef("conv-base", "Number Base", "Converters", "binary hex octal decimal number base convert",
        Icons.Filled.Numbers, "Convert between binary, octal, decimal and hexadecimal.",
        listOf(tf("value", "Number", "255"),
            cf("from", "Input base", listOf("Decimal", "Binary", "Octal", "Hexadecimal")))) { m ->
        val radix = mapOf("Decimal" to 10, "Binary" to 2, "Octal" to 8, "Hexadecimal" to 16)[m["from"]] ?: 10
        val v = reqText(m, "value", "number").trim().toLongOrNull(radix)
            ?: throw IllegalArgumentException("Not a valid ${m["from"]} number")
        "Decimal: $v\nBinary: ${v.toString(2)}\nOctal: ${v.toString(8)}\nHexadecimal: ${v.toString(16).uppercase(Locale.US)}"
    },
    CalcDef("conv-roman", "Roman Numerals", "Converters", "roman numerals convert number",
        Icons.Filled.FormatListNumbered, "Number to Roman, or Roman to number (auto-detected).",
        listOf(tf("value", "Number or Roman numeral", "2026"))) { m ->
        val raw = reqText(m, "value", "value").trim()
        val asNum = raw.toIntOrNull()
        if (asNum != null) "$asNum = ${toRoman(asNum)}"
        else "${raw.uppercase(Locale.US)} = ${fromRoman(raw)}"
    },
    CalcDef("conv-timezone", "Time Zone", "Converters", "time zone convert world clock meeting",
        Icons.Filled.Public, "Convert a time between cities (today's date, daylight saving aware).",
        listOf(tf("time", "Time (HH:mm)", "18:00"),
            cf("from", "From", listOf("Asia/Kathmandu", "Asia/Dubai", "Asia/Kolkata", "Asia/Dhaka",
                "Europe/London", "America/New_York", "America/Los_Angeles", "Australia/Sydney", "UTC")),
            cf("to", "To", listOf("Asia/Dubai", "Asia/Kathmandu", "Asia/Kolkata", "Europe/London",
                "America/New_York", "America/Los_Angeles", "Australia/Sydney", "UTC")))) { m ->
        val time = try { LocalTime.parse(reqText(m, "time", "time").trim()) }
            catch (e: Exception) { throw IllegalArgumentException("Time must be HH:mm, e.g. 18:30") }
        val fromZone = ZoneId.of(m["from"] ?: "Asia/Kathmandu")
        val toZone = ZoneId.of(m["to"] ?: "Asia/Dubai")
        val src = LocalDateTime.of(LocalDate.now(), time).atZone(fromZone)
        val dst = src.withZoneSameInstant(toZone)
        val fmt = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.US)
        "${src.format(fmt)} (${m["from"]})\n= ${dst.format(fmt)} (${m["to"]})"
    }
)

// ---------- Developer tools ----------
val DeveloperTools: List<CalcDef> = listOf(
    CalcDef("dev-json", "JSON Formatter", "Developer Tools", "json formatter validator pretty print",
        Icons.Filled.DataObject, "Format and validate JSON. Nothing leaves your phone.",
        listOf(mf("json", "Paste JSON", "{\"name\":\"DigiRoom\",\"tools\":55}"),
            cf("mode", "Mode", listOf("Pretty (indent)", "Minify")))) { m ->
        val raw = reqText(m, "json", "JSON")
        val pretty = formatJson(raw)
        if (m["mode"] == "Minify") JSONObject().let {
            val t = raw.trim()
            if (t.startsWith("[")) JSONArray(t).toString() else JSONObject(t).toString()
        } else "✓ Valid JSON\n\n$pretty"
    },
    CalcDef("dev-json-csv", "JSON ↔ CSV", "Developer Tools", "json csv convert spreadsheet",
        Icons.Filled.TableChart, "Convert a JSON array of objects to CSV, or CSV back to JSON.",
        listOf(mf("input", "Paste JSON array or CSV", "[{\"name\":\"Asha\",\"sales\":120},{\"name\":\"Bikash\",\"sales\":95}]"),
            cf("mode", "Mode", listOf("JSON to CSV", "CSV to JSON")))) { m ->
        val raw = reqText(m, "input", "input")
        if (m["mode"] == "CSV to JSON") csvToJsonArray(raw) else jsonArrayToCsv(raw)
    },
    CalcDef("dev-base64", "Base64", "Developer Tools", "base64 encode decode",
        Icons.Filled.Lock, "Base64 encode or decode text.",
        listOf(mf("input", "Text", "Hello DigiRoom"),
            cf("mode", "Mode", listOf("Encode", "Decode")))) { m ->
        val raw = reqText(m, "input", "text")
        if (m["mode"] == "Decode") base64Decode(raw) else base64Encode(raw)
    },
    CalcDef("dev-url", "URL Encode/Decode", "Developer Tools", "url encode decode percent",
        Icons.Filled.Link, "Percent-encode or decode a URL/text.",
        listOf(mf("input", "Text / URL", "https://example.com/search?q=nepali food"),
            cf("mode", "Mode", listOf("Encode", "Decode")))) { m ->
        val raw = reqText(m, "input", "text")
        try {
            if (m["mode"] == "Decode") URLDecoder.decode(raw, "UTF-8")
            else URLEncoder.encode(raw, "UTF-8").replace("+", "%20")
        } catch (e: Exception) { throw IllegalArgumentException("Could not ${m["mode"]?.lowercase(Locale.US)} that text") }
    },
    CalcDef("dev-uuid", "UUID Generator", "Developer Tools", "uuid guid generator random id",
        Icons.Filled.Fingerprint, "Generate random UUID v4 values.",
        listOf(nf("count", "How many (1-50)", "5"))) { m ->
        val count = optNum(m, "count", 5.0).roundToInt().coerceIn(1, 50)
        (1..count).joinToString("\n") { UUID.randomUUID().toString() }
    },
    CalcDef("dev-password", "Password Generator", "Developer Tools", "password generator secure random",
        Icons.Filled.Password, "Strong random passwords, generated on-device.",
        listOf(nf("len", "Length (8-64)", "16"), nf("count", "How many (1-20)", "5"),
            cf("symbols", "Symbols", listOf("Include symbols", "Letters + numbers only")))) { m ->
        val len = optNum(m, "len", 16.0).roundToInt().coerceIn(8, 64)
        val count = optNum(m, "count", 5.0).roundToInt().coerceIn(1, 20)
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789" +
            if (m["symbols"] == "Include symbols") "!@#$%^&*()-_=+[]{}" else ""
        val rnd = SecureRandom()
        (1..count).joinToString("\n") {
            (1..len).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
        }
    },
    CalcDef("dev-hash", "Hash Generator", "Developer Tools", "hash sha256 md5 checksum",
        Icons.Filled.Tag, "SHA-256 / SHA-512 / SHA-1 / MD5 hash of text.",
        listOf(mf("input", "Text", "DigiRoom"),
            cf("algo", "Algorithm", listOf("SHA-256", "SHA-512", "SHA-1", "MD5")))) { m ->
        hashHex(reqText(m, "input", "text"), m["algo"] ?: "SHA-256")
    },
    CalcDef("dev-regex", "Regex Tester", "Developer Tools", "regex regular expression test match",
        Icons.Filled.Code, "Test a regular expression against sample text.",
        listOf(tf("pattern", "Pattern", "\\b\\d{4}\\b"),
            mf("text", "Test text", "Launched in 2026 with 55 tools"),
            cf("flags", "Flags", listOf("None", "Ignore case", "Multiline", "Ignore case + Multiline")))) { m ->
        val opts = when (m["flags"]) {
            "Ignore case" -> setOf(RegexOption.IGNORE_CASE)
            "Multiline" -> setOf(RegexOption.MULTILINE)
            "Ignore case + Multiline" -> setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
            else -> emptySet()
        }
        val regex = try { Regex(reqText(m, "pattern", "pattern"), opts) }
            catch (e: Exception) { throw IllegalArgumentException("Invalid regex: ${e.message}") }
        val matches = regex.findAll(m["text"] ?: "").toList()
        if (matches.isEmpty()) "No matches."
        else "${matches.size} match(es):\n" + matches.joinToString("\n") {
            "• \"${it.value}\" at ${it.range.first}–${it.range.last}" +
                if (it.groupValues.size > 1) "  groups: ${it.groupValues.drop(1)}" else ""
        }
    },
    CalcDef("dev-cron", "Cron Explainer", "Developer Tools", "cron schedule expression parser explain",
        Icons.Filled.Schedule, "Explain a 5-field cron expression in plain words.",
        listOf(tf("expr", "Cron expression", "30 9 * * 1"))) { m ->
        explainCron(reqText(m, "expr", "cron expression"))
    },
    CalcDef("dev-color", "Color Converter", "Developer Tools", "color hex rgb hsl converter picker",
        Icons.Filled.Palette, "HEX to RGB/HSL, or RGB to HEX/HSL.",
        listOf(tf("input", "HEX (#111111) or R,G,B", "#4F46E5"))) { m ->
        val raw = reqText(m, "input", "color").trim()
        val (r, g, b) = if (raw.contains(",")) {
            val p = raw.split(",").map { it.trim().toIntOrNull()
                ?: throw IllegalArgumentException("RGB must look like 79,70,229") }
            if (p.size != 3 || p.any { it !in 0..255 }) throw IllegalArgumentException("RGB values must be 0-255")
            Triple(p[0], p[1], p[2])
        } else hexToRgb(raw)
        val (h, s, l) = rgbToHsl(r, g, b)
        val hex = "#%02X%02X%02X".format(r, g, b)
        "HEX: $hex\nRGB: rgb($r, $g, $b)\nHSL: hsl(${fmtNum(h, 0)}, ${fmtNum(s, 0)}%, ${fmtNum(l, 0)}%)"
    },
    CalcDef("dev-slug", "Slug Generator", "Developer Tools", "slug url generator permalink",
        Icons.Filled.Link, "Turn a title into a clean URL slug.",
        listOf(tf("input", "Title", "10 Best Nepali Food Places in Dubai!"))) { m ->
        slugify(reqText(m, "input", "title")).ifBlank { throw IllegalArgumentException("Nothing slug-able in that title") }
    }
)

// ---------- Text tools ----------
val TextTools: List<CalcDef> = listOf(
    CalcDef("text-counter", "Word Counter", "Text Tools", "word character counter count reading time",
        Icons.Filled.FormatListNumbered, "Words, characters, sentences, lines and reading time.",
        listOf(mf("text", "Paste text", "DigiRoom helps you create faster."))) { m ->
        val text = m["text"] ?: ""
        val s = wordStats(text)
        "Words: ${s["words"]}\nCharacters: ${s["chars"]}\nCharacters (no spaces): ${s["charsNoSpaces"]}\n" +
            "Sentences: ${s["sentences"]}\nLines: ${s["lines"]}\nParagraphs: ${s["paragraphs"]}\n" +
            "Reading time: ~${fmtNum((s["words"] ?: 0) / 200.0, 1)} min\nSpeaking time: ~${fmtNum((s["words"] ?: 0) / 130.0, 1)} min"
    },
    CalcDef("text-case", "Case Converter", "Text Tools", "case converter upper lower title camel snake",
        Icons.Filled.TextFields, "Convert text case: upper, lower, title, camel, snake and more.",
        listOf(mf("text", "Text", "hello digi room"),
            cf("mode", "Convert to", listOf("Title Case", "UPPERCASE", "lowercase", "Sentence case",
                "camelCase", "PascalCase", "snake_case", "kebab-case", "aLtErNaTiNg")))) { m ->
        convertCase(reqText(m, "text", "text"), m["mode"] ?: "Title Case")
    },
    CalcDef("text-lorem", "Lorem Ipsum", "Text Tools", "lorem ipsum dummy placeholder text generator",
        Icons.Filled.Article, "Placeholder paragraphs for design mockups.",
        listOf(nf("paras", "Paragraphs (1-10)", "3"))) { m ->
        val bank = ("lorem ipsum dolor sit amet consectetur adipiscing elit sed do eiusmod " +
            "tempor incididunt ut labore et dolore magna aliqua enim ad minim veniam quis " +
            "nostrud exercitation ullamco laboris nisi aliquip ex ea commodo consequat").split(" ")
        val rnd = kotlin.random.Random(42)
        val count = optNum(m, "paras", 3.0).roundToInt().coerceIn(1, 10)
        (1..count).joinToString("\n\n") {
            (1..4).joinToString(" ") {
                val words = (8..14).random(rnd)
                (1..words).joinToString(" ") { bank[rnd.nextInt(bank.size)] }
                    .replaceFirstChar { it.uppercaseChar() } + "."
            }
        }
    },
    CalcDef("text-dedupe", "Remove Duplicate Lines", "Text Tools", "remove duplicate lines unique list clean",
        Icons.Filled.FilterList, "Keep each line once (first occurrence wins).",
        listOf(mf("text", "One item per line", "apple\nbanana\napple\nmango\nbanana"),
            cf("case", "Case", listOf("Ignore case", "Exact match")))) { m ->
        val lines = reqText(m, "text", "text").lines()
        val seen = mutableSetOf<String>(); val out = mutableListOf<String>()
        for (line in lines) {
            val key = if (m["case"] == "Ignore case") line.trim().lowercase(Locale.US) else line.trim()
            if (key.isNotEmpty() && seen.add(key)) out.add(line.trim())
        }
        "${out.size} unique line(s), removed ${lines.count { it.isNotBlank() } - out.size}:\n\n" + out.joinToString("\n")
    },
    CalcDef("text-sort", "Sort Lines", "Text Tools", "sort lines alphabetical list order",
        Icons.Filled.SortByAlpha, "Sort lines A-Z, Z-A, by length, or shuffle.",
        listOf(mf("text", "One item per line", "banana\nApple\nmango"),
            cf("mode", "Order", listOf("A to Z", "Z to A", "Shortest first", "Longest first", "Shuffle")))) { m ->
        val lines = reqText(m, "text", "text").lines().map { it.trim() }.filter { it.isNotEmpty() }
        when (m["mode"]) {
            "Z to A" -> lines.sortedByDescending { it.lowercase(Locale.US) }
            "Shortest first" -> lines.sortedBy { it.length }
            "Longest first" -> lines.sortedByDescending { it.length }
            "Shuffle" -> lines.shuffled()
            else -> lines.sortedBy { it.lowercase(Locale.US) }
        }.joinToString("\n")
    },
    CalcDef("text-find-replace", "Find & Replace", "Text Tools", "find replace text substitute",
        Icons.Filled.FindReplace, "Replace every occurrence, plain or regex.",
        listOf(mf("text", "Text", "DigiRoom is great. DigiRoom is fast."),
            tf("find", "Find", "DigiRoom"), tf("replace", "Replace with", "DigitalRoom"),
            cf("mode", "Mode", listOf("Plain text", "Regex")))) { m ->
        val text = reqText(m, "text", "text"); val find = reqText(m, "find", "find text")
        val replacement = m["replace"] ?: ""
        if (m["mode"] == "Regex") {
            val regex = try { Regex(find) }
                catch (e: Exception) { throw IllegalArgumentException("Invalid regex: ${e.message}") }
            val n = regex.findAll(text).count()
            "Replaced $n occurrence(s):\n\n" + regex.replace(text, replacement)
        } else {
            val n = text.split(find).size - 1
            "Replaced $n occurrence(s):\n\n" + text.replace(find, replacement)
        }
    },
    CalcDef("text-diff", "Text Diff", "Text Tools", "text diff compare difference changes",
        Icons.Filled.Compare, "Line-by-line comparison: added, removed and unchanged lines.",
        listOf(mf("a", "Original text", "line one\nline two\nline three"),
            mf("b", "New text", "line one\nline 2 changed\nline three\nline four"))) { m ->
        val a = (m["a"] ?: "").lines(); val b = (m["b"] ?: "").lines()
        // LCS on lines (small inputs; capped for safety).
        if (a.size > 400 || b.size > 400) throw IllegalArgumentException("Keep each side under 400 lines")
        val dp = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed())
            dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        val out = mutableListOf<String>(); var i = 0; var j = 0; var added = 0; var removed = 0
        while (i < a.size && j < b.size) {
            when {
                a[i] == b[j] -> { out.add("  ${a[i]}"); i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> { out.add("- ${a[i]}"); removed++; i++ }
                else -> { out.add("+ ${b[j]}"); added++; j++ }
            }
        }
        while (i < a.size) { out.add("- ${a[i]}"); removed++; i++ }
        while (j < b.size) { out.add("+ ${b[j]}"); added++; j++ }
        "+$added added, -$removed removed\n\n" + out.joinToString("\n")
    }
)

// ---------- SEO extra (non-duplicates of SEO Toolkit) ----------
val SeoExtraTools: List<CalcDef> = listOf(
    CalcDef("seo-density", "Keyword Density", "SEO Tools", "keyword density seo percentage analyse",
        Icons.Filled.Analytics, "How often your keyword appears in the text (healthy range roughly 1-2%).",
        listOf(mf("text", "Paste article text", ""), tf("keyword", "Keyword", "digital marketing"))) { m ->
        val (count, density) = keywordDensity(reqText(m, "text", "article text"),
            reqText(m, "keyword", "keyword"))
        val words = wordStats(m["text"] ?: "")["words"] ?: 0
        "Keyword: \"${m["keyword"]}\"\nOccurrences: $count\nTotal words: $words\nDensity: ${pct(density)}\n" +
            when {
                density == 0.0 -> "Not found — add it naturally in title, intro and headings."
                density < 0.5 -> "A bit low — could appear a few more times naturally."
                density <= 2.5 -> "Healthy range."
                else -> "High — risk of keyword stuffing, reduce repetition."
            }
    },
    CalcDef("seo-meta-width", "Meta Title Width", "SEO Tools", "meta title pixel width serp google length",
        Icons.Filled.Straighten, "Estimated Google title/description width in pixels (estimate, fonts vary).",
        listOf(tf("title", "Meta title", "Best Digital Marketing Tools in Nepal"),
            mf("desc", "Meta description (optional)", ""))) { m ->
        val title = reqText(m, "title", "meta title")
        val tw = estimatePixelWidth(title)
        val sb = StringBuilder()
        sb.append("Title: ${title.length} chars, ~${fmtNum(tw, 0)}px (Google shows ~580px)\n")
        sb.append(if (tw <= 580) "✓ Title should fit." else "✗ Title may be cut off — shorten it.")
        val desc = (m["desc"] ?: "").trim()
        if (desc.isNotEmpty()) {
            val dw = estimatePixelWidth(desc, 14.0)
            sb.append("\n\nDescription: ${desc.length} chars, ~${fmtNum(dw, 0)}px (Google shows ~920px)\n")
            sb.append(if (dw <= 920) "✓ Description should fit." else "✗ Description may be cut off.")
        }
        sb.toString()
    },
    CalcDef("seo-robots", "Robots.txt Generator", "SEO Tools", "robots txt generator crawl block ai bots",
        Icons.Filled.SmartToy, "Generate a robots.txt with sitemap and optional AI-bot blocking.",
        listOf(tf("sitemap", "Sitemap URL", "https://example.com/sitemap.xml"),
            mf("disallow", "Disallow paths (one per line)", "/admin/\n/cart/"),
            cf("ai", "AI crawlers", listOf("Allow AI crawlers", "Block AI crawlers")))) { m ->
        val sb = StringBuilder("User-agent: *\n")
        (m["disallow"] ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }
            .forEach { sb.append("Disallow: ${if (it.startsWith("/")) it else "/$it"}\n") }
        sb.append("Allow: /\n")
        if (m["ai"] == "Block AI crawlers") {
            for (bot in listOf("GPTBot", "ClaudeBot", "CCBot", "Google-Extended", "PerplexityBot", "Bytespider"))
                sb.append("\nUser-agent: $bot\nDisallow: /\n")
        }
        val sitemap = (m["sitemap"] ?: "").trim()
        if (sitemap.isNotEmpty()) sb.append("\nSitemap: $sitemap\n")
        sb.toString().trim()
    },
    CalcDef("seo-llms", "LLMS.txt Generator", "SEO Tools", "llms txt ai search generator",
        Icons.Filled.Description, "Generate an llms.txt so AI tools understand your site.",
        listOf(tf("name", "Site name", "My Website"),
            mf("summary", "One-line summary", "What this site is about."),
            mf("links", "Key pages (Title | URL per line)", "Home | https://example.com/\nBlog | https://example.com/blog"))) { m ->
        val sb = StringBuilder("# ${reqText(m, "name", "site name")}\n\n> ${(m["summary"] ?: "").trim()}\n\n## Key pages\n")
        (m["links"] ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val parts = line.split("|").map { it.trim() }
            if (parts.size >= 2) sb.append("- [${parts[0]}](${parts[1]})\n")
            else sb.append("- $line\n")
        }
        sb.toString().trim()
    }
)

val AllCalcTools: List<CalcDef> =
    CalculatorTools + ConverterTools + DeveloperTools + TextTools + SeoExtraTools +
        GulfCalcTools // change #17: gratuity / UAE VAT / Hijri / leave / gold / zakat

fun calcToolById(id: String): CalcDef? = AllCalcTools.firstOrNull { it.id == id }

// ---------- Generic screen ----------
@Composable
fun CalcToolScreen(toolId: String, onBack: () -> Unit, toast: (String) -> Unit) {
    val def = calcToolById(toolId)
    if (def == null) {
        Screen("Tool", onBack) { Text("Tool not found.", color = Muted) }
        return
    }
    val values = remember(toolId) {
        mutableStateMapOf<String, String>().apply {
            def.fields.forEach { put(it.key, it.default) }
        }
    }
    var result by remember(toolId) { mutableStateOf("") }
    var error by remember(toolId) { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    fun calculate() {
        try {
            result = def.compute(values.toMap()); error = ""
        } catch (e: IllegalArgumentException) {
            error = e.message ?: "Check your inputs"; result = ""
        } catch (e: Exception) {
            error = "Could not calculate: ${e.message}"; result = ""
        }
    }
    Screen(def.title, onBack) {
        LazyColumn(state = rememberRestoredLazyListState("calc-$toolId"),
            modifier = Modifier.fillMaxSize()) {
            item {
                Text(def.description, color = Muted, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(16.dp))
            }
            items(def.fields.size, key = { def.fields[it].key },
                contentType = { def.fields[it].kind }) { idx ->
                val f = def.fields[idx]
                when (f.kind) {
                    CalcFieldKind.Choice -> {
                        Text(f.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            f.options.forEach { opt ->
                                Chip(opt, values[f.key] == opt) { values[f.key] = opt }
                            }
                        }
                    }
                    CalcFieldKind.Multiline ->
                        Field(values[f.key] ?: "", { values[f.key] = it }, f.label,
                            singleLine = false, minLines = 4)
                    else ->
                        Field(values[f.key] ?: "", { values[f.key] = it }, f.label)
                }
                Spacer(Modifier.height(12.dp))
            }
            item {
                PillButton("Calculate", Modifier.fillMaxWidth()) { calculate() }
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(error, color = androidx.compose.ui.graphics.Color(0xFFB3261E), fontSize = 14.sp)
                    }
                }
                if (result.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Result", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Muted)
                        Spacer(Modifier.height(8.dp))
                        Text(result, color = Ink, fontSize = 15.sp, lineHeight = 22.sp,
                            fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.height(14.dp))
                        PillButton("Copy result", Modifier.fillMaxWidth(), dark = false) {
                            clipboard.setText(AnnotatedString(result)); toast("Copied")
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
