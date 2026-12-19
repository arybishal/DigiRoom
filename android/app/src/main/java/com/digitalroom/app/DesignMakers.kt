package com.digitalroom.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// v0.9.1 "Design" makers: Meme, Quote, Festival Poster, Menu, Price
// List, ID Card, Invitation. Each has 10 templates, fill-in fields,
// photo/logo upload, fullscreen template preview with demo autofill
// (TemplatePreview.kt), manual render to PNG/PDF (android Canvas —
// works offline, no key), and "Generate with AI" via the existing
// image-generation provider (honest no-key/error states).
// =====================================================================

data class DesignTemplate(
    val id: String, val name: String,
    val bg: Int, val fg: Int, val accent: Int, val layout: Int
)

data class DesignField(val key: String, val label: String, val multiline: Boolean = false)

class DesignMakerDef(
    val id: String, val title: String, val icon: ImageVector,
    val keywords: String, val intro: String,
    val width: Int, val height: Int, val aspect: String,
    val fields: List<DesignField>,
    val demo: Map<String, String>,
    val templateNames: List<String>,
    val aiPrompt: (values: Map<String, String>, template: DesignTemplate) -> String
) {
    val templates: List<DesignTemplate> = templateNames.mapIndexed { i, name ->
        val p = DESIGN_PALETTES[i % DESIGN_PALETTES.size]
        DesignTemplate("$id-t${i + 1}", name, p.first, p.second, p.third, i % 4)
    }
}

/** (bg, fg, accent) — white/black first, then festive/brand palettes. */
val DESIGN_PALETTES: List<Triple<Int, Int, Int>> = listOf(
    Triple(0xFFFFFFFF.toInt(), 0xFF111111.toInt(), 0xFFE2FF41.toInt()),
    Triple(0xFF111111.toInt(), 0xFFFFFFFF.toInt(), 0xFFE2FF41.toInt()),
    Triple(0xFF7F1D1D.toInt(), 0xFFFFFBEB.toInt(), 0xFFF59E0B.toInt()),
    Triple(0xFFFFFBEB.toInt(), 0xFF7F1D1D.toInt(), 0xFFDC2626.toInt()),
    Triple(0xFF0F766E.toInt(), 0xFFFFFFFF.toInt(), 0xFFFDE68A.toInt()),
    Triple(0xFFEFF6FF.toInt(), 0xFF1E3A8A.toInt(), 0xFF2563EB.toInt()),
    Triple(0xFF312E81.toInt(), 0xFFFFFFFF.toInt(), 0xFFF9A8D4.toInt()),
    Triple(0xFFFDF2F8.toInt(), 0xFF831843.toInt(), 0xFFEC4899.toInt()),
    Triple(0xFF14532D.toInt(), 0xFFF0FDF4.toInt(), 0xFFFACC15.toInt()),
    Triple(0xFFF5EFE6.toInt(), 0xFF292524.toInt(), 0xFFB45309.toInt())
)

private fun makerFields(vararg f: DesignField) = listOf(*f)

