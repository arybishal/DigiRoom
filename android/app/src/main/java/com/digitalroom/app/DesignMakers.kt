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
import androidx.compose.foundation.shape.CircleShape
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
import com.google.zxing.BarcodeFormat
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// "Design" makers: Meme, Quote, Festival Poster, Menu, Price List,
// ID Card, Invitation. Meme/Quote/Festival/Menu/Price List have 10
// templates each; ID Card has 25 and Invitation 24 premium original
// templates (v0.9.2, ID_CARD_TEMPLATE_SPECS /
// INVITATION_TEMPLATE_SPECS below). All have fill-in fields (each with
// the shared "Fix with AI" button, AiField.kt), photo/logo upload,
// fullscreen template preview with demo autofill (TemplatePreview.kt),
// manual render to PNG/PDF (android Canvas — works offline, no key),
// and "Generate with AI" via the existing image-generation provider
// (honest no-key/error states). ID cards render front + back with
// photo, logo/monogram, real QR + Code 128 barcode (ZXing), ID
// number, validity and signature strip; government-style templates
// are generic designs only — no official seals, logos or emblems.
// =====================================================================

data class DesignTemplate(
    val id: String, val name: String,
    val bg: Int, val fg: Int, val accent: Int, val layout: Int,
    val category: String = "", val motif: String = ""
)

/** Explicit premium template (ID Card / Invitation): own palette,
 *  category and decoration motif instead of the cycling palettes. */
data class DesignTemplateSpec(
    val name: String, val category: String,
    val bg: Int, val fg: Int, val accent: Int,
    val layout: Int, val motif: String
)

private fun spec(name: String, category: String, bg: Long, fg: Long,
                 accent: Long, layout: Int, motif: String) =
    DesignTemplateSpec(name, category, bg.toInt(), fg.toInt(),
        accent.toInt(), layout, motif)

data class DesignField(val key: String, val label: String, val multiline: Boolean = false)

