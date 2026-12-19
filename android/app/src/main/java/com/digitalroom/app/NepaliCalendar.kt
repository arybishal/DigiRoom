package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.sin

// =====================================================================
// Full Nepali Calendar (v0.9.3): BS month grid, festival/holiday
// markers, date detail, upcoming festivals, approximate tithi, and the
// BS <-> AD converter. BS month lengths + conversion live in
// ExtraTools091.kt (BS_MONTH_DAYS / bsToAd / adToBs / BsDate) and are
// reused here, not duplicated.
//
// Festival/holiday data coverage & accuracy:
//  - BS 2082 and 2083: compiled Dec 2026 from the Ministry of Home
//    Affairs public-holiday gazette lists for 2082/2083 as reproduced
//    by CollegeNP / NepalHRM, cross-checked against published patro
//    festival calendars (Dashain/Tihar sub-days, Kojagrat, Kag/Kukur
//    Tihar). These are the official dates.
//  - Eid al-Fitr 2083 (26 Falgun = 10 Mar 2027) is an estimate: the
//    gazette leaves Eid undated pending moon sighting. Ram Nawami
//    after 2083 falls on 2 Baisakh 2084 (15 Apr 2027, expected).
//    Both are flagged approximate in the data and in the UI.
//  - Other BS years in the grid range (2079-2081, 2084-2086): only
//    fixed-date national days are shown (New Year, Republic Day,
//    Constitution Day, Prithvi Jayanti, Maghe Sankranti, Martyrs'
//    Day, Democracy Day, Tamu Lhosar, Loktantra Diwas, plus AD-fixed
//    Labour Day / Women's Day / Christmas). Lunar festivals for those
//    years are NOT guessed.
//  - Tithi is computed from mean Sun/Moon longitudes (low-precision
//    astronomical formulae) at approx. Nepal sunrise. It is labelled
//    "approximate" in the UI and can differ by one tithi from the
//    official patro, especially when a tithi starts/ends mid-day.
// =====================================================================

/** One festival / holiday / observance on a BS date. */
data class NepalFestival(
    val name: String,
    val bs: BsDate,
    val publicHoliday: Boolean = false,
    val note: String = "",
    val approximate: Boolean = false
)

private fun fest(year: Int, month: Int, day: Int, name: String,
                 holiday: Boolean = false, note: String = "",
                 approx: Boolean = false) =
    NepalFestival(name, BsDate(year, month, day), holiday, note, approx)