val DesignMakerDefs: List<DesignMakerDef> = listOf(
    DesignMakerDef("meme-maker", "Meme Generator", Icons.Filled.SentimentVerySatisfied,
        "meme generator funny image top bottom text viral",
        "Pick a template, add your photo and top/bottom text — download or generate with AI.",
        1080, 1080, "1:1",
        makerFields(DesignField("title", "Top text"), DesignField("subtitle", "Bottom text"),
            DesignField("body", "Middle caption (optional)", true),
            DesignField("footer", "Your handle / watermark (optional)")),
        mapOf("title" to "WHEN THE CLIENT SAYS", "subtitle" to "\"JUST ONE SMALL CHANGE\"",
            "body" to "", "footer" to "@yourpage"),
        listOf("Classic White", "Classic Black", "Red Alert", "Cream", "Teal Pop",
            "Blue Mood", "Indigo Night", "Pink Fun", "Green Fresh", "Retro Paper")
    ) { v, t -> "Funny meme image, ${t.name} style. Bold white impact-style text " +
        "at top: \"${v["title"]}\" and at bottom: \"${v["subtitle"]}\". " +
        "Expressive relatable scene matching the joke, square format, no watermark." },
    DesignMakerDef("quote-maker", "Quote Image Maker", Icons.Filled.FormatQuote,
        "quote image maker motivational quote post instagram",
        "Motivational quote posts with author line — templates, photo background, PNG/PDF or AI.",
        1080, 1080, "1:1",
        makerFields(DesignField("title", "Quote", true), DesignField("subtitle", "Author / source"),
            DesignField("body", "Small line (optional)", true),
            DesignField("footer", "Your handle (optional)")),
        mapOf("title" to "Small steps every day beat big plans someday.",
            "subtitle" to "— DigiRoom", "body" to "", "footer" to "@yourpage"),
        listOf("Minimal White", "Minimal Black", "Deep Red", "Warm Cream", "Calm Teal",
            "Sky Blue", "Midnight", "Soft Pink", "Forest", "Vintage")
    ) { v, t -> "Elegant quote poster, ${t.name} style, large readable typography: " +
        "\"${v["title"]}\" ${v["subtitle"]}. Calm background, square, no watermark." },
    DesignMakerDef("festival-poster", "Festival Poster", Icons.Filled.Celebration,
        "festival poster maker dashain tihar eid christmas new year greeting offer",
        "Dashain, Tihar, Eid, Christmas and New Year posters — greeting + offer, photo/logo, PNG/PDF or AI.",
        1080, 1350, "4:5",
        makerFields(DesignField("title", "Festival greeting"),
            DesignField("subtitle", "Offer / message"),
            DesignField("body", "Details (dates, discount…)", true),
            DesignField("footer", "Business name + phone")),
        mapOf("title" to "Happy Dashain!", "subtitle" to "Festival Sale — up to 40% OFF",
            "body" to "All clothing & shoes\nAshwin 10 – Kartik 5", "footer" to "Himal Fashion · 98XXXXXXXX"),
        listOf("Dashain Red", "Tihar Lights", "Eid Green", "Christmas Pine", "New Year Gold",
            "Festive Cream", "Royal Indigo", "Blossom Pink", "Evergreen", "Heritage")
    ) { v, t -> "Festival poster design, ${t.name} style. Headline \"${v["title"]}\", " +
        "sub-headline \"${v["subtitle"]}\", details \"${v["body"]?.replace("\n", ", ")}\", " +
        "footer \"${v["footer"]}\". Festive decorations, portrait poster, readable text, no watermark." },
    DesignMakerDef("menu-maker", "Menu Maker", Icons.Filled.RestaurantMenu,
        "menu maker restaurant cafe price menu design food",
        "Restaurant/cafe menu — one item per line as \"Name - Rs 250\". Photo/logo, PNG/PDF or AI.",
        1080, 1350, "4:5",
        makerFields(DesignField("title", "Restaurant / cafe name"),
            DesignField("subtitle", "Tagline (optional)"),
            DesignField("body", "Items — one per line: Name - Price", true),
            DesignField("footer", "Address + phone")),
        mapOf("title" to "Himal Brew Cafe", "subtitle" to "Fresh · Local · Honest prices",
            "body" to "Espresso - Rs 150\nCappuccino - Rs 220\nChicken Momo (10 pc) - Rs 250\nVeg Thakali Set - Rs 450\nCheesecake - Rs 300",
            "footer" to "Lakeside, Pokhara · 98XXXXXXXX"),
        listOf("Clean White", "Chalkboard Black", "Bistro Red", "Cream Cafe", "Mint Fresh",
            "Blue Diner", "Fine Dining", "Bakery Pink", "Organic Green", "Rustic")
    ) { v, t -> "Restaurant menu design, ${t.name} style. Title \"${v["title"]}\", " +
        "items: ${v["body"]?.replace("\n", "; ")}. Elegant readable menu layout, " +
        "portrait, no watermark." },
    DesignMakerDef("price-list", "Price List Maker", Icons.Filled.PriceChange,
        "price list maker rate list salon shop services prices poster",
        "Shop/salon price list — one service per line as \"Service - Rs 500\". PNG/PDF or AI.",
        1080, 1350, "4:5",
        makerFields(DesignField("title", "Business name"),
            DesignField("subtitle", "Price list title (e.g. Salon Services)"),
            DesignField("body", "Services — one per line: Service - Price", true),
            DesignField("footer", "Address + phone")),
        mapOf("title" to "Glow Studio", "subtitle" to "Salon Price List",
            "body" to "Haircut - Rs 500\nHair Colour - Rs 2,500\nFacial - Rs 1,500\nManicure - Rs 800\nBridal Makeup - Rs 15,000",
            "footer" to "New Baneshwor, Kathmandu · 98XXXXXXXX"),
        listOf("Clean White", "Premium Black", "Salon Red", "Soft Cream", "Spa Teal",
            "Clinic Blue", "Luxury Indigo", "Beauty Pink", "Fresh Green", "Classic")
    ) { v, t -> "Price list poster design, ${t.name} style. Business \"${v["title"]}\", " +
        "\"${v["subtitle"]}\", services: ${v["body"]?.replace("\n", "; ")}. " +
        "Clean readable layout, portrait, no watermark." },
    DesignMakerDef("id-card", "ID Card Maker", Icons.Filled.Badge,
        "id card maker employee student identity card badge",
        "Employee/student ID card with photo — front design, PNG/PDF or AI.",
        1080, 675, "3:2",
        makerFields(DesignField("title", "Full name"), DesignField("subtitle", "Role / class"),
            DesignField("body", "ID no. / department / blood group", true),
            DesignField("footer", "Company / school name")),
        mapOf("title" to "Bishal Aryal", "subtitle" to "Marketing Manager",
            "body" to "ID: DR-001\nDept: Marketing\nBlood: O+", "footer" to "DigitalRoom Pvt. Ltd."),
        listOf("Corporate White", "Corporate Black", "School Red", "Cream Classic", "Teal Office",
            "Blue Corporate", "Indigo Pro", "Pink School", "Green Campus", "Heritage")
    ) { v, t -> "Employee ID card design, ${t.name} style, landscape card. Name " +
        "\"${v["title"]}\", role \"${v["subtitle"]}\", company \"${v["footer"]}\", " +
        "photo placeholder on the left, clean professional layout, no watermark." },
    DesignMakerDef("invitation-maker", "Invitation Maker", Icons.Filled.Mail,
        "invitation maker wedding birthday baby shower office invite card",
        "Wedding, birthday, baby shower and office invitations — photo, PNG/PDF or AI.",
        1080, 1350, "4:5",
        makerFields(DesignField("title", "Invitation title"),
            DesignField("subtitle", "Names / occasion"),
            DesignField("body", "Date, time, venue", true),
            DesignField("footer", "RSVP / contact")),
        mapOf("title" to "Wedding Invitation", "subtitle" to "Aarav ♥ Priya",
            "body" to "Saturday, 12 Mangsir 2083\n11 AM onwards\nHotel Yak & Yeti, Kathmandu",
            "footer" to "RSVP: 98XXXXXXXX"),
        listOf("Elegant White", "Evening Black", "Traditional Red", "Golden Cream", "Garden Teal",
            "Sky Celebration", "Royal Indigo", "Blush Pink", "Mehendi Green", "Vintage Gold")
    ) { v, t -> "Invitation card design, ${t.name} style. Title \"${v["title"]}\", " +
        "\"${v["subtitle"]}\", details \"${v["body"]?.replace("\n", ", ")}\", " +
        "elegant decorations, portrait card, readable text, no watermark." }
)