class DesignMakerDef(
    val id: String, val title: String, val icon: ImageVector,
    val keywords: String, val intro: String,
    val width: Int, val height: Int, val aspect: String,
    val fields: List<DesignField>,
    val demo: Map<String, String>,
    val templateNames: List<String>,
    val specs: List<DesignTemplateSpec> = emptyList(),
    val aiPrompt: (values: Map<String, String>, template: DesignTemplate) -> String
) {
    val templates: List<DesignTemplate> =
        if (specs.isNotEmpty()) specs.mapIndexed { i, sp ->
            DesignTemplate("$id-t${i + 1}", sp.name, sp.bg, sp.fg, sp.accent,
                sp.layout, sp.category, sp.motif)
        } else templateNames.mapIndexed { i, name ->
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


// ---------- ID Card templates (24 original, generic) ----------
// Layouts: 0 top band, 1 right panel, 2 bottom band, 3 diagonal+frame,
// 4 sidebar+corners, 5 double frame. Government-style entries are
// generic civic designs only — no official seals/logos/emblems.
val ID_CARD_TEMPLATE_SPECS: List<DesignTemplateSpec> = listOf(
    spec("University Navy Scholar", "University", 0xFFFFFFFF, 0xFF172554, 0xFF1E3A8A, 0, "band"),
    spec("University Maroon Crest", "University", 0xFFFFFBEB, 0xFF450A0A, 0xFF991B1B, 5, "frame"),
    spec("School Sky Junior", "School", 0xFFEFF6FF, 0xFF1E3A8A, 0xFF0284C7, 4, "corners"),
    spec("School Green Primary", "School", 0xFFF0FDF4, 0xFF14532D, 0xFF16A34A, 0, "band"),
    spec("Corporate Slate Pro", "Office / Corporate", 0xFFFFFFFF, 0xFF111827, 0xFF334155, 1, "panel"),
    spec("Corporate Lime Modern", "Office / Corporate", 0xFF111111, 0xFFFFFFFF, 0xFFE2FF41, 3, "diagonal"),
    spec("Executive Black Gold", "Office / Corporate", 0xFF0C0A09, 0xFFFAFAF9, 0xFFD4AF37, 5, "frame"),
    spec("Hospital Teal Care", "Hospital", 0xFFFFFFFF, 0xFF134E4A, 0xFF0F766E, 0, "band"),
    spec("Hospital Blue Clinical", "Hospital", 0xFFEFF6FF, 0xFF172554, 0xFF2563EB, 4, "corners"),
    spec("Press Red Media", "Press / Media", 0xFFFFFFFF, 0xFF111111, 0xFFDC2626, 2, "band"),
    spec("Press Black Journalist", "Press / Media", 0xFF111111, 0xFFFFFFFF, 0xFFFACC15, 1, "panel"),
    spec("Event Staff Purple", "Event Staff", 0xFF2E1065, 0xFFFFFFFF, 0xFFA78BFA, 3, "diagonal"),
    spec("Event Crew Orange", "Event Staff", 0xFFFFF7ED, 0xFF431407, 0xFFEA580C, 0, "band"),
    spec("Gym Energy Black", "Gym", 0xFF09090B, 0xFFFFFFFF, 0xFF84CC16, 3, "diagonal"),
    spec("Gym Fresh Mint", "Gym", 0xFFECFDF5, 0xFF064E3B, 0xFF059669, 4, "corners"),
    spec("Library Heritage", "Library", 0xFFF5EFE6, 0xFF292524, 0xFF92400E, 5, "frame"),
    spec("Library Indigo Reader", "Library", 0xFFEEF2FF, 0xFF312E81, 0xFF4F46E5, 1, "panel"),
    spec("Civic Blue Generic", "Government-style (generic)", 0xFFFFFFFF, 0xFF1E3A8A, 0xFF1D4ED8, 0, "band"),
    spec("Civic Grey Generic", "Government-style (generic)", 0xFFF8FAFC, 0xFF1F2937, 0xFF475569, 5, "frame"),
    spec("Student Campus ID", "Student", 0xFFFFFFFF, 0xFF111827, 0xFF7C3AED, 4, "corners"),
    spec("Employee Access Card", "Employee", 0xFFFFFFFF, 0xFF111827, 0xFF0F766E, 1, "panel"),
    spec("Visitor Pass Yellow", "Visitor", 0xFFFEF9C3, 0xFF713F12, 0xFFEAB308, 2, "band"),
    spec("Visitor Pass Teal", "Visitor", 0xFFCCFBF1, 0xFF134E4A, 0xFF0D9488, 0, "band"),
    spec("Contractor Site Pass", "Contractor", 0xFFFFF7ED, 0xFF431407, 0xFFF97316, 3, "diagonal"),
    spec("Driver Fleet Card", "Transport", 0xFFEFF6FF, 0xFF172554, 0xFF0369A1, 2, "band")
)

// ---------- Invitation templates (24 premium original) ----------
// Motifs: floral, arch, gold-frame, confetti, leaves, balloons, rings,
// stars, geometric, minimal. Colours/font stay user-editable in the UI.
val INVITATION_TEMPLATE_SPECS: List<DesignTemplateSpec> = listOf(
    spec("Royal Gold Wedding", "Wedding", 0xFFFFFBEB, 0xFF451A03, 0xFFB45309, 0, "gold-frame"),
    spec("Blush Floral Wedding", "Wedding", 0xFFFDF2F8, 0xFF831843, 0xFFDB2777, 1, "floral"),
    spec("Emerald Garden Wedding", "Wedding", 0xFFECFDF5, 0xFF064E3B, 0xFF059669, 2, "leaves"),
    spec("Maroon Traditional Wedding", "Wedding", 0xFF7F1D1D, 0xFFFFFBEB, 0xFFF59E0B, 0, "gold-frame"),
    spec("Golden Anniversary", "Anniversary", 0xFF1C1917, 0xFFFFFBEB, 0xFFD4AF37, 0, "rings"),
    spec("Silver Anniversary", "Anniversary", 0xFFF8FAFC, 0xFF1F2937, 0xFF94A3B8, 3, "minimal"),
    spec("Rainbow Kids Birthday", "Birthday (Kids)", 0xFFFFFFFF, 0xFF1E3A8A, 0xFFF97316, 4, "confetti"),
    spec("Balloon Party Kids", "Birthday (Kids)", 0xFFEFF6FF, 0xFF1E3A8A, 0xFFEC4899, 5, "balloons"),
    spec("Midnight Gold Birthday", "Birthday (Adult)", 0xFF09090B, 0xFFFFFFFF, 0xFFD4AF37, 0, "stars"),
    spec("Rose Adult Birthday", "Birthday (Adult)", 0xFFFFF1F2, 0xFF881337, 0xFFE11D48, 1, "floral"),
    spec("Pastel Baby Shower", "Baby Shower", 0xFFFDF4FF, 0xFF701A75, 0xFFC026D3, 5, "balloons"),
    spec("Dreamy Baby Shower", "Baby Shower", 0xFFEFF6FF, 0xFF1E40AF, 0xFF38BDF8, 4, "stars"),
    spec("Diamond Engagement", "Engagement", 0xFFFFFFFF, 0xFF111827, 0xFF0EA5E9, 2, "rings"),
    spec("Floral Engagement", "Engagement", 0xFFFFFBEB, 0xFF78350F, 0xFFD97706, 1, "floral"),
    spec("Warm Housewarming", "Housewarming", 0xFFFFF7ED, 0xFF431407, 0xFFEA580C, 2, "arch"),
    spec("Modern Housewarming", "Housewarming", 0xFFFFFFFF, 0xFF111111, 0xFFE2FF41, 3, "geometric"),
    spec("Corporate Gala", "Corporate Event", 0xFF0C0A09, 0xFFFFFFFF, 0xFFD4AF37, 0, "geometric"),
    spec("Corporate Launch", "Corporate Event", 0xFFFFFFFF, 0xFF111827, 0xFF2563EB, 3, "geometric"),
    spec("Navy Graduation", "Graduation", 0xFF172554, 0xFFFFFFFF, 0xFFFACC15, 0, "stars"),
    spec("Gold Graduation", "Graduation", 0xFFFFFBEB, 0xFF451A03, 0xFFB45309, 2, "arch"),
    spec("Haldi Yellow Celebration", "Haldi / Mehendi", 0xFFFEF9C3, 0xFF713F12, 0xFFF59E0B, 1, "floral"),
    spec("Reception Ivory", "Reception", 0xFFFFFDF5, 0xFF292524, 0xFFA8A29E, 2, "arch"),
    spec("Bridal Shower Pink", "Bridal Shower", 0xFFFDF2F8, 0xFF831843, 0xFFEC4899, 1, "floral"),
    spec("Farewell Elegant", "Farewell", 0xFFEEF2FF, 0xFF312E81, 0xFF6366F1, 3, "minimal")
)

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
        "id card maker employee student visitor university school hospital press event gym library identity badge front back qr barcode",
        "Realistic ID card, front + back — 25 templates (university, school, office, hospital, press, event, gym, library, generic civic, student/employee/visitor). Photo + logo, QR/barcode, validity, signature. PNG/PDF or AI.",
        1080, 675, "3:2",
        makerFields(
            DesignField("title", "Full name"),
            DesignField("subtitle", "Role / class / designation"),
            DesignField("org", "Organisation / institution"),
            DesignField("cardType", "Card type (Student / Employee / Visitor…)"),
            DesignField("idNumber", "ID number"),
            DesignField("department", "Department / faculty / grade"),
            DesignField("blood", "Blood group"),
            DesignField("phone", "Phone"),
            DesignField("email", "Email (optional)"),
            DesignField("validFrom", "Valid from"),
            DesignField("validUntil", "Valid until / expiry"),
            DesignField("address", "Address (back of card)", true),
            DesignField("emergency", "Emergency contact (back)"),
            DesignField("backNote", "Back notes / terms", true),
            DesignField("signature", "Authorised signature (name)"),
            DesignField("qrContent", "QR content (blank = ID number)")),
        mapOf("title" to "Bishal Aryal", "subtitle" to "Marketing Manager",
            "org" to "DigitalRoom Pvt. Ltd.", "cardType" to "EMPLOYEE",
            "idNumber" to "DR-2026-001", "department" to "Marketing",
            "blood" to "O+", "phone" to "98XXXXXXXX",
            "email" to "bishal@digitalroom.example",
            "validFrom" to "01 Jan 2026", "validUntil" to "31 Dec 2027",
            "address" to "New Baneshwor, Kathmandu, Nepal",
            "emergency" to "98XXXXXXXX (Family)",
            "backNote" to "If found, please return this card to the address above. " +
                "This card is for identification within the organisation only.",
            "signature" to "HR Department", "qrContent" to "",
            // Legacy keys kept so older saved/AI flows still read sensibly.
            "body" to "ID: DR-2026-001\nDept: Marketing\nBlood: O+",
            "footer" to "DigitalRoom Pvt. Ltd."),
        emptyList(), specs = ID_CARD_TEMPLATE_SPECS
    ) { v, t -> "Realistic ID card design, front and back, ${t.name} " +
        "(${t.category}) style, landscape card. Organisation " +
        "\"${v["org"] ?: v["footer"]}\", name \"${v["title"]}\", role " +
        "\"${v["subtitle"]}\", card type \"${v["cardType"]}\", ID number " +
        "\"${v["idNumber"]}\", department \"${v["department"]}\", blood group " +
        "\"${v["blood"]}\", valid until \"${v["validUntil"]}\". Photo area, " +
        "logo area, QR code, barcode, signature strip on the back. Clean " +
        "professional print-ready layout, generic design only — no official " +
        "government seals, logos or emblems, no watermark." },
    DesignMakerDef("invitation-maker", "Invitation Maker", Icons.Filled.Mail,
        "invitation maker wedding anniversary birthday baby shower engagement housewarming corporate graduation invite card rsvp qr",
        "Premium invitations — 24 templates (wedding, anniversary, birthday, baby shower, engagement, housewarming, corporate, graduation). Every element editable: names, date/time, venue, message, colours, font, photo, RSVP, QR location. PNG/PDF or AI.",
        1080, 1350, "4:5",
        makerFields(
            DesignField("title", "Invitation title / occasion"),
            DesignField("subtitle", "Names / guest of honour"),
            DesignField("host", "Hosted by / invitation line"),
            DesignField("message", "Message / invitation wording", true),
            DesignField("date", "Date"),
            DesignField("time", "Time"),
            DesignField("venue", "Venue"),
            DesignField("address", "Venue address"),
            DesignField("dress", "Dress code (optional)"),
            DesignField("rsvp", "RSVP (name + phone)"),
            DesignField("qrLocation", "QR location link (map link)"),
            DesignField("footer", "Footer line (optional)")),
        mapOf("title" to "Wedding Invitation", "subtitle" to "Aarav ♥ Priya",
            "host" to "Together with their families",
            "message" to "request the honour of your presence as they " +
                "exchange vows and begin their forever.",
            "date" to "Saturday, 12 Mangsir 2083", "time" to "11:00 AM onwards",
            "venue" to "Hotel Yak & Yeti", "address" to "Durbar Marg, Kathmandu",
            "dress" to "Traditional / formal", "rsvp" to "RSVP: 98XXXXXXXX",
            "qrLocation" to "https://maps.google.com/?q=Hotel+Yak+and+Yeti+Kathmandu",
            "footer" to "Reception to follow",
            "bgColor" to "#FFFBEB", "accentColor" to "#B45309",
            "fontStyle" to "Elegant Serif",
            "body" to "Saturday, 12 Mangsir 2083\n11 AM onwards\nHotel Yak & Yeti, Kathmandu"),
        emptyList(), specs = INVITATION_TEMPLATE_SPECS
    ) { v, t -> "Premium elegant invitation card design, ${t.name} " +
        "(${t.category}) style, portrait card. Title \"${v["title"]}\", names " +
        "\"${v["subtitle"]}\", host line \"${v["host"]}\", message " +
        "\"${v["message"]}\", date \"${v["date"]}\", time \"${v["time"]}\", " +
        "venue \"${v["venue"]}, ${v["address"]}\", dress code \"${v["dress"]}\", " +
        "\"${v["rsvp"]}\". Colours: background ${v["bgColor"]}, accent " +
        "${v["accentColor"]}; font style ${v["fontStyle"]}. Refined " +
        "decorations, generous white space, readable elegant typography, " +
        "space for a QR code for the location, no watermark." }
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


// ---------- Colours / fonts (pure helpers, unit tested) ----------
val INVITATION_FONT_STYLES: List<String> = listOf(
    "Elegant Serif", "Modern Sans", "Classic Serif", "Script", "Bold Display")

/** Editable invitation colour swatches: name to #RRGGBB. */
val DESIGN_COLOR_SWATCHES: List<Pair<String, String>> = listOf(
    "Ivory" to "#FFFBEB", "White" to "#FFFFFF", "Blush" to "#FDF2F8",
    "Rose" to "#E11D48", "Maroon" to "#7F1D1D", "Gold" to "#B45309",
    "Champagne" to "#D4AF37", "Emerald" to "#059669", "Teal" to "#0F766E",
    "Navy" to "#172554", "Sky" to "#38BDF8", "Indigo" to "#4F46E5",
    "Purple" to "#7C3AED", "Orange" to "#EA580C", "Black" to "#111111",
    "Lime" to "#E2FF41")

fun parseDesignColor(hex: String?, fallback: Int): Int {
    val h = hex?.trim()?.removePrefix("#") ?: return fallback
    if (h.length != 6 && h.length != 8) return fallback
    val v = h.toLongOrNull(16) ?: return fallback
    return if (h.length == 6) (0xFF000000L or v).toInt() else v.toInt()
}

fun designColorHex(color: Int): String = "#%06X".format(color and 0xFFFFFF)

private fun designLuminance(c: Int): Double {
    val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
}

/** Black or white, whichever reads on [bg]. */
fun designOnColor(bg: Int): Int =
    if (designLuminance(bg) > 0.62) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()

/** Accent for TEXT: falls back to a readable colour when the accent
 *  (e.g. lime/yellow) would be unreadable on the background. */
fun designAccentText(accent: Int, bg: Int): Int =
    if (kotlin.math.abs(designLuminance(accent) - designLuminance(bg)) < 0.28)
        designOnColor(bg) else accent

private fun invitationTypeface(style: String?, bold: Boolean): Typeface =
    when (style) {
        "Modern Sans" -> Typeface.create(Typeface.SANS_SERIF,
            if (bold) Typeface.BOLD else Typeface.NORMAL)
        "Script" -> Typeface.create("cursive",
            if (bold) Typeface.BOLD else Typeface.NORMAL)
        "Bold Display" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        else -> Typeface.create(Typeface.SERIF,
            if (bold) Typeface.BOLD else Typeface.NORMAL) // Elegant/Classic Serif
    }

// ---------- Shared drawing helpers ----------
private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var t = text
    while (t.isNotEmpty() && paint.measureText("$t…") > maxWidth) t = t.dropLast(1)
    return "$t…"
}

