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

// ---------- Invitation templates (24 premium original, v0.9.3) ----------
// Each category renders a DISTINCT scene (invitationScene /
// drawInvitationScene below) — not one layout recoloured: wedding
// florals + gold filigree, anniversary rings + petals, birthday cake /
// balloons / confetti, neon party glow, baby-shower clouds, corporate
// geometry, engagement rings, housewarming home, graduation cap +
// laurel, haldi marigolds, mehendi paisley/mandala, reception deco
// luxury. Colours/font stay user-editable in the UI.
val INVITATION_TEMPLATE_SPECS: List<DesignTemplateSpec> = listOf(
    spec("Royal Gold Wedding", "Wedding", 0xFFFFFBEB, 0xFF451A03, 0xFFB45309, 0, "gold-frame"),
    spec("Blush Floral Wedding", "Wedding", 0xFFFDF2F8, 0xFF831843, 0xFFDB2777, 1, "floral"),
    spec("Emerald Garden Wedding", "Wedding", 0xFFECFDF5, 0xFF064E3B, 0xFF059669, 2, "leaves"),
    spec("Maroon Traditional Wedding", "Wedding", 0xFF7F1D1D, 0xFFFFFBEB, 0xFFF59E0B, 0, "gold-frame"),
    spec("Golden Anniversary", "Anniversary", 0xFF1C1917, 0xFFFFFBEB, 0xFFD4AF37, 0, "rings"),
    spec("Silver Anniversary", "Anniversary", 0xFFF8FAFC, 0xFF1F2937, 0xFF94A3B8, 3, "minimal"),
    spec("Rainbow Kids Birthday", "Birthday (Kids)", 0xFFFFFFFF, 0xFF1E3A8A, 0xFFF97316, 4, "cake-balloons"),
    spec("Balloon Party Kids", "Birthday (Kids)", 0xFFEFF6FF, 0xFF1E3A8A, 0xFFEC4899, 5, "balloons"),
    spec("Midnight Gold Birthday", "Birthday (Adult)", 0xFF09090B, 0xFFFFFFFF, 0xFFD4AF37, 0, "stars"),
    spec("Rose Adult Birthday", "Birthday (Adult)", 0xFFFFF1F2, 0xFF881337, 0xFFE11D48, 1, "floral"),
    spec("Pastel Baby Shower", "Baby Shower", 0xFFFDF4FF, 0xFF701A75, 0xFFC026D3, 5, "clouds"),
    spec("Dreamy Baby Shower", "Baby Shower", 0xFFEFF6FF, 0xFF1E40AF, 0xFF38BDF8, 4, "moon-clouds"),
    spec("Diamond Engagement", "Engagement", 0xFFFFFFFF, 0xFF111827, 0xFF0EA5E9, 2, "rings"),
    spec("Floral Engagement", "Engagement", 0xFFFFFBEB, 0xFF78350F, 0xFFD97706, 1, "floral"),
    spec("Warm Housewarming", "Housewarming", 0xFFFFF7ED, 0xFF431407, 0xFFEA580C, 2, "house"),
    spec("Modern Housewarming", "Housewarming", 0xFFFFFFFF, 0xFF111111, 0xFFE2FF41, 3, "geometric"),
    spec("Corporate Gala", "Corporate Event", 0xFF0C0A09, 0xFFFFFFFF, 0xFFD4AF37, 0, "geometric"),
    spec("Corporate Launch", "Corporate Event", 0xFFFFFFFF, 0xFF111827, 0xFF2563EB, 3, "geometric"),
    spec("Navy Graduation", "Graduation", 0xFF172554, 0xFFFFFFFF, 0xFFFACC15, 0, "cap-laurel"),
    spec("Gold Graduation", "Graduation", 0xFFFFFBEB, 0xFF451A03, 0xFFB45309, 2, "cap-laurel"),
    spec("Haldi Yellow Celebration", "Haldi / Mehendi", 0xFFFEF9C3, 0xFF713F12, 0xFFF59E0B, 1, "marigold"),
    spec("Mehendi Green Paisley", "Haldi / Mehendi", 0xFF14532D, 0xFFFFFBEB, 0xFFF59E0B, 4, "paisley"),
    spec("Reception Noir Gold", "Reception", 0xFF0C0A09, 0xFFFFFBEB, 0xFFD4AF37, 0, "deco"),
    spec("Neon Glow Party", "Party", 0xFF07031F, 0xFFFFFFFF, 0xFFFF2E9E, 5, "neon")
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
        "invitation maker wedding anniversary birthday party neon baby shower engagement housewarming corporate graduation haldi mehendi reception invite card rsvp qr",
        "Premium invitations — 24 templates, each occasion with its own artwork (wedding florals, birthday cake & balloons, neon party, baby-shower clouds, engagement rings, housewarming home, graduation cap, haldi marigolds, mehendi paisley, reception gold). Every element editable: names, date/time, venue, message, colours, font, photo, RSVP, QR location. PNG/PDF or AI.",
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

// ---------- Invitation (v0.9.3: distinct rich scene per type) ----------
// Every invitation category gets its own composition — birthday cake /
// balloons / confetti, wedding florals + gold filigree, anniversary
// rings + petals, neon party glow, baby-shower clouds, corporate
// geometry, engagement rings, housewarming home, graduation cap +
// laurel, haldi marigolds, mehendi paisley/mandala, reception deco
// luxury — drawn with Canvas gradients, highlights and soft shadows.
// renderInvitation() is the ONLY invitation drawing code: thumbnails,
// editor preview, fullscreen preview, PNG and PDF (bitmap wrapped by
// writeDesignPdf) all flow through renderDesignBitmap -> here, so the
// preview and the export can never diverge.

/** Scene key for an invitation template (pure, unit tested). Distinct
 *  per occasion type; haldi and mehendi split by template name. */
fun invitationScene(tpl: DesignTemplate): String = when (tpl.category) {
    "Wedding" -> "wedding"
    "Anniversary" -> "anniversary"
    "Birthday (Kids)" -> "birthday-kids"
    "Birthday (Adult)" -> "birthday-adult"
    "Party" -> "party-neon"
    "Baby Shower" -> "baby-shower"
    "Engagement" -> "engagement"
    "Housewarming" -> "housewarming"
    "Corporate Event" -> "corporate"
    "Graduation" -> "graduation"
    "Haldi / Mehendi" ->
        if (tpl.name.contains("Mehendi", ignoreCase = true)) "mehendi" else "haldi"
    "Reception" -> "reception"
    else -> "elegant"
}

val INVITATION_SCENES: List<String> = listOf(
    "wedding", "anniversary", "birthday-kids", "birthday-adult",
    "party-neon", "baby-shower", "engagement", "housewarming",
    "corporate", "graduation", "haldi", "mehendi", "reception")

private fun invAlpha(color: Int, alpha: Int): Int =
    (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)

private fun invBlend(a: Int, b: Int, t: Float): Int {
    fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF
    val r = (ch(a, 16) + (ch(b, 16) - ch(a, 16)) * t).toInt()
    val g = (ch(a, 8) + (ch(b, 8) - ch(a, 8)) * t).toInt()
    val bl = (ch(a, 0) + (ch(b, 0) - ch(a, 0)) * t).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
}

private fun invShade(color: Int, t: Float): Int =
    if (t >= 0) invBlend(color, 0xFFFFFFFF.toInt(), t)
    else invBlend(color, 0xFF000000.toInt(), -t)

private fun invPaint(color: Int, alpha: Int = 255): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; this.alpha = alpha }

private fun invStroke(color: Int, width: Float, alpha: Int = 255): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; this.alpha = alpha
        style = Paint.Style.STROKE; strokeWidth = width
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

private fun invLinear(x0: Float, y0: Float, x1: Float, y1: Float,
                      colors: IntArray, stops: FloatArray? = null): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(x0, y0, x1, y1, colors, stops,
            android.graphics.Shader.TileMode.CLAMP)
    }

private fun invRadial(cx: Float, cy: Float, r: Float,
                      colors: IntArray, stops: FloatArray? = null): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(cx, cy, r.coerceAtLeast(1f),
            colors, stops, android.graphics.Shader.TileMode.CLAMP)
    }

/** Soft contact shadow: layered translucent ellipses (no blur filter,
 *  so it renders identically at thumbnail and export scale). */
private fun invShadow(canvas: Canvas, cx: Float, cy: Float,
                      rx: Float, ry: Float, strength: Int = 46) {
    for (i in 3 downTo 1) {
        val f = 0.72f + i * 0.16f
        canvas.drawOval(RectF(cx - rx * f, cy - ry * f, cx + rx * f, cy + ry * f),
            invPaint(0xFF000000.toInt(), strength / i))
    }
}

/** Four-point sparkle star with a bright core. */
private fun invSparkle(canvas: Canvas, cx: Float, cy: Float, r: Float,
                       color: Int, alpha: Int = 230) {
    val p = android.graphics.Path().apply {
        moveTo(cx, cy - r)
        quadTo(cx + r * 0.14f, cy - r * 0.14f, cx + r, cy)
        quadTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r)
        quadTo(cx - r * 0.14f, cy + r * 0.14f, cx - r, cy)
        quadTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r)
        close()
    }
    canvas.drawPath(p, invPaint(color, alpha))
    canvas.drawCircle(cx, cy, r * 0.16f, invPaint(0xFFFFFFFF.toInt(), alpha))
}

private fun invHeart(canvas: Canvas, cx: Float, cy: Float, s: Float,
                     color: Int, alpha: Int = 200) {
    val p = android.graphics.Path().apply {
        moveTo(cx, cy + s * 0.85f)
        cubicTo(cx - s * 1.5f, cy - s * 0.1f, cx - s * 0.85f, cy - s * 1.15f,
            cx, cy - s * 0.38f)
        cubicTo(cx + s * 0.85f, cy - s * 1.15f, cx + s * 1.5f, cy - s * 0.1f,
            cx, cy + s * 0.85f)
        close()
    }
    canvas.drawPath(p, invRadial(cx - s * 0.35f, cy - s * 0.45f, s * 1.9f,
        intArrayOf(invAlpha(invShade(color, 0.35f), alpha), invAlpha(color, alpha),
            invAlpha(invShade(color, -0.18f), alpha))))
}

/** Pointed leaf with centre vein, rotated [angleDeg] (0 = pointing up). */
private fun invLeaf(canvas: Canvas, cx: Float, cy: Float, len: Float,
                    wid: Float, angleDeg: Float, color: Int, alpha: Int = 235) {
    canvas.save(); canvas.translate(cx, cy); canvas.rotate(angleDeg)
    val p = android.graphics.Path().apply {
        moveTo(0f, -len / 2)
        quadTo(wid / 2, -len * 0.08f, 0f, len / 2)
        quadTo(-wid / 2, -len * 0.08f, 0f, -len / 2)
        close()
    }
    canvas.drawPath(p, invLinear(-wid / 2, 0f, wid / 2, 0f,
        intArrayOf(invAlpha(invShade(color, -0.22f), alpha),
            invAlpha(invShade(color, 0.28f), alpha),
            invAlpha(invShade(color, -0.1f), alpha))))
    canvas.drawLine(0f, -len * 0.42f, 0f, len * 0.42f,
        invStroke(invShade(color, -0.35f), len * 0.035f, alpha * 2 / 3))
    canvas.restore()
}

/** Layered rose: outer petals, inner petals, spiral heart, highlight. */
private fun invRose(canvas: Canvas, cx: Float, cy: Float, r: Float,
                    base: Int, alpha: Int = 255) {
    invShadow(canvas, cx, cy + r * 0.55f, r * 0.95f, r * 0.34f, 30)
    for (ring in 0..1) {
        val petals = if (ring == 0) 7 else 5
        val dist = if (ring == 0) r * 0.52f else r * 0.3f
        val pr = if (ring == 0) r * 0.55f else r * 0.4f
        val col = if (ring == 0) invShade(base, -0.12f) else invShade(base, 0.1f)
        for (i in 0 until petals) {
            val ang = Math.toRadians((i * 360.0 / petals + ring * 26.0))
            val px = cx + kotlin.math.cos(ang).toFloat() * dist
            val py = cy + kotlin.math.sin(ang).toFloat() * dist
            canvas.save(); canvas.translate(px, py)
            canvas.rotate((Math.toDegrees(ang) + 90).toFloat())
            canvas.drawOval(RectF(-pr * 0.62f, -pr, pr * 0.62f, pr),
                invRadial(-pr * 0.3f, -pr * 0.4f, pr * 1.8f,
                    intArrayOf(invAlpha(invShade(col, 0.38f), alpha),
                        invAlpha(col, alpha),
                        invAlpha(invShade(col, -0.3f), alpha))))
            canvas.restore()
        }
    }
    canvas.drawCircle(cx, cy, r * 0.34f,
        invRadial(cx - r * 0.12f, cy - r * 0.14f, r * 0.55f,
            intArrayOf(invAlpha(invShade(base, 0.42f), alpha),
                invAlpha(base, alpha), invAlpha(invShade(base, -0.28f), alpha))))
    val spiral = invStroke(invShade(base, -0.38f), r * 0.07f, alpha * 3 / 4)
    canvas.drawArc(RectF(cx - r * 0.24f, cy - r * 0.24f, cx + r * 0.24f, cy + r * 0.24f),
        20f, 260f, false, spiral)
    canvas.drawArc(RectF(cx - r * 0.12f, cy - r * 0.12f, cx + r * 0.12f, cy + r * 0.12f),
        200f, 280f, false, spiral)
}

