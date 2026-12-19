package com.digitalroom.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** In-app ring-buffer log. NEVER pass secrets/keys/tokens here. */
object AppLog {
    private const val MAX = 300
    val entries = mutableStateListOf<String>()
    private val SECRET_PATTERNS = listOf(
        // Authorization headers / bearer + basic credentials
        Regex("(?i)(authorization\\s*[:=]\\s*)(bearer|basic)?\\s*\\S+"),
        Regex("(?i)\\bbearer\\s+[A-Za-z0-9._~+/=-]{8,}"),
        // Provider key shapes (OpenAI/OpenRouter/Groq/xAI-style, Google AIza)
        Regex("\\bsk-[A-Za-z0-9_-]{8,}"),
        Regex("\\bAIza[A-Za-z0-9_-]{10,}"),
        Regex("\\bgsk_[A-Za-z0-9_-]{8,}"),
        // key=value / key: value secrets in URLs, JSON and error messages
        Regex("(?i)\\b(api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|" +
            "app[_-]?password|password|passwd|secret|token)(\\s*[:=]\\s*)[^\\s&,\"']+")
    )

    /** Strip anything that looks like a credential before it reaches the log. */
    internal fun redact(event: String): String {
        var out = event
        for ((i, pattern) in SECRET_PATTERNS.withIndex()) {
            out = pattern.replace(out) { m ->
                when {
                    i == 0 -> m.groupValues[1] + "<redacted>"
                    m.groupValues.size > 2 && m.groupValues[2].isNotEmpty() ->
                        m.groupValues[1] + m.groupValues[2] + "<redacted>"
                    else -> "<redacted>"
                }
            }
        }
        return out
    }

    fun log(event: String) {
        val ts = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date())
        synchronized(entries) {
            entries.add("[$ts] ${redact(event)}")
            while (entries.size > MAX) entries.removeAt(0)
        }
    }
    fun clear() { synchronized(entries) { entries.clear() } }
    fun text(): String = synchronized(entries) { entries.joinToString("\n") }
}

private data class OnboardSlide(val art: ArtKind, val title: String, val body: String)

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val slides = listOf(
        OnboardSlide(ArtKind.Create, "Create with AI tools",
            "Captions, hooks, ad copy, blog drafts, images and background removal — " +
                "30+ tools powered by your own AI keys."),
        OnboardSlide(ArtKind.Schedule, "Plan & schedule social",
            "Connect Instagram, Facebook, TikTok, YouTube and more in Settings, " +
                "then compose once with per-platform options and schedule it."),
        OnboardSlide(ArtKind.Publish, "WordPress + marketing",
            "Publish SEO articles to your WordPress sites, track keywords and " +
                "competitors, build UTM links, reports and invoices."),
        OnboardSlide(ArtKind.Private, "Your keys, your data",
            "Everything stays on this phone. Export a private backup anytime " +
                "from Workspace so you never lose your setup.")
    )
    val pager = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Paper).padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_mark), "DigiRoom logo",
                Modifier.size(44.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(12.dp))
            Text("DigiRoom", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
            Spacer(Modifier.weight(1f))
            if (pager.currentPage < slides.lastIndex)
                Text("Skip", color = Muted, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onDone() }.padding(8.dp))
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            val s = slides[page]
            Column(Modifier.fillMaxSize().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                PosterArt(s.art, Modifier.fillMaxWidth().height(240.dp))
                Spacer(Modifier.height(32.dp))
                Text(s.title, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                    color = Ink, letterSpacing = (-0.5).sp)
                Spacer(Modifier.height(14.dp))
                Text(s.body, fontSize = 16.sp, lineHeight = 24.sp, color = Muted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            slides.indices.forEach { i ->
                val active = pager.currentPage == i
                Box(Modifier.padding(horizontal = 4.dp)
                    .size(width = if (active) 26.dp else 8.dp, height = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) Accent else Soft))
            }
        }
        Spacer(Modifier.height(24.dp))
        PillButton(if (pager.currentPage == slides.lastIndex) "Get started" else "Next",
            Modifier.fillMaxWidth()) {
            if (pager.currentPage == slides.lastIndex) onDone()
            else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun LogsScreen(back: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    Screen("App logs", onBack = back) {
        Text("Recent app events for troubleshooting. Secrets, keys and tokens " +
            "are never logged.", color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Copy log", Modifier.weight(1f)) {
                clipboard.setText(AnnotatedString(AppLog.text()))
                toast("Log copied")
            }
            PillButton("Clear log", Modifier.weight(1f), dark = false) {
                AppLog.clear(); toast("Log cleared")
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp))
            .background(Soft).padding(14.dp)) {
            if (AppLog.entries.isEmpty())
                Text("No log entries yet.", color = Muted, fontSize = 13.sp)
            else LazyColumn(state = rememberRestoredLazyListState("logs"), modifier = Modifier.fillMaxSize()) {
                items(AppLog.entries.size, key = { it }, contentType = { "log" }) { i ->
                    Text(AppLog.entries[i], color = Ink, fontSize = 12.sp,
                        lineHeight = 17.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