private fun roundedClip(canvas: Canvas, rect: RectF, radius: Float, draw: () -> Unit) {
    val path = android.graphics.Path().apply {
        addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW) }
    canvas.save(); canvas.clipPath(path); draw(); canvas.restore()
}

private fun drawQrCode(canvas: Canvas, content: String, rect: RectF,
                       paint: Paint, label: String? = null) {
    val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawRoundRect(rect, 18f, 18f, card)
    val qr = if (content.isBlank()) null
        else barcodeBitmap(content, BarcodeFormat.QR_CODE, 260, 260)
    if (qr != null) {
        val pad = rect.width() * 0.07f
        canvas.drawBitmap(qr, null, RectF(rect.left + pad, rect.top + pad,
            rect.right - pad, rect.bottom - pad - if (label != null) rect.height() * 0.14f else 0f), paint)
    } else {
        paint.color = 0xFF9CA3AF.toInt(); paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = rect.width() * 0.16f
        drawCentered(canvas, listOf("QR"), rect.centerX(),
            rect.centerY() + paint.textSize * 0.35f, paint, paint.textSize)
    }
    if (label != null) {
        paint.color = 0xFF374151.toInt(); paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = rect.height() * 0.085f
        drawCentered(canvas, listOf(fitText(label, paint, rect.width() * 0.92f)),
            rect.centerX(), rect.bottom - rect.height() * 0.045f, paint, paint.textSize)
    }
}

private fun drawBarcode(canvas: Canvas, content: String, rect: RectF, paint: Paint) {
    val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawRoundRect(rect, 12f, 12f, card)
    val bmp = if (content.isBlank()) null
        else barcodeBitmap(content, BarcodeFormat.CODE_128, 520, 120)
    if (bmp != null) {
        val pad = rect.width() * 0.04f
        canvas.drawBitmap(bmp, null, RectF(rect.left + pad, rect.top + pad * 0.5f,
            rect.right - pad, rect.bottom - rect.height() * 0.28f), paint)
    }
    paint.color = 0xFF111111.toInt(); paint.typeface = Typeface.DEFAULT
    paint.textSize = rect.height() * 0.22f
    drawCentered(canvas, listOf(fitText(content.ifBlank { "—" }, paint, rect.width() * 0.92f)),
        rect.centerX(), rect.bottom - rect.height() * 0.07f, paint, paint.textSize)
}

private fun initialsOf(name: String): String =
    name.split(" ", "-", ".").filter { it.isNotBlank() }
        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "ID" }

/** Uploaded logo, or a generic monogram (never an official emblem). */
private fun drawLogoOrMonogram(canvas: Canvas, logo: Bitmap?, org: String,
                               rect: RectF, accent: Int, paint: Paint) {
    if (logo != null) {
        roundedClip(canvas, rect, rect.width() * 0.28f) {
            drawPhotoCover(canvas, logo, rect, paint) }
        return
    }
    paint.color = accent
    canvas.drawCircle(rect.centerX(), rect.centerY(), rect.width() / 2, paint)
    paint.color = designOnColor(accent); paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = rect.width() * 0.36f
    drawCentered(canvas, listOf(initialsOf(org)), rect.centerX(),
        rect.centerY() + paint.textSize * 0.36f, paint, paint.textSize)
}

private fun drawSignatureStrip(canvas: Canvas, signature: String, rect: RectF,
                               paint: Paint, fg: Int) {
    val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawRoundRect(rect, 12f, 12f, card)
    if (signature.isNotBlank()) {
        paint.color = 0xFF1F2937.toInt()
        paint.typeface = Typeface.create("cursive", Typeface.NORMAL)
        paint.textSize = rect.height() * 0.42f
        drawCentered(canvas, listOf(fitText(signature, paint, rect.width() * 0.9f)),
            rect.centerX(), rect.top + rect.height() * 0.52f, paint, paint.textSize)
    }
    paint.color = 0xFF9CA3AF.toInt(); paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f
    canvas.drawLine(rect.left + rect.width() * 0.08f, rect.top + rect.height() * 0.66f,
        rect.right - rect.width() * 0.08f, rect.top + rect.height() * 0.66f, paint)
    paint.style = Paint.Style.FILL
    paint.color = fg; paint.typeface = Typeface.DEFAULT
    paint.textSize = rect.height() * 0.17f
    drawCentered(canvas, listOf("Authorised signature"), rect.centerX(),
        rect.bottom - rect.height() * 0.09f, paint, paint.textSize)
}