fun designMakerDef(id: String): DesignMakerDef? = DesignMakerDefs.firstOrNull { it.id == id }

val DesignToolsRegistry: List<ToolDef> = DesignMakerDefs.map { def ->
    ToolDef(def.id, def.title, def.icon, "Design", def.keywords, Sub.Tool091(def.id))
}

// ---------- Manual render (android Canvas) ----------
private fun wrapLines(text: String, paint: Paint, maxWidth: Float): List<String> {
    val out = mutableListOf<String>()
    for (para in text.split("\n")) {
        if (para.isBlank()) { out += ""; continue }
        var line = ""
        for (word in para.split(" ")) {
            val trial = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(trial) <= maxWidth || line.isEmpty()) line = trial
            else { out += line; line = word }
        }
        if (line.isNotEmpty()) out += line
    }
    return out
}

private fun drawCentered(canvas: Canvas, lines: List<String>, cx: Float,
                         startY: Float, paint: Paint, lineHeight: Float): Float {
    var y = startY
    for (line in lines) {
        canvas.drawText(line, cx - paint.measureText(line) / 2, y, paint)
        y += lineHeight
    }
    return y
}

private fun drawPhotoCover(canvas: Canvas, photo: Bitmap, dest: RectF, paint: Paint) {
    val scale = maxOf(dest.width() / photo.width, dest.height() / photo.height)
    val w = photo.width * scale; val h = photo.height * scale
    canvas.save(); canvas.clipRect(dest)
    canvas.drawBitmap(photo, null, RectF(
        dest.centerX() - w / 2, dest.centerY() - h / 2,
        dest.centerX() + w / 2, dest.centerY() + h / 2), paint)
    canvas.restore()
}

