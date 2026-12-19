package com.digitalroom.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// =====================================================================
// v0.9.1 "AI Tools" category. The old "AI Studio" tools were renamed/
// moved into this ONE category (tool ids unchanged, so favourites/pins
// survive); the tools below are new and deliberately do NOT duplicate
// Prompt Library (saved prompts), Video Script (short scene script),
// Image Studio Pro / Thumbnail Generator / Product Photo (they make
// images) — these produce prompts/scripts/personas as text. Script
// Writer is format-focused long-form/ad script, distinct from the
// short-form Video Script tool. All generation uses the user's default
// provider/model/key; no fake output, honest no-key / no-vision errors.
// Copying a result auto-saves a snippet; prompt outputs can also be
// saved into the Prompt Library.
// =====================================================================

// ---------- Pure prompt builders (unit-tested) ----------
private fun sections(vararg names: String): String =
    "Output EXACTLY these sections, each starting with its marker line:\n" +
        names.joinToString("\n") { "===$it===" }

fun imageToPromptPrompt(focus: String): String = """
    Look at the attached image and reverse-engineer the exact prompt that would
    recreate it in an AI image generator. Be precise about subject, pose,
    clothing/materials, setting, composition, camera angle/lens feel, lighting,
    colour palette, style/medium and mood. Do not identify any real person;
    describe people only in generic visual terms.
    ${if (focus.isNotBlank()) "User focus: $focus" else ""}
    ${sections("BREAKDOWN", "EXACT PROMPT", "MIDJOURNEY", "STABLE DIFFUSION",
        "FLUX", "DALL-E", "NEGATIVE PROMPT")}
    BREAKDOWN: labelled lines Subject / Setting / Composition / Camera /
    Lighting / Colours / Style / Mood.
    EXACT PROMPT: one detailed generation prompt paragraph.
    MIDJOURNEY: same prompt in Midjourney syntax with --ar matching the image
    and sensible --style/--v parameters.
    STABLE DIFFUSION: comma-tag prompt. FLUX: natural-language prompt.
    DALL-E: plain descriptive prompt. NEGATIVE PROMPT: comma list of what to avoid.
""".trimIndent()

fun promptWriterPrompt(idea: String, target: String, detail: String): String = """
    Turn this rough idea into a professional, ready-to-paste AI prompt for $target.
    Idea: $idea
    Detail level: $detail.
    ${sections("PRO PROMPT", "SHORT VERSION", "WHY IT WORKS", "VARIATIONS")}
    PRO PROMPT: the full enhanced prompt (subject, context, style, constraints,
    output format). SHORT VERSION: one-line version. WHY IT WORKS: 3 short
    bullets. VARIATIONS: 3 numbered alternative angles.
    Keep the user's real facts; never invent prices or claims.
""".trimIndent()

fun negativePromptPrompt(subject: String, generator: String, problems: String): String = """
    Write negative prompts for $generator. Subject being generated: $subject.
    Problems to avoid: ${problems.ifBlank { "the usual AI artefacts for this subject" }}.
    ${sections("NEGATIVE PROMPT", "STRONG VERSION", "LIGHT VERSION", "TIPS")}
    NEGATIVE PROMPT: one comma-separated list. STRONG VERSION: maximum artefact
    removal. LIGHT VERSION: minimal, keeps creativity. TIPS: 3 short usage tips
    (weighting/syntax for $generator where relevant).
""".trimIndent()

fun scriptWriterPrompt(topic: String, format: String, length: String): String = """
    Write a complete $format script. Topic/product: $topic. Target length: $length.
    This is a full production script, not a short scene outline.
    ${sections("TITLE OPTIONS", "COLD OPEN", "FULL SCRIPT", "B-ROLL AND VISUALS",
        "CTA AND END SCREEN")}
    TITLE OPTIONS: 5 numbered titles. COLD OPEN: first 15 seconds word-for-word.
    FULL SCRIPT: timestamped beats, spoken lines word-for-word, [visual] notes,
    pattern interrupts/retention hooks marked. B-ROLL AND VISUALS: shot list.
    CTA AND END SCREEN: closing lines + pinned comment text.
    Never invent prices, statistics or fake claims.
""".trimIndent()