/** Small 5-petal blossom / bud with golden centre. */
private fun invBlossom(canvas: Canvas, cx: Float, cy: Float, r: Float,
                       petal: Int, centre: Int, alpha: Int = 245) {
    for (i in 0 until 5) {
        val ang = Math.toRadians(i * 72.0 - 90.0)
        val px = cx + kotlin.math.cos(ang).toFloat() * r * 0.55f
        val py = cy + kotlin.math.sin(ang).toFloat() * r * 0.55f
        canvas.drawCircle(px, py, r * 0.52f,
            invRadial(px - r * 0.18f, py - r * 0.2f, r * 0.85f,
                intArrayOf(invAlpha(invShade(petal, 0.45f), alpha),
                    invAlpha(petal, alpha), invAlpha(invShade(petal, -0.22f), alpha))))
    }
    canvas.drawCircle(cx, cy, r * 0.34f,
        invRadial(cx - r * 0.1f, cy - r * 0.12f, r * 0.5f,
            intArrayOf(invAlpha(invShade(centre, 0.4f), alpha),
                invAlpha(centre, alpha))))
    for (i in 0 until 6) {
        val ang = Math.toRadians(i * 60.0)
        canvas.drawCircle(cx + kotlin.math.cos(ang).toFloat() * r * 0.2f,
            cy + kotlin.math.sin(ang).toFloat() * r * 0.2f, r * 0.06f,
            invPaint(invShade(centre, -0.35f), alpha))
    }
}

/** Marigold: two rings of ruffled petals, orange/gold. */
private fun invMarigold(canvas: Canvas, cx: Float, cy: Float, r: Float,
                        deep: Int = 0xFFEA580C.toInt(),
                        bright: Int = 0xFFF59E0B.toInt(), alpha: Int = 255) {
    for (ring in 0..2) {
        val petals = 10 - ring * 2
        val dist = r * (0.62f - ring * 0.2f)
        val pr = r * (0.42f - ring * 0.07f)
        val col = if (ring % 2 == 0) deep else bright
        for (i in 0 until petals) {
            val ang = Math.toRadians(i * 360.0 / petals + ring * 18.0)
            val px = cx + kotlin.math.cos(ang).toFloat() * dist
            val py = cy + kotlin.math.sin(ang).toFloat() * dist
            canvas.drawCircle(px, py, pr,
                invRadial(px - pr * 0.35f, py - pr * 0.4f, pr * 1.7f,
                    intArrayOf(invAlpha(invShade(col, 0.45f), alpha),
                        invAlpha(col, alpha), invAlpha(invShade(col, -0.3f), alpha))))
        }
    }
    canvas.drawCircle(cx, cy, r * 0.3f,
        invRadial(cx - r * 0.1f, cy - r * 0.12f, r * 0.48f,
            intArrayOf(invAlpha(0xFFFDE68A.toInt(), alpha), invAlpha(bright, alpha),
                invAlpha(invShade(deep, -0.2f), alpha))))
}

/** Glossy balloon: radial shading, specular highlight, knot, curly string. */
private fun invBalloon(canvas: Canvas, cx: Float, cy: Float, rx: Float,
                       ry: Float, color: Int, u: Float, alpha: Int = 255) {
    val string = android.graphics.Path().apply {
        moveTo(cx, cy + ry + 12f * u)
        cubicTo(cx - 26f * u, cy + ry + 70f * u, cx + 30f * u, cy + ry + 120f * u,
            cx - 8f * u, cy + ry + 190f * u)
    }
    canvas.drawPath(string, invStroke(invShade(color, -0.35f), 3f * u, 170))
    val knot = android.graphics.Path().apply {
        moveTo(cx - 11f * u, cy + ry + 14f * u)
        lineTo(cx + 11f * u, cy + ry + 14f * u)
        lineTo(cx, cy + ry - 8f * u); close()
    }
    canvas.drawPath(knot, invPaint(invShade(color, -0.25f), alpha))
    canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry),
        invRadial(cx - rx * 0.38f, cy - ry * 0.42f, rx * 2.1f,
            intArrayOf(invAlpha(invShade(color, 0.62f), alpha),
                invAlpha(invShade(color, 0.22f), alpha), invAlpha(color, alpha),
                invAlpha(invShade(color, -0.34f), alpha)),
            floatArrayOf(0f, 0.32f, 0.68f, 1f)))
    canvas.save(); canvas.translate(cx - rx * 0.4f, cy - ry * 0.46f)
    canvas.rotate(-24f)
    canvas.drawOval(RectF(-rx * 0.2f, -ry * 0.3f, rx * 0.2f, ry * 0.3f),
        invPaint(0xFFFFFFFF.toInt(), 150))
    canvas.restore()
    canvas.drawArc(RectF(cx - rx * 0.92f, cy - ry * 0.92f, cx + rx * 0.92f,
        cy + ry * 0.92f), 18f, 74f, false,
        invStroke(invShade(color, -0.4f), 4f * u, 110))
}

/** Deterministic confetti: rotated slips, dots and ribbon curls,
 *  kept mostly to the edges so text stays clean. */
private fun invConfetti(canvas: Canvas, w: Int, h: Int, u: Float,
                        colors: List<Int>, seed: Int, count: Int = 90,
                        alpha: Int = 225) {
    val rnd = kotlin.random.Random(seed)
    repeat(count) { i ->
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val edge = x < w * 0.17f || x > w * 0.83f || y < h * 0.15f || y > h * 0.88f
        if (!edge && rnd.nextFloat() < 0.82f) return@repeat
        val col = colors[i % colors.size]
        when (i % 3) {
            0 -> {
                canvas.save(); canvas.translate(x, y)
                canvas.rotate(rnd.nextFloat() * 360f)
                val sw = (9 + rnd.nextInt(10)) * u
                canvas.drawRoundRect(RectF(-sw, -sw * 0.32f, sw, sw * 0.32f),
                    3f * u, 3f * u, invLinear(-sw, 0f, sw, 0f,
                        intArrayOf(invAlpha(invShade(col, 0.35f), alpha),
                            invAlpha(invShade(col, -0.2f), alpha))))
                canvas.restore()
            }
            1 -> canvas.drawCircle(x, y, (4 + rnd.nextInt(7)) * u,
                invPaint(col, alpha))
            else -> {
                val r = (12 + rnd.nextInt(14)) * u
                val p = android.graphics.Path().apply {
                    moveTo(x - r, y)
                    cubicTo(x - r * 0.3f, y - r, x + r * 0.3f, y + r, x + r, y - r * 0.4f)
                }
                canvas.drawPath(p, invStroke(col, 4.5f * u, alpha))
            }
        }
    }
}

/** Tiered celebration cake with dripping frosting, berries, lit candles. */
private fun invCake(canvas: Canvas, cx: Float, baseY: Float, s: Float,
                    u: Float, tiers: List<Int>, frosting: Int,
                    candle: Int = 0xFFF59E0B.toInt()) {
    invShadow(canvas, cx, baseY + 16f * u, 190f * s, 26f * s, 52)
    // Plate + stand
    canvas.drawOval(RectF(cx - 196f * s, baseY - 14f * s, cx + 196f * s, baseY + 22f * s),
        invLinear(cx - 196f * s, baseY, cx + 196f * s, baseY,
            intArrayOf(0xFFD6D3D1.toInt(), 0xFFFFFFFF.toInt(), 0xFFA8A29E.toInt())))
    canvas.drawRect(cx - 16f * s, baseY + 14f * s, cx + 16f * s, baseY + 52f * s,
        invPaint(0xFFA8A29E.toInt()))
    canvas.drawOval(RectF(cx - 78f * s, baseY + 44f * s, cx + 78f * s, baseY + 68f * s),
        invPaint(0xFFD6D3D1.toInt()))
    val widths = listOf(330f, 262f, 192f)
    var top = baseY
    for (i in tiers.indices) {
        val tw = widths[i] * s
        val th = 92f * s
        top -= th
        val body = RectF(cx - tw / 2, top, cx + tw / 2, top + th + 6f * s)
        canvas.drawRoundRect(body, 14f * s, 14f * s,
            invLinear(body.left, top, body.right, top,
                intArrayOf(invShade(tiers[i], -0.28f), invShade(tiers[i], 0.3f),
                    tiers[i], invShade(tiers[i], -0.36f)),
                floatArrayOf(0f, 0.3f, 0.62f, 1f)))
        // Frosting cap with drips
        val drip = android.graphics.Path().apply {
            moveTo(body.left, top + 10f * s)
            quadTo(body.left, top - 8f * s, body.left + 22f * s, top - 8f * s)
            lineTo(body.right - 22f * s, top - 8f * s)
            quadTo(body.right, top - 8f * s, body.right, top + 10f * s)
            val drips = 7
            for (d in drips downTo 0) {
                val dx = body.left + body.width() * d / drips
                val len = (20 + (d * 37 % 22)) * s
                quadTo(dx + body.width() / drips * 0.5f, top + 12f * s + len,
                    dx, top + 12f * s)
            }
            close()
        }
        canvas.drawPath(drip, invLinear(body.left, top, body.right, top,
            intArrayOf(invShade(frosting, -0.14f), invShade(frosting, 0.4f),
                invShade(frosting, -0.2f))))
        // Berries / sprinkles on the tier face
        val rnd = kotlin.random.Random(90 + i)
        repeat(9) {
            val bx = body.left + 26f * s + rnd.nextFloat() * (body.width() - 52f * s)
            val by = top + 46f * s + rnd.nextFloat() * 34f * s
            canvas.drawCircle(bx, by, 7f * s,
                invRadial(bx - 2.5f * s, by - 3f * s, 11f * s,
                    intArrayOf(0xFFFFFFFF.toInt(), invShade(frosting, -0.05f),
                        invShade(tiers[i], -0.45f))))
        }
    }
    // Candles with glowing flames
    for ((off, ch) in listOf(-58f to 74f, 0f to 92f, 58f to 74f)) {
        val x = cx + off * s
        val candleTop = top - ch * s
        canvas.drawRoundRect(RectF(x - 9f * s, candleTop, x + 9f * s, top + 4f * s),
            5f * s, 5f * s, invLinear(x - 9f * s, 0f, x + 9f * s, 0f,
                intArrayOf(invShade(candle, -0.3f), 0xFFFFFFFF.toInt(),
                    invShade(candle, -0.15f))))
        var stripeY = candleTop + 12f * s
        while (stripeY < top - 8f * s) {
            canvas.drawLine(x - 9f * s, stripeY, x + 9f * s, stripeY - 9f * s,
                invStroke(candle, 6f * s, 220))
            stripeY += 24f * s
        }
        canvas.drawCircle(x, candleTop - 22f * s, 30f * s,
            invRadial(x, candleTop - 22f * s, 30f * s,
                intArrayOf(invAlpha(0xFFFDE68A.toInt(), 150),
                    invAlpha(0xFFF59E0B.toInt(), 0))))
        val flame = android.graphics.Path().apply {
            moveTo(x, candleTop - 46f * s)
            quadTo(x + 13f * s, candleTop - 20f * s, x, candleTop - 4f * s)
            quadTo(x - 13f * s, candleTop - 20f * s, x, candleTop - 46f * s)
            close()
        }
        canvas.drawPath(flame, invRadial(x, candleTop - 16f * s, 34f * s,
            intArrayOf(0xFFFFFBEB.toInt(), 0xFFFBBF24.toInt(), 0xFFF97316.toInt())))
    }
}

