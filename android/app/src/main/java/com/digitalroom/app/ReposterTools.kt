package com.digitalroom.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

// =====================================================================
// v0.9.3 Instagram Reposter + Facebook Reposter. Honest by design: this
// NEVER scrapes or downloads media from Instagram/Facebook (that breaks
// platform ToS). It only (1) parses the pasted link locally to find the
// creator/post id for credit, (2) writes a credit caption (templates +
// AI via the user's own key), (3) lets the user attach media they own or
// have permission to repost, plan it in a queue, and (4) hand media +
// caption to the official app through the Android share sheet.
// Queue lives in AppData.repostQueue (backup-compatible, defaulted);
// saved items also auto-save to Assets (media + caption, kind "post").
// =====================================================================

// ---------- Pure helpers (unit-tested) ----------

/** What a pasted link tells us, parsed locally — no network, no scraping. */
data class RepostLink(
    val platform: String,          // Instagram | Facebook
    val username: String = "",     // creator handle/page, no @ ("" if link hides it)
    val postId: String = "",
    val kind: String = ""          // reel | post | video | photo | story | profile
)

fun repostPlatformForTool(toolId: String): String =
    if (toolId == "fb-reposter") "Facebook" else "Instagram"

/** Official app package for a targeted share intent. */
fun repostPackage(platform: String): String =
    if (platform == "Facebook") "com.facebook.katana" else "com.instagram.android"

/** "@creator " / "creator/" -> "creator". */
fun normalizeHandle(raw: String): String =
    raw.trim().removePrefix("@").trim().trimEnd('/').replace(" ", "")

/** First token in pasted text that looks like an IG/FB link. */
private fun extractRepostUrl(raw: String): String? =
    raw.trim().split(Regex("\\s+")).firstOrNull { token ->
        val t = token.lowercase()
        "instagram.com" in t || "facebook.com" in t || "fb.watch" in t || "fb.com/" in t
    }?.trimEnd(')', ']', ',', ';')

/** (host, path segments, query params) for a link, scheme optional. */
private fun splitRepostUrl(url: String): Triple<String, List<String>, Map<String, String>> {
    val noScheme = url.substringAfter("://", url)
    val host = noScheme.substringBefore('/').substringBefore('?').lowercase()
        .removePrefix("www.").removePrefix("m.").removePrefix("web.")
    val rest = noScheme.substringAfter('/', "")
    val path = rest.substringBefore('?').substringBefore('#')
    val query = rest.substringAfter('?', "").substringBefore('#')
    val params = query.split('&').filter { it.contains('=') }.associate {
        it.substringBefore('=') to it.substringAfter('=')
    }
    val segments = path.split('/').map { it.trim() }.filter { it.isNotEmpty() }
    return Triple(host, segments, params)
}

private val IG_RESERVED = setOf("reel", "reels", "p", "tv", "explore", "accounts",
    "stories", "direct", "about", "legal", "developer", "challenge", "nametag")
private val FB_RESERVED = setOf("watch", "share", "reel", "reels", "groups",
    "events", "pages", "marketplace", "gaming", "login", "help", "photo",
    "story.php", "profile.php", "permalink.php", "photo.php", "videos", "posts")

private fun validHandle(s: String): Boolean =
    s.matches(Regex("[A-Za-z0-9._-]{1,80}")) && s.any { it.isLetterOrDigit() }

private fun validPostId(s: String): Boolean =
    s.matches(Regex("[A-Za-z0-9_-]{2,120}"))

fun parseInstagramUrl(raw: String): RepostLink? {
    val url = extractRepostUrl(raw) ?: return null
    val (host, seg, _) = splitRepostUrl(url)
    if (host != "instagram.com") return null
    fun kindOf(s: String) = when (s.lowercase()) {
        "reel", "reels" -> "reel"; "p" -> "post"; "tv" -> "video"; else -> ""
    }
    return when {
        // instagram.com/reel/<id> · /p/<id> · /tv/<id> (creator not in link)
        seg.size >= 2 && kindOf(seg[0]).isNotEmpty() && validPostId(seg[1]) ->
            RepostLink("Instagram", "", seg[1], kindOf(seg[0]))
        // instagram.com/<username>/reel/<id> (also /p/, /tv/)
        seg.size >= 3 && kindOf(seg[1]).isNotEmpty() &&
            validHandle(seg[0]) && seg[0].lowercase() !in IG_RESERVED &&
            validPostId(seg[2]) ->
            RepostLink("Instagram", seg[0], seg[2], kindOf(seg[1]))
        // instagram.com/stories/<username>/<id>
        seg.size >= 2 && seg[0].lowercase() == "stories" && validHandle(seg[1]) ->
            RepostLink("Instagram", seg[1], seg.getOrElse(2) { "" }, "story")
        // instagram.com/<username>
        seg.size == 1 && validHandle(seg[0]) && seg[0].lowercase() !in IG_RESERVED ->
            RepostLink("Instagram", seg[0], "", "profile")
        else -> null
    }
}