/** Explicit festival/holiday dates, BS 2082-2083 (+ Ram Nawami 2084). */
val NEPAL_FESTIVAL_DATES: List<NepalFestival> = listOf(
    // ---------- BS 2082 (14 Apr 2025 - 13 Apr 2026) ----------
    fest(2082, 1, 1, "Nepali New Year", true),
    fest(2082, 1, 11, "Loktantra Diwas", note = "Democracy Day observance"),
    fest(2082, 1, 18, "International Labour Day", true, "1 May"),
    fest(2082, 1, 29, "Buddha Jayanti · Ubhauli", true,
        "Chandi Purnima; Kirat Ubhauli festival"),
    fest(2082, 2, 15, "Republic Day", true),
    fest(2082, 2, 24, "Eid al-Adha (Bakra Eid)", true),
    fest(2082, 3, 15, "Asar 15 · National Paddy Day", note = "Rice planting day"),
    fest(2082, 4, 24, "Janai Purnima · Raksha Bandhan", true),
    fest(2082, 4, 25, "Gai Jatra", true, "Kathmandu Valley / Newar community"),
    fest(2082, 4, 31, "Krishna Janmashtami", true),
    fest(2082, 5, 10, "Haritalika Teej", true, "Public holiday for women"),
    fest(2082, 5, 15, "Gaura Parva", note = "Observed mainly in Sudurpashchim"),
    fest(2082, 5, 21, "Indra Jatra", true, "Kathmandu Valley"),
    fest(2082, 5, 30, "Jitiya", note = "For women who observe Jitiya"),
    fest(2082, 6, 3, "Constitution Day", true, "National Day"),
    fest(2082, 6, 6, "Ghatasthapana", true, "Dashain begins"),
    fest(2082, 6, 13, "Fulpati", true, "Dashain day 7"),
    fest(2082, 6, 14, "Maha Ashtami", true, "Dashain day 8"),
    fest(2082, 6, 15, "Maha Navami", true, "Dashain day 9"),
    fest(2082, 6, 16, "Vijaya Dashami", true, "Dashain tika day"),
    fest(2082, 6, 17, "Dashain Holiday", true, "Ekadashi"),
    fest(2082, 6, 18, "Dashain Holiday", true, "Dwadashi"),
    fest(2082, 6, 20, "Kojagrat Purnima", note = "Dashain ends"),
    fest(2082, 7, 2, "Kag Tihar", note = "Tihar begins"),
    fest(2082, 7, 3, "Kukur Tihar", true),
    fest(2082, 7, 3, "Laxmi Puja", true, "Tihar — lamps in the evening"),
    fest(2082, 7, 4, "Tihar Holiday", true),
    fest(2082, 7, 5, "Gai Tihar · Gobardhan Puja · Mha Puja", true,
        "Nepal Sambat New Year"),
    fest(2082, 7, 6, "Bhai Tika", true, "Kija Puja; Tihar ends"),
    fest(2082, 7, 7, "Tihar Holiday", true),
    fest(2082, 7, 10, "Chhath Parva", true),
    fest(2082, 7, 25, "Falgunanda Jayanti", note = "Kirat community"),
    fest(2082, 8, 18, "Yomari Punhi · Udhauli", true, "Dhanya Purnima"),
    fest(2082, 9, 10, "Christmas Day", true, "25 December"),
    fest(2082, 9, 15, "Tamu Lhosar", true, "Gurung New Year"),
    fest(2082, 9, 27, "Prithvi Jayanti", true, "National Unity Day"),
    fest(2082, 10, 1, "Maghe Sankranti · Maghi", true),
    fest(2082, 10, 5, "Sonam Lhosar", true, "Tamang New Year"),
    fest(2082, 10, 9, "Basanta Panchami", note = "Saraswati Puja; schools"),
    fest(2082, 10, 16, "Martyrs' Day", true),
    fest(2082, 11, 3, "Maha Shivaratri", true),
    fest(2082, 11, 6, "Gyalpo Lhosar", true, "Sherpa New Year"),
    fest(2082, 11, 7, "National Democracy Day", true),
    fest(2082, 11, 18, "Holi (Fagu Purnima)", true, "Hill & Himalayan districts"),
    fest(2082, 11, 19, "Holi (Fagu Purnima)", true, "Terai districts"),
    fest(2082, 11, 24, "International Women's Day", true, "8 March"),
    fest(2082, 12, 4, "Ghode Jatra", true, "Kathmandu Valley"),
    fest(2082, 12, 7, "Eid al-Fitr", true),
    fest(2082, 12, 13, "Ram Nawami", true),
    // ---------- BS 2083 (14 Apr 2026 - 13 Apr 2027) ----------
    fest(2083, 1, 1, "Nepali New Year", true),
    fest(2083, 1, 11, "Loktantra Diwas", note = "Democracy Day observance"),
    fest(2083, 1, 18, "Buddha Jayanti · Ubhauli", true,
        "Chandi Purnima; Kirat Ubhauli festival"),
    fest(2083, 1, 18, "International Labour Day", true, "1 May"),
    fest(2083, 2, 14, "Eid al-Adha (Bakra Eid)", true),
    fest(2083, 2, 15, "Republic Day", true),
    fest(2083, 3, 15, "Asar 15 · National Paddy Day", note = "Rice planting day"),
    fest(2083, 5, 12, "Janai Purnima · Raksha Bandhan", true),
    fest(2083, 5, 13, "Gai Jatra", true, "Kathmandu Valley / Newar community"),
    fest(2083, 5, 19, "Krishna Janmashtami", true),
    fest(2083, 5, 19, "Gaura Parva", note = "Observed mainly in Sudurpashchim"),
    fest(2083, 5, 29, "Haritalika Teej", true, "Public holiday for women"),
    fest(2083, 6, 3, "Constitution Day", true, "National Day"),
    fest(2083, 6, 9, "Indra Jatra", true, "Kathmandu Valley"),
    fest(2083, 6, 18, "Jitiya", note = "For women who observe Jitiya"),
    fest(2083, 6, 25, "Ghatasthapana", true, "Dashain begins"),
    fest(2083, 6, 31, "Fulpati", true, "Dashain day 7"),
    fest(2083, 7, 1, "Dashain Holiday", true),
    fest(2083, 7, 2, "Maha Ashtami", true, "Dashain day 8"),
    fest(2083, 7, 3, "Maha Navami", true, "Dashain day 9"),
    fest(2083, 7, 4, "Vijaya Dashami", true, "Dashain tika day"),
    fest(2083, 7, 5, "Dashain Holiday", true, "Ekadashi"),
    fest(2083, 7, 6, "Dashain Holiday", true, "Dwadashi"),
    fest(2083, 7, 8, "Kojagrat Purnima", note = "Dashain ends"),
    fest(2083, 7, 21, "Kag Tihar", note = "Tihar begins"),
    fest(2083, 7, 22, "Kukur Tihar", true),
    fest(2083, 7, 22, "Laxmi Puja", true, "Tihar — lamps in the evening"),
    fest(2083, 7, 23, "Tihar Holiday", true),
    fest(2083, 7, 24, "Gai Tihar · Gobardhan Puja · Mha Puja", true,
        "Nepal Sambat New Year"),
    fest(2083, 7, 25, "Bhai Tika", true, "Kija Puja; Tihar ends"),
    fest(2083, 7, 25, "Falgunanda Jayanti", note = "Kirat community"),
    fest(2083, 7, 26, "Tihar Holiday", true),
    fest(2083, 7, 29, "Chhath Parva", true, "Evening arghya"),
    fest(2083, 7, 30, "Chhath Holiday", true, "Morning arghya"),
    fest(2083, 9, 9, "Yomari Punhi · Udhauli", true, "Dhanya Purnima"),
    fest(2083, 9, 10, "Christmas Day", true, "25 December"),
    fest(2083, 9, 15, "Tamu Lhosar", true, "Gurung New Year"),
    fest(2083, 9, 27, "Prithvi Jayanti", true, "National Unity Day"),
    fest(2083, 10, 1, "Maghe Sankranti · Maghi", true),
    fest(2083, 10, 16, "Martyrs' Day", true),
    fest(2083, 10, 24, "Sonam Lhosar", true, "Tamang New Year"),
    fest(2083, 10, 28, "Basanta Panchami", note = "Saraswati Puja; schools"),
    fest(2083, 11, 7, "National Democracy Day", true),
    fest(2083, 11, 22, "Maha Shivaratri", true),
    fest(2083, 11, 24, "International Women's Day", true, "8 March"),
    fest(2083, 11, 25, "Gyalpo Lhosar", true, "Sherpa New Year"),
    fest(2083, 11, 26, "Eid al-Fitr", true,
        "Estimated — depends on moon sighting", approx = true),
    fest(2083, 12, 7, "Holi (Fagu Purnima)", true, "Hill & Himalayan districts"),
    fest(2083, 12, 8, "Holi (Fagu Purnima)", true, "Terai districts"),
    fest(2083, 12, 23, "Ghode Jatra", true, "Kathmandu Valley"),
    // Ram Nawami after 2083 lands in early Baisakh 2084.
    fest(2084, 1, 2, "Ram Nawami", true,
        "Expected date — confirm from the official patro", approx = true)
)

