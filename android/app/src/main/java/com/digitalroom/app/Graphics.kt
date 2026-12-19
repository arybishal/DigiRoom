package com.digitalroom.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// Designed graphics (Change #16): poster-style illustrations drawn
// entirely in Compose Canvas — vector shapes, no image binaries, so
// APK size is unchanged. Style: white/black minimal with the lime
// accent of the Design-2 logo (lime tile + black chat bubble + spark).
// One reusable PosterArt drives onboarding, empty states, category
// headers and job-tool header bands; BgSceneThumb drives the BG
// editor's scene/gradient swatches.
// =====================================================================

/** Lime accent from the Design-2 logo. Black text/icons only on lime. */
val LimeAccent = Color(0xFFE2FF41)

enum class ArtKind {
    Create, Schedule, Publish, Private, Favourites, Drafts, Assets,
    Search, Approvals, Cv, Letter, Interview, Tracker, Profile, Salary
}

/** Category (Create tab) -> illustration motif. */
fun artKindForCategory(category: String): ArtKind = when (category) {
    "Social Media", "Instagram", "Facebook", "TikTok", "YouTube", "WhatsApp" -> ArtKind.Create
    "WordPress", "SEO Tools" -> ArtKind.Publish
    "Content", "Text Tools" -> ArtKind.Drafts
    "Marketing" -> ArtKind.Tracker
    "Business" -> ArtKind.Salary
    "AI Tools", "Design" -> ArtKind.Assets
    "Job" -> ArtKind.Cv
    "Productivity" -> ArtKind.Schedule
    "Calculators", "Converters", "Developer Tools", "PDF Tools" -> ArtKind.Search
    else -> ArtKind.Approvals // Manage + anything new
}

// ---------- Canvas helpers (coordinates are fractions of the canvas) ----------

private fun DrawScope.rr(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) =
    drawRoundRect(c, Offset(size.width * x, size.height * y),
        Size(size.width * w, size.height * h),
        CornerRadius(size.minDimension * r, size.minDimension * r))

private fun DrawScope.rrStroke(x: Float, y: Float, w: Float, h: Float, r: Float,
                               c: Color, stroke: Float = 0.035f) =
    drawRoundRect(c, Offset(size.width * x, size.height * y),
        Size(size.width * w, size.height * h),
        CornerRadius(size.minDimension * r, size.minDimension * r),
        style = Stroke(size.minDimension * stroke))

private fun DrawScope.dot(cx: Float, cy: Float, r: Float, c: Color) =
    drawCircle(c, size.minDimension * r, Offset(size.width * cx, size.height * cy))

private fun DrawScope.bar(x: Float, y: Float, w: Float, c: Color, h: Float = 0.045f) =
    rr(x, y, w, h, 0.03f, c)

private fun DrawScope.spark(cx: Float, cy: Float, r: Float, c: Color) {
    val x = size.width * cx; val y = size.height * cy; val s = size.minDimension * r
    val p = Path().apply {
        moveTo(x, y - s); quadraticTo(x, y, x + s, y)
        quadraticTo(x, y, x, y + s); quadraticTo(x, y, x - s, y)
        quadraticTo(x, y, x, y - s); close()
    }
    drawPath(p, c)
}

private fun DrawScope.heart(cx: Float, cy: Float, s: Float, c: Color) {
    val x = size.width * cx; val y = size.height * cy; val u = size.minDimension * s
    val p = Path().apply {
        moveTo(x, y + u * 0.85f)
        cubicTo(x - u * 1.5f, y - u * 0.1f, x - u * 0.85f, y - u * 1.15f, x, y - u * 0.35f)
        cubicTo(x + u * 0.85f, y - u * 1.15f, x + u * 1.5f, y - u * 0.1f, x, y + u * 0.85f)
        close()
    }
    drawPath(p, c)
}