fun seriesWriterPrompt(idea: String, episodes: String, platform: String): String = """
    Plan a $episodes-episode AI content series for $platform.
    Series idea: $idea
    ${sections("SERIES CONCEPT", "EPISODE PLAN", "EPISODE 1 SCRIPT",
        "HOOKS FOR EACH EPISODE", "POSTING PLAN")}
    SERIES CONCEPT: name options, promise, recurring format/structure, character
    or host. EPISODE PLAN: numbered episodes with title, hook and payoff, each
    ending on a reason to watch the next. EPISODE 1 SCRIPT: full short script.
    HOOKS FOR EACH EPISODE: first-3-seconds line per episode. POSTING PLAN:
    order, cadence, caption/CTA pattern.
""".trimIndent()

fun characterSheetPrompt(character: String, style: String): String = """
    Create a consistent character sheet prompt set so this character looks the
    SAME in every AI image/video generation. Character: $character
    Art style: $style.
    ${sections("CHARACTER LOCK", "MASTER PROMPT", "TURNAROUND SHEET PROMPT",
        "EXPRESSION SHEET PROMPT", "SCENE PROMPTS", "NEGATIVE PROMPT")}
    CHARACTER LOCK: fixed traits that must never change (face, hair, outfit,
    colours, proportions, signature item) as a reusable text block.
    MASTER PROMPT: one prompt incl. the lock. TURNAROUND/EXPRESSION prompts:
    sheet layouts. SCENE PROMPTS: 4 numbered prompts reusing the lock verbatim.
    NEGATIVE PROMPT: traits that would break consistency.
""".trimIndent()

fun storyboardPrompt(story: String, shots: String, style: String): String = """
    Turn this story/idea into a visual storyboard of $shots shots. Style: $style.
    Story: $story
    ${sections("STORYBOARD", "IMAGE PROMPTS", "VIDEO PROMPTS", "VOICEOVER")}
    STORYBOARD: numbered shots — shot size, camera angle/movement, action,
    dialogue/VO, duration. IMAGE PROMPTS: one numbered image-generation prompt
    per shot, same characters/style wording repeated for consistency.
    VIDEO PROMPTS: one numbered image-to-video motion prompt per shot.
    VOICEOVER: the full narration text only.
""".trimIndent()

fun logoPromptPrompt(brand: String, style: String, colours: String): String = """
    Write AI logo-generation prompts. Brand/business: $brand
    Style: $style. Colours: ${colours.ifBlank { "suggest a palette" }}.
    ${sections("LOGO PROMPTS", "ICON ONLY", "NEGATIVE PROMPT", "DESIGN NOTES")}
    LOGO PROMPTS: 4 numbered prompts (different concepts: symbol, lettermark,
    mascot/badge, minimal) — each asking for flat vector style, plain
    background, no mockup, no photo. ICON ONLY: app-icon version prompt.
    NEGATIVE PROMPT: what to avoid (gradients if flat, text errors, mockups…).
    DESIGN NOTES: palette hex suggestions, typography direction, usage tips.
    Warn in DESIGN NOTES that AI text in logos often misspells — check letters.
""".trimIndent()

fun thumbnailPromptPrompt(video: String, style: String): String = """
    Write image-generation prompts for a YouTube thumbnail (16:9). This is
    prompt text only, not the thumbnail itself. Video: $video
    Style: $style.
    ${sections("THUMBNAIL PROMPTS", "TEXT ON THUMBNAIL", "NEGATIVE PROMPT")}
    THUMBNAIL PROMPTS: 4 numbered prompts — one clear focal subject, exaggerated
    emotion/action, high contrast, rule-of-thirds, empty space for text,
    readable at small size. TEXT ON THUMBNAIL: 5 numbered options, max 4 words
    each, different from the title. NEGATIVE PROMPT: clutter/blur/small text.
""".trimIndent()

fun productPhotoPromptPrompt(product: String, scene: String, style: String): String = """
    Write AI product-photo prompts (prompt text only). Product: $product
    Scene/setting: $scene. Style: $style.
    ${sections("HERO SHOT PROMPT", "LIFESTYLE PROMPT", "DETAIL PROMPT",
        "NEGATIVE PROMPT", "SHOOT NOTES")}
    Each prompt: product placement, surface, props (minimal), lighting
    (softbox/window/golden hour), camera angle, background, colour palette,
    commercial advertising quality, space for text where useful.
    SHOOT NOTES: aspect ratios for shop/social + consistency tips.
    Never invent product features or claims.
""".trimIndent()