/** Fixed BS-date national days shown for years without a full table. */
private val FIXED_BS_DAYS = listOf(
    Triple(1, 1, "Nepali New Year"),
    Triple(1, 11, "Loktantra Diwas"),
    Triple(2, 15, "Republic Day"),
    Triple(6, 3, "Constitution Day"),
    Triple(9, 15, "Tamu Lhosar"),
    Triple(9, 27, "Prithvi Jayanti"),
    Triple(10, 1, "Maghe Sankranti · Maghi"),
    Triple(10, 16, "Martyrs' Day"),
    Triple(11, 7, "National Democracy Day")
)

/** Festivals/holidays on a BS date. Empty for an ordinary day. */
fun festivalsOn(bs: BsDate): List<NepalFestival> {
    val explicit = NEPAL_FESTIVAL_DATES.filter { it.bs == bs }
    if (bs.year in 2082..2083) return explicit
    val fixed = FIXED_BS_DAYS
        .filter { it.first == bs.month && it.second == bs.day }
        .map { NepalFestival(it.third, bs, publicHoliday = it.third != "Loktantra Diwas") }
    val ad = bsToAd(bs)
    val adFixed = when {
        ad == null -> emptyList()
        ad.monthValue == 12 && ad.dayOfMonth == 25 ->
            listOf(NepalFestival("Christmas Day", bs, true, "25 December"))
        ad.monthValue == 5 && ad.dayOfMonth == 1 ->
            listOf(NepalFestival("International Labour Day", bs, true, "1 May"))
        ad.monthValue == 3 && ad.dayOfMonth == 8 ->
            listOf(NepalFestival("International Women's Day", bs, true, "8 March"))
        else -> emptyList()
    }
    return (explicit + fixed + adFixed)
        .distinctBy { it.name }
        .sortedByDescending { it.publicHoliday }
}