fun parseFacebookUrl(raw: String): RepostLink? {
    val url = extractRepostUrl(raw) ?: return null
    val (host, seg, q) = splitRepostUrl(url)
    if (host !in listOf("facebook.com", "fb.watch", "fb.com")) return null
    fun kindOf(s: String) = when (s.lowercase()) {
        "reel", "reels", "r" -> "reel"
        "videos", "video", "watch", "v" -> "video"
        "posts", "post", "permalink", "p" -> "post"
        "photos", "photo" -> "photo"
        else -> ""
    }
    return when {
        // fb.watch/<id>
        host == "fb.watch" && seg.isNotEmpty() && validPostId(seg[0]) ->
            RepostLink("Facebook", "", seg[0], "video")
        // facebook.com/share/r/<id> · /share/p/<id> · /share/v/<id>
        seg.size >= 3 && seg[0].lowercase() == "share" &&
            kindOf(seg[1]).isNotEmpty() && validPostId(seg[2]) ->
            RepostLink("Facebook", "", seg[2], kindOf(seg[1]))
        // facebook.com/reel/<id>
        seg.size >= 2 && kindOf(seg[0]) == "reel" && validPostId(seg[1]) ->
            RepostLink("Facebook", "", seg[1], "reel")
        // facebook.com/watch?v=<id>
        seg.firstOrNull()?.lowercase() == "watch" && validPostId(q["v"].orEmpty()) ->
            RepostLink("Facebook", "", q["v"].orEmpty(), "video")
        // facebook.com/photo?fbid=<id> · /photo.php?fbid=<id>
        seg.firstOrNull()?.lowercase() in listOf("photo", "photo.php") &&
            validPostId(q["fbid"].orEmpty()) ->
            RepostLink("Facebook", "", q["fbid"].orEmpty(), "photo")
        // facebook.com/story.php?story_fbid=<id>&id=<page> (permalink.php too)
        seg.firstOrNull()?.lowercase() in listOf("story.php", "permalink.php") &&
            validPostId(q["story_fbid"].orEmpty()) ->
            RepostLink("Facebook", q["id"].orEmpty(), q["story_fbid"].orEmpty(), "post")
        // facebook.com/profile.php?id=<id>
        seg.firstOrNull()?.lowercase() == "profile.php" && q["id"].orEmpty().isNotBlank() ->
            RepostLink("Facebook", q["id"].orEmpty(), "", "profile")
        // facebook.com/groups/<group>/posts/<id>
        seg.size >= 4 && seg[0].lowercase() == "groups" &&
            kindOf(seg[2]).isNotEmpty() && validPostId(seg[3]) ->
            RepostLink("Facebook", seg[1], seg[3], kindOf(seg[2]))
        // facebook.com/<page>/posts/<id> · /videos/<id> · /reel/<id> · /photos/<id>
        seg.size >= 3 && kindOf(seg[1]).isNotEmpty() &&
            validHandle(seg[0]) && seg[0].lowercase() !in FB_RESERVED &&
            validPostId(seg[2]) ->
            RepostLink("Facebook", seg[0], seg[2], kindOf(seg[1]))
        // facebook.com/<page>
        seg.size == 1 && validHandle(seg[0]) && seg[0].lowercase() !in FB_RESERVED ->
            RepostLink("Facebook", seg[0], "", "profile")
        else -> null
    }
}

/** Parse a pasted link for [platform]; null = not a recognisable link. */
fun parseRepostUrl(platform: String, raw: String): RepostLink? =
    if (platform == "Facebook") parseFacebookUrl(raw) else parseInstagramUrl(raw)