private fun DrawScope.check(cx: Float, cy: Float, s: Float, c: Color) {
    val x = size.width * cx; val y = size.height * cy; val u = size.minDimension * s
    val p = Path().apply {
        moveTo(x - u, y); lineTo(x - u * 0.3f, y + u * 0.7f); lineTo(x + u, y - u * 0.8f)
    }
    drawPath(p, c, style = Stroke(size.minDimension * 0.055f,
        cap = androidx.compose.ui.graphics.StrokeCap.Round,
        join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

private fun DrawScope.tri(points: List<Pair<Float, Float>>, c: Color) {
    val p = Path().apply {
        points.forEachIndexed { i, (x, y) ->
            if (i == 0) moveTo(size.width * x, size.height * y)
            else lineTo(size.width * x, size.height * y)
        }
        close()
    }
    drawPath(p, c)
}

/** Shared poster backdrop: soft field, lime sun-blob, dot grid, spark. */
private fun DrawScope.posterBackdrop() {
    dot(0.88f, 0.10f, 0.20f, LimeAccent)
    dot(0.08f, 0.92f, 0.13f, Soft)
    for (row in 0..2) for (col in 0..3)
        dot(0.07f + col * 0.055f, 0.80f + row * 0.07f, 0.012f, Hairline)
    spark(0.90f, 0.82f, 0.055f, Ink)
}

private fun DrawScope.motif(kind: ArtKind) {
    when (kind) {
        ArtKind.Create -> { // Design-2 logo motif: lime tile, black chat bubble, spark
            rr(0.24f, 0.16f, 0.52f, 0.68f, 0.16f, LimeAccent)
            rr(0.33f, 0.32f, 0.34f, 0.26f, 0.09f, Ink)
            tri(listOf(0.40f to 0.58f, 0.40f to 0.70f, 0.54f to 0.58f), Ink)
            dot(0.42f, 0.45f, 0.028f, Color.White); dot(0.50f, 0.45f, 0.028f, Color.White)
            dot(0.58f, 0.45f, 0.028f, Color.White)
            spark(0.68f, 0.26f, 0.085f, Ink)
        }
        ArtKind.Schedule -> {
            rr(0.24f, 0.20f, 0.52f, 0.62f, 0.08f, Color.White)
            rrStroke(0.24f, 0.20f, 0.52f, 0.62f, 0.08f, Ink)
            rr(0.24f, 0.20f, 0.52f, 0.16f, 0.08f, Ink)
            rr(0.24f, 0.30f, 0.52f, 0.06f, 0f, Ink)
            bar(0.33f, 0.13f, 0.035f, Ink, 0.12f); bar(0.63f, 0.13f, 0.035f, Ink, 0.12f)
            for (row in 0..2) for (col in 0..3) {
                val sel = row == 1 && col == 2
                dot(0.35f + col * 0.105f, 0.47f + row * 0.13f,
                    if (sel) 0.045f else 0.022f, if (sel) LimeAccent else Hairline)
                if (sel) check(0.35f + col * 0.105f, 0.47f + row * 0.13f, 0.022f, Ink)
            }
        }
        ArtKind.Publish -> {
            rr(0.18f, 0.20f, 0.64f, 0.60f, 0.08f, Color.White)
            rrStroke(0.18f, 0.20f, 0.64f, 0.60f, 0.08f, Ink)
            rr(0.18f, 0.20f, 0.64f, 0.13f, 0.08f, Ink); rr(0.18f, 0.27f, 0.64f, 0.06f, 0f, Ink)
            dot(0.25f, 0.265f, 0.02f, LimeAccent); dot(0.32f, 0.265f, 0.02f, Color.White)
            rr(0.27f, 0.41f, 0.46f, 0.17f, 0.05f, LimeAccent)
            bar(0.32f, 0.46f, 0.30f, Ink, 0.05f); bar(0.32f, 0.525f, 0.18f, Ink, 0.04f)
            bar(0.27f, 0.64f, 0.46f, Hairline); bar(0.27f, 0.72f, 0.32f, Hairline)
        }
        ArtKind.Private -> {
            val shield = Path().apply {
                val w = size.width; val h = size.height
                moveTo(w * 0.50f, h * 0.14f); lineTo(w * 0.74f, h * 0.24f)
                lineTo(w * 0.74f, h * 0.50f)
                cubicTo(w * 0.74f, h * 0.72f, w * 0.62f, h * 0.82f, w * 0.50f, h * 0.88f)
                cubicTo(w * 0.38f, h * 0.82f, w * 0.26f, h * 0.72f, w * 0.26f, h * 0.50f)
                lineTo(w * 0.26f, h * 0.24f); close()
            }
            drawPath(shield, Ink)
            drawArc(Color.White, 180f, 180f, false,
                Offset(size.width * 0.415f, size.height * 0.30f),
                Size(size.width * 0.17f, size.height * 0.22f),
                style = Stroke(size.minDimension * 0.045f))
            rr(0.40f, 0.42f, 0.20f, 0.24f, 0.05f, LimeAccent)
            dot(0.50f, 0.52f, 0.032f, Ink); bar(0.485f, 0.54f, 0.03f, Ink, 0.07f)
        }
        ArtKind.Favourites -> {
            rr(0.16f, 0.24f, 0.30f, 0.30f, 0.08f, Soft); rrStroke(0.16f, 0.24f, 0.30f, 0.30f, 0.08f, Hairline)
            rr(0.56f, 0.52f, 0.30f, 0.30f, 0.08f, Soft); rrStroke(0.56f, 0.52f, 0.30f, 0.30f, 0.08f, Hairline)
            heart(0.50f, 0.50f, 0.24f, Ink)
            heart(0.68f, 0.28f, 0.10f, LimeAccent)
            spark(0.28f, 0.70f, 0.06f, Ink)
        }
        ArtKind.Drafts -> {
            rr(0.30f, 0.22f, 0.42f, 0.56f, 0.05f, Soft); rrStroke(0.30f, 0.22f, 0.42f, 0.56f, 0.05f, Hairline)
            rr(0.24f, 0.16f, 0.42f, 0.56f, 0.05f, Color.White); rrStroke(0.24f, 0.16f, 0.42f, 0.56f, 0.05f, Ink)
            bar(0.31f, 0.27f, 0.24f, Ink, 0.055f)
            bar(0.31f, 0.38f, 0.28f, Hairline); bar(0.31f, 0.47f, 0.28f, Hairline)
            bar(0.31f, 0.56f, 0.17f, Hairline)
            // lime pencil, diagonal
            val p = Path().apply {
                val w = size.width; val h = size.height
                moveTo(w * 0.60f, h * 0.82f); lineTo(w * 0.82f, h * 0.44f)
                lineTo(w * 0.90f, h * 0.50f); lineTo(w * 0.68f, h * 0.88f); close()
            }
            drawPath(p, LimeAccent)
            tri(listOf(0.60f to 0.82f, 0.68f to 0.88f, 0.58f to 0.90f), Ink)
        }
        ArtKind.Assets -> {
            rr(0.18f, 0.22f, 0.64f, 0.56f, 0.08f, Color.White)
            rrStroke(0.18f, 0.22f, 0.64f, 0.56f, 0.08f, Ink)
            dot(0.66f, 0.38f, 0.07f, LimeAccent)
            tri(listOf(0.22f to 0.74f, 0.42f to 0.46f, 0.58f to 0.74f), Ink)
            tri(listOf(0.48f to 0.74f, 0.64f to 0.54f, 0.78f to 0.74f), Muted)
            spark(0.30f, 0.34f, 0.05f, Ink)
        }
        ArtKind.Search -> {
            rr(0.14f, 0.20f, 0.26f, 0.26f, 0.07f, Soft); rrStroke(0.14f, 0.20f, 0.26f, 0.26f, 0.07f, Hairline)
            rr(0.62f, 0.16f, 0.26f, 0.26f, 0.07f, LimeAccent)
            dot(0.46f, 0.46f, 0.20f, Color.White)
            drawCircle(Ink, size.minDimension * 0.20f,
                Offset(size.width * 0.46f, size.height * 0.46f),
                style = Stroke(size.minDimension * 0.07f))
            drawLine(Ink, Offset(size.width * 0.60f, size.height * 0.60f),
                Offset(size.width * 0.78f, size.height * 0.80f),
                size.minDimension * 0.09f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round)
            spark(0.46f, 0.46f, 0.07f, Ink)
        }
        ArtKind.Approvals -> {
            rr(0.26f, 0.16f, 0.48f, 0.68f, 0.07f, Color.White)
            rrStroke(0.26f, 0.16f, 0.48f, 0.68f, 0.07f, Ink)
            rr(0.42f, 0.10f, 0.16f, 0.12f, 0.05f, Ink)
            listOf(0.34f, 0.52f, 0.70f).forEachIndexed { i, y ->
                dot(0.37f, y, 0.045f, if (i < 2) LimeAccent else Soft)
                if (i < 2) check(0.37f, y, 0.022f, Ink)
                bar(0.46f, y - 0.022f, if (i == 2) 0.14f else 0.20f, Hairline)
            }
        }
        ArtKind.Cv -> {
            rr(0.28f, 0.12f, 0.44f, 0.76f, 0.05f, Color.White)
            rrStroke(0.28f, 0.12f, 0.44f, 0.76f, 0.05f, Ink)
            rr(0.28f, 0.12f, 0.15f, 0.76f, 0.05f, Ink); rr(0.37f, 0.12f, 0.06f, 0.76f, 0f, Ink)
            dot(0.355f, 0.30f, 0.045f, LimeAccent)
            bar(0.48f, 0.24f, 0.17f, Ink, 0.055f); bar(0.48f, 0.33f, 0.12f, Muted, 0.04f)
            bar(0.48f, 0.46f, 0.18f, Hairline); bar(0.48f, 0.55f, 0.18f, Hairline)
            bar(0.48f, 0.64f, 0.11f, Hairline)
            rr(0.48f, 0.74f, 0.18f, 0.07f, 0.035f, LimeAccent)
        }
        ArtKind.Letter -> {
            rr(0.16f, 0.28f, 0.68f, 0.46f, 0.06f, Color.White)
            rrStroke(0.16f, 0.28f, 0.68f, 0.46f, 0.06f, Ink)
            tri(listOf(0.16f to 0.30f, 0.84f to 0.30f, 0.50f to 0.58f), Soft)
            val flap = Path().apply {
                moveTo(size.width * 0.16f, size.height * 0.30f)
                lineTo(size.width * 0.50f, size.height * 0.58f)
                lineTo(size.width * 0.84f, size.height * 0.30f)
            }
            drawPath(flap, Ink, style = Stroke(size.minDimension * 0.035f))
            dot(0.50f, 0.62f, 0.075f, LimeAccent); spark(0.50f, 0.62f, 0.04f, Ink)
        }
        ArtKind.Interview -> {
            rr(0.14f, 0.18f, 0.48f, 0.34f, 0.10f, Ink)
            tri(listOf(0.26f to 0.52f, 0.26f to 0.66f, 0.42f to 0.52f), Ink)
            bar(0.23f, 0.28f, 0.30f, Color.White, 0.05f); bar(0.23f, 0.39f, 0.20f, LimeAccent, 0.05f)
            rr(0.40f, 0.50f, 0.46f, 0.32f, 0.10f, LimeAccent)
            tri(listOf(0.72f to 0.82f, 0.72f to 0.94f, 0.58f to 0.82f), LimeAccent)
            bar(0.49f, 0.60f, 0.28f, Ink, 0.05f); bar(0.49f, 0.70f, 0.18f, Ink, 0.05f)
        }
        ArtKind.Tracker -> {
            listOf(0.16f, 0.42f, 0.68f).forEachIndexed { col, x ->
                rr(x, 0.20f, 0.20f, 0.60f, 0.06f, Soft)
                rrStroke(x, 0.20f, 0.20f, 0.60f, 0.06f, Hairline)
                val cards = listOf(2, 3, 1)[col]
                repeat(cards) { i ->
                    val y = 0.27f + i * 0.17f
                    rr(x + 0.025f, y, 0.15f, 0.13f, 0.04f,
                        if (col == 2) LimeAccent else Color.White)
                    bar(x + 0.045f, y + 0.035f, 0.09f, Ink, 0.035f)
                    bar(x + 0.045f, y + 0.08f, 0.06f, Hairline, 0.03f)
                }
            }
            dot(0.78f, 0.14f, 0.045f, Ink); check(0.78f, 0.14f, 0.022f, LimeAccent)
        }
        ArtKind.Profile -> {
            rr(0.20f, 0.16f, 0.60f, 0.68f, 0.09f, Color.White)
            rrStroke(0.20f, 0.16f, 0.60f, 0.68f, 0.09f, Ink)
            rr(0.20f, 0.16f, 0.60f, 0.20f, 0.09f, LimeAccent); rr(0.20f, 0.28f, 0.60f, 0.08f, 0f, LimeAccent)
            dot(0.38f, 0.36f, 0.09f, Ink)
            val shoulders = Path().apply {
                moveTo(size.width * 0.26f, size.height * 0.56f)
                quadraticTo(size.width * 0.38f, size.height * 0.42f,
                    size.width * 0.50f, size.height * 0.56f)
                close()
            }
            drawPath(shoulders, Ink)
            bar(0.56f, 0.44f, 0.16f, Ink, 0.05f); bar(0.56f, 0.54f, 0.12f, Muted, 0.04f)
            bar(0.28f, 0.66f, 0.44f, Hairline); bar(0.28f, 0.75f, 0.30f, Hairline)
        }
        ArtKind.Salary -> {
            listOf(0.24f to 0.62f, 0.42f to 0.50f, 0.60f to 0.36f).forEach { (x, y) ->
                rr(x, y, 0.13f, 0.82f - y, 0.04f, Ink)
            }
            rr(0.78f, 0.22f, 0.13f, 0.60f, 0.04f, LimeAccent)
            val arrow = Path().apply {
                moveTo(size.width * 0.22f, size.height * 0.56f)
                lineTo(size.width * 0.48f, size.height * 0.42f)
                lineTo(size.width * 0.84f, size.height * 0.16f)
            }
            drawPath(arrow, Ink, style = Stroke(size.minDimension * 0.045f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round))
            tri(listOf(0.84f to 0.10f, 0.90f to 0.22f, 0.76f to 0.24f), Ink)
            dot(0.30f, 0.24f, 0.075f, LimeAccent); dot(0.30f, 0.24f, 0.045f, Ink)
        }
    }
}

/**
 * Poster illustration tile. Decorative by default (no content
 * description) — surrounding text always explains the feature.
 */
@Composable
fun PosterArt(kind: ArtKind, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Soft)
        .border(1.dp, Hairline, RoundedCornerShape(24.dp))) {
        Canvas(Modifier.fillMaxSize()) { posterBackdrop(); motif(kind) }
    }
}

/** Empty-state card: illustration + plain-language next step. */
@Composable
fun EmptyStateGraphic(kind: ArtKind, title: String, body: String,
                      modifier: Modifier = Modifier,
                      actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(24.dp))
        .then(if (onAction != null) Modifier.clickable { onAction() } else Modifier)
        .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        PosterArt(kind, Modifier.size(width = 96.dp, height = 80.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(loc(title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(3.dp))
            Text(loc(body), fontSize = 13.sp, lineHeight = 17.sp, color = Muted)
            if (actionLabel != null) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(LimeAccent)
                    .padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(loc(actionLabel), fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, color = Ink)
                }
            }
        }
    }
}