/**
 * Render one design at [scale] of full size (1f = download, small = thumb).
 * Pure drawing — same code path for preview, PNG and PDF.
 */
fun renderDesignBitmap(def: DesignMakerDef, tpl: DesignTemplate,
                       values: Map<String, String>, photo: Bitmap?,
                       scale: Float = 1f): Bitmap {
    val w = (def.width * scale).toInt().coerceAtLeast(54)
    val h = (def.height * scale).toInt().coerceAtLeast(54)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val u = w / 1080f // unit
    canvas.drawColor(tpl.bg)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent }
    val isIdCard = def.id == "id-card"

    // Decorations per layout
    when (tpl.layout) {
        0 -> canvas.drawRect(0f, 0f, w.toFloat(), 26f * u, accentPaint)
        1 -> { canvas.drawCircle(w * 0.92f, h * 0.06f, 190f * u, accentPaint)
               canvas.drawCircle(w * 0.04f, h * 0.97f, 150f * u, accentPaint) }
        2 -> { val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                   color = tpl.accent; style = Paint.Style.STROKE; strokeWidth = 10f * u }
               canvas.drawRoundRect(RectF(36f * u, 36f * u, w - 36f * u, h - 36f * u),
                   36f * u, 36f * u, border) }
        else -> { canvas.drawRect(0f, h - 150f * u, w.toFloat(), h.toFloat(), accentPaint) }
    }

    val title = values["title"].orEmpty()
    val subtitle = values["subtitle"].orEmpty()
    val body = values["body"].orEmpty()
    val footer = values["footer"].orEmpty()
    val margin = 90f * u
    val textW = w - margin * 2

    if (isIdCard) {
        // Header band + photo left + details right
        canvas.drawRect(0f, 0f, w.toFloat(), 120f * u, accentPaint)
        paint.color = tpl.bg; paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 52f * u
        val company = footer.ifBlank { "Company" }
        canvas.drawText(company, margin, 80f * u, paint)
        val photoRect = RectF(margin, 190f * u, margin + 320f * u, 190f * u + 360f * u)
        if (photo != null) drawPhotoCover(canvas, photo, photoRect, paint)
        else { paint.color = tpl.accent; canvas.drawRoundRect(photoRect, 24f * u, 24f * u, paint)
               paint.color = tpl.bg; paint.textSize = 44f * u
               drawCentered(canvas, listOf("PHOTO"), photoRect.centerX(),
                   photoRect.centerY() + 16f * u, paint, 52f * u) }
        val tx = margin + 370f * u
        paint.color = tpl.fg; paint.textSize = 64f * u
        var y = 280f * u
        for (line in wrapLines(title, paint, w - tx - margin)) {
            canvas.drawText(line, tx, y, paint); y += 76f * u }
        paint.textSize = 44f * u; paint.color = tpl.accent
        if (subtitle.isNotBlank()) { canvas.drawText(subtitle, tx, y + 8f * u, paint); y += 70f * u }
        paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT; paint.textSize = 40f * u
        for (line in body.lines().filter { it.isNotBlank() }) {
            canvas.drawText(line, tx, y + 20f * u, paint); y += 58f * u }
        return bmp
    }

    var y = h * 0.13f
    // Photo block (meme/quote/festival/invitation) above the title
    if (photo != null && def.id in listOf("meme-maker", "quote-maker",
            "festival-poster", "invitation-maker")) {
        val ph = h * 0.34f
        drawPhotoCover(canvas, photo,
            RectF(margin, y - 40f * u, w - margin, y - 40f * u + ph), paint)
        y += ph + 30f * u
    }
    paint.color = tpl.fg
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    paint.textSize = (if (title.length > 40) 64f else 84f) * u
    y = drawCentered(canvas, wrapLines(title, paint, textW), w / 2f, y, paint,
        paint.textSize * 1.18f)
    // Accent rule
    canvas.drawRoundRect(RectF(w / 2f - 90f * u, y - 6f * u, w / 2f + 90f * u, y + 8f * u),
        8f * u, 8f * u, accentPaint)
    y += 66f * u
    if (subtitle.isNotBlank()) {
        paint.textSize = 52f * u; paint.color = tpl.accent
        // Accent text on light bg can be pale (lime) — fall back to fg.
        if (tpl.accent == 0xFFE2FF41.toInt() && tpl.bg == 0xFFFFFFFF.toInt())
            paint.color = tpl.fg
        y = drawCentered(canvas, wrapLines(subtitle, paint, textW), w / 2f, y, paint, 64f * u)
        y += 26f * u
    }
    // Body: "Name - Price" rows for menu/price list, centred text otherwise
    paint.typeface = Typeface.DEFAULT; paint.color = tpl.fg; paint.textSize = 44f * u
    val bodyLines = body.lines().filter { it.isNotBlank() }
    if (def.id in listOf("menu-maker", "price-list")) {
        for (line in bodyLines.take(14)) {
            val parts = line.split(" - ", " – ", ": ").map { it.trim() }
            if (parts.size >= 2) {
                canvas.drawText(parts[0], margin, y, paint)
                val price = parts.drop(1).joinToString(" - ")
                canvas.drawText(price, w - margin - paint.measureText(price), y, paint)
                // dotted leader
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent }
                var dx = margin + paint.measureText(parts[0]) + 24f * u
                val endX = w - margin - paint.measureText(price) - 24f * u
                while (dx < endX) { canvas.drawCircle(dx, y - 10f * u, 4f * u, dotPaint); dx += 26f * u }
            } else canvas.drawText(line, margin, y, paint)
            y += 72f * u
        }
    } else if (body.isNotBlank()) {
        y = drawCentered(canvas, wrapLines(body, paint, textW), w / 2f, y, paint, 60f * u)
    }
    if (footer.isNotBlank()) {
        paint.textSize = 40f * u
        paint.color = if (tpl.layout == 3) tpl.bg else tpl.fg
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        drawCentered(canvas, wrapLines(footer, paint, textW), w / 2f,
            h - (if (tpl.layout == 3) 62f else 70f) * u, paint, 50f * u)
    }
    return bmp
}

