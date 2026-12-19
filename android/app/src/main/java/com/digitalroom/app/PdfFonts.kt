package com.digitalroom.app

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Downloadable open-licensed (OFL) fonts for the PDF editor.
 *
 * Fonts are fetched on demand from Google Fonts and cached in
 * `filesDir/pdf-fonts`, so nothing is bundled in the APK. All network
 * functions here are blocking — call them off the main thread.
 */

/** One downloadable font family. [category] is one of Sans/Serif/Display/Handwriting/Mono. */
data class PdfFontEntry(
    val id: String,
    val family: String,
    val category: String,
)

val PDF_FONT_CATEGORIES: List<String> =
    listOf("Sans", "Serif", "Display", "Handwriting", "Mono")

private fun fontEntry(family: String, category: String): PdfFontEntry =
    PdfFontEntry(
        id = family.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
        family = family,
        category = category,
    )

/** 62 Google Fonts families, all under the SIL Open Font License. */
val PDF_FONT_CATALOG: List<PdfFontEntry> = listOf(
    // Sans
    fontEntry("Inter", "Sans"),
    fontEntry("Roboto", "Sans"),
    fontEntry("Open Sans", "Sans"),
    fontEntry("Lato", "Sans"),
    fontEntry("Montserrat", "Sans"),
    fontEntry("Poppins", "Sans"),
    fontEntry("Raleway", "Sans"),
    fontEntry("Nunito", "Sans"),
    fontEntry("Work Sans", "Sans"),
    fontEntry("DM Sans", "Sans"),
    fontEntry("Manrope", "Sans"),
    fontEntry("Plus Jakarta Sans", "Sans"),
    fontEntry("Source Sans 3", "Sans"),
    fontEntry("Noto Sans", "Sans"),
    fontEntry("Noto Sans Devanagari", "Sans"),
    fontEntry("Archivo", "Sans"),
    fontEntry("Barlow", "Sans"),
    fontEntry("Rubik", "Sans"),
    fontEntry("Karla", "Sans"),
    fontEntry("Mulish", "Sans"),
    fontEntry("PT Sans", "Sans"),
    fontEntry("Fira Sans", "Sans"),
    fontEntry("Ubuntu", "Sans"),
    fontEntry("Cabin", "Sans"),
    fontEntry("Quicksand", "Sans"),
    fontEntry("Josefin Sans", "Sans"),
    fontEntry("Arimo", "Sans"),
    fontEntry("Carlito", "Sans"),
    fontEntry("IBM Plex Sans", "Sans"),
    fontEntry("Hind", "Sans"),
    fontEntry("Mukta", "Sans"),
    // Serif
    fontEntry("Tinos", "Serif"),
    fontEntry("Caladea", "Serif"),
    fontEntry("Gelasio", "Serif"),
    fontEntry("Merriweather", "Serif"),
    fontEntry("Playfair Display", "Serif"),
    fontEntry("Lora", "Serif"),
    fontEntry("PT Serif", "Serif"),
    fontEntry("Noto Serif", "Serif"),
    fontEntry("Crimson Pro", "Serif"),
    fontEntry("EB Garamond", "Serif"),
    fontEntry("Libre Baskerville", "Serif"),
    fontEntry("Bitter", "Serif"),
    fontEntry("Zilla Slab", "Serif"),
    fontEntry("Roboto Slab", "Serif"),
    fontEntry("Source Serif 4", "Serif"),
    fontEntry("IBM Plex Serif", "Serif"),
    // Display
    fontEntry("Oswald", "Display"),
    fontEntry("Bebas Neue", "Display"),
    fontEntry("Anton", "Display"),
    // Handwriting
    fontEntry("Dancing Script", "Handwriting"),
    fontEntry("Pacifico", "Handwriting"),
    fontEntry("Caveat", "Handwriting"),
    fontEntry("Great Vibes", "Handwriting"),
    fontEntry("Satisfy", "Handwriting"),
    fontEntry("Shadows Into Light", "Handwriting"),
    fontEntry("Permanent Marker", "Handwriting"),
    // Mono
    fontEntry("Cousine", "Mono"),
    fontEntry("JetBrains Mono", "Mono"),
    fontEntry("Roboto Mono", "Mono"),
    fontEntry("Source Code Pro", "Mono"),
    fontEntry("Space Mono", "Mono"),
)