/** Interlocked rings with metallic gradient + optional faceted diamond. */
private fun invRings(canvas: Canvas, cx: Float, cy: Float, r: Float, u: Float,
                     metal: Int, diamond: Boolean) {
    val band = invStroke(metal, r * 0.17f).apply {
        shader = android.graphics.LinearGradient(cx - r * 1.7f, cy - r,
            cx + r * 1.7f, cy + r,
            intArrayOf(invShade(metal, -0.42f), invShade(metal, 0.55f),
                invShade(metal, 0.05f), invShade(metal, 0.6f),
                invShade(metal, -0.38f)),
            floatArrayOf(0f, 0.28f, 0.52f, 0.76f, 1f),
            android.graphics.Shader.TileMode.CLAMP)
    }
    invShadow(canvas, cx, cy + r * 1.12f, r * 1.65f, r * 0.24f, 36)
    canvas.drawCircle(cx - r * 0.62f, cy, r, band)
    canvas.drawCircle(cx + r * 0.62f, cy, r, band)
    // Re-draw the crossing arc of the left ring over the right one.
    canvas.drawArc(RectF(cx - r * 1.62f, cy - r, cx + r * 0.38f, cy + r),
        -52f, 104f, false, band)
    val glint = invStroke(0xFFFFFFFF.toInt(), r * 0.06f, 190)
    canvas.drawArc(RectF(cx - r * 1.62f, cy - r, cx + r * 0.38f, cy + r),
        196f, 62f, false, glint)
    canvas.drawArc(RectF(cx - r * 0.38f, cy - r, cx + r * 1.62f, cy + r),
        196f, 62f, false, glint)
    if (diamond) {
        val dx = cx + r * 0.62f; val dy = cy - r * 1.28f; val s = r * 0.52f
        // Prongs
        canvas.drawLine(dx - s * 0.4f, dy + s * 0.55f, dx - s * 0.18f, dy + s * 1.05f,
            invStroke(metal, 6f * u))
        canvas.drawLine(dx + s * 0.4f, dy + s * 0.55f, dx + s * 0.18f, dy + s * 1.05f,
            invStroke(metal, 6f * u))
        val gem = android.graphics.Path().apply {
            moveTo(dx - s, dy - s * 0.42f); lineTo(dx - s * 0.42f, dy - s * 0.95f)
            lineTo(dx + s * 0.42f, dy - s * 0.95f); lineTo(dx + s, dy - s * 0.42f)
            lineTo(dx, dy + s * 0.85f); close()
        }
        canvas.drawPath(gem, invLinear(dx - s, dy - s, dx + s, dy + s,
            intArrayOf(0xFFFFFFFF.toInt(), 0xFFBAE6FD.toInt(), 0xFF38BDF8.toInt(),
                0xFFE0F2FE.toInt())))
        val facet = invStroke(0xFFFFFFFF.toInt(), 3.5f * u, 210)
        canvas.drawLine(dx - s, dy - s * 0.42f, dx + s, dy - s * 0.42f, facet)
        canvas.drawLine(dx - s * 0.42f, dy - s * 0.95f, dx, dy + s * 0.85f, facet)
        canvas.drawLine(dx + s * 0.42f, dy - s * 0.95f, dx, dy + s * 0.85f, facet)
        canvas.drawLine(dx - s, dy - s * 0.42f, dx, dy + s * 0.85f,
            invStroke(0xFF7DD3FC.toInt(), 3f * u, 160))
        invSparkle(canvas, dx + s * 1.15f, dy - s * 0.8f, 26f * u, 0xFFFFFFFF.toInt())
        invSparkle(canvas, dx - s * 1.2f, dy - s * 0.1f, 17f * u, 0xFFBAE6FD.toInt())
    }
}

/** Puffy soft cloud with shaded base. */
private fun invCloud(canvas: Canvas, cx: Float, cy: Float, s: Float,
                     color: Int, alpha: Int = 245) {
    invShadow(canvas, cx, cy + s * 0.62f, s * 1.35f, s * 0.3f, 22)
    val puffs = listOf(-1.05f to 0.18f to 0.62f, -0.45f to -0.28f to 0.85f,
        0.25f to -0.42f to 1.0f, 0.9f to -0.08f to 0.74f, 1.25f to 0.3f to 0.52f)
    for ((off, r) in puffs.map { (it.first.first to it.first.second) to it.second }) {
        val px = cx + off.first * s; val py = cy + off.second * s
        canvas.drawCircle(px, py, r * s,
            invRadial(px - r * s * 0.35f, py - r * s * 0.4f, r * s * 1.9f,
                intArrayOf(invAlpha(0xFFFFFFFF.toInt(), alpha),
                    invAlpha(color, alpha), invAlpha(invShade(color, -0.16f), alpha))))
    }
    canvas.drawRoundRect(RectF(cx - s * 1.55f, cy + s * 0.12f, cx + s * 1.6f,
        cy + s * 0.72f), s * 0.3f, s * 0.3f, invPaint(color, alpha))
}

/** Paisley (mango) motif with inner teardrops and dot work. */
private fun invPaisley(canvas: Canvas, cx: Float, cy: Float, s: Float,
                       angleDeg: Float, fill: Int, line: Int, alpha: Int = 240) {
    canvas.save(); canvas.translate(cx, cy); canvas.rotate(angleDeg)
    fun drop(scale: Float, paint: Paint) {
        val p = android.graphics.Path().apply {
            moveTo(0f, -s * scale)
            cubicTo(s * 0.95f * scale, -s * 0.55f * scale, s * 0.8f * scale,
                s * 0.75f * scale, 0f, s * scale)
            cubicTo(-s * 0.8f * scale, s * 0.75f * scale, -s * 0.72f * scale,
                -s * 0.2f * scale, -s * 0.18f * scale, -s * 0.52f * scale)
            cubicTo(-s * 0.05f * scale, -s * 0.72f * scale, s * 0.22f * scale,
                -s * 0.78f * scale, 0f, -s * scale)
            close()
        }
        canvas.drawPath(p, paint)
    }
    drop(1f, invRadial(-s * 0.3f, -s * 0.4f, s * 2.1f,
        intArrayOf(invAlpha(invShade(fill, 0.4f), alpha), invAlpha(fill, alpha),
            invAlpha(invShade(fill, -0.3f), alpha))))
    drop(0.72f, invStroke(line, s * 0.055f, alpha))
    drop(0.44f, invPaint(invShade(fill, 0.3f), alpha))
    canvas.drawCircle(0f, s * 0.18f, s * 0.13f, invPaint(line, alpha))
    for (i in 0 until 9) {
        val ang = Math.toRadians(i * 40.0)
        canvas.drawCircle(kotlin.math.cos(ang).toFloat() * s * 0.58f,
            s * 0.05f + kotlin.math.sin(ang).toFloat() * s * 0.62f, s * 0.045f,
            invPaint(line, alpha))
    }
    canvas.restore()
}

/** Laurel branch sweeping up one side. [dir] = -1 left, +1 right. */
private fun invLaurel(canvas: Canvas, x: Float, baseY: Float, len: Float,
                      dir: Float, u: Float, color: Int, alpha: Int = 240) {
    val stem = android.graphics.Path().apply {
        moveTo(x, baseY)
        quadTo(x + dir * len * 0.34f, baseY - len * 0.55f, x + dir * len * 0.1f,
            baseY - len)
    }
    canvas.drawPath(stem, invStroke(invShade(color, -0.25f), 6f * u, alpha))
    for (i in 0 until 8) {
        val t = i / 7f
        val px = x + dir * len * (0.34f * kotlin.math.sin(t * 2.2f))
        val py = baseY - len * t
        val leafLen = len * (0.3f - t * 0.1f)
        invLeaf(canvas, px + dir * leafLen * 0.32f, py - leafLen * 0.18f,
            leafLen, leafLen * 0.36f, dir * (52f - t * 26f), color, alpha)
        invLeaf(canvas, px - dir * leafLen * 0.2f, py - leafLen * 0.3f,
            leafLen * 0.8f, leafLen * 0.3f, dir * (-38f + t * 18f),
            invShade(color, 0.14f), alpha)
    }
}

/** Graduation mortarboard with tassel. */
private fun invCap(canvas: Canvas, cx: Float, cy: Float, s: Float, u: Float,
                   board: Int, tassel: Int) {
    invShadow(canvas, cx, cy + s * 0.78f, s * 1.35f, s * 0.22f, 44)
    // Head band under the board
    val band = android.graphics.Path().apply {
        moveTo(cx - s * 0.72f, cy + s * 0.18f)
        quadTo(cx, cy + s * 0.62f, cx + s * 0.72f, cy + s * 0.18f)
        lineTo(cx + s * 0.72f, cy + s * 0.52f)
        quadTo(cx, cy + s * 0.95f, cx - s * 0.72f, cy + s * 0.52f)
        close()
    }
    canvas.drawPath(band, invLinear(cx - s, cy, cx + s, cy,
        intArrayOf(invShade(board, -0.3f), invShade(board, 0.22f),
            invShade(board, -0.42f))))
    // Board (diamond in perspective)
    val top = android.graphics.Path().apply {
        moveTo(cx, cy - s * 0.62f); lineTo(cx + s * 1.55f, cy)
        lineTo(cx, cy + s * 0.62f); lineTo(cx - s * 1.55f, cy); close()
    }
    canvas.drawPath(top, invLinear(cx - s * 1.55f, cy - s * 0.62f,
        cx + s * 1.55f, cy + s * 0.62f,
        intArrayOf(invShade(board, 0.34f), board, invShade(board, -0.38f))))
    val sheen = android.graphics.Path().apply {
        moveTo(cx, cy - s * 0.62f); lineTo(cx + s * 1.55f, cy)
        lineTo(cx, cy + s * 0.1f); lineTo(cx - s * 0.5f, cy - s * 0.28f); close()
    }
    canvas.drawPath(sheen, invPaint(0xFFFFFFFF.toInt(), 36))
    canvas.drawCircle(cx, cy, s * 0.13f,
        invRadial(cx - s * 0.04f, cy - s * 0.05f, s * 0.2f,
            intArrayOf(invShade(tassel, 0.5f), tassel, invShade(tassel, -0.3f))))
    // Tassel cord + fringe
    val cord = android.graphics.Path().apply {
        moveTo(cx, cy)
        quadTo(cx + s * 1.1f, cy + s * 0.12f, cx + s * 1.42f, cy + s * 0.34f)
        quadTo(cx + s * 1.5f, cy + s * 0.72f, cx + s * 1.42f, cy + s * 1.02f)
    }
    canvas.drawPath(cord, invStroke(tassel, 9f * u))
    for (i in -3..3) {
        canvas.drawLine(cx + s * 1.42f + i * 5f * u, cy + s * 1.0f,
            cx + s * 1.42f + i * 8f * u, cy + s * 1.42f,
            invStroke(invShade(tassel, -0.08f * kotlin.math.abs(i)), 6f * u))
    }
    canvas.drawRoundRect(RectF(cx + s * 1.42f - 20f * u, cy + s * 0.9f,
        cx + s * 1.42f + 20f * u, cy + s * 1.08f), 9f * u, 9f * u,
        invPaint(invShade(tassel, -0.18f)))
}