/** Save a file into Downloads/DigitalRoom (API 29+). */
fun saveFileToDownloads091(context: Context, file: File, mime: String): Boolean {
    if (Build.VERSION.SDK_INT < 29) return false
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, file.name)
        put(MediaStore.Downloads.MIME_TYPE, mime)
        put(MediaStore.Downloads.RELATIVE_PATH, "Download/DigitalRoom")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
    val ok = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { it.copyTo(out) } } != null
    }.getOrDefault(false)
    if (ok) {
        values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
    }
    return ok
}

/** One-page PDF wrapping the design bitmap. */
fun writeDesignPdf(context: Context, def: DesignMakerDef, bitmap: Bitmap): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "${def.id}-${System.currentTimeMillis()}.pdf")
    val doc = PdfDocument()
    val page = doc.startPage(PdfDocument.PageInfo.Builder(
        bitmap.width, bitmap.height, 1).create())
    page.canvas.drawBitmap(bitmap, 0f, 0f, null)
    doc.finishPage(page)
    FileOutputStream(file).use { doc.writeTo(it) }
    doc.close()
    return file
}

// ---------- Screen ----------
@Composable
fun DesignMakerScreen(toolId: String, d: AppData,
                      update: ((AppData) -> AppData) -> Unit,
                      back: () -> Unit, goWorkspace: () -> Unit,
                      toast: (String) -> Unit) {
    val def = designMakerDef(toolId)
    if (def == null) { Screen("Design", back) { Text("Tool not found.", color = Muted) }; return }
    key(def.id) { DesignMakerBody(def, d, update, back, goWorkspace, toast) }
}