/**
 * Next [count] festivals on/after [fromBs], in date order. Scans day by
 * day (max ~13 months) so fixed-date years beyond the explicit table
 * still work; returns fewer if the supported BS range ends first.
 */
fun upcomingFestivals(fromBs: BsDate, count: Int = 10): List<NepalFestival> {
    if (count <= 0) return emptyList()
    var ad = bsToAd(fromBs) ?: return emptyList()
    val out = mutableListOf<NepalFestival>()
    var scanned = 0
    while (out.size < count && scanned < 400) {
        val bs = adToBs(ad) ?: break
        out += festivalsOn(bs)
        ad = ad.plusDays(1); scanned++
    }
    return out.take(count)
}

// ---------- Approximate tithi (pure) ----------
val TITHI_NAMES = listOf(
    "Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
    "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami",
    "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi", "Purnima"
)

/**
 * Approximate tithi index 1..30 (1-15 Shukla paksha, 16-30 Krishna,
 * 15 = Purnima, 30 = Amavasya) from mean Sun/Moon longitudes with the
 * largest periodic corrections, evaluated near Nepal sunrise. Accurate
 * to about one tithi; festival tithis that begin mid-day can differ.
 */
fun approxTithiIndex(ad: LocalDate): Int {
    // Julian day near 06:00 NPT (00:15 UTC) on [ad].
    val jd = ad.toEpochDay() + 2440587.5104
    val t = (jd - 2451545.0) / 36525.0
    fun rad(deg: Double) = Math.toRadians(((deg % 360.0) + 360.0) % 360.0)
    // Sun: mean longitude + equation of centre.
    val sunMean = 280.46646 + t * (36000.76983 + 0.0003032 * t)
    val sunAnomaly = 357.52911 + t * (35999.05029 - 0.0001537 * t)
    val sun = sunMean + 1.914602 * sin(rad(sunAnomaly)) +
        0.019993 * sin(rad(2 * sunAnomaly))
    // Moon: mean longitude + largest periodic terms (Meeus, low precision).
    val moonMean = 218.3164477 + 481267.88123421 * t
    val moonAnomaly = 134.9633964 + 477198.8675055 * t
    val elongationMean = 297.8501921 + 445267.1114034 * t
    val argLatitude = 93.2720950 + 483202.0175233 * t
    val moon = moonMean +
        6.289 * sin(rad(moonAnomaly)) +
        1.274 * sin(rad(2 * elongationMean - moonAnomaly)) +
        0.658 * sin(rad(2 * elongationMean)) +
        0.214 * sin(rad(2 * moonAnomaly)) -
        0.186 * sin(rad(sunAnomaly)) -
        0.114 * sin(rad(2 * argLatitude))
    val elongation = ((moon - sun) % 360.0 + 360.0) % 360.0
    return floor(elongation / 12.0).toInt() + 1
}

/** e.g. "Shukla Dashami", "Krishna Chaturdashi", "Purnima", "Amavasya". */
fun approxTithi(ad: LocalDate): String = when (val i = approxTithiIndex(ad)) {
    15 -> "Purnima"
    30 -> "Amavasya"
    in 1..14 -> "Shukla ${TITHI_NAMES[i - 1]}"
    else -> "Krishna ${TITHI_NAMES[i - 16]}"
}

// ---------- Month grid helpers (pure) ----------
/** Weekday of BS month day 1: 0 = Sunday .. 6 = Saturday, null if out of range. */
fun bsMonthFirstWeekday(year: Int, month: Int): Int? =
    bsToAd(BsDate(year, month, 1))?.let { it.dayOfWeek.value % 7 }