/** Tool header band: illustration + one-line "what this does". */
@Composable
fun ToolHeaderBand(kind: ArtKind, subtitle: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Soft)
        .border(1.dp, Hairline, RoundedCornerShape(24.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PosterArt(kind, Modifier.size(width = 104.dp, height = 76.dp))
        Spacer(Modifier.width(14.dp))
        Text(loc(subtitle), fontSize = 13.sp, lineHeight = 18.sp, color = Muted,
            modifier = Modifier.weight(1f))
    }
}

/** Create-tab category header: motif tile + name + lime count pill. */
@Composable
fun CategoryHeader(category: String, count: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PosterArt(artKindForCategory(category), Modifier.size(width = 52.dp, height = 40.dp))
        Spacer(Modifier.width(12.dp))
        Text(categoryLabel(category), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = Ink, letterSpacing = (-0.3).sp, modifier = Modifier.weight(1f))
        Box(Modifier.clip(RoundedCornerShape(50)).background(LimeAccent)
            .padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text("$count", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
    }
}

// ---------- BG editor scene / swatch thumbnails ----------

/** Mini scene preview so users see the look before generating. */
@Composable
fun BgSceneThumb(name: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics { contentDescription = "AI background scene: $name" }) {
        Box(Modifier.size(width = 76.dp, height = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) Ink else Hairline,
                RoundedCornerShape(16.dp))
            .clickable { onClick() }) {
            Canvas(Modifier.fillMaxSize()) {
                val (top, bottom) = when (name) {
                    "Office" -> Color(0xFFEFF6FF) to Color(0xFFBFDBFE)
                    "Outdoor" -> Color(0xFFECFDF5) to Color(0xFFA7F3D0)
                    "Cafe" -> Color(0xFFFFFBEB) to Color(0xFFFDE68A)
                    "Luxury" -> Color(0xFF374151) to Ink
                    "Nature" -> Color(0xFFEFF6FF) to Color(0xFFD1FAE5)
                    "Custom" -> Color.White to Soft
                    else -> Color.White to Color(0xFFD1D5DB) // Studio
                }
                drawRect(Brush.verticalGradient(listOf(top, bottom)))
                when (name) {
                    "Office" -> {
                        for (i in 0..2) rr(0.12f + i * 0.28f, 0.14f, 0.20f, 0.44f, 0.03f,
                            Color.White.copy(alpha = 0.75f))
                        rr(0f, 0.74f, 1f, 0.26f, 0f, Muted.copy(alpha = 0.35f))
                    }
                    "Outdoor" -> {
                        dot(0.78f, 0.24f, 0.11f, LimeAccent)
                        tri(listOf(0.05f to 0.80f, 0.22f to 0.38f, 0.39f to 0.80f), Ink)
                        tri(listOf(0.55f to 0.80f, 0.72f to 0.46f, 0.89f to 0.80f), Muted)
                        rr(0f, 0.80f, 1f, 0.20f, 0f, Ink.copy(alpha = 0.18f))
                    }
                    "Cafe" -> {
                        rr(0.08f, 0.12f, 0.84f, 0.16f, 0.05f, Ink)
                        for (i in 0..4) dot(0.16f + i * 0.17f, 0.30f, 0.055f, Ink)
                        rr(0.36f, 0.52f, 0.28f, 0.24f, 0.05f, Color.White)
                        drawArc(Ink, -70f, 140f, false,
                            Offset(size.width * 0.60f, size.height * 0.54f),
                            Size(size.width * 0.18f, size.height * 0.20f),
                            style = Stroke(size.minDimension * 0.05f))
                        rr(0f, 0.82f, 1f, 0.18f, 0f, Muted.copy(alpha = 0.35f))
                    }
                    "Luxury" -> {
                        for (i in 0..2) rr(0.14f + i * 0.30f, 0.12f, 0.10f, 0.66f, 0.02f,
                            Color.White.copy(alpha = 0.55f))
                        spark(0.50f, 0.34f, 0.10f, LimeAccent)
                        rr(0f, 0.80f, 1f, 0.20f, 0f, LimeAccent.copy(alpha = 0.35f))
                    }
                    "Nature" -> {
                        dot(0.20f, 0.24f, 0.10f, LimeAccent)
                        tri(listOf(0f to 0.82f, 0.34f to 0.34f, 0.62f to 0.82f), Muted)
                        tri(listOf(0.42f to 0.82f, 0.72f to 0.44f, 1f to 0.82f), Ink)
                    }
                    "Custom" -> {
                        rrStroke(0.14f, 0.16f, 0.72f, 0.68f, 0.08f, Muted, 0.045f)
                        spark(0.50f, 0.50f, 0.13f, Ink)
                        dot(0.72f, 0.28f, 0.05f, LimeAccent)
                    }
                    else -> { // Studio seamless backdrop + floor line
                        drawArc(Muted.copy(alpha = 0.5f), 180f, 180f, false,
                            Offset(size.width * 0.22f, size.height * 0.16f),
                            Size(size.width * 0.56f, size.height * 0.80f),
                            style = Stroke(size.minDimension * 0.05f))
                        rr(0f, 0.78f, 1f, 0.22f, 0f, Muted.copy(alpha = 0.25f))
                        dot(0.50f, 0.58f, 0.09f, Ink)
                    }
                }
            }
            if (selected) Box(Modifier.align(Alignment.TopEnd).padding(5.dp)
                .size(18.dp).clip(CircleShape).background(LimeAccent),
                Alignment.Center) {
                Canvas(Modifier.size(12.dp)) { check(0.5f, 0.5f, 0.30f, Ink) }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(name, fontSize = 11.sp, color = Ink,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

/** Small subject silhouette centred on a swatch: shows where the
 *  cut-out subject will sit on this background. */
@Composable
fun SwatchSubjectMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        dot(0.50f, 0.38f, 0.13f, Ink.copy(alpha = 0.55f))
        val body = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.88f)
            quadraticTo(size.width * 0.50f, size.height * 0.48f,
                size.width * 0.70f, size.height * 0.88f)
            close()
        }
        drawPath(body, Ink.copy(alpha = 0.55f))
    }
}

/** Checkerboard swatch = transparent background. */
@Composable
fun CheckerSwatch(modifier: Modifier = Modifier) {
    Canvas(modifier.background(Color.White)) {
        val cw = size.width / 4f; val ch = size.height / 4f
        for (row in 0..3) for (col in 0..3)
            if ((row + col) % 2 == 0)
                drawRect(Color(0xFFD1D5DB),
                    Offset(col * cw, row * ch), Size(cw, ch))
    }
}