/** Warm house with lit windows, door, roof, chimney smoke, plants. */
private fun invHouse(canvas: Canvas, cx: Float, baseY: Float, s: Float,
                     u: Float, wall: Int, roof: Int, glow: Int, modern: Boolean) {
    invShadow(canvas, cx, baseY + 14f * s, 210f * s, 24f * s, 44)
    // Ground + path
    canvas.drawOval(RectF(cx - 220f * s, baseY - 16f * s, cx + 220f * s,
        baseY + 34f * s), invPaint(invShade(wall, -0.32f), 90))
    val path = android.graphics.Path().apply {
        moveTo(cx - 34f * s, baseY); lineTo(cx + 34f * s, baseY)
        lineTo(cx + 66f * s, baseY + 44f * s); lineTo(cx - 66f * s, baseY + 44f * s)
        close()
    }
    canvas.drawPath(path, invPaint(0xFFD6D3D1.toInt(), 200))
    if (!modern) {
        // Chimney + smoke curls
        canvas.drawRect(cx + 96f * s, baseY - 252f * s, cx + 138f * s,
            baseY - 176f * s, invPaint(invShade(roof, -0.15f)))
        for (i in 0..2) {
            canvas.drawCircle(cx + (128 + i * 22) * s, baseY - (272 + i * 34) * s,
                (17 + i * 8) * s, invPaint(0xFFFFFFFF.toInt(), 120 - i * 30))
        }
    }
    // Walls
    val walls = RectF(cx - 158f * s, baseY - 196f * s, cx + 158f * s, baseY)
    canvas.drawRoundRect(walls, 10f * s, 10f * s,
        invLinear(walls.left, walls.top, walls.right, walls.bottom,
            intArrayOf(invShade(wall, 0.34f), wall, invShade(wall, -0.24f))))
    if (modern) {
        // Flat roof slab + glass band
        canvas.drawRoundRect(RectF(cx - 182f * s, baseY - 228f * s, cx + 182f * s,
            baseY - 192f * s), 8f * s, 8f * s,
            invLinear(cx - 182f * s, baseY - 228f * s, cx + 182f * s, baseY - 192f * s,
                intArrayOf(invShade(roof, 0.3f), roof, invShade(roof, -0.3f))))
        canvas.drawRect(cx - 158f * s, baseY - 176f * s, cx + 158f * s,
            baseY - 128f * s, invLinear(cx - 158f * s, baseY - 176f * s,
                cx + 158f * s, baseY - 128f * s,
                intArrayOf(invAlpha(0xFFBAE6FD.toInt(), 210),
                    invAlpha(glow, 235), invAlpha(0xFF7DD3FC.toInt(), 200))))
    } else {
        // Pitched roof with shingle lines + gable
        val roofPath = android.graphics.Path().apply {
            moveTo(cx - 196f * s, baseY - 188f * s)
            lineTo(cx, baseY - 316f * s)
            lineTo(cx + 196f * s, baseY - 188f * s)
            lineTo(cx + 158f * s, baseY - 188f * s)
            lineTo(cx, baseY - 282f * s)
            lineTo(cx - 158f * s, baseY - 188f * s)
            close()
        }
        canvas.drawPath(roofPath, invLinear(cx - 196f * s, baseY - 316f * s,
            cx + 196f * s, baseY - 188f * s,
            intArrayOf(invShade(roof, 0.32f), roof, invShade(roof, -0.38f))))
        for (i in 1..3) {
            val t = i / 4f
            canvas.drawLine(cx - 196f * s + 196f * s * t,
                baseY - 188f * s - 128f * s * t,
                cx + 196f * s - 196f * s * t, baseY - 188f * s - 128f * s * t,
                invStroke(invShade(roof, -0.34f), 4f * u, 130))
        }
        canvas.drawCircle(cx, baseY - 228f * s, 30f * s,
            invRadial(cx - 10f * s, baseY - 240f * s, 46f * s,
                intArrayOf(0xFFFFFBEB.toInt(), glow, invShade(glow, -0.25f))))
        canvas.drawCircle(cx, baseY - 228f * s, 30f * s,
            invStroke(invShade(roof, -0.2f), 7f * s))
        canvas.drawLine(cx - 30f * s, baseY - 228f * s, cx + 30f * s,
            baseY - 228f * s, invStroke(invShade(roof, -0.2f), 5f * s))
        canvas.drawLine(cx, baseY - 258f * s, cx, baseY - 198f * s,
            invStroke(invShade(roof, -0.2f), 5f * s))
    }
    // Door with wreath + knob, lit windows either side
    val door = RectF(cx - 42f * s, baseY - 128f * s, cx + 42f * s, baseY)
    canvas.drawRoundRect(door, 38f * s, 38f * s,
        invLinear(door.left, door.top, door.right, door.bottom,
            intArrayOf(invShade(roof, 0.18f), roof, invShade(roof, -0.34f))))
    canvas.drawCircle(cx, baseY - 88f * s, 24f * s,
        invStroke(0xFF16A34A.toInt(), 11f * s))
    for (i in 0 until 8) {
        val ang = Math.toRadians(i * 45.0)
        canvas.drawCircle(cx + kotlin.math.cos(ang).toFloat() * 24f * s,
            baseY - 88f * s + kotlin.math.sin(ang).toFloat() * 24f * s, 6f * s,
            invPaint(if (i % 2 == 0) 0xFFDC2626.toInt() else 0xFFF59E0B.toInt()))
    }
    canvas.drawCircle(cx + 28f * s, baseY - 56f * s, 7f * s,
        invPaint(0xFFFACC15.toInt()))
    for (side in listOf(-1f, 1f)) {
        val wx = cx + side * 104f * s
        val win = RectF(wx - 38f * s, baseY - 148f * s, wx + 38f * s, baseY - 62f * s)
        canvas.drawCircle(wx, baseY - 105f * s, 62f * s,
            invRadial(wx, baseY - 105f * s, 62f * s,
                intArrayOf(invAlpha(glow, 110), invAlpha(glow, 0))))
        canvas.drawRoundRect(win, 9f * s, 9f * s,
            invLinear(win.left, win.top, win.right, win.bottom,
                intArrayOf(0xFFFFFBEB.toInt(), glow, invShade(glow, -0.28f))))
        canvas.drawRoundRect(win, 9f * s, 9f * s,
            invStroke(invShade(wall, -0.42f), 7f * s))
        canvas.drawLine(wx, win.top, wx, win.bottom,
            invStroke(invShade(wall, -0.42f), 5f * s))
        canvas.drawLine(win.left, baseY - 105f * s, win.right, baseY - 105f * s,
            invStroke(invShade(wall, -0.42f), 5f * s))
        // Planter with flowers under each window
        canvas.drawRoundRect(RectF(wx - 44f * s, baseY - 58f * s, wx + 44f * s,
            baseY - 34f * s), 7f * s, 7f * s, invPaint(invShade(roof, -0.12f)))
        for (i in -2..2) {
            invBlossom(canvas, wx + i * 19f * s, baseY - 66f * s, 13f * s,
                if (i % 2 == 0) 0xFFEC4899.toInt() else 0xFFF59E0B.toInt(),
                0xFFFDE68A.toInt())
            invLeaf(canvas, wx + i * 19f * s + 8f * s, baseY - 52f * s, 26f * s,
                11f * s, 42f, 0xFF16A34A.toInt())
        }
    }
    // Shrubs
    for (side in listOf(-1f, 1f)) {
        for (i in 0..2) {
            val bx = cx + side * (168 + i * 30) * s
            canvas.drawCircle(bx, baseY - (18 + (i % 2) * 16) * s, (30 - i * 5) * s,
                invRadial(bx - 10f * s, baseY - 42f * s, 52f * s,
                    intArrayOf(0xFF86EFAC.toInt(), 0xFF22C55E.toInt(),
                        0xFF14532D.toInt())))
        }
    }
}

/** Hanging marigold garland strands across the top. */
private fun invMarigoldGarland(canvas: Canvas, w: Int, u: Float,
                               strands: Int = 9, drop: Float = 250f) {
    for (sIdx in 0 until strands) {
        val x = w * (0.06f + 0.88f * sIdx / (strands - 1).coerceAtLeast(1))
        val len = drop * u * (0.62f + 0.38f *
            kotlin.math.sin(sIdx * 1.7f).let { (it + 1f) / 2f })
        canvas.drawLine(x, 0f, x, len, invStroke(0xFF16A34A.toInt(), 3.5f * u, 180))
        var y = 26f * u
        var i = 0
        while (y < len) {
            if (i % 3 == 2) invLeaf(canvas, x + 16f * u, y, 42f * u, 18f * u,
                58f, 0xFF16A34A.toInt())
            else invMarigold(canvas, x, y, (24 - (i % 2) * 4) * u)
            y += 46f * u; i++
        }
        invMarigold(canvas, x, len + 16f * u, 30f * u)
    }
}

/** Bunting: sagging string with gradient triangle flags. */
private fun invBunting(canvas: Canvas, w: Int, u: Float, colors: List<Int>,
                       y0: Float = 6f, sag: Float = 96f, rows: Int = 1) {
    for (row in 0 until rows) {
        val top = (y0 + row * 74f) * u
        val inset = row * 90f * u
        val string = android.graphics.Path().apply {
            moveTo(inset, top)
            quadTo(w / 2f, top + sag * 2f * u, w - inset, top)
        }
        canvas.drawPath(string, invStroke(0xFF78716C.toInt(), 3.5f * u, 190))
        val flags = 11 - row * 2
        for (i in 0 until flags) {
            val t = (i + 0.5f) / flags
            // Point on the quadratic string curve.
            val px = (1 - t) * (1 - t) * inset + 2 * (1 - t) * t * (w / 2f) +
                t * t * (w - inset)
            val py = (1 - t) * (1 - t) * top + 2 * (1 - t) * t *
                (top + sag * 2f * u) + t * t * top
            val fw = 58f * u; val fh = 74f * u
            val col = colors[(i + row * 3) % colors.size]
            val flag = android.graphics.Path().apply {
                moveTo(px - fw / 2, py - 6f * u)
                quadTo(px, py + 8f * u, px + fw / 2, py - 6f * u)
                lineTo(px, py + fh); close()
            }
            canvas.drawPath(flag, invLinear(px - fw / 2, py, px + fw / 2, py + fh,
                intArrayOf(invShade(col, 0.4f), col, invShade(col, -0.3f))))
        }
    }
}

/** Floral corner spray; mirrored into each corner via [dirX]/[dirY]. */
private fun invFloralCorner(canvas: Canvas, x: Float, y: Float,
                            dirX: Float, dirY: Float, u: Float,
                            rose: Int, blossom: Int, leaf: Int,
                            gold: Int, scale: Float = 1f) {
    canvas.save(); canvas.translate(x, y); canvas.scale(dirX * scale, dirY * scale)
    // Curving stem
    val stem = android.graphics.Path().apply {
        moveTo(6f * u, 250f * u)
        cubicTo(30f * u, 120f * u, 120f * u, 30f * u, 250f * u, 6f * u)
    }
    canvas.drawPath(stem, invStroke(invShade(leaf, -0.2f), 6f * u, 200))
    invLeaf(canvas, 66f * u, 168f * u, 118f * u, 44f * u, -38f, leaf)
    invLeaf(canvas, 168f * u, 66f * u, 118f * u, 44f * u, 38f, leaf)
    invLeaf(canvas, 108f * u, 108f * u, 96f * u, 38f * u, 0f, invShade(leaf, 0.16f))
    invLeaf(canvas, 34f * u, 96f * u, 84f * u, 32f * u, -64f, invShade(leaf, -0.08f))
    invLeaf(canvas, 96f * u, 34f * u, 84f * u, 32f * u, 64f, invShade(leaf, -0.08f))
    invRose(canvas, 84f * u, 84f * u, 62f * u, rose)
    invRose(canvas, 196f * u, 52f * u, 40f * u, invShade(rose, 0.18f))
    invRose(canvas, 52f * u, 196f * u, 40f * u, invShade(rose, -0.06f))
    invBlossom(canvas, 150f * u, 128f * u, 34f * u, blossom, gold)
    invBlossom(canvas, 128f * u, 150f * u, 28f * u, invShade(blossom, 0.15f), gold)
    invBlossom(canvas, 238f * u, 108f * u, 24f * u, blossom, gold)
    invBlossom(canvas, 108f * u, 238f * u, 24f * u, blossom, gold)
    // Gold berries
    for ((bx, by) in listOf(216f to 150f, 150f to 216f, 262f to 62f, 62f to 262f)) {
        canvas.drawCircle(bx * u, by * u, 11f * u,
            invRadial((bx - 4) * u, (by - 4) * u, 17f * u,
                intArrayOf(0xFFFFFBEB.toInt(), gold, invShade(gold, -0.4f))))
    }
    canvas.restore()
}

/** Gold filigree corner scroll for formal frames. */
private fun invFiligreeCorner(canvas: Canvas, x: Float, y: Float,
                              dirX: Float, dirY: Float, u: Float, gold: Int) {
    canvas.save(); canvas.translate(x, y); canvas.scale(dirX, dirY)
    val line = invStroke(gold, 5f * u, 235)
    val thin = invStroke(gold, 2.6f * u, 210)
    val scroll = android.graphics.Path().apply {
        moveTo(0f, 190f * u)
        cubicTo(4f * u, 70f * u, 70f * u, 4f * u, 190f * u, 0f)
    }
    canvas.drawPath(scroll, line)
    val scroll2 = android.graphics.Path().apply {
        moveTo(0f, 132f * u)
        cubicTo(10f * u, 52f * u, 52f * u, 10f * u, 132f * u, 0f)
    }
    canvas.drawPath(scroll2, thin)
    canvas.drawArc(RectF(38f * u, 38f * u, 104f * u, 104f * u), 90f, 300f, false, line)
    canvas.drawArc(RectF(56f * u, 56f * u, 88f * u, 88f * u), 270f, 280f, false, thin)
    invLeaf(canvas, 120f * u, 44f * u, 66f * u, 24f * u, 66f, gold, 220)
    invLeaf(canvas, 44f * u, 120f * u, 66f * u, 24f * u, -66f, gold, 220)
    canvas.drawCircle(71f * u, 71f * u, 9f * u, invPaint(gold))
    canvas.restore()
}

private fun invFrame(canvas: Canvas, w: Int, h: Int, u: Float, color: Int,
                     inset: Float = 40f, radius: Float = 30f,
                     width: Float = 5f, alpha: Int = 255) {
    canvas.drawRoundRect(RectF(inset * u, inset * u, w - inset * u, h - inset * u),
        radius * u, radius * u, invStroke(color, width * u, alpha))
}

private fun invDoubleFrame(canvas: Canvas, w: Int, h: Int, u: Float,
                           color: Int, radius: Float = 14f) {
    invFrame(canvas, w, h, u, color, 42f, radius, 5.5f)
    invFrame(canvas, w, h, u, color, 62f, radius * 0.7f, 2.2f, 215)
    for ((cx, cy) in listOf(42f to 42f, (w / u - 42f) to 42f,
            42f to (h / u - 42f), (w / u - 42f) to (h / u - 42f))) {
        val r = 15f * u
        val diamond = android.graphics.Path().apply {
            moveTo(cx * u, cy * u - r); lineTo(cx * u + r, cy * u)
            lineTo(cx * u, cy * u + r); lineTo(cx * u - r, cy * u); close()
        }
        canvas.drawPath(diamond, invRadial(cx * u - 5f * u, cy * u - 5f * u, r * 1.7f,
            intArrayOf(invShade(color, 0.55f), color, invShade(color, -0.35f))))
    }
}

/** Falling petals drifting down both sides. */
private fun invPetals(canvas: Canvas, w: Int, h: Int, u: Float,
                      color: Int, seed: Int, count: Int = 26) {
    val rnd = kotlin.random.Random(seed)
    repeat(count) {
        val side = if (it % 2 == 0) rnd.nextFloat() * 0.2f
            else 0.8f + rnd.nextFloat() * 0.2f
        val x = side * w
        val y = rnd.nextFloat() * h
        val s = (20 + rnd.nextInt(26)) * u
        canvas.save(); canvas.translate(x, y); canvas.rotate(rnd.nextFloat() * 360f)
        val p = android.graphics.Path().apply {
            moveTo(0f, -s)
            quadTo(s * 0.85f, -s * 0.2f, 0f, s)
            quadTo(-s * 0.85f, -s * 0.2f, 0f, -s)
            close()
        }
        canvas.drawPath(p, invRadial(-s * 0.3f, -s * 0.4f, s * 2f,
            intArrayOf(invAlpha(invShade(color, 0.5f), 205),
                invAlpha(color, 190), invAlpha(invShade(color, -0.25f), 175))))
        canvas.restore()
    }
}