/** Calendar cells for a BS month: leading/trailing nulls pad to whole weeks. */
fun bsMonthGrid(year: Int, month: Int): List<BsDate?> {
    val days = BS_MONTH_DAYS[year]?.getOrNull(month - 1) ?: return emptyList()
    val lead = bsMonthFirstWeekday(year, month) ?: return emptyList()
    val cells = MutableList<BsDate?>(lead) { null }
    for (d in 1..days) cells += BsDate(year, month, d)
    while (cells.size % 7 != 0) cells += null
    return cells
}

/** Shift a BS (year, month) by [delta] months; null outside the supported range. */
fun shiftBsMonth(year: Int, month: Int, delta: Int): Pair<Int, Int>? {
    val total = year * 12 + (month - 1) + delta
    val y = Math.floorDiv(total, 12)
    val m = Math.floorMod(total, 12) + 1
    return if (y in BS_MONTH_DAYS.keys) y to m else null
}

// ---------- UI ----------
private val HolidayRed: Color
    get() = if (AppDarkState.value) Color(0xFFF87171) else Color(0xFFDC2626)

private val AD_MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val AD_MONTHS_FULL = listOf("January", "February", "March", "April",
    "May", "June", "July", "August", "September", "October", "November", "December")

private fun adShort(ad: LocalDate) =
    "${ad.dayOfMonth} ${AD_MONTHS[ad.monthValue - 1]} ${ad.year}"