@Composable
private fun DesignMakerBody(def: DesignMakerDef, d: AppData,
                            update: ((AppData) -> AppData) -> Unit,
                            back: () -> Unit, goWorkspace: () -> Unit,
                            toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var templateId by rememberRestoredValue("design-${def.id}-tpl", def.templates.first().id)
    val tpl = def.templates.firstOrNull { it.id == templateId } ?: def.templates.first()
    val values = remember(def.id) { mutableStateMapOf<String, String>().apply {
        putAll(def.demo) } }
    var photoUri by rememberRestoredValue("design-${def.id}-photo", "")
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var previewTpl by remember { mutableStateOf<DesignTemplate?>(null) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val pickPhoto = rememberImagePicker { uri -> photoUri = uri.toString() }
    LaunchedEffect(photoUri) {
        photo = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(photoUri), 1024) }
    }
    val snapshot = values.toMap()
    val preview by produceState<Bitmap?>(null, tpl.id, snapshot, photo) {
        value = withContext(Dispatchers.Default) {
            renderDesignBitmap(def, tpl, snapshot, photo, 0.5f) }
    }
    fun fullBitmap(): Bitmap = renderDesignBitmap(def, tpl, values.toMap(), photo, 1f)
    val hasImageKey = !d.apiKeys["Google Gemini"].isNullOrBlank() ||
        !d.apiKeys["OpenAI"].isNullOrBlank()

    Screen(def.title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("design-${def.id}")) {
            item(key = "design-header-${def.id}", contentType = "header") {
                Text(def.intro, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                SectionLabel("Templates — tap for fullscreen preview")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(def.templates, key = { it.id },
                        contentType = { "designTemplate" }) { t ->
                        val thumb by produceState<Bitmap?>(null, t.id) {
                            value = withContext(Dispatchers.Default) {
                                renderDesignBitmap(def, t, def.demo, null, 0.14f) }
                        }
                        Column(Modifier.width(104.dp).clip(RoundedCornerShape(14.dp))
                            .background(Card)
                            .border(if (t.id == tpl.id) 2.dp else 1.dp,
                                if (t.id == tpl.id) Ink else Hairline,
                                RoundedCornerShape(14.dp))
                            .clickable { previewTpl = t }.padding(6.dp)) {
                            thumb?.let { Image(it.asImageBitmap(), t.name,
                                Modifier.fillMaxWidth().height(92.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop) }
                            Text(t.name, fontSize = 11.sp, color = Ink,
                                fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                preview?.let { Image(it.asImageBitmap(), "${def.title} preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.FillWidth) }
                SectionLabel("Fill details")
                def.fields.forEach { f ->
                    Field(values[f.key] ?: "", { values[f.key] = it }, f.label,
                        singleLine = !f.multiline, minLines = if (f.multiline) 4 else 1)
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (photoUri.isBlank()) "Add photo / logo"
                        else "Change photo / logo",
                        Modifier.weight(1f), dark = false) { pickPhoto() }
                    PillButton("Use demo data", Modifier.weight(1f), dark = false) {
                        values.clear(); values.putAll(def.demo); toast("Demo data loaded") }
                }
                if (photoUri.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    PillButton("Remove photo", Modifier.fillMaxWidth(), dark = false) {
                        photoUri = "" }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Download PNG", Modifier.weight(1f)) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                savePngToGallery(context, fullBitmap(),
                                    "${def.id}-${System.currentTimeMillis()}.png") }
                            toast(if (ok) "Saved to Pictures/DigitalRoom"
                                  else "Save failed — try Share")
                        }
                    }
                    PillButton("Download PDF", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                val f = writeDesignPdf(context, def, fullBitmap())
                                saveFileToDownloads091(context, f, "application/pdf") }
                            toast(if (ok) "PDF saved to Downloads/DigitalRoom"
                                  else "PDF save failed on this Android version")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Share PNG", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                val dir = File(context.cacheDir, "exports")
                                    .apply { mkdirs() }
                                File(dir, "${def.id}-${System.currentTimeMillis()}.png")
                                    .also { f -> FileOutputStream(f).use { out ->
                                        fullBitmap().compress(
                                            Bitmap.CompressFormat.PNG, 100, out) } } }
                            shareFile(context, file, "image/png", def.title)
                        }
                    }
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val uri = withContext(Dispatchers.IO) {
                                val dir = File(context.filesDir, "design")
                                    .apply { mkdirs() }
                                val f = File(dir, "${def.id}-${System.currentTimeMillis()}.png")
                                FileOutputStream(f).use { out ->
                                    fullBitmap().compress(Bitmap.CompressFormat.PNG, 100, out) }
                                Uri.fromFile(f).toString() }
                            update { it.copy(assets = listOf(
                                AssetItem(newId(), uri, def.title)) + it.assets) }
                            toast("Saved to Assets")
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (!hasImageKey) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Generate with AI needs an image key",
                            fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Add a Google Gemini or OpenAI key in Workspace to " +
                            "generate this design with AI. Manual download above " +
                            "works without any key.", color = Muted,
                            fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goWorkspace() }
                    }
                } else {
                    PillButton(if (aiBusy) "Generating with AI…"
                        else "✦ Generate with AI", Modifier.fillMaxWidth()) {
                        if (!aiBusy) {
                            aiBusy = true
                            scope.launch {
                                when (val r = Ai.generateImage(
                                    def.aiPrompt(values.toMap(), tpl),
                                    d.apiKeys, d.defaultTextProvider, def.aspect)) {
                                    is Ai.Result.Ok -> aiBitmap =
                                        BitmapFactory.decodeByteArray(
                                            r.value.bytes, 0, r.value.bytes.size)
                                    is Ai.Result.Err -> toast(r.message)
                                }
                                aiBusy = false
                            }
                        }
                    }
                }
                aiBitmap?.let { bmp ->
                    Spacer(Modifier.height(14.dp))
                    SectionLabel("AI version")
                    Image(bmp.asImageBitmap(), "AI generated design",
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                        contentScale = ContentScale.FillWidth)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Save AI PNG", Modifier.weight(1f)) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    savePngToGallery(context, bmp,
                                        "${def.id}-ai-${System.currentTimeMillis()}.png") }
                                toast(if (ok) "Saved to Pictures/DigitalRoom"
                                      else "Save failed")
                            }
                        }
                        PillButton("Save AI to Assets", Modifier.weight(1f), dark = false) {
                            scope.launch {
                                val uri = withContext(Dispatchers.IO) {
                                    val dir = File(context.filesDir, "design")
                                        .apply { mkdirs() }
                                    val f = File(dir, "${def.id}-ai-${System.currentTimeMillis()}.png")
                                    FileOutputStream(f).use { out ->
                                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                                    Uri.fromFile(f).toString() }
                                update { it.copy(assets = listOf(
                                    AssetItem(newId(), uri, "${def.title} (AI)")) + it.assets) }
                                toast("Saved to Assets")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    previewTpl?.let { t ->
        TemplatePreviewDialog(
            title = t.name, subtitle = "${def.title} template",
            d = d, toast = toast,
            onClose = { previewTpl = null },
            onUse = { templateId = t.id; previewTpl = null },
            onUseDemo = {
                templateId = t.id
                values.clear(); values.putAll(def.demo)
                previewTpl = null; toast("Demo data loaded — edit and download")
            },
            goWorkspace = goWorkspace
        ) { demo ->
            val shown = if (demo) def.demo else values.toMap()
            val bmp by produceState<Bitmap?>(null, t.id, demo, shown, photo) {
                value = withContext(Dispatchers.Default) {
                    renderDesignBitmap(def, t, shown, if (demo) null else photo, 0.6f) }
            }
            bmp?.let { Image(it.asImageBitmap(), "${t.name} preview",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                contentScale = ContentScale.FillWidth) }
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo data — tap \"Use demo\" to load it into the editor."
                else "Your current details in this template.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