/** Soft bokeh circles for romantic / luxury scenes. */
private fun invBokeh(canvas: Canvas, w: Int, h: Int, u: Float,
                     colors: List<Int>, seed: Int, count: Int = 34,
                     alpha: Int = 90) {
    val rnd = kotlin.random.Random(seed)
    repeat(count) { i ->
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h
        val r = (14 + rnd.nextInt(56)) * u
        val col = colors[i % colors.size]
        canvas.drawCircle(x, y, r, invRadial(x, y, r,
            intArrayOf(invAlpha(col, alpha), invAlpha(col, alpha / 3),
                invAlpha(col, 0)), floatArrayOf(0f, 0.72f, 1f)))
        canvas.drawCircle(x, y, r * 0.82f, invStroke(col, 2f * u, alpha / 2))
    }
}

/**
 * Paints the full scene background for [tpl] and returns the y (px)
 * where the text block should start, so hero artwork (rings, cap,
 * house…) sits above the wording instead of behind it.
 */
private fun drawInvitationScene(canvas: Canvas, tpl: DesignTemplate,
                                bg: Int, accent: Int, fg: Int,
                                w: Int, h: Int, u: Float,
                                showHero: Boolean): Float {
    val scene = invitationScene(tpl)
    val dark = designLuminance(bg) < 0.42
    val gold = 0xFFD4AF37.toInt()
    // Base: vertical gradient + central glow + vignette, tinted by the
    // user-editable background colour.
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(),
        invLinear(0f, 0f, w * 0.25f, h.toFloat(),
            intArrayOf(invShade(bg, if (dark) 0.14f else 0.05f), bg,
                invShade(bg, if (dark) -0.3f else -0.09f))))
    canvas.drawCircle(w / 2f, h * 0.42f, w * 0.78f,
        invRadial(w / 2f, h * 0.42f, w * 0.78f,
            intArrayOf(invAlpha(invShade(bg, if (dark) 0.2f else 0.5f), 120),
                invAlpha(bg, 0))))
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(),
        invRadial(w / 2f, h / 2f, h * 0.72f,
            intArrayOf(invAlpha(0xFF000000.toInt(), 0),
                invAlpha(0xFF000000.toInt(), if (dark) 105 else 34)),
            floatArrayOf(0.62f, 1f)))

    var startY = 252f * u
    when (scene) {
        "wedding" -> {
            val rose = when (tpl.motif) {
                "floral" -> 0xFFDB2777.toInt()
                "leaves" -> 0xFFF9A8D4.toInt()
                else -> if (dark) 0xFFF59E0B.toInt() else 0xFFE11D48.toInt()
            }
            val leaf = if (tpl.motif == "leaves") 0xFF059669.toInt()
                else 0xFF65A30D.toInt()
            invPetals(canvas, w, h, u, invShade(rose, 0.3f), 11, 20)
            invDoubleFrame(canvas, w, h, u, accent)
            if (tpl.motif == "gold-frame") {
                invFiligreeCorner(canvas, 64f * u, 64f * u, 1f, 1f, u, accent)
                invFiligreeCorner(canvas, w - 64f * u, 64f * u, -1f, 1f, u, accent)
                invFiligreeCorner(canvas, 64f * u, h - 64f * u, 1f, -1f, u, accent)
                invFiligreeCorner(canvas, w - 64f * u, h - 64f * u, -1f, -1f, u, accent)
                // Wreath medallion above the wording.
                if (showHero) {
                    for (i in 0 until 14) {
                        val ang = Math.toRadians(i * 360.0 / 14)
                        invLeaf(canvas,
                            w / 2f + kotlin.math.cos(ang).toFloat() * 74f * u,
                            158f * u + kotlin.math.sin(ang).toFloat() * 74f * u,
                            56f * u, 21f * u, (Math.toDegrees(ang) + 128).toFloat(),
                            leaf, 225)
                    }
                    invRose(canvas, w / 2f - 74f * u, 222f * u, 30f * u, rose)
                    invRose(canvas, w / 2f + 74f * u, 222f * u, 30f * u, rose)
                    invHeart(canvas, w / 2f, 158f * u, 34f * u, accent)
                    startY = 292f * u
                }
            } else {
                val s = if (tpl.motif == "leaves") 0.86f else 0.94f
                invFloralCorner(canvas, 52f * u, 52f * u, 1f, 1f, u,
                    rose, invShade(rose, 0.45f), leaf, gold, s)
                invFloralCorner(canvas, w - 52f * u, 52f * u, -1f, 1f, u,
                    rose, invShade(rose, 0.45f), leaf, gold, s)
                invFloralCorner(canvas, 52f * u, h - 52f * u, 1f, -1f, u,
                    rose, invShade(rose, 0.45f), leaf, gold, s * 0.9f)
                invFloralCorner(canvas, w - 52f * u, h - 52f * u, -1f, -1f, u,
                    rose, invShade(rose, 0.45f), leaf, gold, s * 0.9f)
                if (tpl.motif == "leaves") {
                    // Eucalyptus-style garland arch across the top.
                    for (i in 0..16) {
                        val t = i / 16f
                        val x = w * (0.14f + 0.72f * t)
                        val y = (86f + 150f * kotlin.math.sin(t * Math.PI)
                            .toFloat()) * u
                        invLeaf(canvas, x, y, 62f * u, 27f * u,
                            -64f + t * 128f, invShade(leaf, (i % 3) * 0.12f), 215)
                        if (i % 4 == 2) invBlossom(canvas, x, y + 22f * u,
                            22f * u, 0xFFFBCFE8.toInt(), gold)
                    }
                    startY = 300f * u
                }
            }
        }
        "anniversary" -> {
            val silver = tpl.name.contains("Silver", ignoreCase = true)
            val metal = if (silver) 0xFFCBD5E1.toInt() else gold
            invBokeh(canvas, w, h, u,
                listOf(metal, 0xFFF9A8D4.toInt(), 0xFFFDE68A.toInt()), 23, 30,
                if (dark) 95 else 70)
            invPetals(canvas, w, h, u, 0xFFF472B6.toInt(), 29, 24)
            invDoubleFrame(canvas, w, h, u, accent)
            invFloralCorner(canvas, 52f * u, h - 52f * u, 1f, -1f, u,
                0xFFE11D48.toInt(), 0xFFFBCFE8.toInt(), 0xFF65A30D.toInt(),
                metal, 0.86f)
            invFloralCorner(canvas, w - 52f * u, h - 52f * u, -1f, -1f, u,
                0xFFE11D48.toInt(), 0xFFFBCFE8.toInt(), 0xFF65A30D.toInt(),
                metal, 0.86f)
            if (showHero) {
                invRings(canvas, w / 2f, 168f * u, 62f * u, u, metal, diamond = true)
                invHeart(canvas, w / 2f - 168f * u, 128f * u, 22f * u,
                    0xFFE11D48.toInt(), 215)
                invHeart(canvas, w / 2f + 168f * u, 128f * u, 22f * u,
                    0xFFE11D48.toInt(), 215)
                startY = 306f * u
            }
        }
        "birthday-kids", "birthday-adult" -> {
            val kids = scene == "birthday-kids"
            val party = listOf(0xFFEC4899.toInt(), 0xFF38BDF8.toInt(),
                0xFFFACC15.toInt(), 0xFF34D399.toInt(), 0xFFA78BFA.toInt(),
                0xFFF97316.toInt())
            val midnight = tpl.name.contains("Midnight", ignoreCase = true)
            val roseAdult = tpl.name.contains("Rose", ignoreCase = true)
            if (kids) {
                // Rainbow arc behind the top corners.
                val rainbow = listOf(0xFFEF4444.toInt(), 0xFFF97316.toInt(),
                    0xFFFACC15.toInt(), 0xFF22C55E.toInt(), 0xFF38BDF8.toInt(),
                    0xFFA78BFA.toInt())
                rainbow.forEachIndexed { i, col ->
                    canvas.drawArc(RectF(w / 2f - (470 - i * 34) * u,
                        -330f * u + i * 34f * u, w / 2f + (470 - i * 34) * u,
                        610f * u - i * 34f * u), 180f, 180f, false,
                        invStroke(col, 32f * u, 120))
                }
                invBunting(canvas, w, u, party, rows = 2)
            } else if (midnight) {
                invBokeh(canvas, w, h, u, listOf(gold, 0xFFFDE68A.toInt()),
                    37, 38, 110)
                val rnd = kotlin.random.Random(41)
                repeat(26) {
                    invSparkle(canvas, rnd.nextFloat() * w,
                        rnd.nextFloat() * h * 0.9f, (8 + rnd.nextInt(16)) * u,
                        gold, 200)
                }
            } else if (roseAdult) {
                invPetals(canvas, w, h, u, 0xFFF472B6.toInt(), 43, 30)
                invFloralCorner(canvas, 52f * u, 52f * u, 1f, 1f, u,
                    0xFFE11D48.toInt(), 0xFFFBCFE8.toInt(), 0xFF65A30D.toInt(),
                    gold, 1.0f)
                invFloralCorner(canvas, w - 52f * u, 52f * u, -1f, 1f, u,
                    0xFFE11D48.toInt(), 0xFFFBCFE8.toInt(), 0xFF65A30D.toInt(),
                    gold, 1.0f)
            }
            invConfetti(canvas, w, h, u,
                if (kids) party else listOf(gold, accent, 0xFFFDE68A.toInt(),
                    0xFFF9A8D4.toInt()), if (kids) 7 else 13, 110)
            // Glossy balloon clusters, both top corners.
            val balloonCols = if (kids) party
                else if (midnight) listOf(gold, 0xFF292524.toInt(), 0xFFFDE68A.toInt())
                else listOf(0xFFE11D48.toInt(), 0xFFF9A8D4.toInt(), gold)
            invBalloon(canvas, 138f * u, 196f * u, 74f * u, 92f * u,
                balloonCols[0], u)
            invBalloon(canvas, 238f * u, 140f * u, 60f * u, 76f * u,
                balloonCols[1 % balloonCols.size], u)
            invBalloon(canvas, 84f * u, 330f * u, 52f * u, 66f * u,
                balloonCols[2 % balloonCols.size], u)
            invBalloon(canvas, w - 138f * u, 196f * u, 74f * u, 92f * u,
                balloonCols[3 % balloonCols.size], u)
            invBalloon(canvas, w - 238f * u, 140f * u, 60f * u, 76f * u,
                balloonCols[4 % balloonCols.size], u)
            invBalloon(canvas, w - 84f * u, 330f * u, 52f * u, 66f * u,
                balloonCols[5 % balloonCols.size], u)
            // Tiered cake, bottom-left, clear of the QR corner.
            val tiers = when {
                kids -> listOf(0xFF38BDF8.toInt(), 0xFFF472B6.toInt(),
                    0xFFFACC15.toInt())
                midnight -> listOf(0xFF292524.toInt(), 0xFF44403C.toInt(),
                    0xFF292524.toInt())
                else -> listOf(0xFFF9A8D4.toInt(), 0xFFFDF2F8.toInt(),
                    0xFFF472B6.toInt())
            }
            invCake(canvas, 212f * u, h - 92f * u, 0.62f * u, u, tiers,
                if (midnight) gold else 0xFFFFFFFF.toInt())
            invFrame(canvas, w, h, u, accent, 40f, 36f, 5f)
            startY = if (kids) 292f * u else 268f * u
        }
        "party-neon" -> {
            // Deep club backdrop regardless of a light editable bg tint:
            // blend the chosen bg toward near-black navy.
            val club = invBlend(bg, 0xFF07031F.toInt(), 0.82f)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(),
                invLinear(0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(invShade(club, 0.16f), club,
                        invShade(club, -0.25f))))
            val neon = listOf(0xFFFF2E9E.toInt(), 0xFF22D3EE.toInt(),
                0xFFA3E635.toInt(), 0xFFFACC15.toInt(), 0xFFA78BFA.toInt())
            // Light beams from the top corners.
            for ((i, col) in neon.take(3).withIndex()) {
                val beam = android.graphics.Path().apply {
                    moveTo((90 + i * 60) * u, 0f)
                    lineTo(w * (0.34f + i * 0.16f), h * 0.72f)
                    lineTo(w * (0.5f + i * 0.16f), h * 0.72f)
                    lineTo((210 + i * 60) * u, 0f); close()
                }
                canvas.drawPath(beam, invPaint(col, 26))
                val beamR = android.graphics.Path().apply {
                    moveTo(w - (90 + i * 60) * u, 0f)
                    lineTo(w * (0.66f - i * 0.16f), h * 0.72f)
                    lineTo(w * (0.5f - i * 0.16f), h * 0.72f)
                    lineTo(w - (210 + i * 60) * u, 0f); close()
                }
                canvas.drawPath(beamR, invPaint(neon[(i + 2) % neon.size], 26))
            }
            // Disco ball, top centre, with facet glints.
            if (showHero) {
                val dcx = w / 2f; val dcy = 138f * u; val dr = 82f * u
                canvas.drawLine(dcx, 0f, dcx, dcy - dr,
                    invStroke(0xFF94A3B8.toInt(), 4f * u, 200))
                canvas.drawCircle(dcx, dcy, dr * 1.5f,
                    invRadial(dcx, dcy, dr * 1.5f,
                        intArrayOf(invAlpha(0xFFA78BFA.toInt(), 90),
                            invAlpha(0xFFA78BFA.toInt(), 0))))
                canvas.drawCircle(dcx, dcy, dr,
                    invRadial(dcx - dr * 0.4f, dcy - dr * 0.45f, dr * 2.1f,
                        intArrayOf(0xFFFFFFFF.toInt(), 0xFFC4B5FD.toInt(),
                            0xFF6D28D9.toInt(), 0xFF1E1B4B.toInt())))
                val facet = invStroke(0xFFFFFFFF.toInt(), 2.4f * u, 130)
                for (i in -3..3) {
                    canvas.drawArc(RectF(dcx - dr, dcy - dr, dcx + dr, dcy + dr),
                        0f, 360f, false, facet)
                    val yy = dcy + i * dr * 0.28f
                    val half = kotlin.math.sqrt(
                        (dr * dr - (i * dr * 0.28f) * (i * dr * 0.28f))
                            .coerceAtLeast(0f))
                    canvas.drawLine(dcx - half, yy, dcx + half, yy, facet)
                    canvas.drawArc(RectF(dcx - dr * kotlin.math.abs(i) / 3.4f,
                        dcy - dr, dcx + dr * kotlin.math.abs(i) / 3.4f, dcy + dr),
                        0f, 360f, false, facet)
                }
                val rnd = kotlin.random.Random(53)
                repeat(22) {
                    invSparkle(canvas, dcx + (rnd.nextFloat() - 0.5f) * 560f * u,
                        dcy + (rnd.nextFloat() - 0.5f) * 300f * u,
                        (7 + rnd.nextInt(14)) * u, neon[it % neon.size], 220)
                }
                startY = 300f * u
            }
            // Neon glow rings + frame (shadow-layer glow, drawn twice).
            fun glowStroke(color: Int, width: Float): Paint =
                invStroke(color, width).apply {
                    setShadowLayer(26f * u, 0f, 0f, color) }
            canvas.drawCircle(120f * u, h - 210f * u, 92f * u,
                glowStroke(neon[0], 7f * u))
            canvas.drawCircle(120f * u, h - 210f * u, 64f * u,
                glowStroke(neon[1], 5f * u))
            canvas.drawCircle(w - 120f * u, 330f * u, 74f * u,
                glowStroke(neon[1], 7f * u))
            canvas.drawCircle(108f * u, 420f * u, 46f * u,
                glowStroke(neon[3], 5f * u))
            canvas.drawRoundRect(RectF(42f * u, 42f * u, w - 42f * u, h - 42f * u),
                40f * u, 40f * u, glowStroke(neon[0], 6f * u))
            canvas.drawRoundRect(RectF(62f * u, 62f * u, w - 62f * u, h - 62f * u),
                32f * u, 32f * u, glowStroke(neon[1], 3.4f * u))
            // Perspective dance-floor grid along the bottom.
            val grid = invStroke(neon[1], 3f * u, 120)
            for (i in 0..10) {
                canvas.drawLine(w * i / 10f, h.toFloat(),
                    w / 2f + (w * i / 10f - w / 2f) * 0.32f, h - 250f * u, grid)
            }
            for (i in 0..4) {
                val gy = h - (26 + i * i * 13) * u
                canvas.drawLine(0f, gy, w.toFloat(), gy,
                    invStroke(neon[0], 3f * u, 90 + i * 16))
            }
            invConfetti(canvas, w, h, u, neon, 59, 70, 200)
        }
        "baby-shower" -> {
            val dreamy = tpl.name.contains("Dreamy", ignoreCase = true)
            val pastel = listOf(0xFFF9A8D4.toInt(), 0xFF93C5FD.toInt(),
                0xFFFDE68A.toInt(), 0xFFA7F3D0.toInt(), 0xFFDDD6FE.toInt())
            invBokeh(canvas, w, h, u, pastel, 61, 26, 80)
            if (dreamy) {
                // Crescent moon + hanging stars.
                val mx = w - 196f * u; val my = 168f * u
                canvas.drawCircle(mx, my, 118f * u,
                    invRadial(mx, my, 118f * u,
                        intArrayOf(invAlpha(0xFFFDE68A.toInt(), 120),
                            invAlpha(0xFFFDE68A.toInt(), 0))))
                val moon = android.graphics.Path().apply {
                    addCircle(mx, my, 74f * u, android.graphics.Path.Direction.CW)
                    val cut = android.graphics.Path().apply {
                        addCircle(mx + 42f * u, my - 30f * u, 64f * u,
                            android.graphics.Path.Direction.CW)
                    }
                    op(cut, android.graphics.Path.Op.DIFFERENCE)
                }
                canvas.drawPath(moon,
                    invRadial(mx - 26f * u, my - 28f * u, 150f * u,
                        intArrayOf(0xFFFFFBEB.toInt(), 0xFFFDE68A.toInt(),
                            0xFFF59E0B.toInt())))
                val rnd = kotlin.random.Random(67)
                repeat(18) {
                    val sx = 90f * u + rnd.nextFloat() * (w - 180f * u)
                    val sy = 70f * u + rnd.nextFloat() * 300f * u
                    if (it % 3 == 0) canvas.drawLine(sx, 0f, sx, sy,
                        invStroke(0xFF94A3B8.toInt(), 2.4f * u, 130))
                    invSparkle(canvas, sx, sy, (11 + rnd.nextInt(15)) * u,
                        pastel[it % pastel.size], 235)
                }
                invCloud(canvas, 190f * u, 196f * u, 74f * u, 0xFFFFFFFF.toInt())
                invCloud(canvas, w - 330f * u, 300f * u, 52f * u,
                    0xFFEFF6FF.toInt(), 225)
            } else {
                invBunting(canvas, w, u, pastel, rows = 1)
                invBalloon(canvas, 150f * u, 250f * u, 62f * u, 78f * u,
                    pastel[0], u, 235)
                invBalloon(canvas, 248f * u, 196f * u, 50f * u, 64f * u,
                    pastel[1], u, 235)
                invBalloon(canvas, w - 150f * u, 250f * u, 62f * u, 78f * u,
                    pastel[2], u, 235)
                invBalloon(canvas, w - 248f * u, 196f * u, 50f * u, 64f * u,
                    pastel[4], u, 235)
                invCloud(canvas, w / 2f, 168f * u, 58f * u, 0xFFFFFFFF.toInt(), 235)
            }
            // Cloud banks top + bottom, scalloped dotted frame.
            invCloud(canvas, 150f * u, 66f * u, 66f * u, 0xFFFFFFFF.toInt(), 230)
            invCloud(canvas, w - 150f * u, 66f * u, 66f * u, 0xFFFFFFFF.toInt(), 230)
            invCloud(canvas, 170f * u, h - 58f * u, 78f * u, 0xFFFFFFFF.toInt(), 235)
            invCloud(canvas, w / 2f, h - 30f * u, 64f * u, 0xFFFDF4FF.toInt(), 220)
            invCloud(canvas, w - 170f * u, h - 58f * u, 78f * u,
                0xFFFFFFFF.toInt(), 235)
            val dotPaint = invPaint(accent, 190)
            var dx = 74f * u
            while (dx < w - 60f * u) {
                canvas.drawCircle(dx, 52f * u, 7f * u, dotPaint)
                canvas.drawCircle(dx, h - 52f * u, 7f * u, dotPaint)
                dx += 44f * u
            }
            var dy = 96f * u
            while (dy < h - 60f * u) {
                canvas.drawCircle(52f * u, dy, 7f * u, dotPaint)
                canvas.drawCircle(w - 52f * u, dy, 7f * u, dotPaint)
                dy += 44f * u
            }
            // Tiny hearts + booties-soft dots in the corners.
            invHeart(canvas, 128f * u, h - 220f * u, 26f * u, pastel[0], 220)
            invHeart(canvas, w - 128f * u, h - 220f * u, 26f * u, pastel[1], 220)
            startY = 300f * u
        }
        "corporate" -> {
            val gala = tpl.name.contains("Gala", ignoreCase = true)
            val panel = if (gala) invShade(bg, 0.16f) else accent
            // Formal diagonal panels, top-left and bottom-right.
            val tri = android.graphics.Path().apply {
                moveTo(0f, 0f); lineTo(430f * u, 0f); lineTo(0f, 430f * u); close()
            }
            canvas.drawPath(tri, invLinear(0f, 0f, 430f * u, 430f * u,
                intArrayOf(invShade(panel, 0.3f), panel, invShade(panel, -0.32f))))
            val tri2 = android.graphics.Path().apply {
                moveTo(w.toFloat(), h.toFloat()); lineTo(w - 430f * u, h.toFloat())
                lineTo(w.toFloat(), h - 430f * u); close()
            }
            canvas.drawPath(tri2, invLinear(w.toFloat(), h.toFloat(),
                w - 430f * u, h - 430f * u,
                intArrayOf(invShade(panel, 0.3f), panel, invShade(panel, -0.32f))))
            // Parallel pinstripes following the diagonals.
            for (i in 0..3) {
                val off = (452 + i * 30) * u
                canvas.drawLine(off, 0f, 0f, off,
                    invStroke(accent, (if (i == 0) 7f else 3f) * u, 235 - i * 40))
                canvas.drawLine(w - off, h.toFloat(), w.toFloat(), h - off,
                    invStroke(accent, (if (i == 0) 7f else 3f) * u, 235 - i * 40))
            }
            // Dot grid, top-right and bottom-left.
            val dotCol = if (gala) gold else accent
            for (row in 0 until 5) for (col in 0 until 6) {
                canvas.drawCircle(w - (110 + col * 42) * u, (104 + row * 42) * u,
                    6.5f * u, invPaint(dotCol, 200 - row * 22))
                canvas.drawCircle((110 + col * 42) * u, h - (104 + row * 42) * u,
                    6.5f * u, invPaint(dotCol, 200 - row * 22))
            }
            // Sharp rectangular frame + corner ticks.
            canvas.drawRect(RectF(48f * u, 48f * u, w - 48f * u, h - 48f * u),
                invStroke(accent, 4.5f * u, 235))
            val tick = invStroke(accent, 11f * u)
            for ((cx, cy, sx, sy) in listOf(
                    listOf(48f, 48f, 1f, 1f), listOf(w / u - 48f, 48f, -1f, 1f),
                    listOf(48f, h / u - 48f, 1f, -1f),
                    listOf(w / u - 48f, h / u - 48f, -1f, -1f))) {
                canvas.drawLine(cx * u, cy * u, (cx + sx * 74f) * u, cy * u, tick)
                canvas.drawLine(cx * u, cy * u, cx * u, (cy + sy * 74f) * u, tick)
            }
            if (gala) invBokeh(canvas, w, h, u, listOf(gold), 71, 22, 80)
            startY = 262f * u
        }
        "engagement" -> {
            val floral = tpl.name.contains("Floral", ignoreCase = true)
            invBokeh(canvas, w, h, u,
                listOf(accent, 0xFFF9A8D4.toInt(), 0xFFBAE6FD.toInt()), 73, 28, 75)
            invPetals(canvas, w, h, u, 0xFFFBCFE8.toInt(), 79, 18)
            if (floral) {
                invFloralCorner(canvas, 52f * u, 52f * u, 1f, 1f, u,
                    0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFF65A30D.toInt(),
                    gold, 0.95f)
                invFloralCorner(canvas, w - 52f * u, 52f * u, -1f, 1f, u,
                    0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFF65A30D.toInt(),
                    gold, 0.95f)
                invFloralCorner(canvas, 52f * u, h - 52f * u, 1f, -1f, u,
                    0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFF65A30D.toInt(),
                    gold, 0.82f)
                invFloralCorner(canvas, w - 52f * u, h - 52f * u, -1f, -1f, u,
                    0xFFF59E0B.toInt(), 0xFFFDE68A.toInt(), 0xFF65A30D.toInt(),
                    gold, 0.82f)
            } else {
                invDoubleFrame(canvas, w, h, u, accent, 30f)
                invFiligreeCorner(canvas, 66f * u, 66f * u, 1f, 1f, u, accent)
                invFiligreeCorner(canvas, w - 66f * u, 66f * u, -1f, 1f, u, accent)
                invFiligreeCorner(canvas, 66f * u, h - 66f * u, 1f, -1f, u, accent)
                invFiligreeCorner(canvas, w - 66f * u, h - 66f * u, -1f, -1f, u, accent)
            }
            if (showHero) {
                // Halo behind the rings.
                canvas.drawCircle(w / 2f, 176f * u, 168f * u,
                    invRadial(w / 2f, 176f * u, 168f * u,
                        intArrayOf(invAlpha(invShade(accent, 0.4f), 95),
                            invAlpha(accent, 0))))
                invRings(canvas, w / 2f, 188f * u, 76f * u, u,
                    if (floral) gold else 0xFFCBD5E1.toInt(), diamond = true)
                startY = 330f * u
            }
        }
        "housewarming" -> {
            val modern = tpl.name.contains("Modern", ignoreCase = true)
            // Sun / warm glow + soft hills at the base.
            val sunX = if (modern) w - 180f * u else 176f * u
            canvas.drawCircle(sunX, 168f * u, 150f * u,
                invRadial(sunX, 168f * u, 150f * u,
                    intArrayOf(invAlpha(0xFFFDE68A.toInt(), 150),
                        invAlpha(0xFFF59E0B.toInt(), 0))))
            canvas.drawCircle(sunX, 168f * u, 58f * u,
                invRadial(sunX - 18f * u, 150f * u, 110f * u,
                    intArrayOf(0xFFFFFBEB.toInt(), 0xFFFDE68A.toInt(),
                        0xFFF59E0B.toInt())))
            invCloud(canvas, w - 230f * u, 150f * u, 54f * u,
                0xFFFFFFFF.toInt(), 215)
            invCloud(canvas, 240f * u, 300f * u, 42f * u, 0xFFFFFFFF.toInt(), 190)
            val hill = android.graphics.Path().apply {
                moveTo(0f, h - 150f * u)
                quadTo(w * 0.3f, h - 250f * u, w * 0.58f, h - 160f * u)
                quadTo(w * 0.82f, h - 90f * u, w.toFloat(), h - 170f * u)
                lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close()
            }
            canvas.drawPath(hill, invLinear(0f, h - 250f * u, 0f, h.toFloat(),
                intArrayOf(invAlpha(0xFF86EFAC.toInt(), 95),
                    invAlpha(0xFF16A34A.toInt(), 125))))
            // String lights swagged across the top.
            for (row in 0..0) {
                val top = (36 + row * 64) * u
                val wire = android.graphics.Path().apply {
                    moveTo(30f * u, top)
                    quadTo(w / 2f, top + 150f * u, w - 30f * u, top)
                }
                canvas.drawPath(wire, invStroke(0xFF78716C.toInt(), 3.4f * u, 190))
                for (i in 0..12) {
                    val t = i / 12f
                    val px = (1 - t) * (1 - t) * 30f * u +
                        2 * (1 - t) * t * (w / 2f) + t * t * (w - 30f * u)
                    val py = (1 - t) * (1 - t) * top +
                        2 * (1 - t) * t * (top + 150f * u) + t * t * top
                    val bulb = listOf(0xFFF59E0B.toInt(), 0xFFEC4899.toInt(),
                        0xFF38BDF8.toInt(), 0xFF34D399.toInt())[i % 4]
                    canvas.drawCircle(px, py + 20f * u, 30f * u,
                        invRadial(px, py + 20f * u, 30f * u,
                            intArrayOf(invAlpha(bulb, 130), invAlpha(bulb, 0))))
                    canvas.drawLine(px, py, px, py + 12f * u,
                        invStroke(0xFF44403C.toInt(), 4f * u))
                    canvas.drawCircle(px, py + 24f * u, 11f * u,
                        invRadial(px - 4f * u, py + 19f * u, 18f * u,
                            intArrayOf(0xFFFFFFFF.toInt(), bulb,
                                invShade(bulb, -0.3f))))
                }
            }
            if (showHero) {
                invHouse(canvas, w / 2f, 322f * u, 0.5f * u, u,
                    wall = if (modern) 0xFFFFFFFF.toInt() else 0xFFFFEDD5.toInt(),
                    roof = if (modern) 0xFF111111.toInt() else 0xFFB45309.toInt(),
                    glow = 0xFFFBBF24.toInt(), modern = modern)
                startY = 384f * u
            }
            invFrame(canvas, w, h, u, accent, 40f, 34f, 5f)
        }
        "graduation" -> {
            val navy = tpl.name.contains("Navy", ignoreCase = true)
            invConfetti(canvas, w, h, u,
                listOf(gold, accent, 0xFFFDE68A.toInt()), 83, 56, 190)
            val rnd = kotlin.random.Random(89)
            repeat(20) {
                invSparkle(canvas, rnd.nextFloat() * w, rnd.nextFloat() * h * 0.85f,
                    (8 + rnd.nextInt(14)) * u, gold, 195)
            }
            // Laurel branches rising from the bottom corners.
            invLaurel(canvas, 104f * u, h - 96f * u, 430f * u, 1f, u,
                if (navy) gold else 0xFF65A30D.toInt())
            invLaurel(canvas, w - 104f * u, h - 96f * u, 430f * u, -1f, u,
                if (navy) gold else 0xFF65A30D.toInt())
            // Diploma scroll, bottom centre-left, tied with a ribbon.
            canvas.save(); canvas.translate(238f * u, h - 150f * u); canvas.rotate(-16f)
            canvas.drawRoundRect(RectF(-150f * u, -44f * u, 150f * u, 44f * u),
                42f * u, 42f * u, invLinear(0f, -44f * u, 0f, 44f * u,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFF5EFE6.toInt(),
                        0xFFD6C7A8.toInt())))
            canvas.drawOval(RectF(-172f * u, -44f * u, -128f * u, 44f * u),
                invPaint(0xFFE7DCC3.toInt()))
            canvas.drawOval(RectF(128f * u, -44f * u, 172f * u, 44f * u),
                invPaint(0xFFF5EFE6.toInt()))
            canvas.drawRect(RectF(-26f * u, -46f * u, 26f * u, 46f * u),
                invLinear(-26f * u, 0f, 26f * u, 0f,
                    intArrayOf(0xFF991B1B.toInt(), 0xFFDC2626.toInt(),
                        0xFF7F1D1D.toInt())))
            canvas.drawCircle(0f, 52f * u, 30f * u,
                invRadial(-10f * u, 42f * u, 48f * u,
                    intArrayOf(0xFFFDE68A.toInt(), gold, invShade(gold, -0.4f))))
            invSparkle(canvas, 0f, 52f * u, 17f * u, 0xFFFFFBEB.toInt())
            canvas.restore()
            invDoubleFrame(canvas, w, h, u, accent, 22f)
            if (showHero) {
                invCap(canvas, w / 2f, 176f * u, 104f * u, u,
                    board = if (navy) 0xFF0F172A.toInt() else 0xFF292524.toInt(),
                    tassel = gold)
                startY = 356f * u
            }
        }
        "haldi" -> {
            // Turmeric wash + marigold garlands + paisleys + diyas.
            canvas.drawCircle(w / 2f, 120f * u, 520f * u,
                invRadial(w / 2f, 120f * u, 520f * u,
                    intArrayOf(invAlpha(0xFFF59E0B.toInt(), 95),
                        invAlpha(0xFFF59E0B.toInt(), 0))))
            invMarigoldGarland(canvas, w, u, strands = 9, drop = 268f)
            invPaisley(canvas, 118f * u, 560f * u, 74f * u, -24f,
                0xFFF59E0B.toInt(), 0xFFB45309.toInt(), 225)
            invPaisley(canvas, w - 118f * u, 560f * u, 74f * u, 24f,
                0xFFF59E0B.toInt(), 0xFFB45309.toInt(), 225)
            invPaisley(canvas, 104f * u, 880f * u, 56f * u, 18f,
                0xFFFBBF24.toInt(), 0xFFB45309.toInt(), 205)
            invPaisley(canvas, w - 104f * u, 880f * u, 56f * u, -18f,
                0xFFFBBF24.toInt(), 0xFFB45309.toInt(), 205)
            // Diya lamps along the bottom.
            for (dx in listOf(150f, w / u - 150f)) {
                val cx = dx * u; val cy = h - 108f * u
                canvas.drawCircle(cx, cy - 44f * u, 66f * u,
                    invRadial(cx, cy - 44f * u, 66f * u,
                        intArrayOf(invAlpha(0xFFF59E0B.toInt(), 140),
                            invAlpha(0xFFF59E0B.toInt(), 0))))
                val bowl = android.graphics.Path().apply {
                    moveTo(cx - 62f * u, cy)
                    quadTo(cx, cy + 58f * u, cx + 62f * u, cy)
                    quadTo(cx, cy + 20f * u, cx - 62f * u, cy)
                    close()
                }
                canvas.drawPath(bowl, invLinear(cx - 62f * u, cy, cx + 62f * u, cy,
                    intArrayOf(0xFF7C2D12.toInt(), 0xFFB45309.toInt(),
                        0xFF451A03.toInt())))
                val flame = android.graphics.Path().apply {
                    moveTo(cx, cy - 74f * u)
                    quadTo(cx + 19f * u, cy - 34f * u, cx, cy - 8f * u)
                    quadTo(cx - 19f * u, cy - 34f * u, cx, cy - 74f * u)
                    close()
                }
                canvas.drawPath(flame, invRadial(cx, cy - 26f * u, 52f * u,
                    intArrayOf(0xFFFFFBEB.toInt(), 0xFFFBBF24.toInt(),
                        0xFFF97316.toInt())))
            }
            // Patterned border band.
            invFrame(canvas, w, h, u, accent, 40f, 26f, 6f)
            invFrame(canvas, w, h, u, 0xFFB45309.toInt(), 58f, 20f, 2.4f, 200)
            var bx = 96f * u
            while (bx < w - 80f * u) {
                invMarigold(canvas, bx, h - 49f * u, 15f * u, alpha = 235)
                bx += 62f * u
            }
            startY = 330f * u
        }
        "mehendi" -> {
            // Henna mandalas in the corners, paisleys, marigold accents.
            fun mandala(cx: Float, cy: Float, r: Float) {
                for (ring in 0..2) {
                    val rr = r * (1f - ring * 0.26f)
                    canvas.drawCircle(cx, cy, rr,
                        invStroke(accent, 3.4f * u, 205 - ring * 35))
                    val dots = 18 - ring * 4
                    for (i in 0 until dots) {
                        val ang = Math.toRadians(i * 360.0 / dots + ring * 12.0)
                        canvas.drawCircle(
                            cx + kotlin.math.cos(ang).toFloat() * rr,
                            cy + kotlin.math.sin(ang).toFloat() * rr,
                            (7 - ring * 1.6f) * u, invPaint(accent, 225))
                        invLeaf(canvas,
                            cx + kotlin.math.cos(ang).toFloat() * rr * 0.86f,
                            cy + kotlin.math.sin(ang).toFloat() * rr * 0.86f,
                            40f * u, 16f * u, (Math.toDegrees(ang) + 90).toFloat(),
                            accent, 150)
                    }
                }
                canvas.drawCircle(cx, cy, r * 0.16f, invPaint(accent, 235))
            }
            mandala(66f * u, 66f * u, 196f * u)
            mandala(w - 66f * u, 66f * u, 196f * u)
            mandala(66f * u, h - 66f * u, 196f * u)
            mandala(w - 66f * u, h - 66f * u, 196f * u)
            invPaisley(canvas, 122f * u, 640f * u, 82f * u, -20f,
                invShade(bg, 0.22f), accent, 245)
            invPaisley(canvas, w - 122f * u, 640f * u, 82f * u, 20f,
                invShade(bg, 0.22f), accent, 245)
            invMarigoldGarland(canvas, w, u, strands = 7, drop = 190f)
            invFrame(canvas, w, h, u, accent, 40f, 26f, 5f)
            invFrame(canvas, w, h, u, accent, 58f, 20f, 2.2f, 190)
            startY = 316f * u
        }
        "reception" -> {
            // Luxury dark deco: sunburst fan, chandelier drops, coupes.
            val noir = invBlend(bg, 0xFF0C0A09.toInt(), 0.78f)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(),
                invRadial(w / 2f, h * 0.36f, h * 0.78f,
                    intArrayOf(invShade(noir, 0.2f), noir,
                        invShade(noir, -0.3f))))
            invBokeh(canvas, w, h, u, listOf(gold, 0xFFFDE68A.toInt()),
                97, 36, 105)
            // Art-deco sunburst behind the top centre.
            val fx = w / 2f; val fy = 300f * u
            for (i in 0..16) {
                val ang = Math.toRadians(180.0 + i * 180.0 / 16)
                val len = (if (i % 2 == 0) 300f else 228f) * u
                canvas.drawLine(fx, fy,
                    fx + kotlin.math.cos(ang).toFloat() * len,
                    fy + kotlin.math.sin(ang).toFloat() * len,
                    invStroke(gold, 4.5f * u, 165))
                canvas.drawCircle(fx + kotlin.math.cos(ang).toFloat() * len,
                    fy + kotlin.math.sin(ang).toFloat() * len, 8f * u,
                    invPaint(gold, 200))
            }
            for (rr in listOf(150f, 216f, 282f)) {
                canvas.drawArc(RectF(fx - rr * u, fy - rr * u, fx + rr * u,
                    fy + rr * u), 180f, 180f, false,
                    invStroke(gold, 3.6f * u, 180))
            }
            // Crystal chandelier drops hanging from the top edge.
            for (i in 0..10) {
                val t = i / 10f
                val x = w * (0.16f + 0.68f * t)
                val len = (70f + 130f * kotlin.math.sin(t * Math.PI).toFloat()) * u
                canvas.drawLine(x, 0f, x, len,
                    invStroke(gold, 2.6f * u, 170))
                val drop = android.graphics.Path().apply {
                    moveTo(x, len)
                    quadTo(x + 15f * u, len + 30f * u, x, len + 54f * u)
                    quadTo(x - 15f * u, len + 30f * u, x, len)
                    close()
                }
                canvas.drawPath(drop, invLinear(x - 15f * u, len, x + 15f * u,
                    len + 54f * u,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xFFFDE68A.toInt(),
                        invShade(gold, -0.3f))))
                invSparkle(canvas, x, len + 30f * u, 15f * u, 0xFFFFFBEB.toInt(), 210)
            }
            // Champagne coupes clinking, bottom-left (QR keeps bottom-right).
            for (side in listOf(-1f, 1f)) {
                val cx = if (side < 0) 158f * u else 332f * u
                val cy = if (side < 0) h - 230f * u else h - 258f * u
                canvas.drawCircle(cx, cy - 40f * u, 96f * u,
                    invRadial(cx, cy - 40f * u, 96f * u,
                        intArrayOf(invAlpha(gold, 105), invAlpha(gold, 0))))
                val cup = android.graphics.Path().apply {
                    moveTo(cx - 86f * u, cy - 92f * u)
                    quadTo(cx - 80f * u, cy + 6f * u, cx, cy + 14f * u)
                    quadTo(cx + 80f * u, cy + 6f * u, cx + 86f * u, cy - 92f * u)
                    quadTo(cx, cy - 66f * u, cx - 86f * u, cy - 92f * u)
                    close()
                }
                canvas.drawPath(cup, invLinear(cx - 86f * u, cy - 92f * u,
                    cx + 86f * u, cy + 14f * u,
                    intArrayOf(invAlpha(0xFFFDE68A.toInt(), 235),
                        invAlpha(0xFFF59E0B.toInt(), 225),
                        invAlpha(0xFFB45309.toInt(), 235))))
                canvas.drawPath(cup, invStroke(0xFFFFFBEB.toInt(), 4f * u, 190))
                for (b in 0 until 7) {
                    val rnd = kotlin.random.Random(100 + b + if (side < 0) 0 else 20)
                    canvas.drawCircle(cx + (rnd.nextFloat() - 0.5f) * 110f * u,
                        cy - 20f * u - rnd.nextFloat() * 52f * u,
                        (4 + rnd.nextInt(6)) * u,
                        invPaint(0xFFFFFFFF.toInt(), 190))
                }
                canvas.drawLine(cx, cy + 14f * u, cx, cy + 108f * u,
                    invStroke(gold, 7f * u))
                canvas.drawOval(RectF(cx - 52f * u, cy + 100f * u, cx + 52f * u,
                    cy + 124f * u), invPaint(gold, 230))
                invSparkle(canvas, cx + side * 92f * u, cy - 118f * u, 20f * u,
                    0xFFFDE68A.toInt())
            }
            invDoubleFrame(canvas, w, h, u, gold, 18f)
            invFiligreeCorner(canvas, 66f * u, 66f * u, 1f, 1f, u, gold)
            invFiligreeCorner(canvas, w - 66f * u, 66f * u, -1f, 1f, u, gold)
            startY = 338f * u
        }
        else -> { // elegant fallback: double frame + filigree + petals
            invPetals(canvas, w, h, u, invShade(accent, 0.35f), 103, 18)
            invDoubleFrame(canvas, w, h, u, accent)
            invFiligreeCorner(canvas, 64f * u, 64f * u, 1f, 1f, u, accent)
            invFiligreeCorner(canvas, w - 64f * u, 64f * u, -1f, 1f, u, accent)
            invFiligreeCorner(canvas, 64f * u, h - 64f * u, 1f, -1f, u, accent)
            invFiligreeCorner(canvas, w - 64f * u, h - 64f * u, -1f, -1f, u, accent)
        }
    }
    // Keep the wording legible over busy edges: a soft central wash in
    // the background colour behind the text column.
    canvas.drawRoundRect(RectF(w * 0.115f, startY - 58f * u, w * 0.885f,
        h - 330f * u), 56f * u, 56f * u,
        invRadial(w / 2f, h * 0.52f, w * 0.62f,
            intArrayOf(invAlpha(bg, if (dark) 118 else 96), invAlpha(bg, 0))))
    return startY
}