// ---------- ID Card front / back ----------
private fun renderIdCard(canvas: Canvas, tpl: DesignTemplate,
                         values: Map<String, String>, photo: Bitmap?,
                         logo: Bitmap?, side: String, w: Int, h: Int) {
    val u = w / 1080f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent }
    val org = values["org"]?.ifBlank { null } ?: values["footer"].orEmpty()
        .ifBlank { "Organisation" }
    val legacy = values["body"].orEmpty().lines()
    fun legacyValue(prefix: String) = legacy.firstOrNull {
        it.startsWith(prefix, ignoreCase = true) }?.substringAfter(":")?.trim().orEmpty()
    val idNumber = values["idNumber"]?.ifBlank { null } ?: legacyValue("ID")
    val qrContent = values["qrContent"]?.ifBlank { null } ?: idNumber
    val cardType = values["cardType"].orEmpty().ifBlank { tpl.category.uppercase() }
    val accentText = designAccentText(tpl.accent, tpl.bg)

    // Layout decoration
    when (tpl.layout) {
        0 -> canvas.drawRect(0f, 0f, w.toFloat(), 118f * u, accentPaint)
        1 -> canvas.drawRect(w - 196f * u, 0f, w.toFloat(), h.toFloat(), accentPaint)
        2 -> { canvas.drawRect(0f, 0f, w.toFloat(), 14f * u, accentPaint)
               canvas.drawRect(0f, h - 58f * u, w.toFloat(), h.toFloat(), accentPaint) }
        3 -> { val path = android.graphics.Path().apply {
                   moveTo(w * 0.62f, 0f); lineTo(w.toFloat(), 0f)
                   lineTo(w.toFloat(), 150f * u); close() }
               canvas.drawPath(path, accentPaint)
               val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent
                   style = Paint.Style.STROKE; strokeWidth = 5f * u }
               canvas.drawRoundRect(RectF(18f * u, 18f * u, w - 18f * u, h - 18f * u),
                   28f * u, 28f * u, frame) }
        4 -> { canvas.drawRect(0f, 0f, 26f * u, h.toFloat(), accentPaint)
               val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                   color = tpl.accent; alpha = 46 }
               canvas.drawCircle(w * 0.97f, h * 0.08f, 130f * u, soft)
               canvas.drawCircle(w * 0.03f, h * 0.98f, 110f * u, soft) }
        else -> { val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent
                      style = Paint.Style.STROKE; strokeWidth = 6f * u }
                  canvas.drawRoundRect(RectF(20f * u, 20f * u, w - 20f * u, h - 20f * u),
                      30f * u, 30f * u, frame)
                  frame.strokeWidth = 2f * u
                  canvas.drawRoundRect(RectF(34f * u, 34f * u, w - 34f * u, h - 34f * u),
                      24f * u, 24f * u, frame) }
    }
    val onBand = tpl.layout == 0
    val headerFg = if (onBand) designOnColor(tpl.accent) else tpl.fg
    val headerLeft = if (tpl.layout == 4) 56f * u else 56f * u

    if (side == "back") {
        // Magnetic stripe + header
        paint.color = 0xFF111111.toInt()
        if (tpl.layout != 0) canvas.drawRect(0f, 0f, w.toFloat(), 54f * u, paint)
        val backTop = if (onBand) 16f * u else 72f * u
        drawLogoOrMonogram(canvas, logo, org,
            RectF(headerLeft, backTop, headerLeft + 76f * u, backTop + 76f * u),
            if (onBand) tpl.bg else tpl.accent, paint)
        paint.color = headerFg; paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 42f * u
        val orgX = headerLeft + 96f * u
        canvas.drawText(fitText(org, paint, w - orgX - 240f * u), orgX,
            backTop + 36f * u, paint)
        paint.textSize = 25f * u; paint.typeface = Typeface.DEFAULT
        canvas.drawText("IDENTITY CARD · BACK", orgX, backTop + 70f * u, paint)
        paint.color = if (onBand) headerFg else accentText
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 34f * u
        val backLabel = "BACK"
        canvas.drawText(backLabel, w - 56f * u - paint.measureText(backLabel),
            backTop + 36f * u, paint)

        drawQrCode(canvas, qrContent,
            RectF(64f * u, 190f * u, 64f * u + 240f * u, 190f * u + 270f * u),
            paint, "SCAN TO VERIFY")
        drawBarcode(canvas, idNumber,
            RectF(64f * u, 492f * u, 64f * u + 320f * u, 492f * u + 104f * u), paint)

        val tx = 432f * u; val tw = w - tx - 56f * u
        var y = 224f * u
        val rows = listOf(
            "NAME" to values["title"].orEmpty(),
            "ID NUMBER" to idNumber,
            "VALID" to listOf(values["validFrom"].orEmpty(),
                values["validUntil"].orEmpty()).filter { it.isNotBlank() }
                .joinToString("  –  "),
            "EMERGENCY" to values["emergency"].orEmpty(),
            "PHONE / EMAIL" to listOf(values["phone"].orEmpty(),
                values["email"].orEmpty()).filter { it.isNotBlank() }
                .joinToString(" · "))
        for ((label, value) in rows) {
            if (value.isBlank()) continue
            paint.color = accentText; paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 23f * u
            canvas.drawText(label, tx, y, paint)
            paint.color = tpl.fg; paint.textSize = 34f * u
            canvas.drawText(fitText(value, paint, tw - 196f * u), tx + 196f * u, y, paint)
            y += 50f * u
        }
        val address = values["address"].orEmpty()
        if (address.isNotBlank()) {
            paint.color = accentText; paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 23f * u; canvas.drawText("ADDRESS", tx, y + 6f * u, paint)
            paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT
            paint.textSize = 31f * u
            y = drawCenteredLeft(canvas, wrapLines(address, paint, tw).take(2),
                tx, y + 44f * u, paint, 40f * u)
        }
        val note = values["backNote"].orEmpty()
        if (note.isNotBlank()) {
            paint.color = tpl.fg; paint.textSize = 27f * u
            y = drawCenteredLeft(canvas, wrapLines(note, paint, tw).take(3),
                tx, y + 12f * u, paint, 36f * u)
        }
        drawSignatureStrip(canvas, values["signature"].orEmpty(),
            RectF(tx, h - 132f * u, tx + 330f * u, h - 44f * u), paint, tpl.fg)
        paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT
        paint.textSize = 22f * u
        val foot = if (tpl.category.contains("Government"))
            "Generic design — not an official document."
        else "Property of $org · return if found."
        canvas.drawText(fitText(foot, paint, w - tx - 396f * u),
            tx + 356f * u, h - 62f * u, paint)
        return
    }

    // ---- Front header ----
    drawLogoOrMonogram(canvas, logo, org,
        RectF(headerLeft, 24f * u, headerLeft + 88f * u, 112f * u),
        if (onBand) tpl.bg else tpl.accent, paint)
    val orgX = headerLeft + 110f * u
    paint.color = headerFg; paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = 46f * u
    val pillW = 250f * u
    canvas.drawText(fitText(org, paint, w - orgX - pillW - 70f * u), orgX, 70f * u, paint)
    paint.textSize = 25f * u; paint.typeface = Typeface.DEFAULT
    paint.letterSpacing = 0.12f
    canvas.drawText(fitText(tpl.category.uppercase() + " IDENTITY CARD", paint,
        w - orgX - pillW - 70f * u), orgX, 104f * u, paint)
    paint.letterSpacing = 0f
    // Card-type pill
    val pillRect = RectF(w - 56f * u - pillW, 34f * u, w - 56f * u, 92f * u)
    paint.color = if (onBand || tpl.layout == 1 || tpl.layout == 3) tpl.bg else tpl.accent
    canvas.drawRoundRect(pillRect, 29f * u, 29f * u, paint)
    paint.color = designOnColor(paint.color); paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = 30f * u
    drawCentered(canvas, listOf(fitText(cardType, paint, pillW - 28f * u)),
        pillRect.centerX(), pillRect.centerY() + 11f * u, paint, 36f * u)

    // Photo + validity
    val photoRect = RectF(64f * u, 156f * u, 64f * u + 272f * u, 156f * u + 330f * u)
    if (photo != null) {
        roundedClip(canvas, photoRect, 26f * u) {
            drawPhotoCover(canvas, photo, photoRect, paint) }
    } else {
        paint.color = tpl.accent; paint.alpha = 38
        canvas.drawRoundRect(photoRect, 26f * u, 26f * u, paint)
        paint.alpha = 255
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent
            style = Paint.Style.STROKE; strokeWidth = 4f * u }
        canvas.drawRoundRect(photoRect, 26f * u, 26f * u, frame)
        paint.color = tpl.accent
        canvas.drawCircle(photoRect.centerX(), photoRect.top + 128f * u, 58f * u, paint)
        canvas.drawRoundRect(RectF(photoRect.centerX() - 92f * u,
            photoRect.top + 202f * u, photoRect.centerX() + 92f * u,
            photoRect.bottom - 62f * u), 70f * u, 70f * u, paint)
        paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 28f * u
        drawCentered(canvas, listOf("PHOTO"), photoRect.centerX(),
            photoRect.bottom - 24f * u, paint, 34f * u)
    }
    val validUntil = values["validUntil"].orEmpty()
    if (validUntil.isNotBlank()) {
        val vr = RectF(64f * u, 504f * u, 64f * u + 272f * u, 556f * u)
        paint.color = tpl.accent
        canvas.drawRoundRect(vr, 16f * u, 16f * u, paint)
        paint.color = designOnColor(tpl.accent); paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 27f * u
        drawCentered(canvas, listOf(fitText("VALID UNTIL $validUntil", paint,
            vr.width() - 20f * u)), vr.centerX(), vr.centerY() + 10f * u, paint, 32f * u)
    }

    // Name / role / details
    val tx = 376f * u
    val qrRect = if (tpl.layout == 1)
        RectF(w - 164f * u, 156f * u, w - 32f * u, 156f * u + 150f * u)
    else RectF(w - 196f * u, 140f * u, w - 56f * u, 140f * u + 158f * u)
    drawQrCode(canvas, qrContent, qrRect, paint, "SCAN")
    val nameW = qrRect.left - tx - 26f * u
    paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT_BOLD
    paint.textSize = 60f * u
    var y = drawCenteredLeft(canvas,
        wrapLines(values["title"].orEmpty().ifBlank { "Full Name" }, paint, nameW).take(2),
        tx, 214f * u, paint, 70f * u)
    val role = values["subtitle"].orEmpty()
    if (role.isNotBlank()) {
        paint.color = accentText; paint.textSize = 40f * u
        y = drawCenteredLeft(canvas, wrapLines(role, paint, nameW).take(1),
            tx, y + 4f * u, paint, 50f * u)
    }
    y += 26f * u
    val detailW = (if (tpl.layout == 1) w - 220f * u else w - 56f * u) - tx
    val rows = listOf(
        "ID NUMBER" to idNumber,
        "DEPARTMENT" to (values["department"]?.ifBlank { null } ?: legacyValue("Dept")),
        "BLOOD GROUP" to (values["blood"]?.ifBlank { null } ?: legacyValue("Blood")),
        "PHONE" to values["phone"].orEmpty(),
        "EMAIL" to values["email"].orEmpty(),
        "VALID FROM" to values["validFrom"].orEmpty())
    for ((label, value) in rows) {
        if (value.isBlank() || y > h - 170f * u) continue
        paint.color = accentText; paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 23f * u
        canvas.drawText(label, tx, y, paint)
        paint.color = tpl.fg; paint.typeface = Typeface.DEFAULT_BOLD
        paint.textSize = 35f * u
        canvas.drawText(fitText(value, paint, detailW - 200f * u),
            tx + 200f * u, y, paint)
        y += 52f * u
    }
    // Barcode + signature along the bottom
    val bottom = if (tpl.layout == 2) h - 72f * u else h - 34f * u
    drawBarcode(canvas, idNumber,
        RectF(tx, bottom - 96f * u, tx + 350f * u, bottom), paint)
    drawSignatureStrip(canvas, values["signature"].orEmpty(),
        RectF(tx + 376f * u, bottom - 96f * u,
            (if (tpl.layout == 1) w - 220f * u else w - 56f * u), bottom),
        paint, tpl.fg)
}