/**
 * Ready-made credit captions. Every template credits @username — that is
 * the whole point of a repost. [topic] is the user's own note about the
 * post (optional); nothing about the original post is invented.
 */
fun creditCaptionTemplates(platform: String, username: String,
                           topic: String = ""): List<String> {
    val handle = normalizeHandle(username).ifBlank { "creator" }
    val about = topic.trim()
    val tags = if (platform == "Facebook") "#repost #credit #originalcreator"
        else "#repost #credit #originalcreator #reshare"
    val lead = if (about.isNotBlank()) "$about\n\n" else ""
    return listOf(
        "${lead}All credit to the original creator 🙏\n📸 Credit: @$handle\n" +
            "Reposted with credit — go follow @$handle for more!\n$tags",
        "${lead}Loved this from @$handle 🔥\nCredit: @$handle (original creator)\n" +
            "Sharing it here so more people see it. Full credit to @$handle!\n$tags",
        "${lead}Repost 🔁\nOriginal by @$handle — please check out their page " +
            "and support the creator.\nCredit: @$handle\n$tags",
        "${lead}This one deserved a reshare ✨\n🎥 Original creator: @$handle\n" +
            "Not my content — all rights and credit belong to @$handle.\n$tags",
        "${lead}Credit where it's due 👏\n@$handle made this — reposting with " +
            "full credit. Follow @$handle for the original and more like it.\n$tags"
    )
}

fun repostCaptionPrompt(platform: String, username: String, topic: String,
                        sourceUrl: String): String {
    val handle = normalizeHandle(username).ifBlank { "creator" }
    return """
        Write 5 different $platform repost captions. The user is reposting
        content originally created by @$handle${if (topic.isNotBlank())
            " about: ${topic.trim()}" else ""}.
        ${if (sourceUrl.isNotBlank()) "Original post link: ${sourceUrl.trim()}" else ""}
        Rules for EVERY caption:
        - Credit the original creator by writing @$handle exactly (at least once, ideally twice).
        - Never claim the content as the user's own work.
        - Encourage people to follow/support @$handle.
        - Short and natural, a few emojis maximum, end with 3-5 relevant hashtags.
        - Do not invent facts, prices, results or details about the original post.
        Numbered list 1-5 only, no explanation.
        Write in the same language as the topic note if one is given (Romanized Nepali stays Romanized Nepali).
    """.trimIndent()
}

/** Guarantee the credit survives AI output: append it if @username is missing. */
fun ensureCredit(caption: String, username: String): String {
    val handle = normalizeHandle(username)
    val text = caption.trim()
    if (handle.isBlank() || text.contains("@$handle", ignoreCase = true)) return text
    return "$text\n\n📸 Credit: @$handle (original creator) — reposted with credit."
}

/** Queue for one platform: planned first (by planned date/time), then shared. */
fun repostQueueFor(items: List<RepostItem>, platform: String): List<RepostItem> =
    items.filter { it.platform == platform }.sortedWith(
        compareBy<RepostItem> { if (it.status == "shared") 1 else 0 }
            .thenBy { it.plannedDate.ifBlank { "9999-99-99" } }
            .thenBy { it.plannedTime.ifBlank { "99:99" } }
            .thenByDescending { it.createdAt })

fun markRepostShared(items: List<RepostItem>, id: String, now: Long): List<RepostItem> =
    items.map { if (it.id == id) it.copy(status = "shared", sharedAt = now) else it }

// ---------- Share intent ----------

/**
 * Hand media + caption to the official Instagram/Facebook app when it is
 * installed (targeted package), else the system share sheet. Note: both
 * apps may ignore the caption text that rides with media, so callers copy
 * the caption to the clipboard first and tell the user to paste it.
 * Returns false only when no share target could be opened at all.
 */