fun aiVideoPromptPrompt(idea: String, generator: String, duration: String): String = """
    Write AI video-generation prompts for $generator. Idea: $idea
    Duration: $duration.
    ${sections("MAIN PROMPT", "SHOT BY SHOT", "CAMERA AND MOTION",
        "NEGATIVE PROMPT", "SETTINGS TIPS")}
    MAIN PROMPT: one copy-paste prompt in $generator style (subject, action,
    environment, lighting, camera movement, mood). SHOT BY SHOT: numbered
    prompts if the idea needs cuts. CAMERA AND MOTION: movement vocabulary used.
    NEGATIVE PROMPT: morphing, extra limbs, flicker, watermark etc.
    SETTINGS TIPS: aspect ratio/duration/motion-strength guidance for $generator.
""".trimIndent()

fun voiceoverScriptPrompt(topic: String, tone: String, length: String): String = """
    Write a voiceover-only script (words to be spoken/recorded or fed to TTS).
    Topic/product: $topic. Tone: $tone. Length: $length.
    ${sections("VOICEOVER SCRIPT", "SHORT VERSION", "DELIVERY NOTES")}
    VOICEOVER SCRIPT: spoken text only, short sentences, natural pauses marked
    with line breaks, numbers written as spoken. SHORT VERSION: half length.
    DELIVERY NOTES: pace, emphasis words, where to pause/breathe.
    Never invent prices or fake claims.
""".trimIndent()

fun promptTranslatorPrompt(idea: String, target: String): String = """
    The user wrote an idea in Nepali / Romanized Nepali / mixed language.
    Convert it into a strong English AI prompt for $target, keeping every
    detail and the original intent. Idea: $idea
    ${sections("ENGLISH PROMPT", "LITERAL TRANSLATION", "DETAILS KEPT")}
    ENGLISH PROMPT: ready-to-paste prompt (add helpful style/format detail only
    where it does not change the idea). LITERAL TRANSLATION: plain English
    translation of the idea. DETAILS KEPT: short list proving nothing was lost;
    flag anything ambiguous instead of guessing.
""".trimIndent()

fun systemPromptPrompt(role: String, rules: String): String = """
    Build a production-ready system prompt for an AI assistant.
    Role/purpose: $role
    Must-follow rules from the user: ${rules.ifBlank { "none given — use sensible defaults" }}
    ${sections("SYSTEM PROMPT", "SHORT VERSION", "TEST PROMPTS")}
    SYSTEM PROMPT: role, expertise, tone, step-by-step behaviour, output format,
    guardrails (what to refuse/avoid), how to handle missing info, examples
    placeholders. SHORT VERSION: compact version for small context windows.
    TEST PROMPTS: 4 numbered prompts to verify it behaves.
""".trimIndent()

fun photoRestorationPrompt(photo: String, damage: String, target: String): String = """
    Write prompts to restore/enhance an old or damaged photo with AI.
    Photo: $photo. Damage/problems: ${damage.ifBlank { "faded, scratches, low resolution" }}.
    Target use: $target.
    ${sections("RESTORATION PROMPT", "COLORIZE PROMPT", "UPSCALE PROMPT",
        "NEGATIVE PROMPT", "STEPS")}
    RESTORATION PROMPT: repair scratches/tears/fading, keep faces and identity
    EXACTLY the same, keep original composition and era clothing.
    COLORIZE PROMPT: natural period-accurate colours. UPSCALE PROMPT: sharpness
    and detail without changing features. NEGATIVE PROMPT: changed face, new
    people, modern objects, cartoon, over-smoothing. STEPS: order to apply
    (scan/crop, restore, colorize, upscale) + settings tips.
    Warn: always keep the original scan; AI can alter faces — compare carefully.
""".trimIndent()