/** Left-aligned wrapped lines; returns next y. */
private fun drawCenteredLeft(canvas: Canvas, lines: List<String>, x: Float,
                             startY: Float, paint: Paint, lineHeight: Float): Float {
    var y = startY
    for (line in lines) { canvas.drawText(line, x, y, paint); y += lineHeight }
    return y
}

// ---------- Invitation ----------
private fun renderInvitation(canvas: Canvas, tpl: DesignTemplate,
                             values: Map<String, String>, photo: Bitmap?,
                             logo: Bitmap?, w: Int, h: Int) {
    val u = w / 1080f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val bg = parseDesignColor(values["bgColor"], tpl.bg)
    val accent = parseDesignColor(values["accentColor"], tpl.accent)
    val fg = if (values["bgColor"].isNullOrBlank()) tpl.fg else designOnColor(bg)
    val fontStyle = values["fontStyle"] ?: "Elegant Serif"
    val accentText = designAccentText(accent, bg)
    canvas.drawColor(bg)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }

    // Motif decoration
    val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
        style = Paint.Style.STROKE; strokeWidth = 5f * u }
    when (tpl.motif) {
        "geometric" -> {
            val tri = android.graphics.Path().apply {
                moveTo(0f, 0f); lineTo(300f * u, 0f); lineTo(0f, 300f * u); close() }
            canvas.drawPath(tri, accentPaint)
            val tri2 = android.graphics.Path().apply {
                moveTo(w.toFloat(), h.toFloat()); lineTo(w - 300f * u, h.toFloat())
                lineTo(w.toFloat(), h - 300f * u); close() }
            canvas.drawPath(tri2, accentPaint)
            canvas.drawRoundRect(RectF(44f * u, 44f * u, w - 44f * u, h - 44f * u),
                8f * u, 8f * u, frame)
        }
        "arch" -> {
            val arch = android.graphics.Path().apply {
                moveTo(70f * u, h - 70f * u); lineTo(70f * u, 420f * u)
                arcTo(RectF(70f * u, 70f * u, w - 70f * u, 770f * u), 180f, 180f)
                lineTo(w - 70f * u, h - 70f * u); close() }
            frame.strokeWidth = 6f * u; canvas.drawPath(arch, frame)
            frame.strokeWidth = 2f * u
            val arch2 = android.graphics.Path().apply {
                moveTo(92f * u, h - 92f * u); lineTo(92f * u, 430f * u)
                arcTo(RectF(92f * u, 92f * u, w - 92f * u, 768f * u), 180f, 180f)
                lineTo(w - 92f * u, h - 92f * u); close() }
            canvas.drawPath(arch2, frame)
        }
        "confetti", "stars" -> {
            canvas.drawRoundRect(RectF(40f * u, 40f * u, w - 40f * u, h - 40f * u),
                36f * u, 36f * u, frame)
            val rnd = kotlin.random.Random(42)
            val dots = listOf(accent, 0xFFEC4899.toInt(), 0xFF38BDF8.toInt(),
                0xFFFACC15.toInt(), 0xFF34D399.toInt())
            repeat(70) {
                val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * h
                if (x in w * 0.16f..w * 0.84f && y in h * 0.14f..h * 0.86f) return@repeat
                paint.color = dots[it % dots.size]; paint.alpha = 190
                if (tpl.motif == "stars") {
                    val r = (7 + rnd.nextInt(9)) * u
                    val diamond = android.graphics.Path().apply {
                        moveTo(x, y - r); lineTo(x + r * 0.45f, y)
                        lineTo(x, y + r); lineTo(x - r * 0.45f, y); close() }
                    canvas.drawPath(diamond, paint)
                } else canvas.drawCircle(x, y, (6 + rnd.nextInt(10)) * u, paint)
            }
            paint.alpha = 255
        }
        "balloons" -> {
            canvas.drawRoundRect(RectF(40f * u, 40f * u, w - 40f * u, h - 40f * u),
                36f * u, 36f * u, frame)
            val cols = listOf(accent, 0xFFEC4899.toInt(), 0xFF38BDF8.toInt())
            listOf(150f to 190f, 250f to 130f, 930f to 180f, 840f to 120f)
                .forEachIndexed { i, (cx, cy) ->
                    paint.color = cols[i % cols.size]; paint.alpha = 215
                    canvas.drawOval(RectF((cx - 62) * u, (cy - 78) * u,
                        (cx + 62) * u, (cy + 78) * u), paint)
                    paint.alpha = 255; paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 3f * u; paint.color = accent
                    canvas.drawLine(cx * u, (cy + 80) * u, (cx - 18) * u,
                        (cy + 210) * u, paint)
                    paint.style = Paint.Style.FILL
                }
        }
        "floral", "leaves" -> {
            canvas.drawRoundRect(RectF(40f * u, 40f * u, w - 40f * u, h - 40f * u),
                36f * u, 36f * u, frame)
            val corners = listOf(90f to 90f, (w / u - 90f) to 90f,
                90f to (h / u - 90f), (w / u - 90f) to (h / u - 90f))
            for ((cx, cy) in corners) {
                for (i in 0..4) {
                    val ang = i * 72.0
                    val dx = kotlin.math.cos(Math.toRadians(ang)).toFloat() * 44f * u
                    val dy = kotlin.math.sin(Math.toRadians(ang)).toFloat() * 44f * u
                    paint.color = accent; paint.alpha = 120 + i * 24
                    if (tpl.motif == "leaves") {
                        canvas.save(); canvas.translate(cx * u + dx, cy * u + dy)
                        canvas.rotate(ang.toFloat())
                        canvas.drawOval(RectF(-16f * u, -42f * u, 16f * u, 42f * u), paint)
                        canvas.restore()
                    } else canvas.drawCircle(cx * u + dx, cy * u + dy, 34f * u, paint)
                }
                paint.alpha = 255; paint.color = accent
                canvas.drawCircle(cx * u, cy * u, 20f * u, paint)
            }
        }
        "rings" -> {
            canvas.drawRoundRect(RectF(40f * u, 40f * u, w - 40f * u, h - 40f * u),
                36f * u, 36f * u, frame)
            frame.strokeWidth = 7f * u
            canvas.drawCircle(w / 2f - 52f * u, 150f * u, 58f * u, frame)
            canvas.drawCircle(w / 2f + 52f * u, 150f * u, 58f * u, frame)
        }
        else -> { // gold-frame / minimal: double frame + corner diamonds
            canvas.drawRoundRect(RectF(42f * u, 42f * u, w - 42f * u, h - 42f * u),
                10f * u, 10f * u, frame)
            frame.strokeWidth = 2f * u
            canvas.drawRoundRect(RectF(62f * u, 62f * u, w - 62f * u, h - 62f * u),
                8f * u, 8f * u, frame)
            paint.color = accent
            for ((cx, cy) in listOf(42f to 42f, (w / u - 42f) to 42f,
                    42f to (h / u - 42f), (w / u - 42f) to (h / u - 42f))) {
                val r = 16f * u
                val diamond = android.graphics.Path().apply {
                    moveTo(cx * u, cy * u - r); lineTo(cx * u + r, cy * u)
                    lineTo(cx * u, cy * u + r); lineTo(cx * u - r, cy * u); close() }
                canvas.drawPath(diamond, paint)
            }
        }
    }

    val cx = w / 2f
    val textW = w - 260f * u
    var y = if (tpl.motif == "rings") 300f * u else 196f * u
    if (logo != null) {
        val lr = RectF(cx - 58f * u, y - 96f * u, cx + 58f * u, y + 20f * u)
        roundedClip(canvas, lr, 30f * u) { drawPhotoCover(canvas, logo, lr, paint) }
        y += 64f * u
    }
    val host = values["host"].orEmpty()
    if (host.isNotBlank()) {
        paint.color = accentText; paint.typeface = invitationTypeface(fontStyle, false)
        paint.textSize = 34f * u; paint.letterSpacing = 0.14f
        y = drawCentered(canvas, wrapLines(host.uppercase(), paint, textW).take(2),
            cx, y, paint, 46f * u)
        paint.letterSpacing = 0f; y += 18f * u
    }
    paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
    paint.textSize = 58f * u
    y = drawCentered(canvas,
        wrapLines(values["title"].orEmpty().ifBlank { "Invitation" }, paint, textW).take(2),
        cx, y + 30f * u, paint, 70f * u)
    // Ornament rule with centre diamond
    paint.color = accent
    canvas.drawRect(cx - 150f * u, y + 6f * u, cx - 30f * u, y + 11f * u, paint)
    canvas.drawRect(cx + 30f * u, y + 6f * u, cx + 150f * u, y + 11f * u, paint)
    val diamond = android.graphics.Path().apply {
        moveTo(cx, y - 8f * u); lineTo(cx + 16f * u, y + 8f * u)
        lineTo(cx, y + 24f * u); lineTo(cx - 16f * u, y + 8f * u); close() }
    canvas.drawPath(diamond, paint)
    y += 78f * u
    paint.color = fg
    paint.typeface = invitationTypeface(fontStyle, true)
    paint.textSize = if (fontStyle == "Script") 96f * u else 84f * u
    y = drawCentered(canvas,
        wrapLines(values["subtitle"].orEmpty(), paint, textW).take(2),
        cx, y + 44f * u, paint, paint.textSize * 1.12f)
    val message = values["message"]?.ifBlank { null }
        ?: values["body"].orEmpty().lines().firstOrNull().orEmpty()
    if (message.isNotBlank()) {
        paint.typeface = invitationTypeface(fontStyle, false)
        paint.textSize = 38f * u; paint.color = fg
        y = drawCentered(canvas, wrapLines(message, paint, textW - 90f * u).take(3),
            cx, y + 34f * u, paint, 52f * u)
    }
    if (photo != null) {
        val d = 248f * u
        val pr = RectF(cx - d / 2, y + 18f * u, cx + d / 2, y + 18f * u + d)
        val circle = android.graphics.Path().apply {
            addOval(pr, android.graphics.Path.Direction.CW) }
        canvas.save(); canvas.clipPath(circle)
        drawPhotoCover(canvas, photo, pr, paint); canvas.restore()
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
            style = Paint.Style.STROKE; strokeWidth = 6f * u }
        canvas.drawOval(pr, ring)
        y += d + 52f * u
    } else y += 44f * u

    // Date / time box
    val date = values["date"].orEmpty(); val time = values["time"].orEmpty()
    if (date.isNotBlank() || time.isNotBlank()) {
        val boxH = if (date.isNotBlank() && time.isNotBlank()) 158f * u else 104f * u
        val box = RectF(cx - 360f * u, y, cx + 360f * u, y + boxH)
        val boxFrame = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent
            style = Paint.Style.STROKE; strokeWidth = 3f * u }
        canvas.drawRoundRect(box, 26f * u, 26f * u, boxFrame)
        var by = y + 58f * u
        if (date.isNotBlank()) {
            paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
            paint.textSize = 46f * u
            drawCentered(canvas, listOf(fitText(date, paint, box.width() - 50f * u)),
                cx, by, paint, 56f * u); by += 58f * u
        }
        if (time.isNotBlank()) {
            paint.color = accentText; paint.typeface = invitationTypeface(fontStyle, false)
            paint.textSize = 40f * u
            drawCentered(canvas, listOf(fitText(time, paint, box.width() - 50f * u)),
                cx, by, paint, 50f * u)
        }
        y += boxH + 56f * u
    }
    val venue = values["venue"].orEmpty()
    if (venue.isNotBlank()) {
        paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
        paint.textSize = 48f * u
        y = drawCentered(canvas, wrapLines(venue, paint, textW).take(1),
            cx, y, paint, 60f * u)
    }
    val address = values["address"].orEmpty()
    if (address.isNotBlank()) {
        paint.typeface = invitationTypeface(fontStyle, false); paint.textSize = 37f * u
        y = drawCentered(canvas, wrapLines(address, paint, textW).take(2),
            cx, y + 6f * u, paint, 48f * u)
    }
    val dress = values["dress"].orEmpty()
    if (dress.isNotBlank()) {
        paint.color = accentText; paint.textSize = 34f * u
        paint.typeface = Typeface.create(invitationTypeface(fontStyle, false),
            Typeface.ITALIC)
        y = drawCentered(canvas, listOf(fitText("Dress code: $dress", paint, textW)),
            cx, y + 16f * u, paint, 44f * u)
    }

    // RSVP + QR location + footer, anchored to the bottom
    val qrLocation = values["qrLocation"].orEmpty()
    if (qrLocation.isNotBlank()) {
        drawQrCode(canvas, qrLocation,
            RectF(w - 286f * u, h - 300f * u, w - 116f * u, h - 116f * u),
            paint, "SCAN FOR LOCATION")
    }
    val rsvp = values["rsvp"]?.ifBlank { null } ?: values["footer"].orEmpty()
    if (rsvp.isNotBlank()) {
        paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
        paint.textSize = 38f * u
        val rsvpCx = if (qrLocation.isNotBlank()) cx - 130f * u else cx
        drawCentered(canvas, wrapLines(rsvp, paint, textW - 240f * u).take(2),
            rsvpCx, h - 196f * u, paint, 50f * u)
    }
    val footer = values["footer"].orEmpty()
    if (footer.isNotBlank() && footer != rsvp) {
        paint.color = accentText; paint.typeface = invitationTypeface(fontStyle, false)
        paint.textSize = 33f * u
        val footCx = if (qrLocation.isNotBlank()) cx - 130f * u else cx
        drawCentered(canvas, listOf(fitText(footer, paint, textW - 240f * u)),
            footCx, h - 118f * u, paint, 42f * u)
    }
}