fun pdfFontById(id: String): PdfFontEntry? =
    PDF_FONT_CATALOG.firstOrNull { it.id == id.trim().lowercase() }

// ---------------------------------------------------------------------------
// Cache files
// ---------------------------------------------------------------------------

fun pdfFontCacheDir(context: Context): File =
    File(context.filesDir, "pdf-fonts")

/** Expected cache path for one variant, whether or not it is downloaded yet. */
fun pdfFontFile(
    context: Context,
    entry: PdfFontEntry,
    bold: Boolean = false,
    italic: Boolean = false,
): File {
    val weight = if (bold) 700 else 400
    val suffix = if (italic) "-italic" else ""
    return File(pdfFontCacheDir(context), "${entry.id}-$weight$suffix.ttf")
}

fun isPdfFontDownloaded(
    context: Context,
    entry: PdfFontEntry,
    bold: Boolean = false,
    italic: Boolean = false,
): Boolean {
    val file = pdfFontFile(context, entry, bold, italic)
    return file.isFile && file.length() > MIN_FONT_BYTES
}

private const val MIN_FONT_BYTES = 10 * 1024L

// ---------------------------------------------------------------------------
// Google Fonts CSS parsing (pure)
// ---------------------------------------------------------------------------

/**
 * Parses a Google Fonts css2 response into variant -> font file URL,
 * keyed by (weight, italic). When the CSS splits a variant into
 * unicode-range subsets, the `latin` subset wins over the others.
 */
fun parseGoogleFontsCss(css: String): Map<Pair<Int, Boolean>, String> =
    parseGoogleFontsCss(css, preferredSubset = "latin")