private fun renderInvitation(canvas: Canvas, tpl: DesignTemplate,
                             values: Map<String, String>, photo: Bitmap?,
                             logo: Bitmap?, w: Int, h: Int) {
    val u = w / 1080f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val bg = parseDesignColor(values["bgColor"], tpl.bg)
    val accent = parseDesignColor(values["accentColor"], tpl.accent)
    // Neon party / reception scenes paint a dark backdrop, so their
    // wording is always light; other scenes follow the editable bg.
    val scene = invitationScene(tpl)
    val fg = when {
        scene == "party-neon" || scene == "reception" -> 0xFFFFFBEB.toInt()
        values["bgColor"].isNullOrBlank() -> tpl.fg
        else -> designOnColor(bg)
    }
    val fontStyle = values["fontStyle"] ?: "Elegant Serif"
    val accentText = if (scene == "party-neon" || scene == "reception")
        designAccentText(accent, 0xFF111111.toInt())
    else designAccentText(accent, bg)
    val startY = drawInvitationScene(canvas, tpl, bg, accent, fg, w, h, u,
        showHero = logo == null)

    val cx = w / 2f
    val textW = w - 250f * u
    var y = startY
    if (logo != null) {
        val lr = RectF(cx - 54f * u, y - 118f * u, cx + 54f * u, y - 10f * u)
        invShadow(canvas, cx, y - 8f * u, 58f * u, 12f * u, 36)
        roundedClip(canvas, lr, 28f * u) { drawPhotoCover(canvas, logo, lr, paint) }
        canvas.drawRoundRect(lr, 28f * u, 28f * u, invStroke(accent, 4f * u, 220))
        y += 14f * u
    }
    // Shrink-to-fit so long titles/names stay on one elegant line
    // instead of pushing the details into the RSVP band.
    fun fitSize(text: String, start: Float, min: Float, maxW: Float): Float {
        var size = start
        paint.textSize = size
        while (size > min && paint.measureText(text) > maxW) {
            size -= 4f * u; paint.textSize = size
        }
        return size
    }
    val host = values["host"].orEmpty()
    if (host.isNotBlank()) {
        paint.color = accentText; paint.typeface = invitationTypeface(fontStyle, false)
        paint.letterSpacing = 0.13f
        fitSize(host.uppercase(), 31f * u, 22f * u, textW)
        y = drawCentered(canvas, wrapLines(host.uppercase(), paint, textW).take(2),
            cx, y, paint, 40f * u)
        paint.letterSpacing = 0f; y += 4f * u
    }
    val title = values["title"].orEmpty().ifBlank { "Invitation" }
    paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
    val titleSize = fitSize(title, 54f * u, 36f * u, textW)
    y = drawCentered(canvas, wrapLines(title, paint, textW).take(2),
        cx, y + 20f * u, paint, titleSize * 1.14f)
    // Ornament rule with centre diamond (neon glow on the party scene).
    val rulePaint = invPaint(accent).apply {
        if (scene == "party-neon") setShadowLayer(18f * u, 0f, 0f, accent)
    }
    canvas.drawRoundRect(RectF(cx - 152f * u, y + 4f * u, cx - 32f * u, y + 9f * u),
        3f * u, 3f * u, rulePaint)
    canvas.drawRoundRect(RectF(cx + 32f * u, y + 4f * u, cx + 152f * u, y + 9f * u),
        3f * u, 3f * u, rulePaint)
    val diamond = android.graphics.Path().apply {
        moveTo(cx, y - 9f * u); lineTo(cx + 16f * u, y + 7f * u)
        lineTo(cx, y + 23f * u); lineTo(cx - 16f * u, y + 7f * u); close()
    }
    canvas.drawPath(diamond, rulePaint)
    invSparkle(canvas, cx - 178f * u, y + 7f * u, 13f * u, accent, 220)
    invSparkle(canvas, cx + 178f * u, y + 7f * u, 13f * u, accent, 220)
    y += 44f * u
    val subtitle = values["subtitle"].orEmpty()
    if (subtitle.isNotBlank()) {
        paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
        val subSize = fitSize(subtitle,
            (if (fontStyle == "Script") 86f else 76f) * u, 46f * u, textW)
        y = drawCentered(canvas, wrapLines(subtitle, paint, textW).take(2),
            cx, y + 32f * u, paint, subSize * 1.1f)
    }
    val message = values["message"]?.ifBlank { null }
        ?: values["body"].orEmpty().lines().firstOrNull().orEmpty()
    if (message.isNotBlank()) {
        paint.typeface = invitationTypeface(fontStyle, false)
        paint.textSize = 36f * u; paint.color = fg
        y = drawCentered(canvas, wrapLines(message, paint, textW - 70f * u)
            .take(if (photo != null) 2 else 3), cx, y + 24f * u, paint, 47f * u)
    }
    if (photo != null) {
        val d = (if (startY > 320f * u) 142f else 164f) * u
        val pr = RectF(cx - d / 2, y + 14f * u, cx + d / 2, y + 14f * u + d)
        invShadow(canvas, cx, pr.bottom + 8f * u, d * 0.46f, 15f * u, 42)
        val circle = android.graphics.Path().apply {
            addOval(pr, android.graphics.Path.Direction.CW) }
        canvas.save(); canvas.clipPath(circle)
        drawPhotoCover(canvas, photo, pr, paint); canvas.restore()
        canvas.drawOval(pr, invStroke(accent, 6f * u))
        canvas.drawOval(RectF(pr.left - 11f * u, pr.top - 11f * u,
            pr.right + 11f * u, pr.bottom + 11f * u),
            invStroke(accent, 2.4f * u, 170))
        y += d + 40f * u
    } else y += 22f * u

    // Date / time box: soft filled panel with accent frame.
    val date = values["date"].orEmpty(); val time = values["time"].orEmpty()
    if (date.isNotBlank() || time.isNotBlank()) {
        val boxH = if (date.isNotBlank() && time.isNotBlank()) 128f * u else 90f * u
        val box = RectF(cx - 362f * u, y, cx + 362f * u, y + boxH)
        invShadow(canvas, cx, box.bottom + 6f * u, 330f * u, 16f * u, 30)
        canvas.drawRoundRect(box, 26f * u, 26f * u,
            invLinear(box.left, box.top, box.right, box.bottom,
                intArrayOf(invAlpha(invShade(bg, 0.16f), 185),
                    invAlpha(bg, 165), invAlpha(invShade(bg, -0.1f), 185))))
        canvas.drawRoundRect(box, 26f * u, 26f * u, invStroke(accent, 3.4f * u))
        canvas.drawRoundRect(RectF(box.left + 9f * u, box.top + 9f * u,
            box.right - 9f * u, box.bottom - 9f * u), 20f * u, 20f * u,
            invStroke(accent, 1.8f * u, 160))
        var by = y + 54f * u
        if (date.isNotBlank()) {
            paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
            fitSize(date, 44f * u, 30f * u, box.width() - 56f * u)
            drawCentered(canvas, listOf(date), cx, by, paint, 54f * u)
            by += 54f * u
        }
        if (time.isNotBlank()) {
            paint.color = accentText
            paint.typeface = invitationTypeface(fontStyle, false)
            fitSize(time, 38f * u, 27f * u, box.width() - 56f * u)
            drawCentered(canvas, listOf(time), cx, by, paint, 48f * u)
        }
        y += boxH + 46f * u
    }
    val venue = values["venue"].orEmpty()
    if (venue.isNotBlank()) {
        paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
        fitSize(venue, 45f * u, 31f * u, textW)
        y = drawCentered(canvas, listOf(venue), cx, y, paint, 56f * u)
    }
    val address = values["address"].orEmpty()
    if (address.isNotBlank()) {
        paint.color = fg
        paint.typeface = invitationTypeface(fontStyle, false); paint.textSize = 34f * u
        y = drawCentered(canvas, wrapLines(address, paint, textW).take(2),
            cx, y + 4f * u, paint, 44f * u)
    }
    val dress = values["dress"].orEmpty()
    if (dress.isNotBlank()) {
        paint.color = accentText; paint.textSize = 32f * u
        paint.typeface = Typeface.create(invitationTypeface(fontStyle, false),
            Typeface.ITALIC)
        y = drawCentered(canvas, listOf(fitText("Dress code: $dress", paint, textW)),
            cx, y + 14f * u, paint, 42f * u)
    }

    // RSVP + QR location + footer, anchored to the bottom. Scenes with
    // bottom-left hero art (cake / diploma / coupes) shift the text
    // right so it never sits on the artwork; QR keeps bottom-right.
    val qrLocation = values["qrLocation"].orEmpty()
    if (qrLocation.isNotBlank()) {
        drawQrCode(canvas, qrLocation,
            RectF(w - 278f * u, h - 292f * u, w - 108f * u, h - 108f * u),
            paint, "SCAN FOR LOCATION")
    }
    val bottomArt = scene in listOf("birthday-kids", "birthday-adult",
        "graduation", "reception")
    val footCx = when {
        bottomArt && qrLocation.isNotBlank() -> 600f * u
        bottomArt -> 640f * u
        qrLocation.isNotBlank() -> cx - 140f * u
        else -> cx
    }
    val footW = when {
        bottomArt && qrLocation.isNotBlank() -> 380f * u
        bottomArt -> 520f * u
        qrLocation.isNotBlank() -> 540f * u
        else -> textW - 60f * u
    }
    val rsvp = values["rsvp"]?.ifBlank { null } ?: values["footer"].orEmpty()
    if (rsvp.isNotBlank()) {
        paint.color = fg; paint.typeface = invitationTypeface(fontStyle, true)
        paint.textSize = 36f * u
        drawCentered(canvas, wrapLines(rsvp, paint, footW).take(2),
            footCx, h - 182f * u, paint, 47f * u)
    }
    val footer = values["footer"].orEmpty()
    if (footer.isNotBlank() && footer != rsvp) {
        paint.color = accentText; paint.typeface = invitationTypeface(fontStyle, false)
        paint.textSize = 32f * u
        drawCentered(canvas, listOf(fitText(footer, paint, footW)),
            footCx, h - 108f * u, paint, 42f * u)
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