fun shareRepost(context: Context, platform: String, caption: String,
                mediaUri: String, mediaType: String): Boolean {
    fun buildIntent(targeted: Boolean): Intent = Intent(Intent.ACTION_SEND).apply {
        type = when {
            mediaUri.isBlank() -> "text/plain"
            mediaType == "video" -> "video/*"
            else -> "image/*"
        }
        if (caption.isNotBlank()) putExtra(Intent.EXTRA_TEXT, caption)
        if (mediaUri.isNotBlank()) {
            putExtra(Intent.EXTRA_STREAM,
                shareableAssetUri(context, mediaUri) ?: Uri.parse(mediaUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (targeted) setPackage(repostPackage(platform))
    }
    return try {
        context.startActivity(buildIntent(targeted = true)); true
    } catch (_: Exception) {
        try {
            context.startActivity(Intent.createChooser(buildIntent(targeted = false),
                "Share to $platform")); true
        } catch (_: Exception) { false }
    }
}

// ---------- Screen ----------

@Composable
fun ReposterToolScreen(toolId: String, d: AppData,
                       update: ((AppData) -> AppData) -> Unit,
                       back: () -> Unit, goWorkspace: () -> Unit,
                       toast: (String) -> Unit) {
    key(toolId) {
        ReposterScreen(repostPlatformForTool(toolId), d, update, back, goWorkspace, toast)
    }
}

@Composable
private fun CreditCaptionCard(text: String, onUse: (String) -> Unit,
                              toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = Ink)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Use", Modifier.weight(1f)) { onUse(text) }
            PillButton("Copy", Modifier.weight(1f), dark = false) {
                clipboard.setText(AnnotatedString(text)); toast("Caption copied")
            }
        }
    }
}