internal fun parseGoogleFontsCss(
    css: String,
    preferredSubset: String,
): Map<Pair<Int, Boolean>, String> {
    val result = LinkedHashMap<Pair<Int, Boolean>, String>()
    val chosenSubset = HashMap<Pair<Int, Boolean>, String?>()

    // Split keeping the /* subset */ comment that precedes each block.
    val blockRegex = Regex(
        """(?:/\*\s*([a-z0-9-]+)\s*\*/\s*)?@font-face\s*\{([^}]*)\}""",
        RegexOption.IGNORE_CASE,
    )
    val styleRegex = Regex("""font-style\s*:\s*([a-z]+)""", RegexOption.IGNORE_CASE)
    val weightRegex = Regex("""font-weight\s*:\s*([a-z0-9 ]+)""", RegexOption.IGNORE_CASE)
    val urlRegex = Regex("""url\(\s*['"]?([^'")]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)

    for (match in blockRegex.findAll(css)) {
        val subset = match.groupValues[1].lowercase().ifEmpty { null }
        val body = match.groupValues[2]
        val url = urlRegex.find(body)?.groupValues?.get(1)?.trim() ?: continue
        if (url.isEmpty()) continue

        val italic = styleRegex.find(body)?.groupValues?.get(1)
            ?.lowercase() in setOf("italic", "oblique")
        val weightText = weightRegex.find(body)?.groupValues?.get(1)?.trim()?.lowercase()
        val weight = when {
            weightText == null -> 400
            weightText == "bold" -> 700
            weightText == "normal" -> 400
            // A variable range like "400 700": take the first value.
            else -> Regex("""\d+""").find(weightText)?.value?.toIntOrNull() ?: 400
        }
        val key = weight to italic

        val existingSubset = chosenSubset[key]
        val keepExisting = key in result && when {
            existingSubset == preferredSubset -> true
            existingSubset == null -> subset != null && subset != preferredSubset
            else -> subset == null || subset != preferredSubset
        }
        if (!keepExisting) {
            result[key] = url
            chosenSubset[key] = subset
        }
    }
    return result
}

// ---------------------------------------------------------------------------
// Downloading (blocking — call off the main thread)
// ---------------------------------------------------------------------------

private class HttpStatusException(val code: Int, url: String) :
    IOException("HTTP $code for $url")

private fun httpGetBytes(url: String): ByteArray {
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            // An old User-Agent makes Google Fonts serve plain TTF files
            // (one full file per variant) instead of woff2 subsets.
            setRequestProperty("User-Agent", "Mozilla/4.0")
        }
        val code = conn.responseCode
        if (code !in 200..299) throw HttpStatusException(code, url)
        return conn.inputStream.use { it.readBytes() }
    } finally {
        conn?.disconnect()
    }
}

/** TTF/OTF magic bytes: 0x00010000, 'true', 'OTTO' (CFF), 'ttcf' (collection). */
private fun hasFontMagic(bytes: ByteArray): Boolean {
    if (bytes.size < 4) return false
    val magic = String(bytes, 0, 4, Charsets.US_ASCII)
    return magic == "\u0000\u0001\u0000\u0000" ||
        magic == "true" || magic == "OTTO" || magic == "ttcf"
}

private fun downloadVariant(url: String, target: File) {
    val bytes = httpGetBytes(url)
    if (bytes.size <= MIN_FONT_BYTES) {
        throw IOException("Downloaded font is too small (${bytes.size} bytes)")
    }
    if (!hasFontMagic(bytes)) {
        throw IOException("Downloaded file is not a TTF/OTF font")
    }
    target.parentFile?.mkdirs()
    val part = File(target.parentFile, target.name + ".part")
    try {
        part.writeBytes(bytes)
        if (target.exists() && !target.delete()) {
            throw IOException("Could not replace ${target.name}")
        }
        if (!part.renameTo(target)) {
            // Same-directory rename should not fail; fall back to a copy.
            part.copyTo(target, overwrite = true)
            part.delete()
        }
    } finally {
        if (part.exists()) part.delete()
    }
}

/**
 * Downloads the regular/bold/italic/bold-italic TTF variants of [entry]
 * (whichever the family actually has) into the cache. Variants already
 * cached are skipped. Returns the regular variant's file.
 *
 * @throws IllegalStateException with a friendly message if the regular
 * variant cannot be downloaded.
 */
fun downloadPdfFont(
    context: Context,
    entry: PdfFontEntry,
    onProgress: (String) -> Unit = {},
): File {
    val regularFile = pdfFontFile(context, entry)
    val variants = listOf(
        Triple(400, false, "regular"),
        Triple(700, false, "bold"),
        Triple(400, true, "italic"),
        Triple(700, true, "bold italic"),
    )
    val missing = variants.filter { (weight, italic, _) ->
        !isPdfFontDownloaded(context, entry, bold = weight == 700, italic = italic)
    }
    if (missing.isEmpty()) {
        onProgress("${entry.family} is already downloaded")
        return regularFile
    }

    onProgress("Fetching ${entry.family} from Google Fonts…")
    val familyParam = entry.family.replace(" ", "+")
    // Full request first; families without bold/italic reject it with
    // HTTP 400, so fall back to narrower requests, ending with the
    // family alone (regular only).
    val cssUrls = listOf(
        "https://fonts.googleapis.com/css2?family=$familyParam" +
            ":ital,wght@0,400;0,700;1,400;1,700&display=swap",
        "https://fonts.googleapis.com/css2?family=$familyParam" +
            ":wght@400;700&display=swap",
        "https://fonts.googleapis.com/css2?family=$familyParam" +
            ":ital,wght@0,400;1,400&display=swap",
        "https://fonts.googleapis.com/css2?family=$familyParam&display=swap",
    )

    var variantUrls: Map<Pair<Int, Boolean>, String> = emptyMap()
    var lastError: Exception? = null
    for ((index, cssUrl) in cssUrls.withIndex()) {
        if (variantUrls.size >= variants.size) break
        // The family-only request adds nothing once regular is known.
        if (index == cssUrls.lastIndex && (400 to false) in variantUrls) break
        try {
            val css = String(httpGetBytes(cssUrl), Charsets.UTF_8)
            // Merge: a family missing only bold-italic rejects the full
            // request, so bold may come from one fallback and italic
            // from another. Earlier (wider) responses win per variant.
            variantUrls = parseGoogleFontsCss(css) + variantUrls
        } catch (e: HttpStatusException) {
            lastError = e
            // HTTP 400 means some requested variant does not exist, so a
            // narrower request may work. Other errors will not be fixed
            // by asking differently.
            if (e.code != 400 && variantUrls.isEmpty()) break
        } catch (e: Exception) {
            lastError = e
            if (variantUrls.isEmpty()) break
        }
    }
    if ((400 to false) !in variantUrls) {
        throw IllegalStateException(
            "Couldn't download ${entry.family}. " +
                "Check your internet connection and try again." +
                (lastError?.message?.let { " ($it)" } ?: ""),
            lastError,
        )
    }

    var regularOk = isPdfFontDownloaded(context, entry)
    for ((weight, italic, label) in missing) {
        val url = variantUrls[weight to italic] ?: continue
        val target = pdfFontFile(context, entry, bold = weight == 700, italic = italic)
        onProgress("Downloading ${entry.family} $label…")
        try {
            downloadVariant(url, target)
            if (weight == 400 && !italic) regularOk = true
        } catch (e: Exception) {
            if (weight == 400 && !italic) {
                throw IllegalStateException(
                    "Couldn't download ${entry.family}. " +
                        "Check your internet connection and try again. (${e.message})",
                    e,
                )
            }
            // A missing bold/italic variant is not fatal; the editor can
            // fall back to the regular file.
            onProgress("${entry.family} $label is unavailable, skipping")
        }
    }
    if (!regularOk) {
        throw IllegalStateException(
            "Couldn't download ${entry.family}. " +
                "Check your internet connection and try again.",
        )
    }
    onProgress("${entry.family} downloaded")
    return regularFile
}

// ---------------------------------------------------------------------------
// Matching a PDF's embedded font name to the catalog (pure)
// ---------------------------------------------------------------------------

data class PdfFontMatch(
    val entry: PdfFontEntry,
    val exact: Boolean,
    val bold: Boolean,
    val italic: Boolean,
    val originalFamily: String,
    val note: String,
)

/** Style/weight/postfix tokens that are not part of a family name. */
private val FONT_STYLE_TOKENS = setOf(
    "regular", "normal", "book", // "roman" is kept: it is part of e.g. Times New Roman
    "thin", "extralight", "ultralight", "light", "medium",
    "semibold", "demibold", "demi", "bold", "extrabold", "ultrabold",
    "black", "heavy", "extra", "semi", "ultra",
    "italic", "oblique", "it", "bd", "bi",
    "mt", "ps", "psmt", "std", "lt",
)

/** Splits a raw PDF font name into lowercase word tokens. */
private fun fontNameTokens(name: String): List<String> {
    // Strip the subset prefix, e.g. "ABCDEF+Calibri".
    val withoutSubset = name.trim().replace(Regex("^[A-Za-z]{6}\\+"), "")
    val spaced = withoutSubset
        .replace(Regex("[-_,./\\\\]+"), " ")
        // CamelCase and acronym boundaries: "PlayfairDisplay", "EBGaramond".
        .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ")
        .replace(Regex("(?<=[A-Z])(?=[A-Z][a-z])"), " ")
        // Letter/digit boundaries: "SourceSans3", "Inter700".
        .replace(Regex("(?<=[A-Za-z])(?=[0-9])"), " ")
        .replace(Regex("(?<=[0-9])(?=[A-Za-z])"), " ")
    return spaced.lowercase()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.isNotEmpty() }
}

/**
 * Normalizes a font family name for comparison: subset prefix, weight and
 * style words, spaces and punctuation are removed and the result is
 * lowercased, e.g. "ABCDEF+PlayfairDisplay-BoldItalic" -> "playfairdisplay".
 */
fun normalizeFontFamily(name: String): String =
    fontNameTokens(name)
        .filter { token ->
            token !in FONT_STYLE_TOKENS &&
                // Numeric weights (400/700/…) are style, but a lone digit
                // can be part of the family ("Source Sans 3").
                !(token.length == 3 && token.all { it.isDigit() })
        }
        .joinToString("")

/** Well-known proprietary families -> metric-compatible or closest catalog family. */
private val FONT_ALIASES: Map<String, Pair<String, String>> = mapOf(
    // normalized name -> (catalog family, explanation)
    "arial" to ("Arimo" to "metric-compatible substitute for Arial"),
    "helvetica" to ("Arimo" to "metric-compatible substitute for Helvetica"),
    "helveticaneue" to ("Arimo" to "closest match for Helvetica Neue"),
    "liberationsans" to ("Arimo" to "same metrics as Liberation Sans / Arial"),
    "times" to ("Tinos" to "metric-compatible substitute for Times"),
    "timesnewroman" to ("Tinos" to "metric-compatible substitute for Times New Roman"),
    "timesroman" to ("Tinos" to "metric-compatible substitute for Times Roman"),
    "liberationserif" to ("Tinos" to "same metrics as Liberation Serif / Times"),
    "courier" to ("Cousine" to "metric-compatible substitute for Courier"),
    "couriernew" to ("Cousine" to "metric-compatible substitute for Courier New"),
    "liberationmono" to ("Cousine" to "same metrics as Liberation Mono / Courier"),
    "calibri" to ("Carlito" to "metric-compatible substitute for Calibri"),
    "cambria" to ("Caladea" to "metric-compatible substitute for Cambria"),
    "georgia" to ("Gelasio" to "metric-compatible substitute for Georgia"),
    "verdana" to ("Noto Sans" to "closest match for Verdana"),
    "tahoma" to ("Noto Sans" to "closest match for Tahoma"),
    "segoeui" to ("Noto Sans" to "closest match for Segoe UI"),
    "garamond" to ("EB Garamond" to "open Garamond revival"),
    "comicsans" to ("Nunito" to "rounded friendly substitute for Comic Sans"),
    "comicsansms" to ("Nunito" to "rounded friendly substitute for Comic Sans MS"),
    "sourcesanspro" to ("Source Sans 3" to "renamed successor of Source Sans Pro"),
    "sourceserifpro" to ("Source Serif 4" to "renamed successor of Source Serif Pro"),
    "dejavusans" to ("Noto Sans" to "closest match for DejaVu Sans"),
    "dejavuserif" to ("Noto Serif" to "closest match for DejaVu Serif"),
    "dejavusansmono" to ("Roboto Mono" to "closest match for DejaVu Sans Mono"),
)

private fun catalogByFamily(family: String): PdfFontEntry =
    PDF_FONT_CATALOG.first { it.family == family }

/**
 * Matches a font name found in a PDF (e.g. "ABCDEF+Calibri,Bold") to the
 * closest downloadable catalog font, preserving bold/italic.
 */
fun matchPdfFont(originalName: String): PdfFontMatch {
    val original = originalName.trim()
    val tokens = fontNameTokens(original)
    val lower = original.lowercase()

    val bold = "bold" in lower || "black" in lower || "heavy" in lower ||
        tokens.any { it in setOf("bd", "bi", "600", "700", "800", "900") }
    val italic = "italic" in lower || "oblique" in lower ||
        tokens.any { it in setOf("it", "bi") }

    if (original.isEmpty()) {
        return PdfFontMatch(
            entry = catalogByFamily("Inter"),
            exact = false,
            bold = false,
            italic = false,
            originalFamily = original,
            note = "No font name in the PDF, so Inter is used as the default.",
        )
    }

    val normalized = normalizeFontFamily(original)

    // 1. Exact catalog family.
    PDF_FONT_CATALOG.firstOrNull { normalizeFontFamily(it.family) == normalized }
        ?.let { entry ->
            return PdfFontMatch(
                entry = entry,
                exact = true,
                bold = bold,
                italic = italic,
                originalFamily = original,
                note = "Exact match: ${entry.family} is in the font library.",
            )
        }

    // 2. Known proprietary family -> substitute.
    FONT_ALIASES[normalized]?.let { (family, why) ->
        return PdfFontMatch(
            entry = catalogByFamily(family),
            exact = false,
            bold = bold,
            italic = italic,
            originalFamily = original,
            note = "$family is the $why.",
        )
    }

    // 3. Style heuristics for unknown families.
    val (family, why) = when {
        tokens.any { it in setOf("mono", "monospace", "courier", "console", "typewriter", "code") } ->
            "Roboto Mono" to "it looks like a monospace font"
        tokens.any {
            it in setOf(
                "script", "handwriting", "handwritten", "cursive", "brush",
                "calligraphy", "marker", "comic",
            )
        } -> "Dancing Script" to "it looks like a script/handwriting font"
        tokens.any { it in setOf("condensed", "narrow", "compressed", "display", "poster", "headline") } ->
            "Oswald" to "it looks like a condensed/display font"
        "slab" in tokens ->
            "Roboto Slab" to "it looks like a slab-serif font"
        tokens.any {
            it in setOf("serif", "roman", "mincho", "song", "ming", "antiqua", "book")
        } && "sans" !in tokens ->
            "Lora" to "it looks like a serif font"
        else -> "Inter" to "no closer match was found"
    }
    return PdfFontMatch(
        entry = catalogByFamily(family),
        exact = false,
        bold = bold,
        italic = italic,
        originalFamily = original,
        note = "$family is used because $why.",
    )
}