private fun weekdayName(ad: LocalDate) =
    ad.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun NepaliCalendarFullScreen(back: () -> Unit, toast: (String) -> Unit) {
    val today = LocalDate.now()
    val todayBs = adToBs(today)
    var viewYear by rememberRestoredValue("nepali-cal-year", todayBs?.year ?: 2083)
    var viewMonth by rememberRestoredValue("nepali-cal-month", todayBs?.month ?: 1)
    var selectedText by rememberRestoredValue("nepali-cal-selected",
        todayBs?.let { "${it.year}-${it.month}-${it.day}" } ?: "2083-1-1")
    var bsInput by rememberRestoredValue("bs-input",
        todayBs?.let { "${it.year}-${it.month}-${it.day}" } ?: "2083-1-1")
    var adInput by rememberRestoredValue("ad-input", today.toString())
    var result by rememberRestoredValue("bs-result", "")

    val selected = selectedText.split("-").mapNotNull { it.toIntOrNull() }
        .takeIf { it.size == 3 }?.let { BsDate(it[0], it[1], it[2]) }
        ?.takeIf { bsToAd(it) != null } ?: todayBs ?: BsDate(2083, 1, 1)

    fun select(bs: BsDate) {
        selectedText = "${bs.year}-${bs.month}-${bs.day}"
        viewYear = bs.year; viewMonth = bs.month
    }
    fun moveMonth(delta: Int) {
        val next = shiftBsMonth(viewYear, viewMonth, delta)
        if (next == null) {
            toast("Supported range BS ${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()}")
            return
        }
        viewYear = next.first; viewMonth = next.second
        val maxDay = BS_MONTH_DAYS[next.first]!![next.second - 1]
        val day = selected.day.coerceAtMost(maxDay)
        selectedText = "${next.first}-${next.second}-$day"
    }

    Screen("Nepali Calendar", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("nepali-calendar")) {
            item(key = "nepali-calendar-body") {
                Text("Bikram Sambat calendar with festivals & public holidays, " +
                    "approximate tithi, and a BS ⇄ AD converter. Supported range " +
                    "BS ${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()}.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))

                // ---- Today ----
                if (todayBs != null) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Today · $todayBs", fontWeight = FontWeight.Bold,
                            color = Ink, fontSize = 18.sp)
                        Text("${adShort(today)} AD · ${weekdayName(today)} · " +
                            "Tithi: ${approxTithi(today)} (approximate)",
                            color = Muted, fontSize = 13.sp)
                        festivalsOn(todayBs).forEach { f ->
                            Text("• ${f.name}" +
                                if (f.publicHoliday) " — public holiday" else "",
                                color = if (f.publicHoliday) HolidayRed else Ink,
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // ---- Month navigation ----
                CardBox(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircleButton(Icons.Filled.ChevronLeft, "Previous month",
                            bg = Soft, size = 42) { moveMonth(-1) }
                        Column(Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${BS_MONTH_NAMES[viewMonth - 1]} $viewYear BS",
                                fontWeight = FontWeight.Bold, color = Ink,
                                fontSize = 19.sp, textAlign = TextAlign.Center)
                            val firstAd = bsToAd(BsDate(viewYear, viewMonth, 1))
                            val lastAd = bsToAd(BsDate(viewYear, viewMonth,
                                BS_MONTH_DAYS[viewYear]!![viewMonth - 1]))
                            if (firstAd != null && lastAd != null) Text(
                                "${adShort(firstAd)} – ${adShort(lastAd)} AD",
                                color = Muted, fontSize = 12.sp,
                                textAlign = TextAlign.Center)
                        }
                        CircleButton(Icons.Filled.ChevronRight, "Next month",
                            bg = Soft, size = 42) { moveMonth(1) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (todayBs != null) Chip("Today", viewYear == todayBs.year &&
                            viewMonth == todayBs.month && selected == todayBs) {
                            select(todayBs)
                        }
                        BS_MONTH_DAYS.keys.sorted().forEach { y ->
                            Chip("$y BS", y == viewYear) {
                                viewYear = y
                                val maxDay = BS_MONTH_DAYS[y]!![viewMonth - 1]
                                selectedText = "$y-$viewMonth-" +
                                    "${selected.day.coerceAtMost(maxDay)}"
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))

                    // ---- Weekday header + grid ----
                    Row(Modifier.fillMaxWidth()) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                            .forEachIndexed { i, label ->
                                Text(label, Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    color = if (i == 6) HolidayRed else Muted)
                            }
                    }
                    Spacer(Modifier.height(6.dp))
                    bsMonthGrid(viewYear, viewMonth).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { cell ->
                                Box(Modifier.weight(1f)) {
                                    if (cell != null) NepaliDayCell(
                                        bs = cell, isToday = cell == todayBs,
                                        isSelected = cell == selected
                                    ) { select(cell) }
                                    else Spacer(Modifier.height(56.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    Text("Red = Saturday / public holiday · dot = festival · " +
                        "small number = AD date",
                        color = Muted, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp))
                }

                // ---- Selected date detail ----
                SectionLabel("Date details")
                val selAd = bsToAd(selected)
                CardBox(Modifier.fillMaxWidth()) {
                    Text("$selected", fontWeight = FontWeight.Bold, color = Ink,
                        fontSize = 17.sp)
                    if (selAd != null) {
                        Text("${selAd.dayOfMonth} " +
                            "${AD_MONTHS_FULL[selAd.monthValue - 1]} ${selAd.year} AD · " +
                            weekdayName(selAd), color = Muted, fontSize = 13.sp)
                        Text("Tithi: ${approxTithi(selAd)} (approximate, ±1)",
                            color = Muted, fontSize = 13.sp)
                        if (selAd.dayOfWeek.value == 6)
                            Text("Saturday — weekly holiday", color = HolidayRed,
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 6.dp))
                    }
                    val dayFestivals = festivalsOn(selected)
                    if (dayFestivals.isEmpty()) {
                        Text("No festival or public holiday on this day.",
                            color = Muted, fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp))
                    } else dayFestivals.forEach { f ->
                        Column(Modifier.padding(top = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape)
                                    .background(if (f.publicHoliday) HolidayRed else Ink))
                                Spacer(Modifier.width(8.dp))
                                Text(f.name + if (f.approximate) " *" else "",
                                    color = Ink, fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f))
                                if (f.publicHoliday) Box(
                                    Modifier.clip(RoundedCornerShape(50))
                                        .background(Soft)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Public holiday", color = HolidayRed,
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (f.note.isNotBlank()) Text(f.note, color = Muted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 16.dp, top = 2.dp))
                        }
                    }
                }

                // ---- Festivals this month ----
                val monthFestivals = (1..BS_MONTH_DAYS[viewYear]!![viewMonth - 1])
                    .flatMap { festivalsOn(BsDate(viewYear, viewMonth, it)) }
                if (monthFestivals.isNotEmpty()) {
                    SectionLabel("Festivals in ${BS_MONTH_NAMES[viewMonth - 1]} $viewYear")
                    monthFestivals.forEach { f -> FestivalRow(f, today) { select(f.bs) } }
                }

                // ---- Upcoming ----
                if (todayBs != null) {
                    SectionLabel("Upcoming festivals")
                    upcomingFestivals(todayBs, 10).forEach { f ->
                        FestivalRow(f, today) { select(f.bs) }
                    }
                }

                // ---- Converter (existing functionality) ----
                SectionLabel("BS ⇄ AD converter")
                Field(bsInput, { bsInput = it }, "BS date YYYY-M-D (e.g. 2083-8-23)")
                Spacer(Modifier.height(10.dp))
                PillButton("BS → AD", Modifier.fillMaxWidth()) {
                    val p = bsInput.split("-").mapNotNull { it.trim().toIntOrNull() }
                    val ad = if (p.size == 3) bsToAd(BsDate(p[0], p[1], p[2])) else null
                    result = if (ad != null)
                        "${BsDate(p[0], p[1], p[2])} = ${adShort(ad)} AD (${weekdayName(ad)})"
                    else "Invalid or out of supported range BS " +
                        "${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()}"
                }
                Spacer(Modifier.height(14.dp))
                Field(adInput, { adInput = it }, "AD date YYYY-MM-DD")
                Spacer(Modifier.height(10.dp))
                PillButton("AD → BS", Modifier.fillMaxWidth(), dark = false) {
                    val ad = runCatching { LocalDate.parse(adInput.trim()) }.getOrNull()
                    val bs = ad?.let { adToBs(it) }
                    result = when {
                        ad == null -> "Date must be YYYY-MM-DD"
                        bs == null -> "Out of supported range (BS " +
                            "${BS_MONTH_DAYS.keys.min()}–${BS_MONTH_DAYS.keys.max()})"
                        else -> "${adShort(ad)} AD = $bs (${weekdayName(ad)})"
                    }
                }
                if (result.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(result, fontWeight = FontWeight.SemiBold, color = Ink,
                            fontSize = 15.sp)
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("Festival & public-holiday dates for BS 2082–2083 follow the " +
                    "Government of Nepal (MoHA) holiday lists. * Eid and Ram Nawami " +
                    "2084 are estimates (moon sighting / expected date). For other " +
                    "years only fixed national days are shown. Tithi is approximate " +
                    "(±1) — confirm important dates from the official patro.",
                    color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun NepaliDayCell(bs: BsDate, isToday: Boolean, isSelected: Boolean,
                          onClick: () -> Unit) {
    val ad = bsToAd(bs)
    val festivals = festivalsOn(bs)
    val isHoliday = festivals.any { it.publicHoliday }
    val isSaturday = ad?.dayOfWeek?.value == 6
    val dayColor = when {
        isToday -> OnAccent
        isSaturday || isHoliday -> HolidayRed
        else -> Ink
    }
    Column(
        Modifier.fillMaxWidth().height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(when {
                isToday -> Accent
                isSelected -> Soft
                else -> Color.Transparent
            })
            .then(if (isSelected && !isToday)
                Modifier.border(1.5.dp, Ink, RoundedCornerShape(14.dp))
                else Modifier)
            .clickable { onClick() }
            .padding(vertical = 5.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("${bs.day}", color = dayColor, fontSize = 15.sp,
            fontWeight = FontWeight.Bold, lineHeight = 17.sp)
        if (ad != null) Text(
            if (ad.dayOfMonth == 1) "1 ${AD_MONTHS[ad.monthValue - 1]}"
            else "${ad.dayOfMonth}",
            color = if (isToday) OnAccent.copy(alpha = 0.75f) else Muted,
            fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1)
        if (festivals.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Box(Modifier.size(5.dp).clip(CircleShape)
                .background(if (isToday) OnAccent
                    else if (isHoliday) HolidayRed else Ink))
            Text(festivals.first().name.substringBefore(" ·")
                    .substringBefore(" (").substringBefore(" "),
                color = if (isToday) OnAccent
                    else if (isHoliday) HolidayRed else Muted,
                fontSize = 7.sp, lineHeight = 9.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun FestivalRow(f: NepalFestival, today: LocalDate, onClick: () -> Unit) {
    val ad = bsToAd(f.bs)
    val days = ad?.let { it.toEpochDay() - today.toEpochDay() }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .clickable { onClick() }.padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape)
            .background(if (f.publicHoliday) HolidayRed else Ink))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name + if (f.approximate) " *" else "", color = Ink,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text("${f.bs}" + (ad?.let { " · ${adShort(it)} AD" } ?: "") +
                if (f.publicHoliday) " · Public holiday" else "",
                color = Muted, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        if (days != null && days >= 0) Text(
            when (days) { 0L -> "Today!"; 1L -> "Tomorrow"; else -> "in $days days" },
            color = if (days == 0L) HolidayRed else Muted, fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold)
    }
}