@Composable
private fun ReposterScreen(platform: String, d: AppData,
                           update: ((AppData) -> AppData) -> Unit,
                           back: () -> Unit, goWorkspace: () -> Unit,
                           toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val p = "reposter-$platform"
    var link by rememberRestoredValue("$p-link", "")
    var manualUser by rememberRestoredValue("$p-user", "")
    var topic by rememberRestoredValue("$p-topic", "")
    var caption by rememberRestoredValue("$p-caption", "")
    var mediaUri by rememberRestoredValue("$p-media", "")
    var mediaType by rememberRestoredValue("$p-media-type", "")
    var plannedDate by rememberRestoredValue("$p-date", "")
    var plannedTime by rememberRestoredValue("$p-time", "")
    var note by rememberRestoredValue("$p-note", "")
    var aiResults by rememberRestoredValue("$p-ai", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)

    val parsed = remember(link, platform) { parseRepostUrl(platform, link) }
    val effectiveUser = normalizeHandle(manualUser)
        .ifBlank { parsed?.username.orEmpty() }
    val templates = remember(platform, effectiveUser, topic) {
        creditCaptionTemplates(platform, effectiveUser, topic)
    }
    val queue = remember(d.repostQueue, platform) {
        repostQueueFor(d.repostQueue, platform)
    }

    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val mime = runCatching { context.contentResolver.getType(uri) }
                    .getOrNull().orEmpty()
                mediaUri = uri.toString()
                mediaType = if (mime.startsWith("video")) "video" else "image"
            }
        }

    fun buildItem(status: String): RepostItem = RepostItem(
        id = newId(), platform = platform, sourceUrl = link.trim(),
        username = effectiveUser, postId = parsed?.postId.orEmpty(),
        kind = parsed?.kind.orEmpty(), caption = caption.trim(),
        mediaUri = mediaUri, mediaType = mediaType,
        plannedDate = plannedDate.trim(), plannedTime = plannedTime.trim(),
        note = note.trim(), status = status,
        createdAt = System.currentTimeMillis(),
        sharedAt = if (status == "shared") System.currentTimeMillis() else 0)

    fun saveItem(item: RepostItem) {
        update { data ->
            data.copy(
                repostQueue = listOf(item) + data.repostQueue,
                // Media + caption also land in Assets Library history.
                assets = upsertAssets(data.assets, listOf(newAsset(
                    label = ("@${item.username} repost").take(48)
                        .ifBlank { "$platform repost" },
                    uri = item.mediaUri, source = "$platform Reposter",
                    kind = "post", originId = "repost-${item.id}",
                    caption = item.caption,
                    mediaUris = listOf(item.mediaUri).filter { it.isNotBlank() }))))
        }
    }

    fun clearForm() {
        link = ""; manualUser = ""; topic = ""; caption = ""
        mediaUri = ""; mediaType = ""; plannedDate = ""; plannedTime = ""
        note = ""; aiResults = emptyList()
    }

    fun shareWithCredit(cap: String, uri: String, type: String): Boolean {
        if (cap.isNotBlank()) clipboard.setText(AnnotatedString(cap))
        val ok = shareRepost(context, platform, cap, uri, type)
        if (ok) toast("Caption copied — paste it in $platform if it isn't filled in")
        else toast("Could not open $platform or the share sheet")
        return ok
    }

    Screen("$platform Reposter", back) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Plan a repost with proper credit: paste the original link, " +
                "make a credit caption, attach your own copy of the media, " +
                "then share it into $platform.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            CardBox(Modifier.fillMaxWidth()) {
                Text("Please repost responsibly", fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, color = Ink)
                Spacer(Modifier.height(4.dp))
                Text("DigiRoom does not scrape or download media from $platform " +
                    "(that breaks platform rules/ToS). Only repost media you own " +
                    "or have the creator's permission to use, and always credit " +
                    "the original creator in the caption.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }

            SectionLabel("1 · Original post link")
            Field(link, { link = it },
                "Paste $platform ${if (platform == "Instagram") "reel/post" else "reel/post/video"} link",
                singleLine = false, minLines = 2)
            when {
                link.isBlank() -> {}
                parsed != null -> Text(
                    "Detected: " + listOfNotNull(
                        parsed.username.takeIf { it.isNotBlank() }?.let { "@$it" },
                        parsed.kind.takeIf { it.isNotBlank() }
                            ?.replaceFirstChar { it.uppercase() },
                        parsed.postId.takeIf { it.isNotBlank() }?.let { "ID $it" }
                    ).joinToString(" · "),
                    color = Muted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp))
                else -> Text("That doesn't look like a $platform link — check it, " +
                    "or type the creator's username below for the credit.",
                    color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
            Field(manualUser, { manualUser = it },
                "Creator username (auto from link, or type it)")
            Spacer(Modifier.height(10.dp))
            Field(topic, { topic = it }, "What is the post about? (optional)",
                singleLine = false, minLines = 2)

            SectionLabel("2 · Credit caption")
            Text("Templates — tap Use, then edit if you like. Every one credits " +
                "@${effectiveUser.ifBlank { "creator" }}.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(8.dp))
            templates.forEach { t ->
                CreditCaptionCard(t, onUse = { caption = it }, toast = toast)
            }
            Spacer(Modifier.height(6.dp))
            GenerateButton(d, busy, "Generate credit captions with AI", goWorkspace) {
                if (effectiveUser.isBlank()) {
                    toast("Paste the link or type the creator username first")
                    return@GenerateButton
                }
                busy = true
                run(repostCaptionPrompt(platform, effectiveUser, topic, link),
                    { text ->
                        val items = parseListItems(text)
                            .ifEmpty { listOf(text) }
                        aiResults = items.map { ensureCredit(it, effectiveUser) }
                    }) { busy = false }
            }
            if (aiResults.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                aiResults.forEach { t ->
                    CreditCaptionCard(t, onUse = { caption = it }, toast = toast)
                }
            }
            Spacer(Modifier.height(10.dp))
            Field(caption, { caption = it }, "Your caption (editable)",
                singleLine = false, minLines = 5)
            Spacer(Modifier.height(8.dp))
            PillButton("Copy caption", Modifier.fillMaxWidth(), dark = false) {
                if (caption.isBlank()) toast("Write or pick a caption first")
                else {
                    clipboard.setText(AnnotatedString(caption.trim()))
                    toast("Caption copied")
                }
            }

            SectionLabel("3 · Your media")
            Text("Attach the photo/video from your phone — only media you own " +
                "or have permission to repost.",
                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(8.dp))
            PillButton(if (mediaUri.isBlank()) "Choose photo / video"
                else "Change photo / video", Modifier.fillMaxWidth(), dark = false) {
                pickMedia.launch(arrayOf("image/*", "video/*"))
            }
            if (mediaUri.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    if (mediaType == "video") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PlayCircle, null, tint = Ink,
                                modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Video selected", fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp, color = Ink)
                                Text(Uri.parse(mediaUri).lastPathSegment.orEmpty(),
                                    color = Muted, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    } else {
                        AsyncImage(Uri.parse(mediaUri), "Selected photo",
                            Modifier.fillMaxWidth().height(220.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop)
                    }
                    Spacer(Modifier.height(10.dp))
                    PillButton("Remove media", Modifier.fillMaxWidth(), dark = false) {
                        mediaUri = ""; mediaType = ""
                    }
                }
            }

            SectionLabel("4 · Plan it")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(plannedDate, { plannedDate = it }, "Date (e.g. 2026-12-25)",
                    modifier = Modifier.weight(1f))
                Field(plannedTime, { plannedTime = it }, "Time (e.g. 7:00 PM)",
                    modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Field(note, { note = it }, "Note (optional)", singleLine = false, minLines = 2)
            Spacer(Modifier.height(12.dp))
            PillButton("Save to repost queue", Modifier.fillMaxWidth()) {
                when {
                    caption.isBlank() && mediaUri.isBlank() && link.isBlank() ->
                        toast("Add a link, caption or media first")
                    caption.isBlank() ->
                        toast("Add a credit caption first — always credit the creator")
                    else -> {
                        saveItem(buildItem("planned")); clearForm()
                        toast("Saved to queue as planned")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PillButton("Share to $platform now", Modifier.fillMaxWidth(), dark = false) {
                when {
                    caption.isBlank() ->
                        toast("Add a credit caption first — always credit the creator")
                    shareWithCredit(caption.trim(), mediaUri, mediaType) -> {
                        saveItem(buildItem("shared")); clearForm()
                    }
                }
            }

            SectionLabel("Repost queue")
            if (queue.isEmpty()) {
                Text("Nothing queued yet — saved reposts will appear here with " +
                    "their planned date and status.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            queue.forEach { item ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        if (item.mediaUri.isNotBlank() && item.mediaType != "video") {
                            AsyncImage(Uri.parse(item.mediaUri), "Repost media",
                                Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(10.dp))
                        } else if (item.mediaType == "video") {
                            Icon(Icons.Filled.PlayCircle, null, tint = Ink,
                                modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (item.username.isNotBlank()) "@${item.username}"
                                    else "$platform repost") +
                                    " · " + if (item.status == "shared") "Shared ✓"
                                        else "Planned",
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                color = Ink)
                            val plan = listOf(item.plannedDate, item.plannedTime)
                                .filter { it.isNotBlank() }.joinToString(" · ")
                            if (plan.isNotBlank())
                                Text("Planned: $plan", color = Muted, fontSize = 12.sp)
                            if (item.note.isNotBlank())
                                Text(item.note, color = Muted, fontSize = 12.sp)
                            if (item.sourceUrl.isNotBlank())
                                Text(item.sourceUrl, color = Muted, fontSize = 12.sp,
                                    maxLines = 1)
                        }
                        IconButton(onClick = {
                            update { data -> data.copy(repostQueue =
                                data.repostQueue.filter { it.id != item.id }) }
                            toast("Removed from queue")
                        }) { Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                    if (item.caption.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(item.caption, fontSize = 13.sp, lineHeight = 18.sp,
                            color = Ink)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Share", Modifier.weight(1f)) {
                            if (shareWithCredit(item.caption, item.mediaUri,
                                    item.mediaType)) {
                                update { data -> data.copy(repostQueue =
                                    markRepostShared(data.repostQueue, item.id,
                                        System.currentTimeMillis())) }
                            }
                        }
                        PillButton("Copy caption", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(item.caption))
                            toast("Caption copied")
                        }
                    }
                    if (item.sourceUrl.isNotBlank() || item.status == "shared") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (item.sourceUrl.isNotBlank())
                                PillButton("Open original", Modifier.weight(1f),
                                    dark = false) {
                                    try {
                                        context.startActivity(Intent(
                                            Intent.ACTION_VIEW, Uri.parse(item.sourceUrl)))
                                    } catch (_: Exception) {
                                        toast("Could not open the link")
                                    }
                                }
                            if (item.status == "shared")
                                PillButton("Mark planned", Modifier.weight(1f),
                                    dark = false) {
                                    update { data -> data.copy(repostQueue =
                                        data.repostQueue.map {
                                            if (it.id == item.id)
                                                it.copy(status = "planned", sharedAt = 0)
                                            else it }) }
                                }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