fun chatbotPersonaPrompt(business: String, tone: String, language: String): String = """
    Build a chatbot persona for: $business
    Tone: $tone. Language: $language.
    ${sections("PERSONA PROMPT", "GREETING AND REPLIES", "FAQ ANSWERS",
        "HANDOFF RULES")}
    PERSONA PROMPT: copy-paste system prompt (name, personality, knowledge
    limits, never invent prices/stock, ask clarifying questions).
    GREETING AND REPLIES: greeting + 5 sample replies in character.
    FAQ ANSWERS: 6 likely customer questions with in-character answers using
    [brackets] for facts the owner must fill. HANDOFF RULES: when to pass to a
    human and the exact handoff message.
""".trimIndent()

// ---------- Tool definitions ----------
class AiToolDef(
    val id: String, val title: String, val icon: ImageVector,
    val keywords: String, val intro: String, val generateLabel: String,
    val inputLabel: String, val secondaryLabel: String? = null,
    val optionGroups: List<Pair<String, List<String>>> = emptyList(),
    val samples: List<Pair<String, String>>,
    val saveToPrompts: Boolean = true,
    val build: (input: String, secondary: String, opts: List<String>) -> String
)

val AiToolDefs: List<AiToolDef> = listOf(
    AiToolDef("prompt-writer", "Prompt Writer", Icons.Filled.AutoFixHigh,
        "prompt writer enhancer improve idea pro prompt engineering",
        "Rough idea → professional ready-to-paste prompt, with short version and variations.",
        "Write pro prompt", "Your rough idea",
        optionGroups = listOf(
            "For" to listOf("Image generation", "ChatGPT / Claude", "Video generation", "Writing", "Coding"),
            "Detail" to listOf("Detailed", "Balanced", "Minimal")),
        samples = listOf(
            "Cafe poster" to "poster for my cafe, coffee cup, monsoon rain window, cozy",
            "Product ad" to "ad for handmade soap, natural, women 25-40, instagram",
            "Blog help" to "help me write blog about trekking in Nepal for beginners")
    ) { i, _, o -> promptWriterPrompt(i, o[0], o[1]) },
    AiToolDef("negative-prompt", "Negative Prompt", Icons.Filled.Block,
        "negative prompt stable diffusion sd avoid blurry extra fingers",
        "Negative prompts that remove AI artefacts — strong and light versions.",
        "Generate negative prompt", "What are you generating?",
        secondaryLabel = "Problems to avoid (optional)",
        optionGroups = listOf("Generator" to
            listOf("Stable Diffusion", "Midjourney", "Flux", "Leonardo", "General")),
        samples = listOf(
            "Portrait" to "realistic portrait of a woman in a cafe",
            "Product" to "product photo of sneakers on white background",
            "Anime" to "anime girl character, full body")
    ) { i, s, o -> negativePromptPrompt(i, o[0], s) },
    AiToolDef("script-writer", "Script Writer", Icons.Filled.Description,
        "script writer youtube long video ad commercial full script voiceover b-roll",
        "Full production script for YouTube, ads and reels — timestamps, B-roll, CTA. (Short scene scripts live in Video Script.)",
        "Write full script", "Topic / product",
        optionGroups = listOf(
            "Format" to listOf("YouTube video", "Ad (30-60s)", "Reel / TikTok", "Explainer"),
            "Length" to listOf("60 seconds", "3 minutes", "8 minutes", "15 minutes")),
        samples = listOf(
            "Shop ad" to "30 second ad for my clothing shop in Kathmandu, Dashain offer",
            "YouTube" to "how I started a cafe with small budget, mistakes and lessons",
            "Explainer" to "explain QR payment for small shop owners in Nepal"),
        saveToPrompts = false
    ) { i, _, o -> scriptWriterPrompt(i, o[0], o[1]) },
    AiToolDef("series-writer", "AI Series Writer", Icons.Filled.PlaylistPlay,
        "series writer episodes ai series plan story episodes reel series",
        "Episode series plan + hooks + full episode 1 script that keeps viewers coming back.",
        "Plan my series", "Series idea",
        optionGroups = listOf(
            "Episodes" to listOf("5", "7", "10", "15", "30"),
            "Platform" to listOf("TikTok / Reels", "YouTube Shorts", "YouTube", "Facebook")),
        samples = listOf(
            "Cafe story" to "small cafe owner solves one customer problem every episode",
            "History" to "untold stories from Nepal history in 60 seconds",
            "Business" to "30 days of marketing tips for small shops"),
        saveToPrompts = false
    ) { i, _, o -> seriesWriterPrompt(i, o[0], o[1]) },
    AiToolDef("character-sheet", "Character Sheet", Icons.Filled.Face,
        "character sheet consistent character prompt turnaround expression mascot",
        "Character lock + turnaround/expression/scene prompts so your character stays identical everywhere.",
        "Build character sheet", "Describe your character",
        optionGroups = listOf("Style" to
            listOf("3D Pixar style", "Anime", "Realistic", "Flat illustration", "Clay / stop-motion")),
        samples = listOf(
            "Mascot" to "cute red panda mascot, green hoodie, round glasses, holding a coffee cup",
            "Girl character" to "Nepali girl, 22, long black braid, red kurta, gold jhumka earrings",
            "Robot" to "small white robot with blue eyes and a yellow scarf")
    ) { i, _, o -> characterSheetPrompt(i, o[0]) },
    AiToolDef("storyboard", "Storyboard", Icons.Filled.GridView,
        "storyboard shots scenes image prompts video prompts film ad",
        "Story → numbered shots with matching image prompts, video prompts and voiceover.",
        "Build storyboard", "Your story / ad idea",
        optionGroups = listOf(
            "Shots" to listOf("4", "6", "8", "12"),
            "Style" to listOf("Cinematic realistic", "3D animation", "Anime", "Flat illustration")),
        samples = listOf(
            "Tea ad" to "old man tastes tea, remembers his youth in the hills, smiles at granddaughter",
            "App ad" to "busy shop owner drowning in paper bills, app makes it one tap, relaxes",
            "Short film" to "a street dog follows a girl to school every day and waits at the gate"),
        saveToPrompts = false
    ) { i, _, o -> storyboardPrompt(i, o[0], o[1]) },
    AiToolDef("logo-prompt", "Logo Prompt", Icons.Filled.BrandingWatermark,
        "logo prompt maker brand icon vector emblem",
        "Logo generation prompts in 4 concepts + icon version and design notes.",
        "Write logo prompts", "Brand / business + what it does",
        secondaryLabel = "Colours (optional)",
        optionGroups = listOf("Style" to
            listOf("Minimal flat", "Mascot", "Vintage badge", "Luxury", "Playful")),
        samples = listOf(
            "Cafe" to "Himal Brew — coffee cafe in Pokhara, mountain theme",
            "Salon" to "Glow Studio — beauty salon for women",
            "Tech" to "SajiloSoft — software for small shops in Nepal")
    ) { i, s, o -> logoPromptPrompt(i, o[0], s) },
    AiToolDef("thumbnail-prompt", "Thumbnail Prompt", Icons.Filled.SmartDisplay,
        "thumbnail prompt youtube ctr click title text prompt only",
        "Thumbnail image prompts + 4-word text options. Prompt text only — Thumbnail tool makes the image.",
        "Write thumbnail prompts", "Video title / topic",
        optionGroups = listOf("Style" to
            listOf("Shocked face", "Before / after", "Big object", "Clean minimal", "Versus")),
        samples = listOf(
            "Money video" to "I tried selling on Daraz for 30 days — results",
            "Travel" to "Kathmandu to Pokhara on Rs 1000 challenge",
            "Tutorial" to "edit reels like a pro on your phone, free")
    ) { i, _, o -> thumbnailPromptPrompt(i, o[0]) },
    AiToolDef("product-photo-prompt", "Product Photo Prompt", Icons.Filled.ShoppingBag,
        "product photo prompt ecommerce hero lifestyle shot prompt",
        "Hero, lifestyle and detail product-shot prompts. Prompt text only — Product Photo enhances real photos.",
        "Write product prompts", "Product",
        secondaryLabel = "Scene / setting (optional)",
        optionGroups = listOf("Style" to
            listOf("Studio clean", "Lifestyle", "Luxury dark", "Natural / eco", "Festival")),
        samples = listOf(
            "Soap" to "handmade herbal soap bar, beige, dried flowers on top",
            "Shoes" to "white running shoes with red sole",
            "Honey" to "glass jar of wild honey with wooden dipper")
    ) { i, s, o -> productPhotoPromptPrompt(i, s.ifBlank { "clean studio background" }, o[0]) },
    AiToolDef("ai-video-prompt", "AI Video Prompt", Icons.Filled.Videocam,
        "ai video prompt runway kling pika luma veo text to video motion",
        "Text-to-video prompts in Runway / Kling / Pika style, with camera and negative prompts.",
        "Write video prompt", "Video idea",
        optionGroups = listOf(
            "Generator" to listOf("Runway", "Kling", "Pika", "Luma", "Veo", "General"),
            "Duration" to listOf("5 seconds", "10 seconds", "15 seconds")),
        samples = listOf(
            "Drone shot" to "drone flying over Pokhara lake at sunrise, boats below",
            "Product" to "coffee pouring into cup in slow motion, steam rising",
            "Character" to "red panda mascot dancing in a cafe, funny")
    ) { i, _, o -> aiVideoPromptPrompt(i, o[0], o[1]) },
    AiToolDef("voiceover-script", "Voiceover Script", Icons.Filled.RecordVoiceOver,
        "voiceover script vo narration tts spoken ad reel",
        "Spoken-words-only script for recording or TTS, with delivery notes.",
        "Write voiceover", "Topic / product",
        optionGroups = listOf(
            "Tone" to listOf("Friendly", "Energetic sales", "Calm premium", "Funny", "Emotional"),
            "Length" to listOf("15 seconds", "30 seconds", "60 seconds", "2 minutes")),
        samples = listOf(
            "Shop offer" to "Dashain sale at my clothing shop, up to 40% off, this week only",
            "App" to "introducing an app that tracks shop expenses in one tap",
            "Restaurant" to "new momo place in Thamel, handmade daily"),
        saveToPrompts = false
    ) { i, _, o -> voiceoverScriptPrompt(i, o[0], o[1]) },
    AiToolDef("prompt-translator", "Prompt Translator", Icons.Filled.Translate,
        "prompt translator nepali romanized english prompt convert",
        "Nepali / Romanized Nepali idea → strong English AI prompt, nothing lost.",
        "Translate to prompt", "Timro idea (Nepali / Romanized / mixed)",
        optionGroups = listOf("For" to
            listOf("Image generation", "ChatGPT / Claude", "Video generation", "Writing")),
        samples = listOf(
            "Photo idea" to "mero pasal ko agadi ubhiyeko manche, bihan ko gham, cinematic photo jasto",
            "Poster" to "Dashain ko lagi kapada pasal ko poster, rato ra suntala rang, khusi manche haru",
            "Story" to "ekjana budha manche ra usko kukur ko maya lagdo katha lekha")
    ) { i, _, o -> promptTranslatorPrompt(i, o[0]) },
    AiToolDef("system-prompt", "System Prompt Builder", Icons.Filled.Terminal,
        "system prompt builder assistant instructions custom gpt",
        "Production system prompt for your AI assistant + short version + test prompts.",
        "Build system prompt", "Assistant role / purpose",
        secondaryLabel = "Must-follow rules (optional)",
        samples = listOf(
            "Sales assistant" to "sales assistant for a clothing shop, answers price/size questions, pushes to order on WhatsApp",
            "Tutor" to "maths tutor for class 10 students in Nepal, simple language, step by step",
            "Writer" to "blog writer that follows SEO rules and never uses difficult words")
    ) { i, s, _ -> systemPromptPrompt(i, s) },
    AiToolDef("photo-restoration", "Photo Restoration Prompt", Icons.Filled.Restore,
        "photo restoration prompt old photo repair colorize upscale damaged restore",
        "Restore/colorize/upscale prompts for old damaged photos — identity kept exact.",
        "Write restoration prompts", "Describe the photo",
        secondaryLabel = "Damage / problems (optional)",
        optionGroups = listOf("Target" to
            listOf("Family album print", "Social media post", "Framed portrait", "ID / document")),
        samples = listOf(
            "Grandparents" to "black and white wedding photo of grandparents, 1970s, studio portrait",
            "Childhood" to "faded colour photo of kids outside old house, torn corner",
            "Document" to "old citizenship photo, low resolution, creases")
    ) { i, s, o -> photoRestorationPrompt(i, s, o[0]) },
    AiToolDef("chatbot-persona", "Chatbot Persona", Icons.Filled.SmartToy,
        "chatbot persona builder customer support whatsapp bot character",
        "Chatbot persona prompt + greetings, FAQ answers and human handoff rules.",
        "Build persona", "Business / bot purpose",
        optionGroups = listOf(
            "Tone" to listOf("Friendly", "Professional", "Funny", "Premium"),
            "Language" to listOf("Romanized Nepali + English", "English", "Nepali", "Mixed")),
        samples = listOf(
            "Clothing shop" to "online clothing shop on Instagram, orders via DM, delivery all over Nepal",
            "Restaurant" to "momo restaurant, table booking and menu questions",
            "Salon" to "beauty salon, appointment booking and price questions")
    ) { i, _, o -> chatbotPersonaPrompt(i, o[0], o[1]) }
)