/**
 * Render one design at [scale] of full size (1f = download, small = thumb).
 * Pure drawing — same code path for preview, PNG and PDF.
 */
fun renderDesignBitmap(def: DesignMakerDef, tpl: DesignTemplate,
                       values: Map<String, String>, photo: Bitmap?,
                       scale: Float = 1f, logo: Bitmap? = null,
                       side: String = "front"): Bitmap {
    val w = (def.width * scale).toInt().coerceAtLeast(54)
    val h = (def.height * scale).toInt().coerceAtLeast(54)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val u = w / 1080f // unit
    canvas.drawColor(tpl.bg)
    // ID Card (front/back) and Invitation have dedicated realistic
    // renderers; the generic layout below serves the other makers.
    if (def.id == "id-card") {
        renderIdCard(canvas, tpl, values, photo, logo, side, w, h); return bmp
    }
    if (def.id == "invitation-maker") {
        renderInvitation(canvas, tpl, values, photo, logo, w, h); return bmp
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tpl.accent }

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

    var y = h * 0.13f
    // Photo block (meme/quote/festival/invitation) above the title
    if (photo != null && def.id in listOf("meme-maker", "quote-maker",
            "festival-poster")) {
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
    if (logo != null) {
        val lr = RectF(w - 190f * u, 44f * u, w - 64f * u, 170f * u)
        roundedClip(canvas, lr, 24f * u) { drawPhotoCover(canvas, logo, lr, paint) }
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
fun writeDesignPdf(context: Context, def: DesignMakerDef, bitmap: Bitmap): File =
    writeDesignPdf(context, def, listOf(bitmap))

/** Multi-page PDF (e.g. ID card front + back, one page each). */
fun writeDesignPdf(context: Context, def: DesignMakerDef,
                   bitmaps: List<Bitmap>): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "${def.id}-${System.currentTimeMillis()}.pdf")
    val doc = PdfDocument()
    bitmaps.forEachIndexed { i, bitmap ->
        val page = doc.startPage(PdfDocument.PageInfo.Builder(
            bitmap.width, bitmap.height, i + 1).create())
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        doc.finishPage(page)
    }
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
    var logoUri by rememberRestoredValue("design-${def.id}-logo", "")
    var logo by remember { mutableStateOf<Bitmap?>(null) }
    var side by rememberRestoredValue("design-${def.id}-side", "front")
    val isIdCard = def.id == "id-card"
    val isInvitation = def.id == "invitation-maker"
    var previewTpl by remember { mutableStateOf<DesignTemplate?>(null) }
    var aiBusy by remember { mutableStateOf(false) }
    var aiBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var aiOriginSuffix by remember { mutableStateOf("") }
    val pickPhoto = rememberImagePicker { uri -> photoUri = uri.toString() }
    val pickLogo = rememberImagePicker { uri -> logoUri = uri.toString() }
    LaunchedEffect(photoUri) {
        photo = if (photoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(photoUri), 1024) }
    }
    LaunchedEffect(logoUri) {
        logo = if (logoUri.isBlank()) null else withContext(Dispatchers.IO) {
            decodeScaled(context, Uri.parse(logoUri), 512) }
    }
    // Selecting an invitation template adopts its colours (still editable).
    fun useTemplate(t: DesignTemplate) {
        templateId = t.id
        if (isInvitation) {
            values["bgColor"] = designColorHex(t.bg)
            values["accentColor"] = designColorHex(t.accent)
        }
        if (isIdCard) side = "front"
    }
    val snapshot = values.toMap()
    val preview by produceState<Bitmap?>(null, tpl.id, snapshot, photo, logo, side) {
        value = withContext(Dispatchers.Default) {
            renderDesignBitmap(def, tpl, snapshot, photo, 0.5f, logo, side) }
    }
    fun fullBitmap(forSide: String = side): Bitmap =
        renderDesignBitmap(def, tpl, values.toMap(), photo, 1f, logo, forSide)

    // Auto-save (v0.9.2): every export/share/AI output lands in Assets
    // with source + date. Origin = maker+template+side+field values, so
    // Download-then-Share of the same design upserts one asset instead
    // of duplicating; editing a field makes a new asset.
    fun designOrigin(suffix: String = ""): String =
        "design-${def.id}-${tpl.id}-$side-${values.toMap().hashCode()}$suffix"
    suspend fun autoSaveDesign(bitmap: Bitmap, label: String = def.title,
                               kind: String = "design", suffix: String = "") {
        val uri = withContext(Dispatchers.IO) {
            writeAssetBitmap(context, bitmap, "design") }
        update { it.copy(assets = upsertAssets(it.assets, listOf(newAsset(
            label, uri, def.title, kind, originId = designOrigin(suffix),
            width = bitmap.width, height = bitmap.height)))) }
    }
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
                            if (t.category.isNotBlank())
                                Text(t.category, fontSize = 10.sp, color = Muted,
                                    maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                preview?.let { Image(it.asImageBitmap(), "${def.title} preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.FillWidth) }
                if (isIdCard) {
                    Spacer(Modifier.height(12.dp))
                    ChipRow(listOf("Front", "Back"),
                        if (side == "back") "Back" else "Front") {
                        side = it.lowercase() }
                    Text("Previewing the ${side} — PDF export includes both sides.",
                        color = Muted, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
                if (isInvitation) {
                    SectionLabel("Colours & font")
                    Text("Background colour", fontSize = 13.sp, color = Ink,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DESIGN_COLOR_SWATCHES, key = { "bg-" + it.second }) { (name, hex) ->
                            val selected = (values["bgColor"] ?: "").equals(hex, true)
                            Box(Modifier.size(38.dp).clip(CircleShape)
                                .background(Color(parseDesignColor(hex, tpl.bg)))
                                .border(if (selected) 3.dp else 1.dp,
                                    if (selected) Ink else Hairline, CircleShape)
                                .clickable { values["bgColor"] = hex })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Accent colour", fontSize = 13.sp, color = Ink,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DESIGN_COLOR_SWATCHES, key = { "ac-" + it.second }) { (name, hex) ->
                            val selected = (values["accentColor"] ?: "").equals(hex, true)
                            Box(Modifier.size(38.dp).clip(CircleShape)
                                .background(Color(parseDesignColor(hex, tpl.accent)))
                                .border(if (selected) 3.dp else 1.dp,
                                    if (selected) Ink else Hairline, CircleShape)
                                .clickable { values["accentColor"] = hex })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Font style", fontSize = 13.sp, color = Ink,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(INVITATION_FONT_STYLES,
                        values["fontStyle"] ?: INVITATION_FONT_STYLES.first()) {
                        values["fontStyle"] = it }
                }
                SectionLabel("Fill details")
                def.fields.forEach { f ->
                    FixWithAiField(values[f.key] ?: "", { values[f.key] = it },
                        f.label, d, toast, goWorkspace = goWorkspace,
                        singleLine = !f.multiline,
                        minLines = if (f.multiline) 4 else 1,
                        contextHint = "${def.title} (${tpl.name} template)")
                    Spacer(Modifier.height(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (photoUri.isBlank()) "Add photo"
                        else "Change photo",
                        Modifier.weight(1f), dark = false) { pickPhoto() }
                    PillButton(if (logoUri.isBlank()) "Add logo"
                        else "Change logo",
                        Modifier.weight(1f), dark = false) { pickLogo() }
                }
                Spacer(Modifier.height(8.dp))
                PillButton("Use demo data", Modifier.fillMaxWidth(), dark = false) {
                    values.clear(); values.putAll(def.demo)
                    if (isInvitation) {
                        values["bgColor"] = designColorHex(tpl.bg)
                        values["accentColor"] = designColorHex(tpl.accent)
                    }
                    toast("Demo data loaded") }
                if (photoUri.isNotBlank() || logoUri.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (photoUri.isNotBlank())
                            PillButton("Remove photo", Modifier.weight(1f),
                                dark = false) { photoUri = "" }
                        if (logoUri.isNotBlank())
                            PillButton("Remove logo", Modifier.weight(1f),
                                dark = false) { logoUri = "" }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton(if (isIdCard) "PNG (${side.replaceFirstChar { it.uppercase() }})"
                        else "Download PNG", Modifier.weight(1f)) {
                        scope.launch {
                            val bmp = withContext(Dispatchers.Default) { fullBitmap() }
                            val ok = withContext(Dispatchers.IO) {
                                savePngToGallery(context, bmp,
                                    "${def.id}${if (isIdCard) "-$side" else ""}-" +
                                        "${System.currentTimeMillis()}.png") }
                            autoSaveDesign(bmp)
                            toast(if (ok) "Saved to Pictures/DigitalRoom + Assets"
                                  else "Gallery save failed — kept in Assets")
                        }
                    }
                    PillButton(if (isIdCard) "PDF Front+Back" else "Download PDF",
                        Modifier.weight(1f), dark = false) {
                        scope.launch {
                            val (ok, assetUri) = withContext(Dispatchers.IO) {
                                val f = if (isIdCard) writeDesignPdf(context, def,
                                    listOf(fullBitmap("front"), fullBitmap("back")))
                                else writeDesignPdf(context, def, fullBitmap())
                                val saved = saveFileToDownloads091(
                                    context, f, "application/pdf")
                                saved to copyFileToAssets(context, f, "design-pdf")
                            }
                            update { it.copy(assets = upsertAssets(it.assets,
                                listOf(newAsset("${def.title} PDF", assetUri,
                                    def.title, "pdf",
                                    originId = designOrigin("-pdf"))))) }
                            toast(if (ok) "PDF saved to Downloads/DigitalRoom + Assets"
                                  else "PDF kept in Assets (Downloads save failed)")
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
                                File(dir, "${def.id}${if (isIdCard) "-$side" else ""}-" +
                                    "${System.currentTimeMillis()}.png")
                                    .also { f -> FileOutputStream(f).use { out ->
                                        fullBitmap().compress(
                                            Bitmap.CompressFormat.PNG, 100, out) } } }
                            autoSaveDesign(withContext(Dispatchers.Default) {
                                fullBitmap() })
                            shareFile(context, file, "image/png", def.title)
                        }
                    }
                    PillButton("Save to Assets", Modifier.weight(1f), dark = false) {
                        scope.launch {
                            autoSaveDesign(withContext(Dispatchers.Default) {
                                fullBitmap() })
                            toast("Saved to Assets \u2713")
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
                                    is Ai.Result.Ok -> {
                                        val bmp = BitmapFactory.decodeByteArray(
                                            r.value.bytes, 0, r.value.bytes.size)
                                        aiBitmap = bmp
                                        if (bmp != null) {
                                            aiOriginSuffix =
                                                "-ai-${r.value.bytes.contentHashCode()}"
                                            autoSaveDesign(bmp, "${def.title} (AI)",
                                                suffix = aiOriginSuffix)
                                            toast("AI design saved to Assets")
                                        }
                                    }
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
                        PillButton("Saved AI to Assets \u2713", Modifier.weight(1f), dark = false) {
                            scope.launch {
                                autoSaveDesign(bmp, "${def.title} (AI)",
                                    suffix = aiOriginSuffix.ifBlank {
                                        "-ai-${bmp.width}x${bmp.height}" })
                                toast("In Assets \u2713")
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
            title = t.name,
            subtitle = "${def.title} template" +
                if (t.category.isNotBlank()) " · ${t.category}" else "",
            d = d, toast = toast,
            onClose = { previewTpl = null },
            onUse = { useTemplate(t); previewTpl = null },
            onUseDemo = {
                values.clear(); values.putAll(def.demo)
                useTemplate(t)
                previewTpl = null; toast("Demo data loaded — edit and download")
            },
            goWorkspace = goWorkspace
        ) { demo ->
            val shown = if (demo && isInvitation) def.demo + mapOf(
                    "bgColor" to designColorHex(t.bg),
                    "accentColor" to designColorHex(t.accent))
                else if (demo) def.demo else values.toMap()
            val bmp by produceState<Bitmap?>(null, t.id, demo, shown, photo, logo) {
                value = withContext(Dispatchers.Default) {
                    renderDesignBitmap(def, t, shown,
                        if (demo) null else photo, 0.6f,
                        if (demo) null else logo, "front") }
            }
            if (isIdCard) Text("Front", fontWeight = FontWeight.SemiBold,
                color = Ink, fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp))
            bmp?.let { Image(it.asImageBitmap(), "${t.name} preview",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                contentScale = ContentScale.FillWidth) }
            if (isIdCard) {
                val backBmp by produceState<Bitmap?>(null, t.id, demo, shown, photo, logo) {
                    value = withContext(Dispatchers.Default) {
                        renderDesignBitmap(def, t, shown,
                            if (demo) null else photo, 0.6f,
                            if (demo) null else logo, "back") }
                }
                Spacer(Modifier.height(14.dp))
                Text("Back", fontWeight = FontWeight.SemiBold, color = Ink,
                    fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                backBmp?.let { Image(it.asImageBitmap(), "${t.name} back preview",
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .border(1.dp, Hairline, RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.FillWidth) }
            }
            Spacer(Modifier.height(10.dp))
            Text(if (demo) "Demo data — tap \"Use demo\" to load it into the editor."
                else "Your current details in this template.",
                color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}