fun aiToolDef(id: String): AiToolDef? = AiToolDefs.firstOrNull { it.id == id }

/** Registry entries for the AI Tools category (searchable/pinnable/heart). */
val AiToolsRegistry: List<ToolDef> = listOf(
    ToolDef("image-to-prompt", "Image to Prompt", Icons.Filled.ImageSearch,
        "AI Tools", "image to prompt reverse prompt photo describe midjourney stable diffusion flux dall-e vision",
        Sub.AiTool("image-to-prompt"))
) + AiToolDefs.map { def ->
    ToolDef(def.id, def.title, def.icon, "AI Tools", def.keywords, Sub.AiTool(def.id))
}

// ---------- Screens ----------
@Composable
fun AiToolScreen(toolId: String, d: AppData, update: ((AppData) -> AppData) -> Unit,
                 back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    if (toolId == "image-to-prompt") {
        ImageToPromptScreen(d, update, back, goWorkspace, toast); return
    }
    val def = aiToolDef(toolId)
    if (def == null) { Screen("AI Tool", back) { Text("Tool not found.", color = Muted) }; return }
    key(def.id) { AiToolDefScreen(def, d, update, back, goWorkspace, toast) }
}

@Composable
private fun AiToolDefScreen(def: AiToolDef, d: AppData,
                            update: ((AppData) -> AppData) -> Unit,
                            back: () -> Unit, goWorkspace: () -> Unit,
                            toast: (String) -> Unit) {
    var input by rememberRestoredValue("aitool-${def.id}-input", "")
    var secondary by rememberRestoredValue("aitool-${def.id}-secondary", "")
    val opts = def.optionGroups.map { (label, options) ->
        var v by rememberRestoredValue("aitool-${def.id}-$label", options.first())
        Triple(label, options, v to { nv: String -> v = nv })
    }
    var sections by rememberRestoredValue(
        "aitool-${def.id}-results", emptyList<Pair<String, String>>())
    var busy by remember { mutableStateOf(false) }
    val run = rememberAiRunner(d, toast)
    val saveToLibrary: ((String) -> Unit)? = if (def.saveToPrompts) { text ->
        update { data -> data.copy(prompts = listOf(PromptItem(newId(),
            "${def.title} result", "AI Tools", text.trim(), false,
            System.currentTimeMillis())) + data.prompts) }
        toast("Saved to Prompt Library")
    } else null
    Screen(def.title, onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("aitool-${def.id}")) {
            item(key = "aitool-header-${def.id}", contentType = "header") {
                Text(def.intro, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                SectionLabel("Try a sample")
                ChipRow(def.samples.map { it.first }, "") { title ->
                    def.samples.firstOrNull { it.first == title }?.let { input = it.second }
                }
                Spacer(Modifier.height(12.dp))
                Field(input, { input = it }, def.inputLabel, singleLine = false, minLines = 3)
                def.secondaryLabel?.let { label ->
                    Spacer(Modifier.height(10.dp))
                    Field(secondary, { secondary = it }, label, singleLine = false, minLines = 2)
                }
                opts.forEach { (label, options, state) ->
                    SectionLabel(label)
                    ChipRow(options, state.first) { state.second(it) }
                }
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, def.generateLabel, goWorkspace) {
                    if (input.isBlank()) { toast("Write your idea first, or tap a sample"); return@GenerateButton }
                    busy = true
                    run(def.build(input.trim(), secondary.trim(), opts.map { it.third.first }),
                        { text ->
                            sections = parseSections(text).ifEmpty { listOf("Result" to text) }
                        }) { busy = false }
                }
                if (sections.isNotEmpty())
                    SectionLabel("Results — copying saves automatically")
            }
            itemsIndexed(sections, key = { i, (name, _) -> "aitool-section-$i-$name" },
                contentType = { _, _ -> "result-section" }) { _, (name, body) ->
                SectionLabel(name.lowercase().replaceFirstChar { it.uppercase() })
                ResultCard(body, "aitool-${def.id}", "${def.title} · $name",
                    update, toast, saveToLibrary, "Save to Prompts")
            }
            savedSnippetItems("aitool-${def.id}", d, update, toast,
                saveToLibrary, "Save to Prompts")
            item(key = "aitool-bottom-${def.id}", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Downscale + JPEG-encode a picked image for a vision call (max 1024px). */
fun encodeImageForVision(context: Context, uri: Uri): Pair<String, String>? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
    val bmp = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null,
            BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP) to "image/jpeg"
} catch (_: Exception) { null }

@Composable
fun ImageToPromptScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                        back: () -> Unit, goWorkspace: () -> Unit,
                        toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoUri by rememberRestoredValue("image-to-prompt-uri", "")
    var focus by rememberRestoredValue("image-to-prompt-focus", "")
    var sections by rememberRestoredValue(
        "image-to-prompt-results", emptyList<Pair<String, String>>())
    var busy by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { photoUri = it.toString() }
    val saveToLibrary: (String) -> Unit = { text ->
        update { data -> data.copy(prompts = listOf(PromptItem(newId(),
            "Image to Prompt result", "AI Tools", text.trim(), false,
            System.currentTimeMillis())) + data.prompts) }
        toast("Saved to Prompt Library")
    }
    Screen("Image to Prompt", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("image-to-prompt")) {
            item(key = "image-to-prompt-header", contentType = "header") {
                Text("Upload a photo — get the exact prompt to recreate it, with " +
                    "style/camera/lighting breakdown and Midjourney / Stable " +
                    "Diffusion / Flux / DALL-E variants. Uses your default " +
                    "provider's vision model; the photo is sent only to that provider.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton(if (photoUri.isBlank()) "Choose photo" else "Change photo",
                    Modifier.fillMaxWidth(), dark = photoUri.isBlank()) { pick() }
                if (photoUri.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    AsyncImage(Uri.parse(photoUri), "Chosen photo",
                        Modifier.fillMaxWidth().height(260.dp),
                        contentScale = ContentScale.Crop)
                }
                Spacer(Modifier.height(12.dp))
                Field(focus, { focus = it }, "Focus (optional: e.g. copy the lighting only)",
                    singleLine = false, minLines = 2)
                Spacer(Modifier.height(14.dp))
                GenerateButton(d, busy, "Get exact prompt", goWorkspace) {
                    if (photoUri.isBlank()) { toast("Choose a photo first"); return@GenerateButton }
                    busy = true
                    val provider = d.defaultTextProvider
                    scope.launch {
                        val encoded = withContext(Dispatchers.IO) {
                            encodeImageForVision(context, Uri.parse(photoUri)) }
                        if (encoded == null) {
                            toast("Could not read that photo — try another image")
                            busy = false; return@launch
                        }
                        when (val r = Ai.describeImage(provider,
                            d.apiKeys[provider] ?: "",
                            d.selectedModels[provider] ?: "",
                            imageToPromptPrompt(focus.trim()) + brandVoiceContext(d),
                            encoded.first, encoded.second)) {
                            is Ai.Result.Ok ->
                                sections = parseSections(r.value)
                                    .ifEmpty { listOf("Result" to r.value) }
                            is Ai.Result.Err -> toast(r.message)
                        }
                        busy = false
                    }
                }
                if (sections.isNotEmpty())
                    SectionLabel("Results — copying saves automatically")
            }
            itemsIndexed(sections, key = { i, (name, _) -> "itp-section-$i-$name" },
                contentType = { _, _ -> "result-section" }) { _, (name, body) ->
                SectionLabel(name.lowercase().replaceFirstChar { it.uppercase() })
                ResultCard(body, "aitool-image-to-prompt", "Image to Prompt · $name",
                    update, toast, saveToLibrary, "Save to Prompts")
            }
            savedSnippetItems("aitool-image-to-prompt", d, update, toast,
                saveToLibrary, "Save to Prompts")
            item(key = "image-to-prompt-bottom", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
