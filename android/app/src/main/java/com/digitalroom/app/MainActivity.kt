package com.digitalroom.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Design system: TRUE MINIMAL white/black in Light; near-black surfaces
 * with off-white text in Dark (v0.9.1). Theme mode Light/Dark/System is
 * chosen in Workspace → Appearance and persisted in AppData.themeMode.
 */
// Theme tokens (v0.9.1 Light/Dark/System — see Theme.kt). Getters over
// AppDarkState so all token-using UI re-themes live; reading them in
// composition subscribes to the state.
val Accent: Color get() = if (AppDarkState.value) DarkInk else LightInk
val OnAccent: Color get() = if (AppDarkState.value) Color(0xFF111111) else Color.White
val AccentSoft: Color get() = if (AppDarkState.value) DarkAccentSoft else LightAccentSoft
val TrueBlack: Color get() = if (AppDarkState.value) DarkInk else LightInk
val Charcoal: Color get() = if (AppDarkState.value) DarkCard else Color.White
val CharcoalSoft: Color get() = if (AppDarkState.value) DarkSoft else LightAccentSoft
val Ink: Color get() = if (AppDarkState.value) DarkInk else LightInk
val Paper: Color get() = if (AppDarkState.value) DarkPaper else LightPaper
val Card: Color get() = if (AppDarkState.value) DarkCard else LightCard
val Soft: Color get() = if (AppDarkState.value) DarkSoft else LightSoft
val Hairline: Color get() = if (AppDarkState.value) DarkHairline else LightHairline
val Muted: Color get() = if (AppDarkState.value) DarkMuted else LightMuted
val MutedOnBlack: Color get() = if (AppDarkState.value) DarkMuted else LightMuted
val Green: Color get() = if (AppDarkState.value) Color(0xFF4ADE80) else Color(0xFF15803D)

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_400, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_500, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_600, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_700, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans_800, FontWeight.ExtraBold)
)

val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp, letterSpacing = (-0.2).sp),
    titleSmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 15.sp),
    labelSmall = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 14.sp)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp), large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Request the highest refresh-rate display mode (up to 120Hz+) so
        // spring animations are not capped at 60Hz on capable panels.
        try {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay
            val current = display.mode
            val best = display.supportedModes
                .filter { it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (best != null && best.refreshRate > current.refreshRate) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = best.modeId
                }
                AppLog.log("Display: requested ${best.refreshRate.toInt()}Hz mode")
            }
        } catch (e: Exception) {
            AppLog.log("Display mode request failed: ${e.message}")
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            AppLog.log("Crash on ${thread.name}: ${error.javaClass.simpleName}: ${error.message}")
            previous?.uncaughtException(thread, error)
        }
        AppLog.log("App started (v${BuildConfig.VERSION_NAME})")
        setContent { DigitalRoomApp() }
    }
}

/** Back behaviour: pop one sub-screen, else tab -> Home, else exit (no handler). */
fun navBackAction(stackEmpty: Boolean, isHomeTab: Boolean): String = when {
    !stackEmpty -> "pop"
    !isHomeTab -> "home"
    else -> "exit"
}

/**
 * Scroll positions hoisted to the app root, keyed per screen. Tab/sub-screen
 * content is disposed while a tool is open, so a screen-local
 * rememberLazyListState() resets to the top on back. Keeping the states here
 * (root stays composed) restores exactly where the user left each list —
 * Home/Create/Calendar/Assets/Workspace and every tool's saved section.
 */
class ScrollStateStore {
    val lazyLists = mutableMapOf<String, LazyListState>()
    val grids = mutableMapOf<String, LazyGridState>()
    val values = mutableMapOf<String, MutableState<*>>()
}
val LocalScrollStates = compositionLocalOf<ScrollStateStore> {
    error("LocalScrollStates not provided")
}
@Composable fun rememberRestoredLazyListState(key: String): LazyListState {
    val store = LocalScrollStates.current
    return remember(key) { store.lazyLists.getOrPut(key) { LazyListState() } }
}
@Composable fun rememberRestoredGridState(key: String): LazyGridState {
    val store = LocalScrollStates.current
    return remember(key) { store.grids.getOrPut(key) { LazyGridState() } }
}
/** Small UI state (search text, calendar view) kept with the scroll store so
 *  a restored scroll offset still matches the list the user left. */
@Composable fun <T> rememberRestoredValue(key: String, initial: T): MutableState<T> {
    val store = LocalScrollStates.current
    @Suppress("UNCHECKED_CAST")
    return remember(key) {
        store.values.getOrPut(key) { mutableStateOf(initial) } as MutableState<T>
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home), Create("Create", Icons.Filled.AddCircle),
    Calendar("Calendar", Icons.Filled.DateRange), Assets("Assets", Icons.Filled.PhotoLibrary),
    Workspace("Workspace", Icons.Filled.Person)
}

/** Bottom-nav string-table key per tab (Tab.label stays the English key). */
fun tabStrKey(tab: Tab): String = when (tab) {
    Tab.Home -> "home"; Tab.Create -> "create"; Tab.Calendar -> "calendar"
    Tab.Assets -> "assets"; Tab.Workspace -> "workspace"
}

sealed interface Sub {
    data class Editor(val draftId: String?) : Sub
    data object BlogNew : Sub
    data object Rules : Sub
    data class TemplateEdit(val id: String) : Sub
    data object Templates : Sub
    data object Websites : Sub
    data class WpEdit(val id: String?) : Sub
    data object Fashion : Sub
    data class ImageStudio(val mode: String = "Generate") : Sub
    data object Campaign : Sub
    data class Composer(val postId: String?, val prefillCaption: String = "",
                        val prefillMediaUri: String = "",
                        val prefillMediaUris: List<String> = emptyList()) : Sub
    data object Approvals : Sub
    data object Seo : Sub
    data object Analytics : Sub
    data object Brands : Sub
    data object Automation : Sub
    data object Hashtag : Sub
    data object CaptionGen : Sub
    data object Repurpose : Sub
    data object Hooks : Sub
    data object Replies : Sub
    data object DmScripts : Sub
    data object AdCopy : Sub
    data object EmailWriter : Sub
    data object WhatsAppWriter : Sub
    data object PromptLibrary : Sub
    data object VideoScript : Sub
    data object BulkSchedule : Sub
    data object Trends : Sub
    data object Keywords : Sub
    data object LandingPage : Sub
    data object UtmLinks : Sub
    data object Competitors : Sub
    data object Reports : Sub
    data object Invoices : Sub
    data object BgRemover : Sub
    data object Arena : Sub
    data object Voice : Sub
    data object Logs : Sub
    data class PdfTool(val toolId: String) : Sub
    data class CalcTool(val toolId: String) : Sub
    data class DocTool(val toolId: String) : Sub // change #17 document/Nepal tools
    data class ExtraTool(val toolId: String) : Sub // change #18 marketing/social/job/productivity
    data object CvMaker : Sub
    data object CoverLetter : Sub
    data object InterviewPrep : Sub
    data object JobTracker : Sub
    data object LinkedIn : Sub
    data object Resignation : Sub
    data object Salary : Sub
    data object NoticePeriod : Sub
    data object Experience : Sub
    data object PlagiarismChecker : Sub
    data object UrlShortener : Sub
    data class AiTool(val toolId: String) : Sub // v0.9.1 AI Tools category
    data class Tool091(val toolId: String) : Sub // v0.9.1 Design + extra tools
}

// ---------- Favourite this tool (heart in the tool header) ----------
// Every tool/module screen shares the Screen() header; DigitalRoomApp
// provides the current destination's favourite action through this local,
// so the heart appears at the top of each tool with no per-screen wiring.
// Detail screens (template/website edit, logs) and settings (Workspace)
// get no heart. State is AppData.pinnedTools — the same list Home shows
// and Create long-press toggles.
class FavouriteToolAction(val tool: ToolDef, val isFavourite: Boolean, val toggle: () -> Unit)
val LocalFavouriteTool = compositionLocalOf<FavouriteToolAction?> { null }

fun favouriteToolIdFor(sub: Sub?, tab: Tab): String? = when (sub) {
    null -> when (tab) {
        Tab.Calendar -> "calendar"
        Tab.Assets -> "assets"
        else -> null // Home / Create / Workspace (settings) — no heart
    }
    is Sub.Editor -> "drafts"
    Sub.BlogNew -> "blog"
    Sub.Rules -> "rules"
    Sub.Templates -> "templates"
    Sub.Websites -> "websites"
    Sub.Fashion -> "fashion"
    is Sub.ImageStudio -> when (sub.mode) {
        "Thumbnail" -> "thumbnail"
        "Product" -> "product"
        else -> "image"
    }
    Sub.Campaign -> "campaign"
    is Sub.Composer -> "composer"
    Sub.Approvals -> "approvals"
    Sub.Seo -> "seo"
    Sub.BulkSchedule -> "bulk"
    Sub.Trends -> "trends"
    Sub.Keywords -> "keywords"
    Sub.LandingPage -> "landing"
    Sub.UtmLinks -> "utm"
    Sub.Competitors -> "competitors"
    Sub.Reports -> "reports"
    Sub.Invoices -> "invoices"
    Sub.Analytics -> "analytics"
    Sub.Brands -> "brands"
    Sub.Automation -> "automation"
    Sub.Hashtag -> "hashtag"
    Sub.Repurpose -> "repurpose"
    Sub.Hooks -> "hooks"
    Sub.Replies -> "replies"
    Sub.DmScripts -> "dm"
    Sub.AdCopy -> "adcopy"
    Sub.EmailWriter -> "email"
    Sub.WhatsAppWriter -> "whatsapp"
    Sub.PromptLibrary -> "prompts"
    Sub.VideoScript -> "video"
    Sub.BgRemover -> "bgremover"
    Sub.Arena -> "arena"
    Sub.Voice -> "voice"
    Sub.CaptionGen -> "caption"
    Sub.CvMaker -> "cv"
    Sub.CoverLetter -> "cover"
    Sub.InterviewPrep -> "interview"
    Sub.JobTracker -> "job-tracker"
    Sub.LinkedIn -> "linkedin"
    Sub.Resignation -> "resignation"
    Sub.Salary -> "salary"
    Sub.NoticePeriod -> "notice-period"
    Sub.Experience -> "experience"
    Sub.PlagiarismChecker -> "plagiarism"
    Sub.UrlShortener -> "shortener"
    is Sub.PdfTool -> "pdf-" + sub.toolId
    is Sub.CalcTool -> sub.toolId
    is Sub.DocTool -> sub.toolId
    is Sub.ExtraTool -> sub.toolId
    is Sub.AiTool -> sub.toolId
    is Sub.Tool091 -> sub.toolId
    is Sub.TemplateEdit, is Sub.WpEdit, Sub.Logs -> null
}

/** Toggle one favourite + honest toast (shared by heart and Create long-press). */
fun toggleFavourite(tool: ToolDef, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit) {
    var result = FavouriteToggle.Added
    update { data ->
        val (next, r) = toggleFavouriteTool(data.pinnedTools, tool.id)
        result = r
        data.copy(pinnedTools = next)
    }
    toast(when (result) {
        FavouriteToggle.Added -> "${tool.title} added to Home favourites"
        FavouriteToggle.Removed -> "${tool.title} removed from Home favourites"
    })
}

fun favouriteAction(toolId: String?, d: AppData,
                    update: ((AppData) -> AppData) -> Unit,
                    toast: (String) -> Unit): FavouriteToolAction? {
    val tool = toolId?.let { toolById(it) } ?: return null
    return FavouriteToolAction(tool, tool.id in d.pinnedTools) {
        toggleFavourite(tool, update, toast)
    }
}

@Composable
fun DigitalRoomApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Explicit holders so the navigation/update lambdas below can be
    // remembered ONCE with stable identity. Previously every root
    // recomposition (snackbar, download progress, chat sheet) recreated
    // update/navigate/back and invalidated every screen.
    val dataState = remember { mutableStateOf<AppData?>(null) }
    var data by dataState
    val tabState = remember { mutableStateOf(Tab.Home) }
    var tab by tabState
    val scrollStates = remember { ScrollStateStore() }
    // Proper back stack: back = one step back (sub-screen -> parent,
    // tab -> Home, Home -> exit). Sheets/dialogs dismiss themselves first.
    val subStackState = remember { mutableStateOf<List<Sub>>(emptyList()) }
    var subStack by subStackState
    val sub: Sub? = subStack.lastOrNull()
    val navigate: (Sub) -> Unit = remember { { next ->
        if (subStackState.value.lastOrNull() != next)
            subStackState.value = subStackState.value + next
    } }
    val back: () -> Unit = remember { {
        when (navBackAction(subStackState.value.isEmpty(), tabState.value == Tab.Home)) {
            "pop" -> subStackState.value = subStackState.value.dropLast(1)
            "home" -> tabState.value = Tab.Home
        }
    } }
    val goTab: (Tab) -> Unit = remember { { t -> tabState.value = t; subStackState.value = emptyList() } }
    val goWorkspace: () -> Unit = remember { { tabState.value = Tab.Workspace; subStackState.value = emptyList() } }
    var showChat by remember { mutableStateOf(false) }
    val chatMessages = remember { mutableStateListOf<ChatMsg>() }
    val snackbar = remember { SnackbarHostState() }
    val saveMutex = remember { Mutex() }
    val update: ((AppData) -> AppData) -> Unit = remember { { fn ->
        // Always apply to the LATEST state (not the snapshot captured at
        // composition time) and serialize saves, writing the newest snapshot,
        // so rapid updates (save key -> select model) can never overwrite
        // each other with stale whole-JSON saves.
        val current = dataState.value
        if (current != null) {
            dataState.value = fn(current)
            // Encode+encrypt of the whole AppData JSON is CPU work; keep it
            // off the main thread so updates (favourite, copy, save) never
            // drop scroll/animation frames. Mutex still serialises saves
            // and each save writes the newest snapshot.
            scope.launch {
                saveMutex.withLock {
                    val snapshot = dataState.value
                    if (snapshot != null) withContext(Dispatchers.IO) {
                        Store.save(context, snapshot)
                    }
                }
            }
        }
    } }
    val toast: (String) -> Unit = remember { { msg -> scope.launch { snackbar.showSnackbar(msg) } } }
    // AI Cost Tracker: capture provider-reported token usage (v0.8).
    // Set once (stable update lambda) instead of on every recomposition.
    LaunchedEffect(Unit) {
        Ai.onUsage = { u ->
            update { it.copy(usageLog = addUsage(it.usageLog, UsageEntry(newId(),
                u.provider, u.model, u.inputTokens, u.outputTokens, u.images,
                u.feature, System.currentTimeMillis()))) }
        }
    }

    LaunchedEffect(Unit) { data = withContext(Dispatchers.IO) { Store.load(context) } }
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize().background(Paper), Alignment.Center) { CircularProgressIndicator(color = Ink) }
        return
    }
    LaunchedEffect(d.providerBaseUrls) { Ai.baseUrlOverrides = d.providerBaseUrls }
    // Theme (Light/Dark/System) + status/navigation bar icon contrast.
    val systemDark = isSystemInDarkTheme()
    val darkTheme = resolveThemeDark(d.themeMode, systemDark)
    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        AppDarkState.value = darkTheme
        AppLanguageState.value = normalizeLanguageCode(d.languageCode)
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            val controller = androidx.core.view.WindowCompat
                .getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    BackHandler(enabled = subStack.isNotEmpty() || tab != Tab.Home, onBack = back)

    // ---- auto-update ----
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<Int?>(null) }
    var downloadedApk by remember { mutableStateOf<java.io.File?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    fun checkUpdates(manual: Boolean) {
        scope.launch {
            if (manual) updateStatus = "Checking for updates…"
            when (val r = Updater.check(DEFAULT_GITHUB_REPO)) {
                is Updater.CheckResult.Available -> { updateInfo = r.info; updateStatus = null; AppLog.log("Update available: ${r.info.versionName}") }
                Updater.CheckResult.UpToDate ->
                    if (manual) updateStatus = "✓ You're on the latest version (${BuildConfig.VERSION_NAME})."
                is Updater.CheckResult.Failed -> if (manual) updateStatus = r.message
            }
        }
    }
    LaunchedEffect(Unit) { if (d.autoUpdateCheck) checkUpdates(manual = false) }

    val layoutDirection = if (isRtlLanguage(d.languageCode))
        LayoutDirection.Rtl else LayoutDirection.Ltr
    if (!d.onboardingDone) {
        MaterialTheme(colorScheme = appColorScheme(darkTheme),
            typography = AppTypography, shapes = AppShapes) {
          CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            OnboardingScreen {
                AppLog.log("Onboarding completed")
                update { it.copy(onboardingDone = true, themeMigrated = true) }
            }
          }
        }
        return
    }
    MaterialTheme(colorScheme = appColorScheme(darkTheme),
        typography = AppTypography, shapes = AppShapes) {
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalScrollStates provides scrollStates,
        // Heart in the current tool's header (null on Home/Create/Workspace).
        LocalFavouriteTool provides favouriteAction(
            favouriteToolIdFor(sub, tab), d, update, toast)
    ) {

    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (sub == null) {
                // AI chat popup button, floating above the pill nav.
                Box(Modifier.size(58.dp).clip(CircleShape).background(Accent)
                    .clickable { showChat = true }, Alignment.Center) {
                    Icon(Icons.Filled.ChatBubble, "Ask DigiRoom AI",
                        tint = OnAccent, modifier = Modifier.size(26.dp))
                }
            }
        },
        bottomBar = {
            // Floating dark pill nav with sliding accent bubble (reference).
            Box(Modifier.fillMaxWidth()
                .navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                BottomNav(tab, subActive = sub != null, onSelect = goTab)
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (val s = sub) {
                null -> androidx.compose.animation.AnimatedContent(
                    targetState = tab, label = "tabContent",
                    transitionSpec = {
                        androidx.compose.animation.fadeIn(
                            androidx.compose.animation.core.tween(140))
                            .togetherWith(androidx.compose.animation.fadeOut(
                                androidx.compose.animation.core.tween(90)))
                    }) { t ->
                    when (t) {
                        Tab.Home -> HomeScreen(d, update, navigate, goTab)
                        Tab.Create -> CreateScreen(d, update, navigate, goTab, toast)
                        Tab.Calendar -> CalendarProScreen(d, update, navigate, toast)
                        Tab.Assets -> AssetsScreen(d, update, navigate, toast)
                        Tab.Workspace -> WorkspaceScreen(d, update, navigate, toast, updateStatus) { checkUpdates(manual = true) }
                    }
                }
                is Sub.Editor -> EditorScreen(d, s.draftId, update, navigate, back, toast,
                    goWorkspace)
                Sub.BlogNew -> BlogNewScreen(d, update, navigate, toast)
                Sub.Rules -> RulesScreen(d, update, navigate, back)
                is Sub.TemplateEdit -> TemplateEditScreen(d, s.id, update, back, toast)
                Sub.Templates -> TemplatesScreen(d, update, navigate, back, toast)
                Sub.Websites -> WebsitesScreen(d, update, navigate, back, toast)
                is Sub.WpEdit -> WpEditScreen(d, s.id, update, back, toast)
                Sub.Fashion -> FashionScreen(d, update, back, toast)
                is Sub.ImageStudio -> ImageStudioProScreen(d, update, navigate, back, toast, s.mode)
                Sub.Campaign -> CampaignScreen(d, update, back, toast)
                is Sub.Composer -> ComposerScreen(d, s.postId, s.prefillCaption, s.prefillMediaUri, update, back,
                    goWorkspace, toast, s.prefillMediaUris)
                Sub.Approvals -> ApprovalsScreen(d, update, navigate, back, toast)
                Sub.Seo -> SeoToolkitScreen(d, update, back,
                    goWorkspace, toast)
                Sub.BulkSchedule -> BulkScheduleScreen(d, update, back, toast)
                Sub.Trends -> TrendsScreen(d, update, back,
                    goWorkspace, toast)
                Sub.Keywords -> KeywordPlannerScreen(d, update, back,
                    goWorkspace, toast)
                Sub.LandingPage -> LandingPageScreen(d, update, navigate, back,
                    goWorkspace, toast)
                Sub.UtmLinks -> UtmLinksScreen(d, update, back, toast)
                Sub.Competitors -> CompetitorsScreen(d, update, back,
                    goWorkspace, toast)
                Sub.Reports -> ReportsScreen(d, update, back,
                    goWorkspace, toast)
                Sub.Invoices -> InvoicesScreen(d, update, back, toast, goWorkspace)
                Sub.Analytics -> AnalyticsScreen(d, back)
                Sub.Brands -> BrandsScreen(d, update, back, toast)
                Sub.Automation -> AutomationRecipesScreen(d, update, back, toast)
                Sub.Hashtag -> HashtagScreen(d, update, back, goWorkspace, toast)
                Sub.Repurpose -> RepurposeScreen(d, update, navigate, back,
                    goWorkspace, toast)
                Sub.Hooks -> HooksScreen(d, update, navigate, back,
                    goWorkspace, toast)
                Sub.Replies -> RepliesScreen(d, update, back,
                    goWorkspace, toast)
                Sub.DmScripts -> DmScriptsScreen(d, update, back,
                    goWorkspace, toast)
                Sub.AdCopy -> AdCopyScreen(d, update, back,
                    goWorkspace, toast)
                Sub.EmailWriter -> EmailWriterScreen(d, update, back,
                    goWorkspace, toast)
                Sub.WhatsAppWriter -> WhatsAppWriterScreen(d, update, back,
                    goWorkspace, toast)
                Sub.PromptLibrary -> PromptLibraryScreen(d, update, back,
                    goWorkspace, toast)
                Sub.VideoScript -> VideoScriptScreen(d, update, navigate, back,
                    goWorkspace, toast)
                Sub.Logs -> LogsScreen(back, toast)
                Sub.BgRemover -> BgRemoverScreen(d, update, navigate, back, toast)
                Sub.Arena -> ModelArenaScreen(d, update, back,
                    goWorkspace, toast)
                Sub.Voice -> VoiceScreen(d, update, navigate, back,
                    goWorkspace, toast)
                is Sub.PdfTool -> PdfToolScreen(s.toolId, d, update, navigate, back, toast)
                is Sub.DocTool -> DocToolScreen(s.toolId, d, update, navigate, back, toast, goWorkspace)
                is Sub.ExtraTool -> ExtraToolScreen(s.toolId, d, update, navigate, back,
                    goWorkspace, toast)
                Sub.CvMaker -> CvMakerScreen(d, update, back,
                    goWorkspace, toast)
                Sub.CoverLetter -> CoverLetterScreen(d, update, back,
                    goWorkspace, toast)
                Sub.InterviewPrep -> InterviewPrepScreen(d, back,
                    goWorkspace, toast)
                Sub.JobTracker -> JobTrackerScreen(d, update, back, toast, goWorkspace)
                Sub.LinkedIn -> LinkedInScreen(d, back,
                    goWorkspace, toast)
                Sub.Resignation -> ResignationScreen(d, back,
                    goWorkspace, toast)
                Sub.Salary -> SalaryScreen(d, back,
                    goWorkspace, toast)
                Sub.NoticePeriod -> NoticePeriodScreen(back, toast)
                Sub.Experience -> ExperienceScreen(back, toast)
                is Sub.CalcTool -> CalcToolScreen(s.toolId, back, toast)
                Sub.PlagiarismChecker -> PlagiarismCheckerScreen(d, update, back,
                    goWorkspace, toast)
                Sub.UrlShortener -> UrlShortenerScreen(d, update, back, toast)
                Sub.CaptionGen -> CaptionGenScreen(d, update, navigate, back, toast, goTab)
                is Sub.AiTool -> AiToolScreen(s.toolId, d, update, back, goWorkspace, toast)
                is Sub.Tool091 -> Tool091Screen(s.toolId, d, update, back, goWorkspace, toast)
            }
        }
    }
    if (showChat) {
        AiChatSheet(d, chatMessages, onClose = { showChat = false },
            goWorkspace = { showChat = false; goWorkspace() })
    }
    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) { updateInfo = null; updateError = null } },
            containerColor = Card,
            title = { Text("Update available", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text("DigitalRoom ${info.versionName} is ready (you have ${BuildConfig.VERSION_NAME}).",
                        fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (info.features.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("What's new:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Column(Modifier.heightIn(max = 220.dp)
                            .verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                            info.features.forEachIndexed { i, f ->
                                Row(Modifier.padding(vertical = 3.dp)) {
                                    Text("${i + 1}.", fontWeight = FontWeight.SemiBold,
                                        color = Green, fontSize = 13.sp,
                                        modifier = Modifier.width(28.dp))
                                    Text(f, color = Ink, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    downloadProgress?.let { prog ->
                        Spacer(Modifier.height(14.dp))
                        if (prog >= 0) {
                            LinearProgressIndicator(progress = { prog / 100f },
                                modifier = Modifier.fillMaxWidth(), color = Accent, trackColor = Hairline)
                            Text("Downloading… $prog%", color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(),
                                color = Accent, trackColor = Hairline)
                            Text("Downloading…", color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    updateError?.let { err ->
                        Spacer(Modifier.height(10.dp))
                        Text(err, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    if (downloadedApk != null && !Updater.canInstall(context)) {
                        Spacer(Modifier.height(10.dp))
                        Text("One-time permission needed: allow DigitalRoom to install updates, then tap Install.",
                            color = Muted, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                val apk = downloadedApk
                when {
                    downloadProgress != null -> TextButton(onClick = {}, enabled = false) {
                        Text("Please wait…", color = Muted) }
                    apk != null && !Updater.canInstall(context) ->
                        PillButton("Allow install") { Updater.openInstallPermissionSettings(context) }
                    apk != null -> PillButton("Install update") {
                        updateError = Updater.install(context, apk)
                    }
                    else -> PillButton("Update now") {
                        updateError = null; downloadProgress = 0
                        scope.launch {
                            when (val r = Updater.download(context, info) { downloadProgress = it }) {
                                is Ai.Result.Ok -> {
                                    downloadedApk = r.value
                                    if (Updater.canInstall(context))
                                        updateError = Updater.install(context, r.value)
                                }
                                is Ai.Result.Err -> updateError = r.message
                            }
                            downloadProgress = null
                        }
                    }
                }
            },
            dismissButton = {
                if (downloadProgress == null) TextButton(onClick = {
                    updateInfo = null; updateError = null; downloadedApk = null
                }) { Text("Later", color = Ink, fontWeight = FontWeight.Bold) }
            }
        )
    }
    } // CompositionLocalProvider(LocalScrollStates)
    }
}

// ---------- common UI ----------
/** Circular icon button on a soft/white/charcoal circle (reference pattern). */
@Composable fun CircleButton(icon: ImageVector, desc: String, bg: Color = Card, tint: Color = Ink,
                           size: Int = 48, dot: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(bg).clickable { onClick() }, Alignment.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(20.dp))
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 11.dp)
            .size(9.dp).clip(CircleShape).background(Accent))
    }
}

/**
 * Floating pill nav with a sliding accent "bubble".
 *
 * Smoothness: the animated values are read ONLY inside graphicsLayer
 * lambdas (draw phase), never in composition. The previous version read
 * center/width via `by` delegates, so every animation frame recomposed
 * all five slots and re-measured the bubble (width/height/offset were
 * layout inputs) — the visible navbar stutter. Now a frame costs one
 * layer update. The bubble has a FIXED layout size (widest pill) and is
 * scaled/translated in the layer; label/grey-icon crossfade is driven
 * continuously by bubble proximity instead of AnimatedVisibility
 * popping the new label in while the bubble was still travelling.
 */
@Composable
fun BottomNav(tab: Tab, subActive: Boolean, onSelect: (Tab) -> Unit) {
    val tabs = Tab.entries
    val activeIndex = tabs.indexOf(tab)
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Near-critically damped, stiff spring: fast settle with a hint of
    // overshoot. The old 150-stiffness/0.58-damping spring wobbled for
    // ~1s, which read as jitter, especially at 120Hz.
    val liquidSpring = remember {
        androidx.compose.animation.core.spring<Float>(dampingRatio = 0.82f, stiffness = 380f)
    }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp))
        .background(Card).border(1.dp, Hairline, RoundedCornerShape(36.dp))
        .padding(horizontal = 6.dp, vertical = 6.dp)) {
        val slot = maxWidth / tabs.size
        val slotPx = with(density) { slot.toPx() }
        val barPx = with(density) { maxWidth.toPx() }
        fun iconOnly(t: Tab) = t == Tab.Home || t == Tab.Workspace
        val tabLabels = tabs.associateWith { tr(tabStrKey(it)) }
        // Pill width fits icon+translated label+padding — never clips.
        // (12sp SemiBold ~7dp/char; capped so long labels stay in the bar.)
        fun pillWidthDp(t: Tab): Float = if (iconOnly(t)) 52f else
            ((tabLabels[t]?.length ?: 0) * 7f + 46f).coerceIn(86f, 124f)
        val maxPillPx = with(density) { 124.dp.toPx() }
        val targetWidthPx = with(density) { pillWidthDp(tab).dp.toPx() }
        // RTL: the Row lays tabs out right-to-left, so mirror the bubble.
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        fun slotCenterPx(index: Int): Float =
            ((if (rtl) tabs.size - 1 - index else index) + 0.5f) * slotPx
        val targetCenterPx = slotCenterPx(activeIndex)
            .coerceIn(targetWidthPx / 2f, barPx - targetWidthPx / 2f)
        val centerState = androidx.compose.animation.core.animateFloatAsState(
            targetValue = targetCenterPx, animationSpec = liquidSpring, label = "bubbleCenter")
        val widthState = androidx.compose.animation.core.animateFloatAsState(
            targetValue = targetWidthPx, animationSpec = liquidSpring, label = "bubbleWidth")
        // 1 = bubble shows its label (on a tab), 0 = sub-screen open.
        val labelState = androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (subActive) 0f else 1f,
            animationSpec = androidx.compose.animation.core.tween(160), label = "bubbleLabel")
        // Fixed-size bubble; stretch/squash/position applied in draw phase.
        Box(Modifier.width(124.dp).height(52.dp)
            .graphicsLayer {
                val center = centerState.value
                // Liquid stretch toward travel direction, capped so the
                // pill never looks rubbery; height squashes to compensate.
                val travel = kotlin.math.abs(targetCenterPx - center) / slotPx
                val stretchX = 1f + (travel * 0.28f).coerceAtMost(0.35f)
                val w = widthState.value * stretchX
                scaleX = w / maxPillPx
                scaleY = 1f / kotlin.math.sqrt(stretchX)
                // Layout box starts at x=0; centre it on the bubble centre,
                // clamped so the stretched pill stays inside the bar.
                val clamped = center.coerceIn(w / 2f, barPx - w / 2f)
                translationX = clamped - maxPillPx / 2f
            }
            .clip(RoundedCornerShape(26.dp)).background(Accent))
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, t ->
                val slotCenter = slotCenterPx(index)
                Box(Modifier.width(slot).height(52.dp) // no clip: pill label may exceed slot
                    .clickable { onSelect(t) }, Alignment.Center) {
                    // Unselected grey-circle icon, fading/shrinking as the
                    // bubble arrives (draw phase only).
                    Box(Modifier.size(44.dp).clip(CircleShape).background(CharcoalSoft)
                        .graphicsLayer {
                            val proximity = (1f - kotlin.math.abs(centerState.value - slotCenter) / slotPx)
                                .coerceIn(0f, 1f)
                            val shown = 1f - proximity * labelState.value
                            alpha = shown
                            val sc = 0.82f + shown * 0.18f
                            scaleX = sc; scaleY = sc
                        },
                        Alignment.Center) {
                        Icon(t.icon, tr(tabStrKey(t)), tint = Ink,
                            modifier = Modifier.size(20.dp))
                    }
                    // Selected white icon+label, fading/growing in with the
                    // bubble. Decorative duplicate for semantics (the grey
                    // icon above already carries the label).
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                            .clearAndSetSemantics { }
                            .graphicsLayer {
                                val proximity = (1f - kotlin.math.abs(centerState.value - slotCenter) / slotPx)
                                    .coerceIn(0f, 1f)
                                val shown = proximity * labelState.value
                                alpha = shown
                                val sc = 0.85f + shown * 0.15f
                                scaleX = sc; scaleY = sc
                            }) {
                        Icon(t.icon, null, tint = OnAccent,
                            modifier = Modifier.size(20.dp))
                        if (!iconOnly(t)) {
                            Spacer(Modifier.width(5.dp))
                            Text(tr(tabStrKey(t)), color = OnAccent, fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

data class ChatMsg(val text: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatSheet(d: AppData, messages: MutableList<ChatMsg>, onClose: () -> Unit, goWorkspace: () -> Unit) {
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val provider = d.defaultTextProvider
    val model = d.selectedModels[provider] ?: ""
    val apiKey = d.apiKeys[provider] ?: ""
    val ready = apiKey.isNotBlank() && model.isNotBlank()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }
    fun send(text: String) {
        val q = text.trim()
        if (q.isBlank() || busy || !ready) return
        messages.add(ChatMsg(q, true)); input = ""; busy = true
        val history = messages.takeLast(12).joinToString("\n") {
            (if (it.fromUser) "User: " else "Assistant: ") + it.text
        }
        val prompt = """
            You are the built-in AI assistant inside the DigiRoom (DigitalRoom) Android app,
            an AI digital marketing hub. Help the user with the app and with marketing content.
            App features you know: Content Studio (blog articles with featured/in-article AI
            images, WordPress publishing), Social Composer (add social accounts, caption +
            media, post now via share sheet or schedule, How to connect guides per platform),
            Caption Generator (copied captions auto-save), Hashtag Generator, Workspace
            (AI provider API keys + model selection, WordPress websites, app updates),
            Calendar scheduling and Approvals, Assets, Brands. Direct social API posting is
            not live yet (backend OAuth phase); Post now opens the share sheet.
            Answer in the same language the user writes in (English, Nepali or Romanized
            Nepali). Be concise, friendly and practical. Never invent app features.
            Conversation so far:
            $history
            Assistant:
        """.trimIndent()
        scope.launch {
            when (val r = Ai.generateText(provider, apiKey, model, prompt)) {
                is Ai.Result.Ok -> messages.add(ChatMsg(r.value.trim(), false))
                is Ai.Result.Err -> messages.add(ChatMsg("⚠ ${r.message}", false))
            }
            busy = false
        }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = Card,
        contentColor = Ink, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.88f)
            .padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Accent), Alignment.Center) {
                    Icon(Icons.Filled.ChatBubble, null, tint = OnAccent, modifier = Modifier.size(22.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ask DigiRoom AI", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(if (ready) "$provider · $model" else "AI not set up yet",
                        fontSize = 13.sp, color = MutedOnBlack, maxLines = 1)
                }
                if (messages.isNotEmpty())
                    CircleButton(Icons.Filled.Delete, "Clear chat", bg = Soft,
                        tint = Ink, size = 44) { messages.clear() }
                Spacer(Modifier.width(8.dp))
                CircleButton(Icons.Filled.Close, "Close", bg = Soft,
                    tint = Ink, size = 44) { onClose() }
            }
            Spacer(Modifier.height(14.dp))
            if (!ready) {
                Column(Modifier.clip(RoundedCornerShape(26.dp)).background(Charcoal).padding(20.dp)) {
                    Text("Add your AI key first", fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold, color = Ink)
                    Spacer(Modifier.height(8.dp))
                    Text("Chat uses your own $provider API key and selected model. " +
                        "Workspace → AI providers: paste key, Save, pick a model. Nothing is faked.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = MutedOnBlack)
                    Spacer(Modifier.height(16.dp))
                    PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goWorkspace() }
                }
            } else {
                if (messages.isEmpty()) {
                    Text("Hi Bishal! Ask me anything about DigiRoom or your marketing.",
                        fontSize = 15.sp, lineHeight = 21.sp, color = Ink)
                    Spacer(Modifier.height(12.dp))
                    listOf("How do I connect Instagram?", "Write a caption idea",
                        "How does scheduling work?").forEach { q ->
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Charcoal)
                            .clickable { send(q) }
                            .padding(horizontal = 16.dp, vertical = 11.dp)) {
                            Text(q, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Ink)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                LazyColumn(state = listState, modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(messages, key = { i, _ -> i },
                        contentType = { _, m -> if (m.fromUser) "chat-user" else "chat-ai" }) { _, m ->
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                            Box(Modifier.fillMaxWidth(0.85f)
                                .clip(RoundedCornerShape(22.dp))
                                .background(if (m.fromUser) Accent else CharcoalSoft)
                                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(m.text, fontSize = 15.sp, lineHeight = 21.sp,
                                    color = if (m.fromUser) OnAccent else Ink)
                            }
                        }
                    }
                    if (busy) item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Thinking…", fontSize = 14.sp, color = MutedOnBlack)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it },
                        placeholder = { Text("Message DigiRoom AI…", color = MutedOnBlack) },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(50),
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent, unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                            focusedTextColor = Ink, unfocusedTextColor = Ink,
                            cursorColor = Accent))
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(54.dp).clip(CircleShape)
                        .background(if (busy) CharcoalSoft else Accent)
                        .clickable { send(input) }, Alignment.Center) {
                        Icon(Icons.Filled.Send, "Send",
                            tint = if (busy) MutedOnBlack else OnAccent,
                            modifier = Modifier.size(23.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/**
 * Shared screen header. Inside a tool/module, a heart sits at the top-right:
 * tap to favourite this tool (filled black heart) / tap again to remove.
 * Favourites appear in Home's "Favourite tools" section near the top.
 */
@Composable fun Screen(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val favourite = LocalFavouriteTool.current
    Column(Modifier.fillMaxSize().background(Paper)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                CircleButton(Icons.AutoMirrored.Filled.ArrowBack, tr("back"), onClick = onBack)
                Spacer(Modifier.width(12.dp))
            }
            Text(localizedScreenTitle(title), fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.6).sp, color = Ink, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            if (favourite != null) {
                Spacer(Modifier.width(8.dp))
                FavouriteHeartButton(favourite)
            }
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp), content = content)
    }
}

/** White/black minimal heart: outline grey = not favourited, filled black = favourited. */
@Composable fun FavouriteHeartButton(action: FavouriteToolAction) {
    val scaleState = androidx.compose.animation.core.animateFloatAsState(
        if (action.isFavourite) 1.12f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "favouriteHeart")
    Box(Modifier.size(44.dp).clip(CircleShape)
        .background(if (action.isFavourite) AccentSoft else Soft)
        .border(1.dp, Hairline, CircleShape)
        .clickable { action.toggle() }, Alignment.Center) {
        Icon(
            if (action.isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            if (action.isFavourite) "Remove ${action.tool.title} from favourites"
            else "Favourite this tool",
            tint = if (action.isFavourite) Ink else Muted,
            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scaleState.value; scaleY = scaleState.value })
    }
}

@Composable fun CardBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(24.dp)).padding(18.dp), content = content)
}

/** dark=true: indigo primary (white text). dark=false: soft tertiary pill. */
@Composable fun PillButton(text: String, modifier: Modifier = Modifier, dark: Boolean = true, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scaleState = androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 0.96f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "buttonPress")
    Button(onClick = onClick, interactionSource = interaction,
        modifier = modifier.height(56.dp).graphicsLayer { scaleX = scaleState.value; scaleY = scaleState.value },
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (dark) Accent else Soft,
            contentColor = if (dark) OnAccent else Ink),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp)
    ) { Text(localizedCommon(text), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1) }
}

@Composable fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50))
        .background(if (selected) Accent else Soft)
        .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = if (selected) OnAccent else Ink, maxLines = 1)
    }
}

@Composable fun SectionLabel(text: String, color: Color = Ink) {
    Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = color,
        letterSpacing = (-0.3).sp,
        modifier = Modifier.padding(top = 24.dp, bottom = 12.dp))
}

/** onBlack=true: charcoal card + white text for the black Home / black sheets. */
@Composable fun MenuRow(icon: ImageVector, title: String, subtitle: String, trailing: String? = null,
                     onBlack: Boolean = false, onClick: () -> Unit) {
    val circleBg = if (onBlack) CharcoalSoft else Soft
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(if (onBlack) Charcoal else Card)
        .clickable { onClick() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(circleBg), Alignment.Center) {
            Icon(icon, null, tint = Ink, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
            Text(subtitle, color = Muted, fontSize = 13.sp, lineHeight = 17.sp)
        }
        if (trailing != null) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Accent)
                .padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(trailing, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = OnAccent)
            }
            Spacer(Modifier.width(8.dp))
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(circleBg), Alignment.Center) {
            Icon(Icons.Filled.ChevronRight, null, tint = Ink, modifier = Modifier.size(18.dp)) }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
                   singleLine: Boolean = true, password: Boolean = false, minLines: Int = 1) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = modifier.fillMaxWidth(),
        singleLine = singleLine, minLines = minLines, shape = RoundedCornerShape(20.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Ink, unfocusedBorderColor = Color.Transparent,
            focusedContainerColor = Soft, unfocusedContainerColor = Soft,
            focusedLabelColor = Ink, unfocusedLabelColor = Muted,
            focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink))
}

fun appLocale(): Locale = Locale.forLanguageTag(AppLanguageState.value)
fun fmtDateTime(ms: Long): String = SimpleDateFormat("EEE d MMM, h:mm a", appLocale()).format(Date(ms))
fun fmtDate(ms: Long): String = SimpleDateFormat("EEEE d MMMM yyyy", appLocale()).format(Date(ms))

@Composable
fun rememberImagePicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            onPicked(uri)
        }
    }
    return { launcher.launch(arrayOf("image/*")) }
}

// ---------- Home ----------
/** Bento stat card alternating charcoal / white in both themes (reference). */
@Composable fun StatCard(modifier: Modifier, icon: ImageVector,
                       value: String, label: String, pill: String, onClick: () -> Unit) {
    Column(modifier.height(136.dp).clip(RoundedCornerShape(28.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(28.dp))
        .clickable { onClick() }.padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape)
                .background(AccentSoft), Alignment.Center) {
                Icon(icon, null, tint = Accent, modifier = Modifier.size(19.dp)) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(50))
                .background(AccentSoft)
                .padding(horizontal = 9.dp, vertical = 4.dp)) {
                Text(pill, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Accent, maxLines = 1) }
        }
        Spacer(Modifier.weight(1f))
        Text(value, fontSize = 34.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.8).sp, color = Ink)
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Muted)
    }
}

/**
 * Compact square tile for Home/Create grids.
 * No entrance animation: the old per-tile AnimatedVisibility+LaunchedEffect
 * re-ran for every tile as lazy rows recycled into view (recomposition +
 * layout churn while scrolling = tools-list jitter) and changed row
 * heights during scroll restore, making the list jump on back.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun HomeTile(modifier: Modifier, icon: ImageVector, label: String,
                       onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(modifier.height(112.dp).clip(RoundedCornerShape(22.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(22.dp))
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(AccentSoft), Alignment.Center) {
            Icon(icon, label, tint = Accent, modifier = Modifier.size(21.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold,
            color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/**
 * One row of up to 4 tool tiles = ONE lazy item. Home/Create previously
 * put every tile of a section/category inside a single LazyColumn item,
 * so nothing virtualised: the whole catalogue composed/measured/drew as
 * one giant item while scrolling. Rows keyed by tool ids let the lazy
 * list recycle and keep the scroll anchor stable across back navigation.
 */
/** Home module tiles translate; real tool titles stay English (tool content). */
@Composable fun moduleTileLabel(t: ToolDef): String = when (t.id) {
    "module-calendar" -> tr("calendar")
    "module-approvals" -> tr("approvals")
    "module-assets" -> tr("assets")
    "module-websites" -> tr("websites")
    "module-brands" -> tr("brands")
    "module-rules" -> tr("rules")
    "module-templates" -> tr("templates")
    "module-automation" -> tr("automation")
    "module-analytics" -> tr("analytics")
    "module-workspace" -> tr("workspace")
    "module-create" -> tr("create")
    else -> t.title // module-seo and every real tool
}

@Composable fun ToolTileRow(row: List<ToolDef>, pinned: Set<String> = emptySet(),
                          onLongClick: ((ToolDef) -> Unit)? = null,
                          onTool: (ToolDef) -> Unit) {
    Row(Modifier.padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        row.forEach { t ->
            Box(Modifier.weight(1f)) {
                HomeTile(Modifier.fillMaxWidth(), t.icon, moduleTileLabel(t),
                    onLongClick = onLongClick?.let { cb -> { cb(t) } }) { onTool(t) }
                if (t.id in pinned) Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .size(20.dp).clip(CircleShape).background(Accent),
                    Alignment.Center) {
                    Icon(Icons.Filled.Favorite, tr("favourite"),
                        tint = OnAccent, modifier = Modifier.size(12.dp))
                }
            }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun HomeScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, goTab: (Tab) -> Unit) {
    val pending = d.posts.count { it.status == "Needs approval" }
    val scheduled = d.posts.count { it.status == "Scheduled" }
    val next = d.posts.filter { it.status == "Scheduled" }.minByOrNull { it.epochMillis }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greetingKey = when { hour < 12 -> "good_morning"; hour < 17 -> "good_afternoon"; else -> "good_evening" }
    // Real counts only — bars are drafts / approvals / scheduled / assets / brands.
    val bars = listOf(d.drafts.size, pending, scheduled, d.assets.size, d.brands.size)
    val barMax = (bars.maxOrNull() ?: 0).coerceAtLeast(1)
    val favRows = remember(d.pinnedTools) { favouriteTools(d.pinnedTools).chunked(4) }
    val openTool: (ToolDef) -> Unit = remember(go, goTab) {
        { t -> t.sub?.let { go(it) } ?: t.tab?.let { goTab(it) } }
    }
    val moduleRows = remember {
        listOf(
            ToolDef("module-calendar", "Calendar", Icons.Filled.DateRange, "Modules", "", tab = Tab.Calendar),
            ToolDef("module-approvals", "Approvals", Icons.Filled.CheckCircle, "Modules", "", Sub.Approvals),
            ToolDef("module-assets", "Assets", Icons.Filled.PhotoLibrary, "Modules", "", tab = Tab.Assets),
            ToolDef("module-websites", "Websites", Icons.Filled.Language, "Modules", "", Sub.Websites),
            ToolDef("module-brands", "Brands", Icons.Filled.Business, "Modules", "", Sub.Brands),
            ToolDef("module-rules", "Rules", Icons.Filled.Rule, "Modules", "", Sub.Rules),
            ToolDef("module-templates", "Templates", Icons.Filled.Article, "Modules", "", Sub.Templates),
            ToolDef("module-automation", "Automation", Icons.Filled.AutoMode, "Modules", "", Sub.Automation),
            ToolDef("module-seo", "SEO", Icons.Filled.TrendingUp, "Modules", "", Sub.Seo),
            ToolDef("module-analytics", "Analytics", Icons.Filled.BarChart, "Modules", "", Sub.Analytics),
            ToolDef("module-workspace", "Workspace", Icons.Filled.Person, "Modules", "", tab = Tab.Workspace),
            ToolDef("module-create", "Create", Icons.Filled.AddCircle, "Modules", "", tab = Tab.Create)
        ).chunked(4)
    }
    // Granular keyed items (was: ONE giant item for the whole screen, so
    // nothing virtualised and the restored offset pointed into a single
    // item whose height changed with favourites/pending -> scroll jumps).
    LazyColumn(state = rememberRestoredLazyListState("tab-home"),
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item(key = "home-header", contentType = "header") {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(R.drawable.logo_mark),
                    "DigiRoom logo",
                    Modifier.size(54.dp).clip(CircleShape).clickable { goTab(Tab.Create) },
                    contentScale = ContentScale.Crop)
                Spacer(Modifier.weight(1f))
                CircleButton(Icons.Filled.Apps, "Create", bg = Card, tint = Ink, size = 54) { goTab(Tab.Create) }
                Spacer(Modifier.width(10.dp))
                CircleButton(Icons.Filled.Notifications, "Approvals", bg = Card,
                    tint = Ink, size = 54, dot = true) { go(Sub.Approvals) }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(54.dp).clip(CircleShape).background(Accent)
                    .clickable { goTab(Tab.Workspace) }, Alignment.Center) {
                    Text("B", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
            }
            Spacer(Modifier.height(28.dp))
            Text(tr(greetingKey) + ",", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Muted)
            Text("Bishal", fontSize = 38.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp, color = Ink, maxLines = 1)
            Spacer(Modifier.height(20.dp))
            // Accent hero card (reference screen 1) with a real headline metric.
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Accent)
                .clickable { goTab(Tab.Calendar) }.padding(22.dp)) {
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("scheduled_posts"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                                color = OnAccent.copy(alpha = 0.85f))
                            Text("$scheduled", fontSize = 56.sp, fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-1.5).sp, lineHeight = 60.sp, color = OnAccent)
                        }
                        Box(Modifier.size(40.dp).clip(CircleShape).background(OnAccent), Alignment.Center) {
                            Icon(Icons.Filled.ArrowOutward, "Open calendar", tint = Accent,
                                modifier = Modifier.size(19.dp)) }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.clip(RoundedCornerShape(50)).background(OnAccent)
                            .padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text("${d.publishingMode} mode", fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold, color = Accent) }
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.Bottom) {
                            bars.forEachIndexed { i, v ->
                                // Visible baseline bars even when every count is 0.
                                val h = if (bars.all { it == 0 }) 14 + i * 6
                                        else 12 + 28 * v / barMax
                                Box(Modifier.width(8.dp).height(h.dp)
                                    .clip(RoundedCornerShape(50)).background(OnAccent.copy(alpha = 0.9f)))
                            }
                        }
                    }
                }
            }
            Text(next?.let { "Next: ${fmtDateTime(it.epochMillis)} · ${it.caption.take(48)}" }
                    ?: "Nothing scheduled yet — your queue, drafts and approvals live here.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 12.dp))
            // Favourite tools near the top of Home: ONLY tools the user
            // favourited (heart inside a tool / long-press in Create).
            SectionLabel(tr("favourite_tools"))
        }
        if (favRows.isEmpty()) {
            item(key = "home-fav-empty", contentType = "empty") {
                EmptyStateGraphic(ArtKind.Favourites, tr("no_favourite_tools"),
                    "Open a tool and tap the heart at the top — it will live here for one-tap access.",
                    actionLabel = tr("browse_tools")) { goTab(Tab.Create) }
                Spacer(Modifier.height(10.dp))
            }
        } else {
            items(favRows,
                key = { row -> "fav-" + row.joinToString("-") { it.id } },
                contentType = { "tool-row" }) { row ->
                ToolTileRow(row, onTool = openTool)
            }
        }
        item(key = "home-all-tools", contentType = "banner") {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Card)
                .border(1.dp, Hairline, RoundedCornerShape(22.dp))
                .clickable { goTab(Tab.Create) }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Apps, null, tint = Accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(tr("all_tools"), fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, null, tint = Muted)
            }
            Spacer(Modifier.height(16.dp))
        }
        item(key = "home-stats", contentType = "stats") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), icon = Icons.Filled.Edit,
                    value = "${d.drafts.size}", label = tr("drafts"),
                    pill = "${d.rules.count { it.enabled }} rules on") { go(Sub.Editor(null)) }
                StatCard(Modifier.weight(1f), icon = Icons.Filled.CheckCircle,
                    value = "$pending", label = tr("approvals"),
                    pill = if (pending > 0) "needs you" else "all clear") { go(Sub.Approvals) }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Modifier.weight(1f), icon = Icons.Filled.DateRange,
                    value = "$scheduled", label = tr("scheduled_posts"),
                    pill = d.publishingMode) { goTab(Tab.Calendar) }
                StatCard(Modifier.weight(1f), icon = Icons.Filled.PhotoLibrary,
                    value = "${d.assets.size}", label = tr("assets"),
                    pill = "${d.brands.size} brands") { goTab(Tab.Assets) }
            }
            if (pending > 0) {
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Accent)
                    .clickable { go(Sub.Approvals) }.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, null, tint = OnAccent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("$pending approval${if (pending == 1) "" else "s"} waiting for you",
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = OnAccent,
                        modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = OnAccent)
                }
            }
        }
        item(key = "home-modules-label", contentType = "section") {
            SectionLabel(tr("modules"))
        }
        items(moduleRows,
            key = { row -> row.joinToString("-") { it.id } },
            contentType = { "tool-row" }) { row ->
            ToolTileRow(row, onTool = openTool)
        }
        item(key = "home-bottom", contentType = "spacer") {
            Spacer(Modifier.height(28.dp))
        }
    }
}

// ---------- Create ----------
@Composable
fun CreateScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit,
                 goTab: (Tab) -> Unit, toast: (String) -> Unit) {
    var query by rememberRestoredValue("create-query", "")
    // Same favourites list as the heart inside each tool + Home section.
    val pinned = remember(d.pinnedTools) { d.pinnedTools.toSet() }
    val togglePin: (ToolDef) -> Unit = remember(update, toast) {
        { t -> toggleFavourite(t, update, toast) }
    }
    val openTool: (ToolDef) -> Unit = remember(go, goTab) {
        { t -> t.sub?.let { go(it) } ?: t.tab?.let { goTab(it) } }
    }
    // Filter+group ONCE per query change (was: full registry filter plus a
    // filter per category inside the LazyColumn content lambda on every
    // recomposition), pre-chunked into tile rows.
    val grouped = remember(query) {
        val visible = if (query.isBlank()) ToolRegistry else ToolRegistry.filter { t ->
            t.title.contains(query, true) || t.keywords.contains(query, true) ||
                t.category.contains(query, true)
        }
        TOOL_CATEGORIES.mapNotNull { cat ->
            val tools = visible.filter { it.category == cat }
            if (tools.isEmpty()) null else cat to tools.chunked(4)
        }
    }
    Screen(tr("create")) {
        LazyColumn(state = rememberRestoredLazyListState("tab-create")) {
            item(key = "create-header", contentType = "header") {
                Text(tr("what_making"), fontSize = 24.sp, fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp, color = Ink)
                Spacer(Modifier.height(14.dp))
                Field(query, { query = it }, tr("search_tools") + "…")
                Text("Long-press a tile to favourite it on Home — or tap the heart inside a tool.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            if (grouped.isEmpty()) item(key = "create-empty", contentType = "empty") {
                Spacer(Modifier.height(20.dp))
                EmptyStateGraphic(ArtKind.Search, "No tool matches \"$query\"",
                    "Try a shorter word — like \"caption\", \"invoice\" or \"cv\" — or clear the search to see every tool.",
                    actionLabel = tr("clear_search")) { query = "" }
            }
            // One lazy item per tile ROW (was: one item per whole category,
            // so ~150 tiles composed/measured as a few giant items and
            // scrolling jittered; keyed rows also anchor scroll restore).
            grouped.forEach { (cat, rows) ->
                item(key = "cat-$cat", contentType = "category") {
                    CategoryHeader(cat, rows.sumOf { it.size })
                }
                items(rows,
                    key = { row -> "row-$cat-" + row.joinToString("-") { it.id } },
                    contentType = { "tool-row" }) { row ->
                    ToolTileRow(row, pinned = pinned,
                        onLongClick = togglePin, onTool = openTool)
                }
            }
            item(key = "create-bottom", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ---------- Article templates ----------
fun resolveTemplateText(context: android.content.Context, d: AppData, t: ArticleTemplate): String =
    t.text.ifBlank {
        if (t.id == "expert") {
            d.blogTemplateText.ifBlank {
                try { context.assets.open("blog_writer_template.md").bufferedReader().readText() }
                catch (_: Exception) { "" }
            }
        } else ""
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateDropdown(d: AppData, selectedId: String, onSelect: (ArticleTemplate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val selected = d.templates.firstOrNull { it.id == selectedId } ?: d.templates.firstOrNull()
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = selected?.name ?: "No template", onValueChange = {}, readOnly = true,
            label = { Text("Article template") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Ink, unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                focusedLabelColor = Ink, unfocusedLabelColor = Muted,
                focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink))
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            d.templates.forEach { t ->
                DropdownMenuItem(
                    text = { Text(t.name,
                        fontWeight = if (t.id == selected?.id) FontWeight.SemiBold else FontWeight.Normal) },
                    onClick = { open = false; onSelect(t) })
            }
        }
    }
}

// ---------- Blog writer ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlogNewScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var templateId by remember { mutableStateOf(d.selectedTemplateId) }
    // Connected WordPress websites only — never sample/default brands as websites.
    var websiteId by remember { mutableStateOf(d.wpSites.firstOrNull()?.id ?: "") }
    var siteMenu by remember { mutableStateOf(false) }
    var featured by remember { mutableStateOf(true) }
    var media by remember { mutableStateOf(true) }
    var checkOriginality by remember { mutableStateOf(true) }
    var mediaCount by remember { mutableStateOf(2) }
    var busy by remember { mutableStateOf<String?>(null) }
    val template = d.templates.firstOrNull { it.id == templateId } ?: d.templates.first()
    val site = d.wpSites.firstOrNull { it.id == websiteId }
    val brandLabel = site?.let { "${it.name} (${it.url})" } ?: "${d.activeBrand.name} (${d.activeBrand.website})"

    fun saveImage(img: Ai.GeneratedImage, name: String): String {
        val dir = java.io.File(context.filesDir, "draft-images").apply { mkdirs() }
        val ext = if (img.mimeType.contains("jpeg") || img.mimeType.contains("jpg")) "jpg" else "png"
        val f = java.io.File(dir, "$name.$ext")
        f.writeBytes(img.bytes)
        return f.absolutePath
    }

    fun create() {
        if (topic.isBlank()) { toast("Add a topic first"); return }
        if (busy != null) return
        val id = newId()
        val brief = buildString {
            appendLine("TOPIC: $topic")
            appendLine("CORE QUESTION: $question")
            appendLine("BRAND/WEBSITE: $brandLabel")
            appendLine("PRIMARY KEYWORD: $keyword")
            appendLine()
            appendLine("— Template applied: ${template.name} —")
            appendLine(applyBlogTemplate(resolveTemplateText(context, d, template), topic, question, brandLabel, keyword))
            appendLine()
            appendLine("— ARTICLE STARTS HERE —")
        }
        scope.launch {
            val notes = mutableListOf<String>()
            // 1) Complete article
            busy = "Generating article…"
            val provider = d.defaultTextProvider
            val prompt = buildString {
                appendLine(resolveTemplateText(context, d, template))
                appendLine()
                appendLine("Write the complete article now, in markdown with ## section headings.")
                appendLine("Topic/headline: $topic")
                if (question.isNotBlank()) appendLine("Core question readers ask: $question")
                if (keyword.isNotBlank()) appendLine("Primary keyword: $keyword")
                appendLine("Brand/Website: $brandLabel")
                val rules = d.rules.filter { it.enabled }
                if (rules.isNotEmpty()) {
                    appendLine("Extra writing rules:")
                    rules.forEach { appendLine("- ${it.text}") }
                }
            }
            var article = ""
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                    d.selectedModels[provider] ?: "", prompt)) {
                is Ai.Result.Ok -> article = r.value
                is Ai.Result.Err -> notes.add("Article not generated: ${r.message}")
            }
            // 2) Featured image
            var featuredPath = ""
            if (featured) {
                busy = "Generating featured image…"
                val fp = "Wide 16:9 blog featured image about: $topic" +
                    (if (keyword.isNotBlank()) " ($keyword)" else "") +
                    ". Clean, professional, photorealistic, no text, no words, no logo."
                when (val r = Ai.generateImage(fp, d.apiKeys, provider)) {
                    is Ai.Result.Ok -> featuredPath = saveImage(r.value, "$id-featured")
                    is Ai.Result.Err -> notes.add("Featured image not generated: ${r.message}")
                }
            }
            // 3) In-article media, spread across sections
            val mediaPaths = mutableListOf<String>()
            if (media && article.isNotBlank()) {
                val headings = article.lines().filter { it.startsWith("## ") }
                    .map { it.drop(3).trim() }
                val angles = listOf("close-up detail", "in everyday use", "step-by-step process",
                    "comparison of options", "finished result", "behind the scenes")
                for (i in 0 until mediaCount) {
                    busy = "Generating media ${i + 1} of $mediaCount…"
                    val section = headings.getOrNull(i * headings.size.coerceAtLeast(1) / mediaCount)
                    val mp = "Blog in-article photo about: $topic" +
                        (if (section != null) ", section: $section" else "") +
                        ", ${angles[i % angles.size]}. Photorealistic, natural light, no text, no logo."
                    when (val r = Ai.generateImage(mp, d.apiKeys, provider)) {
                        is Ai.Result.Ok -> mediaPaths.add(saveImage(r.value, "$id-media-${i + 1}"))
                        is Ai.Result.Err -> notes.add("Media ${i + 1} not generated: ${r.message}")
                    }
                }
                if (mediaPaths.isNotEmpty()) {
                    val lines = article.lines().toMutableList()
                    val headingIdx = lines.indices.filter { lines[it].startsWith("## ") }
                    // Insert from the end so earlier indices stay valid; spread evenly.
                    val spots = mediaPaths.indices.map { i ->
                        if (headingIdx.isEmpty()) (lines.size * (i + 1) / (mediaPaths.size + 1))
                        else headingIdx[(i * headingIdx.size / mediaPaths.size).coerceIn(0, headingIdx.lastIndex)] + 2
                    }
                    mediaPaths.indices.reversed().forEach { i ->
                        val at = spots[i].coerceIn(0, lines.size)
                        lines.add(at, "")
                        lines.add(at + 1, "![$topic](${mediaPaths[i]})")
                        lines.add(at + 2, "")
                    }
                    article = lines.joinToString("\n")
                }
            }
            val bodyText = if (article.isNotBlank()) article else brief
            // Plagiarism/originality (#12): fast local check vs the user's
            // own saved drafts/posts right after generation; the full
            // local + AI check and the save/publish gate live in Content
            // Studio. Result is stored on the draft.
            val plag = if (checkOriginality && article.isNotBlank())
                analyzePlagiarism(bodyText, plagiarismSources(d)) else null
            val draft = Draft(id, topic, bodyText, d.activeBrandId, System.currentTimeMillis(),
                template.id, websiteId = site?.id ?: "",
                featuredImagePath = featuredPath, mediaPaths = mediaPaths,
                plagiarismSimilarity = plag?.similarityPercent ?: -1,
                plagiarismCheckedAt = plag?.checkedAt ?: 0,
                plagiarismFlaggedCount = plag?.flagged?.size ?: 0)
            update { it.copy(drafts = listOf(draft) + it.drafts) }
            busy = null
            val plagNote = when {
                plag == null -> ""
                plag.needsWarning -> " Originality warning: ${plag.similarityPercent}% similar " +
                    "to your saved drafts/posts — review highlighted sentences in Content Studio."
                else -> " Originality: ${plag.similarityPercent}% local similarity."
            }
            toast(when {
                notes.isEmpty() -> "Complete draft created with ${template.name}.$plagNote"
                article.isNotBlank() -> "Draft created. " + notes.first() + plagNote
                else -> "Brief draft saved. " + notes.first()
            })
            go(Sub.Editor(id))
        }
    }

    Screen("New blog post", onBack = { go(Sub.Editor(null)) }) {
        LazyColumn(state = rememberRestoredLazyListState("blog-new")) {
            item {
                TemplateDropdown(d, templateId) { t ->
                    templateId = t.id; update { it.copy(selectedTemplateId = t.id) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Selected template's rules are applied to this article.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { go(Sub.Templates) }) { Text("Manage templates", color = Ink, fontWeight = FontWeight.SemiBold) }
                }
                Spacer(Modifier.height(8.dp))
                Field(topic, { topic = it }, "Topic")
                Spacer(Modifier.height(10.dp))
                Field(question, { question = it }, "Core Question (exact question readers ask)")
                Spacer(Modifier.height(10.dp))
                if (d.wpSites.isEmpty()) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("No website connected yet", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Connect your WordPress website to select it here and publish directly. " +
                            "Until then the article is written for ${d.activeBrand.name}.",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Add website", Modifier.fillMaxWidth(), dark = false) { go(Sub.Websites) }
                    }
                } else {
                    ExposedDropdownMenuBox(expanded = siteMenu, onExpandedChange = { siteMenu = it }) {
                        OutlinedTextField(
                            value = site?.let { "${it.name} (${it.url})" } ?: "Select website",
                            onValueChange = {}, readOnly = true, label = { Text("Website") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = siteMenu) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Ink, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                                focusedLabelColor = Ink, unfocusedLabelColor = Muted,
                                focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink))
                        ExposedDropdownMenu(expanded = siteMenu, onDismissRequest = { siteMenu = false }) {
                            d.wpSites.forEach { s ->
                                DropdownMenuItem(text = { Text("${s.name} — ${s.url}") },
                                    onClick = { websiteId = s.id; siteMenu = false })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Field(keyword, { keyword = it }, "Primary Keyword")
                Spacer(Modifier.height(14.dp))
                CardBox(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(featured, { featured = it },
                            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = OnAccent))
                        Column(Modifier.weight(1f)) {
                            Text("Generate featured image", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                            Text("One wide cover image for the post", color = Muted, fontSize = 12.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(media, { media = it },
                            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = OnAccent))
                        Column(Modifier.weight(1f)) {
                            Text("Add media inside the post", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                            Text("Images placed between article sections", color = Muted, fontSize = 12.sp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checkOriginality, { checkOriginality = it },
                            colors = CheckboxDefaults.colors(checkedColor = Accent, checkmarkColor = OnAccent))
                        Column(Modifier.weight(1f)) {
                            Text("Plagiarism / originality check", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
                            Text("After generating, compare with your saved drafts/posts. " +
                                "Full check + AI analysis in Content Studio before publishing. " +
                                "Not a web plagiarism database check.",
                                color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                    if (media) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
                            Text("How many media images?", color = Muted, fontSize = 12.sp,
                                modifier = Modifier.weight(1f))
                            CircleButton(Icons.Filled.Remove, "Fewer", bg = Soft, size = 40) {
                                if (mediaCount > 1) mediaCount-- }
                            Text("$mediaCount", fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                                color = Ink, modifier = Modifier.padding(horizontal = 14.dp))
                            CircleButton(Icons.Filled.Add, "More", bg = Soft, size = 40) {
                                if (mediaCount < 6) mediaCount++ }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                PillButton(busy ?: "Create blog brief & draft", Modifier.fillMaxWidth()) { create() }
                if (busy != null) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = Hairline)
                }
                Text("This generates the complete article" +
                    (if (featured) ", featured image" else "") +
                    (if (media) " and $mediaCount in-article media image${if (mediaCount == 1) "" else "s"}" else "") +
                    " together, using your own AI key. If image generation is not available on your key/plan, " +
                    "the draft is still saved and you are told honestly.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

// ---------- Editor / Content Studio ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(d: AppData, draftId: String?, update: ((AppData) -> AppData) -> Unit,
                 go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit,
                 goWorkspace: (() -> Unit)? = null) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val existing = d.drafts.firstOrNull { it.id == draftId }
    var title by remember(draftId) { mutableStateOf(existing?.title ?: "") }
    var body by remember(draftId) { mutableStateOf(existing?.body ?: "") }
    var templateId by remember(draftId) { mutableStateOf(existing?.templateId ?: d.selectedTemplateId) }
    var generating by remember { mutableStateOf(false) }
    var confirmGenerate by remember { mutableStateOf(false) }
    var siteId by remember(draftId) { mutableStateOf(existing?.websiteId?.ifBlank { null } ?: d.wpSites.firstOrNull()?.id ?: "") }
    var wpStatus by remember { mutableStateOf("draft") }
    var publishing by remember { mutableStateOf(false) }
    var confirmPublish by remember { mutableStateOf(false) }
    var publishResult by remember { mutableStateOf<String?>(null) }
    var siteMenu by remember { mutableStateOf(false) }
    // Plagiarism / originality check (#12) — shared engine in OriginalityTools.kt
    var plagReport by remember(draftId) { mutableStateOf<PlagiarismReport?>(null) }
    var plagCheckedText by remember(draftId) { mutableStateOf("") }
    var plagAi by remember(draftId) { mutableStateOf<AiOriginality?>(null) }
    var plagAiError by remember(draftId) { mutableStateOf<String?>(null) }
    var plagChecking by remember { mutableStateOf(false) }
    var plagRewriting by remember { mutableStateOf(false) }
    var plagRewrites by remember(draftId) { mutableStateOf<List<String>>(emptyList()) }
    var plagGateAction by remember { mutableStateOf<String?>(null) } // "save" | "publish"
    val words = body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val template = d.templates.firstOrNull { it.id == templateId } ?: d.templates.first()
    val site = d.wpSites.firstOrNull { it.id == siteId }

    fun saveDraft(showToast: Boolean = true) {
        val id = existing?.id ?: newId()
        // Save the latest check result with the draft — only when it was
        // run on exactly this text; otherwise keep prior metadata for an
        // unchanged draft, or reset to "not checked" for edited text.
        val freshReport = plagReport?.takeIf { plagCheckedText == body }
        val keepPrior = freshReport == null && existing != null && existing.body == body
        val draft = Draft(id, title.ifBlank { "Untitled" }, body, existing?.brandId ?: d.activeBrandId,
            System.currentTimeMillis(), templateId,
            websiteId = siteId.ifBlank { existing?.websiteId ?: "" },
            featuredImagePath = existing?.featuredImagePath ?: "",
            mediaPaths = existing?.mediaPaths ?: emptyList(),
            plagiarismSimilarity = freshReport?.similarityPercent
                ?: if (keepPrior) existing!!.plagiarismSimilarity else -1,
            plagiarismCheckedAt = freshReport?.checkedAt
                ?: if (keepPrior) existing!!.plagiarismCheckedAt else 0,
            plagiarismAiRisk = plagAi?.takeIf { plagCheckedText == body }?.risk
                ?: if (keepPrior) existing!!.plagiarismAiRisk else "",
            plagiarismFlaggedCount = freshReport?.flagged?.size
                ?: if (keepPrior) existing!!.plagiarismFlaggedCount else 0)
        update { it.copy(drafts = listOf(draft) + it.drafts.filter { x -> x.id != id }) }
        if (showToast) toast("Draft saved on this phone")
    }
    fun generate() {
        generating = true
        val provider = d.defaultTextProvider
        val prompt = buildString {
            appendLine(resolveTemplateText(context, d, template))
            appendLine()
            appendLine("Write the complete article now.")
            appendLine("Topic/headline: $title")
            if (body.isNotBlank()) { appendLine("Brief/notes:"); appendLine(body.take(6000)) }
            appendLine("Brand: ${d.activeBrand.name} (${d.activeBrand.website})")
            val rules = d.rules.filter { it.enabled }
            if (rules.isNotEmpty()) {
                appendLine("Extra writing rules:")
                rules.forEach { appendLine("- ${it.text}") }
            }
        }
        scope.launch {
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                    d.selectedModels[provider] ?: "", prompt)) {
                is Ai.Result.Ok -> { body = r.value; toast("Article generated with ${template.name}") }
                is Ai.Result.Err -> toast(r.message)
            }
            generating = false
        }
    }
    fun publish() {
        val s = site ?: return
        publishing = true; publishResult = null
        scope.launch {
            val mediaNotes = mutableListOf<String>()
            var html = markdownToHtml(body)
            var featuredId = 0L
            val featuredPath = existing?.featuredImagePath ?: ""
            if (featuredPath.isNotBlank()) {
                val f = java.io.File(featuredPath)
                if (f.exists()) {
                    val mime = if (f.extension.equals("jpg", true) || f.extension.equals("jpeg", true))
                        "image/jpeg" else "image/png"
                    when (val up = WordPress.uploadMedia(s, f.readBytes(), f.name, mime)) {
                        is Ai.Result.Ok -> featuredId = up.value.id
                        is Ai.Result.Err -> mediaNotes.add("Featured image upload failed: ${up.message}")
                    }
                }
            }
            (existing?.mediaPaths ?: emptyList()).forEach { path ->
                val f = java.io.File(path)
                if (f.exists() && html.contains(path)) {
                    val mime = if (f.extension.equals("jpg", true) || f.extension.equals("jpeg", true))
                        "image/jpeg" else "image/png"
                    when (val up = WordPress.uploadMedia(s, f.readBytes(), f.name, mime)) {
                        is Ai.Result.Ok -> html = html.replace(path, up.value.sourceUrl)
                        is Ai.Result.Err -> mediaNotes.add("Media upload failed (${f.name}): ${up.message}")
                    }
                }
            }
            // Any local refs that could not upload would break on the site — drop those img tags.
            html = html.replace(Regex("<img src=\"/[^\"]*\"[^>]*/>"), "")
            when (val r = WordPress.publish(s, title.ifBlank { "Untitled" }, html, wpStatus, featuredId)) {
                is Ai.Result.Ok -> {
                    publishResult = "✓ ${if (wpStatus == "publish") "Published" else "Draft saved"} on ${s.name} " +
                        "(post #${r.value.id})" + if (r.value.link.isNotBlank()) "\n${r.value.link}" else ""
                    if (mediaNotes.isNotEmpty())
                        publishResult += "\n" + mediaNotes.joinToString("\n")
                    saveDraft(showToast = false)
                }
                is Ai.Result.Err -> publishResult = "✗ ${r.message}" +
                    if (mediaNotes.isNotEmpty()) "\n" + mediaNotes.joinToString("\n") else ""
            }
            publishing = false
        }
    }


    // ---------- Plagiarism check + save/publish gate (#12) ----------
    fun plagWarnNeeded(report: PlagiarismReport, aiResult: AiOriginality?): Boolean =
        report.needsWarning || aiResult?.needsWarning == true

    fun runPlagCheck(includeAi: Boolean,
                     onDone: (PlagiarismReport, AiOriginality?) -> Unit = { _, _ -> }) {
        if (body.isBlank()) { toast("Write or generate the article first"); return }
        if (plagChecking) return
        plagChecking = true
        plagRewrites = emptyList()
        val snapshot = body
        scope.launch {
            val outcome = runPlagiarismCheck(d, snapshot, existing?.id, includeAi)
            plagReport = outcome.report
            plagAi = outcome.ai
            plagAiError = outcome.aiError
            plagCheckedText = snapshot
            plagChecking = false
            onDone(outcome.report, outcome.ai)
        }
    }

    fun applyPlagRewrites(rewrites: List<String>) {
        val report = plagReport ?: return
        val (newBody, applied) = applySentenceRewrites(body, report.flagged, rewrites)
        if (applied > 0) {
            body = newBody
            toast("Applied $applied rewrite${if (applied == 1) "" else "s"} — check again before publishing")
        } else toast("Rewrites could not be matched into the article — copy them from the report instead")
    }

    fun rewriteFlaggedSentences(applyAfter: Boolean = false) {
        val report = plagReport ?: return
        if (report.flagged.isEmpty()) {
            toast("No flagged sentences to rewrite — see the suggestions in the report")
            return
        }
        if (!aiReady(d)) {
            toast("AI rewrite needs your ${d.defaultTextProvider} key + model in Workspace")
            return
        }
        if (plagRewriting) return
        plagRewriting = true
        scope.launch {
            when (val r = runAiRewriteFlagged(d, report.flagged)) {
                is Ai.Result.Ok -> {
                    plagRewrites = r.value
                    if (applyAfter) applyPlagRewrites(r.value)
                }
                is Ai.Result.Err -> toast(r.message)
            }
            plagRewriting = false
        }
    }

    /**
     * Gate before Save draft / Publish: never hard-blocks. A fresh check
     * above 30% local similarity, or AI-flagged, warns first. Text that
     * was never checked gets a fast local check automatically (no AI
     * cost); the full local + AI check is the button in the section below.
     */
    fun plagGate(action: String, proceed: () -> Unit) {
        val report = plagReport
        if (report != null && plagCheckedText == body) {
            if (plagWarnNeeded(report, plagAi)) plagGateAction = action else proceed()
            return
        }
        // Unchanged draft with a saved low-risk result: no need to re-check.
        if (existing != null && existing.body == body &&
            existing.plagiarismSimilarity in 0..PLAGIARISM_WARN_PERCENT &&
            existing.plagiarismAiRisk != "Medium" && existing.plagiarismAiRisk != "High") {
            proceed()
            return
        }
        runPlagCheck(includeAi = false) { fresh, _ ->
            if (fresh.needsWarning) plagGateAction = action else proceed()
        }
    }

    fun attemptSaveDraft() = plagGate("save") { saveDraft() }
    fun attemptPublish() = plagGate("publish") {
        if (wpStatus == "publish") confirmPublish = true else publish()
    }

    Screen("Content Studio", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("editor-${draftId ?: "new"}"), modifier = Modifier.weight(1f)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(d.activeBrand.name, true) {}
                    Chip("${d.rules.count { it.enabled }} rules on", false) {}
                    Chip("$words words", false) {}
                }
                Spacer(Modifier.height(12.dp))
                TemplateDropdown(d, templateId) { t ->
                    templateId = t.id; update { it.copy(selectedTemplateId = t.id) }
                }
                Spacer(Modifier.height(10.dp))
                if (!existing?.featuredImagePath.isNullOrBlank()) {
                    AsyncImage(java.io.File(existing!!.featuredImagePath), "Featured image",
                        Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(24.dp)),
                        contentScale = ContentScale.Crop)
                    Spacer(Modifier.height(10.dp))
                }
                if (!existing?.mediaPaths.isNullOrEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        existing!!.mediaPaths.forEach { path ->
                            AsyncImage(java.io.File(path), "Article media",
                                Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Field(title, { title = it }, "Headline")
                Spacer(Modifier.height(10.dp))
                FixWithAiField(body, { body = it }, "Write here…", d, toast,
                    goWorkspace = goWorkspace, singleLine = false, minLines = 10,
                    contextHint = "blog / article body")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Save draft", Modifier.weight(1f)) {
                        if (title.isBlank() && body.isBlank()) toast("Nothing to save yet")
                        else if (body.isBlank()) saveDraft()
                        else attemptSaveDraft()
                    }
                    PillButton(if (generating) "Generating…" else "Generate with AI", Modifier.weight(1f), dark = false) {
                        if (!generating) {
                            if (title.isBlank()) toast("Add a headline/topic first")
                            else if (body.length > 400) confirmGenerate = true else generate()
                        }
                    }
                }
                SectionLabel("Plagiarism / originality check")
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Check this article before saving or publishing: similarity score, " +
                        "highlighted similar sentences, and rewrite help.",
                        color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    PlagiarismHonestyNote()
                    if (plagReport == null && existing != null && existing.body == body &&
                        existing.plagiarismSimilarity >= 0) {
                        Spacer(Modifier.height(8.dp))
                        Text("Last saved check: ${existing.plagiarismSimilarity}% local similarity" +
                            (if (existing.plagiarismFlaggedCount > 0)
                                ", ${existing.plagiarismFlaggedCount} flagged sentence(s)" else "") +
                            (if (existing.plagiarismAiRisk.isNotBlank())
                                ", AI risk ${existing.plagiarismAiRisk}" else "") +
                            (if (existing.plagiarismCheckedAt > 0)
                                " · ${fmtDateTime(existing.plagiarismCheckedAt)}" else ""),
                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    PillButton(if (plagChecking) "Checking…" else
                        if (aiReady(d)) "Check article (local + AI)" else "Check article",
                        Modifier.fillMaxWidth()) {
                        if (!plagChecking) runPlagCheck(includeAi = true)
                    }
                    if (plagChecking) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = Hairline)
                    }
                    if (plagReport != null && plagCheckedText != body) {
                        Spacer(Modifier.height(10.dp))
                        Text("Article changed since the last check — the score below is for the " +
                            "previous text. Save/Publish will re-check automatically.",
                            color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                plagReport?.let { report ->
                    Spacer(Modifier.height(12.dp))
                    PlagiarismReportCard(report, plagAi, plagAiError, aiReady(d),
                        plagRewriting, plagRewrites,
                        onAiCheck = { runPlagCheck(includeAi = true) },
                        onRewrite = { rewriteFlaggedSentences() },
                        onApplyRewrites = { applyPlagRewrites(plagRewrites) },
                        toast = toast)
                }
                SectionLabel("Publish to website")
                if (d.wpSites.isEmpty()) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("No WordPress website added yet", fontWeight = FontWeight.SemiBold)
                        Text("Settings → Website → WordPress → Add Website (Application Password). Then publish straight from here.",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Add website", Modifier.fillMaxWidth()) { go(Sub.Websites) }
                    }
                } else {
                    ExposedDropdownMenuBox(expanded = siteMenu, onExpandedChange = { siteMenu = it }) {
                        OutlinedTextField(
                            value = site?.let { "${it.name} (${it.url})" } ?: "Select website",
                            onValueChange = {}, readOnly = true, label = { Text("Website") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = siteMenu) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Ink, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                                focusedLabelColor = Ink, unfocusedLabelColor = Muted,
                                focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink))
                        ExposedDropdownMenu(expanded = siteMenu, onDismissRequest = { siteMenu = false }) {
                            d.wpSites.forEach { s ->
                                DropdownMenuItem(text = { Text("${s.name} — ${s.url}") },
                                    onClick = { siteId = s.id; siteMenu = false })
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("Save as Draft", wpStatus == "draft") { wpStatus = "draft" }
                        Chip("Publish live", wpStatus == "publish") { wpStatus = "publish" }
                    }
                    Spacer(Modifier.height(12.dp))
                    PillButton(if (publishing) "Publishing…" else
                        if (wpStatus == "publish") "Publish to ${site?.name ?: "website"}" else "Send draft to ${site?.name ?: "website"}",
                        Modifier.fillMaxWidth()) {
                        when {
                            publishing -> {}
                            site == null -> toast("Select a website first")
                            title.isBlank() || body.isBlank() -> toast("Headline and article text needed")
                            else -> attemptPublish()
                        }
                    }
                    publishResult?.let { res ->
                        Spacer(Modifier.height(10.dp))
                        CardBox(Modifier.fillMaxWidth()) {
                            Text(res, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            if (res.contains("http")) TextButton(onClick = {
                                clipboard.setText(AnnotatedString(res.substringAfter("\n").trim()))
                                toast("Post link copied")
                            }) { Text("Copy post link", color = Ink, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                SectionLabel("Saved drafts")
                if (d.drafts.isEmpty()) {
                    EmptyStateGraphic(ArtKind.Drafts, "No saved drafts yet",
                        "Write or generate an article above and save it — drafts stay on this phone and appear here to reopen anytime.")
                    Spacer(Modifier.height(12.dp))
                }
            }
            items(d.drafts, key = { it.id }, contentType = { "draft" }) { dr ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { go(Sub.Editor(dr.id)) }) {
                        Text(dr.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        Text(fmtDateTime(dr.updated), color = Muted, fontSize = 12.sp)
                    }
                    IconButton(onClick = { update { it.copy(drafts = it.drafts.filter { x -> x.id != dr.id }) } }) {
                        Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                }
                HorizontalDivider(color = Hairline)
            }
        }
    }
    if (confirmGenerate) {
        AlertDialog(onDismissRequest = { confirmGenerate = false },
            title = { Text("Replace current text?") },
            text = { Text("AI generation with “${template.name}” will replace the article text in the editor. Save the draft first if you want to keep it.") },
            confirmButton = { TextButton(onClick = { confirmGenerate = false; generate() }) {
                Text("Generate", color = Ink, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { confirmGenerate = false }) { Text("Cancel", color = Muted) } })
    }
    if (confirmPublish) {
        AlertDialog(onDismissRequest = { confirmPublish = false },
            title = { Text("Publish live?") },
            text = { Text("“$title” will go live on ${site?.name} (${site?.url}) immediately.") },
            confirmButton = { TextButton(onClick = { confirmPublish = false; publish() }) {
                Text("Publish", color = Ink, fontWeight = FontWeight.SemiBold) } },
            dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel", color = Muted) } })
    }
    plagGateAction?.let { action ->
        val report = plagReport
        AlertDialog(onDismissRequest = { plagGateAction = null }, containerColor = Card,
            title = { Text("Originality warning", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text(buildString {
                        if (report != null) {
                            append("${report.similarityPercent}% local similarity with your saved " +
                                "drafts/posts")
                            if (report.flagged.isNotEmpty())
                                append(", ${report.flagged.size} flagged sentence(s)")
                            append(". ")
                        }
                        plagAi?.let {
                            if (it.needsWarning)
                                append("AI originality opinion: ${it.risk} risk. ")
                        }
                        append("This is not a web plagiarism database check — but rewriting the " +
                            "highlighted sentences is safer before you " +
                            if (action == "save") "save this draft." else "publish.")
                    }, fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
                    Spacer(Modifier.height(16.dp))
                    PillButton("Rewrite flagged sentences", Modifier.fillMaxWidth()) {
                        plagGateAction = null
                        rewriteFlaggedSentences(applyAfter = true)
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("Check again (local + AI)", Modifier.fillMaxWidth(), dark = false) {
                        plagGateAction = null
                        runPlagCheck(includeAi = true) { fresh, freshAi ->
                            if (plagWarnNeeded(fresh, freshAi)) plagGateAction = action
                            else toast("Check passed — you can ${if (action == "save") "save" else "publish"} now")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PillButton("Continue anyway", Modifier.fillMaxWidth(), dark = false) {
                        plagGateAction = null
                        if (action == "save") saveDraft()
                        else if (wpStatus == "publish") confirmPublish = true
                        else publish()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { plagGateAction = null }) {
                    Text("Cancel", color = Muted)
                }
            })
    }
}


// ---------- Writing rules + template ----------
@Composable
fun RulesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, back: () -> Unit) {
    var newRule by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("Brand") }
    Screen("Writing Rules", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("rules")) {
            item {
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Expert Blog Writer", fontWeight = FontWeight.Bold)
                            Text("Default blog template · editable", color = Muted, fontSize = 12.sp)
                        }
                        Switch(d.blogTemplateEnabled, { v -> update { it.copy(blogTemplateEnabled = v) } })
                    }
                    TextButton(onClick = { go(Sub.Templates) }) { Text("Manage all templates", color = Ink) }
                }
                SectionLabel("Your rules")
            }
            items(d.rules, key = { it.id }, contentType = { "rule" }) { r ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${r.scope} rule", color = Muted, fontSize = 12.sp)
                        }
                        Switch(r.enabled, { v -> update { it.copy(rules = it.rules.map { x -> if (x.id == r.id) x.copy(enabled = v) else x }) } })
                        IconButton(onClick = { update { it.copy(rules = it.rules.filter { x -> x.id != r.id }) } }) {
                            Icon(Icons.Filled.Delete, "Delete", tint = Muted) }
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Global", "Brand", "SEO", "Platform").forEach { s -> Chip(s, scope == s) { scope = s } }
                }
                Spacer(Modifier.height(10.dp))
                Field(newRule, { newRule = it }, "New rule, e.g. Never say “finished buttons”")
                Spacer(Modifier.height(10.dp))
                PillButton("Add rule", Modifier.fillMaxWidth()) {
                    if (newRule.isNotBlank()) {
                        update { it.copy(rules = it.rules + Rule(newId(), newRule.trim(), scope, true)) }
                        newRule = ""
                    }
                }
                Text("Rules are checked for conflicts and applied before every AI generation once the backend is connected.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

// ---------- Templates list / edit ----------
@Composable
fun TemplatesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    Screen("Article Templates", onBack = back) {
        Text("Add your own templates and rules. Pick one from the dropdown in Content Studio when writing or generating.",
            color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        LazyColumn(state = rememberRestoredLazyListState("templates"), modifier = Modifier.weight(1f)) {
            items(d.templates, key = { it.id }, contentType = { "template" }) { t ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name,
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(if (t.id == "expert") "Default · your official blog template"
                                 else "${t.text.length} characters",
                                color = Muted, fontSize = 12.sp)
                        }
                        if (t.id == d.selectedTemplateId)
                            Text("IN USE", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Green)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        PillButton("Use", Modifier.weight(1f), dark = t.id != d.selectedTemplateId) {
                            update { it.copy(selectedTemplateId = t.id) }; toast("${t.name} selected") }
                        PillButton("Edit", Modifier.weight(1f), dark = false) { go(Sub.TemplateEdit(t.id)) }
                        if (t.id != "expert") PillButton("Delete", Modifier.weight(1f), dark = false) {
                            update { data -> data.copy(
                                templates = data.templates.filter { it.id != t.id },
                                selectedTemplateId = if (data.selectedTemplateId == t.id) "expert" else data.selectedTemplateId) }
                            toast("Template deleted") }
                    }
                }
            }
        }
        PillButton("+ Add new template", Modifier.fillMaxWidth()) { go(Sub.TemplateEdit(newId())) }
    }
}

@Composable
fun TemplateEditScreen(d: AppData, id: String, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val existing = d.templates.firstOrNull { it.id == id }
    var name by remember(id) { mutableStateOf(existing?.name ?: "") }
    var text by remember(id) { mutableStateOf(
        existing?.let { resolveTemplateText(context, d, it) } ?: "") }
    Screen(if (existing == null) "New template" else "Edit template", onBack = back) {
        Field(name, { name = it }, "Template name, e.g. Product Review Writer")
        Spacer(Modifier.height(10.dp))
        Text("Write the full rules/instructions. Placeholders [INSERT TOPIC], [INSERT EXACT QUESTION], " +
            "[INSERT BRAND OR WEBSITE, OPTIONAL], [INSERT PRIMARY KEYWORD] are filled automatically.",
            color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Field(text, { text = it }, "Template text / rules", Modifier.weight(1f), singleLine = false, minLines = 14)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Save template", Modifier.weight(1f)) {
                if (name.isBlank()) { toast("Give the template a name"); return@PillButton }
                if (text.isBlank()) { toast("Template text is empty"); return@PillButton }
                val t = ArticleTemplate(id, name.trim(), text)
                update { data -> data.copy(
                    templates = if (existing == null) data.templates + t
                                else data.templates.map { if (it.id == id) t else it },
                    selectedTemplateId = id,
                    blogTemplateText = if (id == "expert") text else data.blogTemplateText) }
                toast("Template saved and selected")
                back()
            }
            if (id == "expert") PillButton("Reset original", Modifier.weight(1f), dark = false) {
                val asset = try { context.assets.open("blog_writer_template.md").bufferedReader().readText() }
                            catch (_: Exception) { "" }
                text = asset
                update { data -> data.copy(blogTemplateText = "",
                    templates = data.templates.map { if (it.id == "expert") it.copy(text = "") else it }) }
                toast("Original Expert Blog Writer restored")
            }
        }
    }
}

// ---------- Settings > Website > WordPress ----------
@Composable
fun WebsitesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    Screen("Website", onBack = back) {
        SectionLabel("WordPress")
        if (d.wpSites.isEmpty()) {
            CardBox(Modifier.fillMaxWidth()) {
                Text("No website connected yet", fontWeight = FontWeight.SemiBold, color = Ink)
                Text("Add your WordPress site with an Application Password, then publish articles straight from Content Studio.",
                    color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
        LazyColumn(state = rememberRestoredLazyListState("websites"), modifier = Modifier.weight(1f)) {
            items(d.wpSites, key = { it.id }, contentType = { "website" }) { s ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                            color = Ink, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f))
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Accent)
                            .padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text("Connected", color = OnAccent, fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold) }
                    }
                    Text("${s.url}\nUser: ${s.username} · App password: ••••••••",
                        color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        PillButton("Edit / Test", Modifier.weight(1f)) { go(Sub.WpEdit(s.id)) }
                        PillButton("Delete", Modifier.weight(1f), dark = false) {
                            update { it.copy(wpSites = it.wpSites.filter { x -> x.id != s.id }) }
                            toast("Website removed") }
                    }
                }
            }
        }
        PillButton("+ Add Website", Modifier.fillMaxWidth()) { go(Sub.WpEdit(null)) }
    }
}

@Composable
fun WpEditScreen(d: AppData, id: String?, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val existing = d.wpSites.firstOrNull { it.id == id }
    val scope = rememberCoroutineScope()
    var name by remember(id) { mutableStateOf(existing?.name ?: "") }
    var url by remember(id) { mutableStateOf(existing?.url ?: "") }
    var username by remember(id) { mutableStateOf(existing?.username ?: "") }
    var password by remember(id) { mutableStateOf(existing?.appPassword ?: "") }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }

    fun currentSite() = WpSite(existing?.id ?: newId(), name.trim().ifBlank { url.trim() },
        url.trim(), username.trim(), password.trim())
    fun save(showToast: Boolean = true): Boolean {
        if (url.isBlank() || username.isBlank() || password.isBlank()) {
            status = "Site URL, username and Application Password are all needed."; statusOk = false
            return false
        }
        val s = currentSite()
        update { data -> data.copy(wpSites =
            if (existing == null) data.wpSites + s else data.wpSites.map { if (it.id == s.id) s else it }) }
        if (showToast) toast("Website saved")
        return true
    }

    Screen(if (existing == null) "Add Website" else "Edit Website", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("wp-edit-${id ?: "new"}")) {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Text("How to get an Application Password", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("1. Open your WordPress Dashboard\n" +
                        "2. Users → Profile\n" +
                        "3. Scroll to “Application Passwords”\n" +
                        "4. Name it DigitalRoom → Add New\n" +
                        "5. Copy the password shown (once only) and paste it below\n\n" +
                        "Use a dedicated Author/Editor user if possible — never share this password in chat. " +
                        "It is stored only on this phone.",
                        color = Muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                Field(name, { name = it }, "Site name, e.g. My Website")
                Spacer(Modifier.height(10.dp))
                Field(url, { url = it }, "Site URL, e.g. https://buttonblank.com")
                Spacer(Modifier.height(10.dp))
                Field(username, { username = it }, "WordPress username")
                Spacer(Modifier.height(10.dp))
                Field(password, { password = it }, "Application Password", password = true)
                status?.let { st ->
                    Spacer(Modifier.height(10.dp))
                    Text(st, color = if (statusOk) Green else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(if (testing) "Testing…" else "Test connection", Modifier.weight(1f), dark = false) {
                        if (!testing) {
                            testing = true; status = null
                            scope.launch {
                                when (val r = WordPress.testConnection(currentSite())) {
                                    is Ai.Result.Ok -> { statusOk = true; status = "✓ Connected as ${r.value}" }
                                    is Ai.Result.Err -> { statusOk = false; status = r.message }
                                }
                                testing = false
                            }
                        }
                    }
                    PillButton("Save website", Modifier.weight(1f)) { if (save()) back() }
                }
            }
        }
    }
}


// ---------- Fashion / Image ----------
@Composable
fun FashionScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    var modelUri by remember { mutableStateOf<String?>(null) }
    var garmentUri by remember { mutableStateOf<String?>(null) }
    val pickModel = rememberImagePicker { modelUri = it.toString() }
    val pickGarment = rememberImagePicker { garmentUri = it.toString() }
    val hasKey = !d.apiKeys["FASHN AI"].isNullOrBlank()
    Screen("Fashion Studio", onBack = back) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ImageSlot("Model photo", modelUri, Modifier.weight(1f)) { pickModel() }
            ImageSlot("Garment photo", garmentUri, Modifier.weight(1f)) { pickGarment() }
        }
        Spacer(Modifier.height(14.dp))
        CardBox(Modifier.fillMaxWidth()) {
            Text("Provider: FASHN AI (dedicated try-on)", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(when {
                !hasKey -> "No FASHN API key saved yet (Workspace → AI providers)."
                else -> "Key saved. Backend generation is not available yet — try-on switches on when the generation backend launches."
            }, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        PillButton("Generate try-on", Modifier.fillMaxWidth()) {
            when {
                modelUri == null || garmentUri == null -> toast("Pick both a model and a garment photo first")
                !hasKey -> toast("Add your FASHN key in Workspace → AI providers first")
                else -> toast("Backend generation is not available yet — no fake result shown")
            }
        }
        if (modelUri != null || garmentUri != null) {
            Spacer(Modifier.height(10.dp))
            PillButton("Save picks to Assets", Modifier.fillMaxWidth(), dark = false) {
                val add = listOfNotNull(
                    modelUri?.let { newAsset("Model", it, "Fashion Try-On", "photo") },
                    garmentUri?.let { newAsset("Garment", it, "Fashion Try-On", "photo") })
                update { it.copy(assets = upsertAssets(it.assets, add)) }
                toast("Saved to Assets")
            }
        }
        Text("Identity and garment preservation are checked before any result is saved. Gemini/OpenAI are general editors, not dedicated try-on.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun ImageSlot(label: String, uri: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(190.dp).clip(RoundedCornerShape(24.dp)).background(Soft)
        .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (uri != null) AsyncImage(uri, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            Icon(Icons.Filled.AddAPhoto, null, tint = Muted, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("Tap to pick", color = Muted, fontSize = 12.sp)
        }
    }
}

// ---------- Social composer ----------
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
val SOCIAL_PLATFORMS = listOf("Instagram", "Facebook", "TikTok", "YouTube",
    "Threads", "LinkedIn", "Pinterest", "X")

data class PlatformGuide(val platform: String, val account: String, val steps: List<String>,
                         val gates: String, val media: String, val url: String)

val PLATFORM_GUIDES = listOf(
    PlatformGuide("Instagram", "Instagram Business or Creator (professional) account. Personal accounts cannot post by API.",
        listOf("Go to developers.facebook.com and create a Meta app (type: Business).",
            "Add the Instagram product and choose Instagram Login.",
            "Add permissions: instagram_business_basic and instagram_business_content_publish.",
            "Connect your Instagram professional account to the app as a tester/admin.",
            "Posting flow: create a media container, then call media_publish."),
        "Your own account works with Standard Access. Posting for other people needs Meta App Review + Business Verification (Advanced Access). Long-lived tokens last 60 days and must be refreshed.",
        "Images must be JPEG, max 8 MB, aspect ratio 4:5 to 1.91:1, hosted on a public URL. Reels are video.",
        "https://developers.facebook.com"),
    PlatformGuide("Facebook", "A Facebook Page you admin (not a personal profile).",
        listOf("Go to developers.facebook.com and create a Meta app (type: Business).",
            "Add Facebook Login and the Pages API.",
            "Add permissions: pages_manage_posts and pages_read_engagement.",
            "Connect the Page and get a Page access token.",
            "Post with POST /{page-id}/feed (or /photos, /videos for media)."),
        "Your own Page works with Standard Access. Other people's Pages need Meta App Review + Business Verification.",
        "Photos/videos are uploaded to the Page or linked from a public URL. Scheduled posts can use Facebook's own scheduling.",
        "https://developers.facebook.com"),
    PlatformGuide("TikTok", "A TikTok creator account (any account can become a creator account in TikTok settings).",
        listOf("Go to developers.tiktok.com and register a developer app.",
            "Add Login Kit and the Content Posting API products.",
            "Request scopes: video.publish (Direct Post) and/or video.upload (send to inbox as draft).",
            "Set your redirect URI and connect your TikTok account.",
            "Build the posting screen exactly as TikTok's audit rules require (see below)."),
        "Until TikTok audits your app, Direct Post is private only (SELF_ONLY), private accounts only, max 5 users per 24 hours. The audit checks your in-app posting screen: creator info shown, privacy dropdown with no default, interaction toggles off by default, commercial-content disclosure. Upload-to-inbox drafts work without the full audit.",
        "Video (MP4/MOV) or photo posts. Direct Post needs the video on a verified public URL or direct file upload in chunks.",
        "https://developers.tiktok.com"),
    PlatformGuide("YouTube", "A YouTube channel owned by the Google account that connects.",
        listOf("Go to console.cloud.google.com and create a project.",
            "Enable YouTube Data API v3.",
            "Create OAuth 2.0 credentials and add scope: youtube.upload.",
            "Connect the channel owner's Google account (an API key cannot upload).",
            "Upload with videos.insert; schedule with privacyStatus=private + publishAt."),
        "Google OAuth verification is needed for public use. In Testing mode, refresh tokens expire every 7 days. Since Nov 2026 unverified projects are no longer locked to private uploads.",
        "Default quota allows about 100 uploads per day. Video files upload directly (resumable upload).",
        "https://console.cloud.google.com"),
    PlatformGuide("Threads", "A Threads profile linked to your Instagram account.",
        listOf("Go to developers.facebook.com and create a Meta app.",
            "Add the Threads API product.",
            "Add permissions: threads_basic and threads_content_publish.",
            "Connect your Threads profile and get a long-lived token.",
            "Create a container, then publish it (same pattern as Instagram)."),
        "Your own profile works with Standard Access; other people's profiles need Meta App Review.",
        "Text, image or video posts; media must be on a public URL.",
        "https://developers.facebook.com"),
    PlatformGuide("LinkedIn", "A LinkedIn profile, or a Company Page you admin for organization posting.",
        listOf("Go to developer.linkedin.com and create an app linked to your Company Page.",
            "Add Sign In with LinkedIn and Share on LinkedIn products.",
            "Request scope w_member_social (personal) or w_organization_social (Page, needs approval).",
            "Connect your account and post via the Posts API."),
        "Personal posting is self-serve. Organization/Page posting needs LinkedIn partner approval.",
        "Text, image and video posts; media is uploaded to LinkedIn first.",
        "https://developer.linkedin.com"),
    PlatformGuide("Pinterest", "A Pinterest business account.",
        listOf("Go to developers.pinterest.com and create an app.",
            "Request scopes: boards:read, boards:write, pins:read, pins:write.",
            "Connect your business account with OAuth.",
            "Create Pins on a board with the Pins API."),
        "Trial access first; standard access needs Pinterest app review.",
        "Pins need an image (or video) and a destination link; images can be uploaded or linked.",
        "https://developers.pinterest.com"),
    PlatformGuide("X", "An X account with a paid API plan (posting is not free).",
        listOf("Go to developer.x.com and create a project + app.",
            "Enable OAuth 2.0 with scopes tweet.write, media.write, users.read, offline.access.",
            "Connect your X account.",
            "Upload media first, then create the post with the media id."),
        "X API posting requires a paid tier (Basic or higher). Free tier is very limited/write-only for your own account.",
        "Images/GIF/video upload via media endpoint; note links in posts cost more on X pricing.",
        "https://developer.x.com")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HowToConnectSection() {
    val context = LocalContext.current
    var open by remember { mutableStateOf<String?>(null) }
    SectionLabel("How to connect accounts")
    Text("What each platform needs for direct API posting. Tap a platform to open its guide.",
        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
    PLATFORM_GUIDES.forEach { g ->
        val expanded = open == g.platform
        CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().clickable { open = if (expanded) null else g.platform },
                verticalAlignment = Alignment.CenterVertically) {
                PlatformIcon(g.platform, 44)
                Spacer(Modifier.width(12.dp))
                Text(g.platform, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    color = Ink, modifier = Modifier.weight(1f))
                Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    if (expanded) "Collapse" else "Expand", tint = Muted)
            }
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(top = 12.dp)) {
                    SOCIAL_SPECS[g.platform]?.let { spec ->
                        Text("Credentials to paste in Workspace → Social accounts",
                            fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                        spec.fields.forEach { f ->
                            Text("• ${f.label}" + if (f.required) "" else " (optional)" +
                                if (f.hint.isNotBlank()) " — ${f.hint}" else "",
                                color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 3.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Text("Account needed", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                    Text(g.account, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Steps", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                    g.steps.forEachIndexed { i, step ->
                        Text("${i + 1}. $step", color = Muted, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 3.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Review / audit", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                    Text(g.gates, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Media rules", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                    Text(g.media, color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("In DigiRoom: add the account in Workspace → Social accounts with the " +
                        "credentials above, then Test connection. Facebook Page text/link posts " +
                        "publish directly by API; other platforms post via share sheet / schedule " +
                        "queue until their media-upload + backend OAuth phase.",
                        fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink)
                    Spacer(Modifier.height(10.dp))
                    PillButton("Open developer site", Modifier.fillMaxWidth(), dark = false) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g.url)))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ComposerScreen(d: AppData, postId: String?, prefillCaption: String = "",
                   prefillMediaUri: String = "",
                   update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                   goWorkspace: () -> Unit, toast: (String) -> Unit,
                   prefillMediaUris: List<String> = emptyList()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = d.posts.firstOrNull { it.id == postId }
    var caption by remember(postId, prefillCaption) {
        mutableStateOf(existing?.caption ?: prefillCaption) }
    var selectedAccounts by remember(postId) {
        mutableStateOf(existing?.accountIds?.toSet() ?: emptySet()) }
    var mediaUris by remember(postId, prefillMediaUri, prefillMediaUris) {
        mutableStateOf(existing?.mediaUris
            ?: prefillMediaUris.ifEmpty {
                if (prefillMediaUri.isNotBlank()) listOf(prefillMediaUri)
                else emptyList() }) }
    var whenMs by remember(postId) { mutableStateOf(existing?.epochMillis ?: (System.currentTimeMillis() + 3600_000)) }
    var mode by remember { mutableStateOf("now") } // now | schedule
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var aiBusy by remember { mutableStateOf(false) }
    val fields = remember(postId) {
        mutableStateMapOf<String, String>().apply { putAll(existing?.platformFields ?: emptyMap()) } }
    fun field(key: String): String = fields[key] ?: ""
    fun setField(key: String, v: String) { fields[key] = v }
    val pickMedia = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        mediaUris = (mediaUris + uris.map { it.toString() }).distinct()
    }
    val selected = d.socialAccounts.filter { it.id in selectedAccounts }
    val platforms = selected.map { it.platform }.distinct()
    val completeAccounts = d.socialAccounts.filter { socialIsComplete(it) }
    val incompleteAccounts = d.socialAccounts.filter { !socialIsComplete(it) }

    fun savePost(status: String): Post {
        val id = existing?.id ?: newId()
        val post = Post(id, caption.trim(), platforms, d.activeBrandId, whenMs, status,
            accountIds = selectedAccounts.toList(), mediaUris = mediaUris,
            platformFields = fields.filterValues { it.isNotBlank() })
        update { it.copy(
            posts = (listOf(post) + it.posts.filter { x -> x.id != id })
                .sortedBy { x -> x.epochMillis },
            // Auto-save the post (media + caption) into Assets; re-saving
            // the same post updates the same asset instead of duplicating.
            assets = upsertAssets(it.assets,
                listOf(postAsset(id, post.caption, post.mediaUris)))) }
        return post
    }
    fun shareNow() {
        val extra = buildString {
            append(caption.trim())
            val fc = field("Instagram.firstComment")
            if (fc.isNotBlank()) append("\n\nFirst comment: $fc")
            val link = field("Facebook.link").ifBlank { field("LinkedIn.link") }
                .ifBlank { field("Pinterest.link") }
            if (link.isNotBlank() && !caption.contains(link)) append("\n$link")
        }
        val uris = mediaUris.map { Uri.parse(it) }
        val intent = if (uris.isEmpty()) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, extra) }
        } else if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = context.contentResolver.getType(uris[0]) ?: "image/*"
                putExtra(Intent.EXTRA_STREAM, uris[0])
                putExtra(Intent.EXTRA_TEXT, extra)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                putExtra(Intent.EXTRA_TEXT, extra)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        context.startActivity(Intent.createChooser(intent, "Post to…"))
    }
    fun aiAssist(kind: String) {
        val provider = d.defaultTextProvider
        val key = d.apiKeys[provider] ?: ""
        val model = d.selectedModels[provider] ?: ""
        if (key.isBlank() || model.isBlank()) {
            toast("Add a $provider key + model in Workspace first"); return }
        if (caption.isBlank()) {
            toast("Write a topic or rough caption first, then tap AI"); return }
        val prompt = when (kind) {
            "generate" -> "Write one ready-to-post social media caption about: ${caption.trim()}\n" +
                "Platforms: ${platforms.joinToString().ifBlank { "general" }}. " +
                "Brand: ${d.activeBrand.name}. Include a clear call to action. " +
                "Reply with the caption only, no explanation."
            "improve" -> "Improve this caption: stronger hook, clearer call to action, " +
                "keep the same language and meaning. Reply with the improved caption only.\n\n${caption.trim()}"
            else -> "Give 5 relevant hashtags for this caption as one line, " +
                "hashtags only, no explanation:\n\n${caption.trim()}"
        }
        aiBusy = true
        scope.launch {
            when (val r = Ai.generateText(provider, key, model, prompt)) {
                is Ai.Result.Ok -> {
                    caption = if (kind == "hashtags")
                        caption.trim() + "\n\n" + r.value.trim() else r.value.trim()
                    toast("AI caption ready")
                }
                is Ai.Result.Err -> toast(r.message)
            }
            aiBusy = false
        }
    }
    fun postNow() {
        savePost("Ready to post")
        val fbAccounts = selected.filter { it.platform == "Facebook" }
        val others = selected.filter { it.platform != "Facebook" }
        // Facebook Page text/link posts go direct by API when no media attached.
        if (fbAccounts.isNotEmpty() && mediaUris.isEmpty()) {
            scope.launch {
                val results = fbAccounts.map { acc ->
                    acc.handle to SocialApi.postToFacebookPage(
                        acc, caption.trim(), field("Facebook.link")) }
                val ok = results.filter { it.second is Ai.Result.Ok }
                val failed = results.filter { it.second is Ai.Result.Err }
                when {
                    failed.isEmpty() && others.isEmpty() ->
                        toast("Posted to Facebook Page ✓")
                    failed.isEmpty() -> {
                        toast("Posted to Facebook ✓ — share into the other apps now")
                        shareNow()
                    }
                    else -> {
                        toast("Facebook post failed: " +
                            (failed.first().second as Ai.Result.Err).message)
                        shareNow()
                    }
                }
            }
        } else {
            toast("Saved as Ready to post — share into the platform app now.")
            shareNow()
        }
    }

    Screen("Social Composer", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("composer-${postId ?: "new"}")) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Chip(d.activeBrand.name, true) {}
                    Chip("${d.publishingMode} mode", false) {}
                }
                SectionLabel("Post to")
                if (completeAccounts.isEmpty()) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("No connected accounts", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Accounts are connected in Workspace → Social accounts with their " +
                            "real API credentials (username alone cannot post). Connect one " +
                            "there, then come back to post or schedule.",
                            color = Muted, fontSize = 13.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(vertical = 8.dp))
                        PillButton("Go to Workspace settings", Modifier.fillMaxWidth()) { goWorkspace() }
                    }
                    Spacer(Modifier.height(8.dp))
                } else {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        completeAccounts.forEach { acc ->
                            val isSel = acc.id in selectedAccounts
                            Column(
                                Modifier.width(104.dp).clip(RoundedCornerShape(24.dp))
                                    .background(if (isSel) Accent else Card)
                                    .clickable { selectedAccounts =
                                        if (isSel) selectedAccounts - acc.id else selectedAccounts + acc.id }
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                PlatformIcon(acc.platform, 44)
                                Spacer(Modifier.height(6.dp))
                                Text(acc.handle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                    color = if (isSel) OnAccent else Ink, maxLines = 1)
                                Text(acc.platform, fontSize = 12.sp,
                                    color = if (isSel) OnAccent else Muted, maxLines = 1)
                                Text(socialStatus(acc), fontSize = 11.sp,
                                    color = if (isSel) OnAccent else Green, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Tap accounts to choose where this post goes.",
                        color = Muted, fontSize = 12.sp)
                }
                if (incompleteAccounts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        incompleteAccounts.forEach { acc ->
                            Row(verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)) {
                                PlatformIcon(acc.platform, 32)
                                Spacer(Modifier.width(10.dp))
                                Text("${acc.platform} ${acc.handle} — setup incomplete",
                                    fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f))
                            }
                        }
                        Text("Finish their API setup in Workspace → Social accounts to post to them.",
                            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
                        PillButton("Open Workspace settings", Modifier.fillMaxWidth(), dark = false) {
                            goWorkspace() }
                    }
                }

                SectionLabel("Caption")
                Field(caption, { caption = it }, "Caption", singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(if (aiBusy) "AI working…" else "✨ AI generate caption", false) {
                        if (!aiBusy) aiAssist("generate") }
                    Chip("Improve with AI", false) { if (!aiBusy) aiAssist("improve") }
                    Chip("AI hashtags", false) { if (!aiBusy) aiAssist("hashtags") }
                }
                if ("X" in platforms && caption.contains("http"))
                    Text("Heads-up: X charges more for posts containing a link.", color = Muted,
                        fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                if (caption.isNotBlank())
                    Text("${caption.length} characters" +
                        if ("X" in platforms) " · X limit 280" else "",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))

                SectionLabel("Media")
                if (mediaUris.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        mediaUris.forEach { uri ->
                            Box {
                                AsyncImage(Uri.parse(uri), "Post media",
                                    Modifier.size(84.dp).clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop)
                                IconButton(onClick = { mediaUris = mediaUris - uri },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp)
                                        .clip(CircleShape).background(TrueBlack)) {
                                    Icon(Icons.Filled.Close, "Remove media", tint = Accent,
                                        modifier = Modifier.size(15.dp)) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                PillButton("Add photos / video", Modifier.fillMaxWidth(), dark = false) {
                    pickMedia.launch(arrayOf("image/*", "video/*")) }
                Spacer(Modifier.height(8.dp))
                PillButton("Preview post", Modifier.fillMaxWidth(), dark = false) {
                    showPreview = true }

                if (platforms.isNotEmpty()) {
                    SectionLabel("Call to action & platform options")
                    platforms.forEach { platform ->
                        CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PlatformIcon(platform, 34)
                                Spacer(Modifier.width(10.dp))
                                Text(platform, fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp, color = Ink)
                            }
                            Spacer(Modifier.height(12.dp))
                            when (platform) {
                                "Facebook" -> {
                                    Field(field("Facebook.link"),
                                        { setField("Facebook.link", it) }, "Link (optional)")
                                    Spacer(Modifier.height(10.dp))
                                    Row(Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("None", "Learn More", "Shop Now", "Send Message",
                                            "Call Now", "Sign Up").forEach { cta ->
                                            Chip(cta, field("Facebook.cta") == cta) {
                                                setField("Facebook.cta", cta) }
                                        }
                                    }
                                    Text("Text/link posts publish directly to your Page by API.",
                                        color = Muted, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp))
                                }
                                "Instagram" -> {
                                    Field(field("Instagram.firstComment"),
                                        { setField("Instagram.firstComment", it) },
                                        "First comment (hashtags go here)", singleLine = false)
                                    Text("Links in captions are not clickable — put the link in bio " +
                                        "and say “link in bio” in the caption.",
                                        color = Muted, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp))
                                }
                                "TikTok" -> {
                                    Field(field("TikTok.title"),
                                        { setField("TikTok.title", it) }, "Video title")
                                    Spacer(Modifier.height(10.dp))
                                    Row(Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Public", "Friends", "Private").forEach { p ->
                                            Chip(p, field("TikTok.privacy") == p) {
                                                setField("TikTok.privacy", p) }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Allow Duet", fontSize = 13.sp, color = Ink,
                                            modifier = Modifier.weight(1f))
                                        Switch(checked = field("TikTok.duet") == "true",
                                            onCheckedChange = {
                                                setField("TikTok.duet", it.toString()) })
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Allow Stitch", fontSize = 13.sp, color = Ink,
                                            modifier = Modifier.weight(1f))
                                        Switch(checked = field("TikTok.stitch") == "true",
                                            onCheckedChange = {
                                                setField("TikTok.stitch", it.toString()) })
                                    }
                                    Text("Until TikTok audits the app, API posts stay private — " +
                                        "share-sheet posting uses these settings as your checklist.",
                                        color = Muted, fontSize = 12.sp)
                                }
                                "YouTube" -> {
                                    Field(field("YouTube.title"),
                                        { setField("YouTube.title", it) }, "Video title")
                                    Spacer(Modifier.height(10.dp))
                                    Field(field("YouTube.description"),
                                        { setField("YouTube.description", it) },
                                        "Description", singleLine = false, minLines = 2)
                                    Spacer(Modifier.height(10.dp))
                                    Field(field("YouTube.tags"),
                                        { setField("YouTube.tags", it) }, "Tags (comma separated)")
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Public", "Unlisted", "Private").forEach { v ->
                                            Chip(v, field("YouTube.visibility") == v) {
                                                setField("YouTube.visibility", v) }
                                        }
                                    }
                                }
                                "X" -> {
                                    Field(field("X.link"),
                                        { setField("X.link", it) }, "Link (optional)")
                                    Text("Links cost more on X API pricing — add only if needed.",
                                        color = Muted, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp))
                                }
                                "LinkedIn" -> {
                                    Field(field("LinkedIn.link"),
                                        { setField("LinkedIn.link", it) }, "Article / link URL (optional)")
                                }
                                "Pinterest" -> {
                                    Field(field("Pinterest.title"),
                                        { setField("Pinterest.title", it) }, "Pin title")
                                    Spacer(Modifier.height(10.dp))
                                    Field(field("Pinterest.link"),
                                        { setField("Pinterest.link", it) }, "Destination link")
                                    Text("Board comes from your Pinterest account setup in Workspace.",
                                        color = Muted, fontSize = 12.sp,
                                        modifier = Modifier.padding(top = 8.dp))
                                }
                                "Threads" -> {
                                    Row(Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("Everyone", "Profiles you follow",
                                            "Mentioned only").forEach { r ->
                                            Chip("Replies: $r", field("Threads.replyControl") == r) {
                                                setField("Threads.replyControl", r) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                SectionLabel("When")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Post now", mode == "now") { mode = "now" }
                    Chip("Schedule", mode == "schedule") { mode = "schedule" }
                }
                if (mode == "schedule") {
                    Spacer(Modifier.height(10.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(fmtDateTime(whenMs), fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Your phone timezone. Scheduled posts wait in Calendar.",
                            color = Muted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 10.dp)) {
                            PillButton("Date", Modifier.weight(1f), dark = false) { showDate = true }
                            PillButton("Time", Modifier.weight(1f), dark = false) { showTime = true }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                val approval = d.publishingMode == "Approval"
                PillButton(when {
                    approval -> "Send for approval"
                    mode == "now" -> "Post now"
                    else -> "Schedule post"
                }, Modifier.fillMaxWidth()) {
                    when {
                        caption.isBlank() && field("YouTube.title").isBlank() ->
                            toast("Write a caption first")
                        selectedAccounts.isEmpty() ->
                            toast("Select at least one connected account")
                        approval -> {
                            savePost("Needs approval"); toast("Sent to Approvals"); back() }
                        mode == "now" -> postNow()
                        else -> {
                            savePost("Scheduled"); toast("Scheduled in Calendar"); back() }
                    }
                }
                Text("Facebook Page text/link posts publish directly by API. Other platforms " +
                    "open the Android share sheet so you can publish into their apps; scheduled " +
                    "posts wait in Calendar. Direct API posting for the rest needs their " +
                    "media-upload flows + backend OAuth phase.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    if (showPreview) PostPreviewDialog(caption, mediaUris,
        selected.firstOrNull()?.handle ?: "", platforms) { showPreview = false }
    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = whenMs)
        DatePickerDialog(onDismissRequest = { showDate = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { sel ->
                    val c = Calendar.getInstance().apply { timeInMillis = whenMs }
                    val s2 = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = sel }
                    c.set(s2.get(Calendar.YEAR), s2.get(Calendar.MONTH), s2.get(Calendar.DAY_OF_MONTH))
                    whenMs = c.timeInMillis
                }; showDate = false
            }) { Text("OK", color = Ink) }
        }) { DatePicker(state) }
    }
    if (showTime) {
        val c = Calendar.getInstance().apply { timeInMillis = whenMs }
        val state = rememberTimePickerState(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        AlertDialog(onDismissRequest = { showTime = false }, confirmButton = {
            TextButton(onClick = {
                val cal = Calendar.getInstance().apply { timeInMillis = whenMs }
                cal.set(Calendar.HOUR_OF_DAY, state.hour); cal.set(Calendar.MINUTE, state.minute)
                whenMs = cal.timeInMillis; showTime = false
            }) { Text("OK", color = Ink) }
        }, text = { TimePicker(state) })
    }
}

// ---------- Calendar / Approvals ----------
@Composable
fun PostRow(d: AppData, p: Post, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    var showPreview by remember { mutableStateOf(false) }
    if (showPreview) PostPreviewDialog(p.caption, p.mediaUris,
        d.socialAccounts.firstOrNull { it.id in p.accountIds }?.handle ?: "",
        p.platforms) { showPreview = false }
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)
        .clip(RoundedCornerShape(26.dp)).background(Charcoal).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.caption, fontSize = 15.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2)
                val accs = d.socialAccounts.filter { it.id in p.accountIds }
                if (p.platforms.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 4.dp)) {
                        p.platforms.forEach { PlatformIcon(it, 24) }
                    }
                }
                Text((if (accs.isNotEmpty()) accs.joinToString(", ") { "${it.platform} ${it.handle}" }
                      else p.platforms.joinToString(", ")) +
                    " · ${fmtDateTime(p.epochMillis)} · " +
                    (d.brands.firstOrNull { it.id == p.brandId }?.name ?: "") +
                    (if (p.mediaUris.isNotEmpty()) " · ${p.mediaUris.size} media" else ""),
                    color = MutedOnBlack, fontSize = 13.sp, lineHeight = 17.sp)
                val ctaSummary = p.platformFields.entries
                    .filter { it.value.isNotBlank() && it.value != "false" }
                    .joinToString(" · ") { "${it.key.substringBefore('.')} ${it.key.substringAfter('.')}: ${it.value}" }
                if (ctaSummary.isNotBlank())
                    Text(ctaSummary, color = MutedOnBlack, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(RoundedCornerShape(50)).background(Accent)
                .padding(horizontal = 11.dp, vertical = 6.dp)) {
                Text(p.status, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnAccent)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (p.status == "Needs approval")
                PillButton("Approve", Modifier.weight(1f)) {
                    update { it.copy(posts = it.posts.map { x -> if (x.id == p.id) x.copy(status = "Scheduled") else x }) }
                    toast("Approved — now scheduled")
                }
            PillButton("Preview", Modifier.weight(1f), dark = false) { showPreview = true }
            PillButton("Edit", Modifier.weight(1f), dark = false) { go(Sub.Composer(p.id)) }
            PillButton("Delete", Modifier.weight(1f), dark = false) {
                update { it.copy(posts = it.posts.filter { x -> x.id != p.id }) }; toast("Deleted")
            }
        }
    }
}

@Composable
fun ApprovalsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val pending = d.posts.filter { it.status == "Needs approval" }
    Screen("Approvals", onBack = back) {
        Text("Nothing publishes without your yes.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Editing after approval sends a post back here automatically once publishing is connected.",
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 8.dp))
        if (pending.isEmpty()) EmptyStateGraphic(ArtKind.Approvals,
            "All clear — no approvals waiting",
            "When a post is ready, it will wait here for your yes before anything publishes.")
        else Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(32.dp))
            .background(Soft).padding(horizontal = 16.dp, vertical = 16.dp)) {
            LazyColumn(state = rememberRestoredLazyListState("approvals")) {
                items(pending, key = { it.id }, contentType = { "post" }) { p -> PostRow(d, p, update, go, toast) }
            }
        }
    }
}

// ---------- Analytics (honest empty state) ----------
@Composable
fun AnalyticsScreen(d: AppData, back: () -> Unit) {
    var sample by remember { mutableStateOf(false) }
    Screen("Analytics", onBack = back) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("Connect your accounts", fontWeight = FontWeight.Bold)
            Text("Reach and engagement per brand/channel appear after Instagram/Facebook/WordPress are connected via your backend. Verified metrics and estimates are always labelled separately.",
                color = Muted, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp)) {
            Text("Preview with sample data", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(sample, { sample = it })
        }
        if (sample) {
            SectionLabel("Sample data — not your real numbers")
            CardBox(Modifier.fillMaxWidth()) {
                Text("TOTAL REACH · SAMPLE", fontSize = 12.sp, color = Muted, fontWeight = FontWeight.Bold)
                Text("48,210", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                Text("Instagram 31k · Facebook 12k · WordPress 5k (sample)", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

// ---------- Brands ----------
@Composable
fun BrandsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    var editId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("#506930") }
    val colors = listOf("#506930", "#0A0A0A", "#1F4D2E", "#363636", "#7A4A21", "#274156")
    // Brand Voice (v0.5) for the active brand
    val voiceBrand = d.activeBrand
    var audience by remember(voiceBrand.id) { mutableStateOf(voiceBrand.audience) }
    var toneWords by remember(voiceBrand.id) { mutableStateOf(voiceBrand.toneWords) }
    var samples by remember(voiceBrand.id) {
        mutableStateOf(voiceBrand.voiceSamples.joinToString("\n---\n")) }
    var summary by remember(voiceBrand.id) { mutableStateOf(voiceBrand.voiceSummary) }
    var voiceBusy by remember { mutableStateOf(false) }
    val voiceScope = rememberCoroutineScope()
    fun saveVoice(newSummary: String = summary) {
        val sampleList = samples.split("---").map { it.trim() }.filter { it.isNotBlank() }
        update { data -> data.copy(brands = data.brands.map { b ->
            if (b.id == voiceBrand.id) b.copy(voiceSamples = sampleList,
                voiceSummary = newSummary.trim(), audience = audience.trim(),
                toneWords = toneWords.trim()) else b }) }
    }
    Screen("Brands", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("brands")) {
            items(d.brands, key = { it.id }, contentType = { "brand" }) { b ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape)
                            .background(try { Color(android.graphics.Color.parseColor(b.colorHex)) } catch (_: Exception) { Ink }),
                            Alignment.Center) {
                            Text(b.name.take(1), color = Color.White, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.name, fontWeight = FontWeight.Bold)
                            Text("${b.website} · ${b.colorHex}", color = Muted, fontSize = 12.sp)
                        }
                        if (b.id == d.activeBrandId) Text("ACTIVE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Green)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        PillButton("Use brand", Modifier.weight(1f), dark = b.id != d.activeBrandId) {
                            update { it.copy(activeBrandId = b.id) }; toast("${b.name} is now active") }
                        PillButton("Edit", Modifier.weight(1f), dark = false) {
                            editId = b.id; name = b.name; website = b.website; color = b.colorHex; showAdd = true }
                        if (d.brands.size > 1) PillButton("Delete", Modifier.weight(1f), dark = false) {
                            update { data -> data.copy(
                                brands = data.brands.filter { it.id != b.id },
                                activeBrandId = if (data.activeBrandId == b.id)
                                    data.brands.first { it.id != b.id }.id else data.activeBrandId) }
                            toast("Brand deleted") }
                    }
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                PillButton("+ Add brand", Modifier.fillMaxWidth()) {
                    editId = null; name = ""; website = ""; color = "#506930"; showAdd = true }
                Text("Each brand stays isolated: its own accounts, rules, assets and permissions.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                SectionLabel("Brand Voice — ${voiceBrand.name}")
                Text("Paste 2-5 of your best posts. AI learns the style, and every generator " +
                    "(captions, hooks, ads, scripts…) writes in this voice automatically.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Field(audience, { audience = it }, "Audience (e.g. young moms in Kathmandu)")
                Spacer(Modifier.height(10.dp))
                Field(toneWords, { toneWords = it }, "Tone words (e.g. friendly, bold, simple)")
                Spacer(Modifier.height(10.dp))
                Field(samples, { samples = it }, "Sample posts — separate each with ---",
                    singleLine = false, minLines = 5)
                Spacer(Modifier.height(12.dp))
                PillButton(if (voiceBusy) "Analysing voice…" else "Analyse my voice with AI",
                    Modifier.fillMaxWidth()) {
                    if (voiceBusy) return@PillButton
                    val sampleList = samples.split("---").map { it.trim() }.filter { it.isNotBlank() }
                    if (sampleList.isEmpty()) { toast("Paste at least one sample post first"); return@PillButton }
                    val provider = d.defaultTextProvider
                    voiceBusy = true
                    voiceScope.launch {
                        when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                                d.selectedModels[provider] ?: "", voiceSummaryPrompt(sampleList))) {
                            is Ai.Result.Ok -> { summary = r.value; saveVoice(r.value)
                                toast("Voice learned & saved") }
                            is Ai.Result.Err -> toast(r.message)
                        }
                        voiceBusy = false
                    }
                }
                Spacer(Modifier.height(10.dp))
                Field(summary, { summary = it }, "Voice summary (editable)",
                    singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                PillButton("Save voice profile", Modifier.fillMaxWidth(), dark = false) {
                    saveVoice(); toast("Voice profile saved")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (showAdd) {
        AlertDialog(onDismissRequest = { showAdd = false },
            title = { Text(if (editId == null) "Add brand" else "Edit brand") },
            text = {
                Column {
                    Field(name, { name = it }, "Brand name")
                    Spacer(Modifier.height(10.dp))
                    Field(website, { website = it }, "Website")
                    Spacer(Modifier.height(12.dp))
                    Text("Brand colour", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 8.dp)) {
                        colors.forEach { c ->
                            Box(Modifier.size(34.dp).clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(c)))
                                .border(if (color == c) 3.dp else 0.dp, if (color == c) Accent else Color.Transparent, CircleShape)
                                .clickable { color = c })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isBlank()) { toast("Brand name needed"); return@TextButton }
                    if (editId == null) {
                        val b = Brand(newId(), name.trim(), website.trim(), color)
                        update { it.copy(brands = it.brands + b, activeBrandId = b.id) }
                    } else update { it.copy(brands = it.brands.map { b ->
                        if (b.id == editId) b.copy(name = name.trim(), website = website.trim(), colorHex = color) else b }) }
                    showAdd = false; toast("Brand saved")
                }) { Text("Save", color = Ink, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel", color = Muted) } })
    }
}

// ---------- Automation / Campaign ----------
@Composable
fun CampaignScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var idea by remember { mutableStateOf("") }
    Screen("Campaign", onBack = back) {
        Field(name, { name = it }, "Campaign name")
        Spacer(Modifier.height(10.dp))
        Field(idea, { idea = it }, "Core idea / offer", singleLine = false, minLines = 3)
        Spacer(Modifier.height(14.dp))
        PillButton("Create campaign drafts", Modifier.fillMaxWidth()) {
            if (name.isBlank()) { toast("Name the campaign first"); return@PillButton }
            val draft = Draft(newId(), "$name — article", "Campaign: $name\nIdea: $idea\nBrand: ${d.activeBrand.name}\n\nWrite with the Expert Blog Writer template + brand rules.",
                d.activeBrandId, System.currentTimeMillis())
            val post = Post(newId(), "$name — $idea", listOf("Instagram", "Facebook"), d.activeBrandId,
                System.currentTimeMillis() + 86400_000, if (d.publishingMode == "Approval") "Needs approval" else "Scheduled")
            update { it.copy(drafts = listOf(draft) + it.drafts, posts = it.posts + post) }
            toast("Campaign draft + social post created")
            back()
        }
    }
}

// ---------- Hashtag Generator ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptionGenScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit,
                     back: () -> Unit, toast: (String) -> Unit, goTab: (Tab) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var topic by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("Instagram") }
    var tone by remember { mutableStateOf("Fun") }
    var includeHashtags by remember { mutableStateOf(true) }
    var results by rememberRestoredValue("caption-results", emptyList<String>())
    var busy by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("General") }
    var bankQuery by rememberRestoredValue("caption-bank-query", "")
    var bankCategory by rememberRestoredValue("caption-bank-category", "All")
    val bank = remember(d.savedCaptions, bankQuery, bankCategory) {
        filterCaptions(d.savedCaptions, bankQuery, bankCategory)
    }
    val bankCategories = remember(d.savedCaptions) {
        listOf("All", "Favorites") +
            d.savedCaptions.map { it.category }.filter { it.isNotBlank() }.distinct()
    }
    val provider = d.defaultTextProvider
    val hasKey = !d.apiKeys[provider].isNullOrBlank()
    val hasModel = !d.selectedModels[provider].isNullOrBlank()

    fun saveCaption(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        update { data ->
            if (data.savedCaptions.any { it.text.trim() == clean }) data
            else data.copy(savedCaptions = listOf(SavedCaption(newId(), clean, platform, tone,
                data.activeBrandId, System.currentTimeMillis(), category = category)) + data.savedCaptions)
        }
    }

    Screen("Caption Generator", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("caption-gen")) {
            item {
                Field(topic, { topic = it }, "What is this post about?", singleLine = false, minLines = 2)
                SectionLabel("Platform")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SOCIAL_PLATFORMS.forEach { p ->
                        PlatformChip(p, platform == p) { platform = p } }
                    Chip("General", platform == "General") { platform = "General" }
                }
                SectionLabel("Tone")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Fun", "Professional", "Sales", "Educational", "Story").forEach { t ->
                        Chip(t, tone == t) { tone = t } }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Include hashtags", fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        color = Ink, modifier = Modifier.weight(1f))
                    Switch(includeHashtags, { includeHashtags = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAccent, checkedTrackColor = Accent,
                            uncheckedThumbColor = Muted, uncheckedTrackColor = Soft,
                            uncheckedBorderColor = Hairline))
                }
                SectionLabel("Save category")
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Product", "Offer", "Educational", "Festival", "Testimonial")
                        .forEach { c -> Chip(c, category == c) { category = c } }
                }
                Spacer(Modifier.height(14.dp))
                if (!hasKey || !hasModel) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("AI not connected yet", fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("Add your $provider API key and pick a model in Workspace → AI providers, " +
                            "then come back here.", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goTab(Tab.Workspace) }
                    }
                } else {
                    PillButton(if (busy) "Generating…" else "Generate 6 captions",
                        Modifier.fillMaxWidth()) {
                        if (busy) return@PillButton
                        if (topic.isBlank()) { toast("Say what the post is about first"); return@PillButton }
                        busy = true
                        scope.launch {
                            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "",
                                    d.selectedModels[provider] ?: "",
                                    Ai.captionPrompt(topic.trim(), platform, tone, includeHashtags) +
                                        brandVoiceContext(d))) {
                                is Ai.Result.Ok -> {
                                    results = parseCaptionVariations(r.value)
                                    if (results.isEmpty()) toast("AI reply could not be read — try again")
                                }
                                is Ai.Result.Err -> toast(r.message)
                            }
                            busy = false
                        }
                    }
                }
                if (results.isNotEmpty()) SectionLabel("Captions — copying saves automatically")
            }
            itemsIndexed(results, key = { i, _ -> i }, contentType = { _, _ -> "caption-result" }) { _, cap ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(cap, fontSize = 14.sp, color = Ink)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(cap))
                            saveCaption(cap)
                            toast("Copied & saved")
                        }
                        PillButton("Save", Modifier.weight(1f), dark = false) {
                            saveCaption(cap); toast("Saved to Saved captions")
                        }
                    }
                }
            }
            item {
                SectionLabel("Caption Bank")
                Field(bankQuery, { bankQuery = it }, "Search saved captions")
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bankCategories.forEach { c -> Chip(c, bankCategory == c) { bankCategory = c } }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (bank.isEmpty()) {
                item {
                    Text(if (d.savedCaptions.isEmpty())
                            "No saved captions yet. Generate captions above — every caption you copy is saved here automatically."
                         else "No captions match your search / filter.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            items(bank, key = { it.id }, contentType = { "caption" }) { cap ->
                fun bumpUse() = update { it.copy(savedCaptions = it.savedCaptions.map { x ->
                    if (x.id == cap.id) x.copy(useCount = x.useCount + 1) else x }) }
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(cap.text, fontSize = 14.sp, lineHeight = 20.sp, color = Ink,
                            modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            update { it.copy(savedCaptions = it.savedCaptions.map { x ->
                                if (x.id == cap.id) x.copy(favorite = !x.favorite) else x }) }
                        }) {
                            Icon(if (cap.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                "Favorite", tint = if (cap.favorite) Green else Muted)
                        }
                    }
                    Text("${cap.platform} · ${cap.tone}" +
                        (if (cap.category.isNotBlank()) " · ${cap.category}" else "") +
                        (if (cap.useCount > 0) " · used ${cap.useCount}×" else "") +
                        " · ${fmtDateTime(cap.createdAt)}",
                        color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy", Modifier.weight(1f), dark = false) {
                            clipboard.setText(AnnotatedString(cap.text)); bumpUse(); toast("Copied") }
                        PillButton("Use in Composer", Modifier.weight(1f)) {
                            bumpUse(); go(Sub.Composer(null, cap.text)) }
                        IconButton(onClick = {
                            update { it.copy(savedCaptions =
                                it.savedCaptions.filter { x -> x.id != cap.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete caption", tint = Muted) }
                    }
                }
            }
        }
    }
}

@Composable
fun HashtagScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit,
                  goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var variations by rememberRestoredValue("hashtag-variations", emptyList<List<String>>())
    var bankName by remember { mutableStateOf("") }
    var bankQuery by rememberRestoredValue("hashtag-bank-query", "")
    val bankSets = remember(d.hashtagSets, bankQuery) {
        d.hashtagSets.filter { set ->
            bankQuery.isBlank() || set.name.contains(bankQuery, true) ||
                set.tags.any { it.contains(bankQuery, true) }
        }
    }
    val provider = d.defaultTextProvider
    val model = d.selectedModels[provider] ?: ""
    val hasKey = !d.apiKeys[provider].isNullOrBlank()

    fun generate() {
        if (caption.isBlank()) { toast("Paste your caption first"); return }
        loading = true; error = null
        scope.launch {
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "", model, Ai.hashtagPrompt(caption.trim()) + brandVoiceContext(d))) {
                is Ai.Result.Ok -> {
                    val parsed = parseHashtagVariations(r.value)
                    if (parsed.isEmpty()) error = "AI reply could not be read as hashtag sets. Tap Regenerate."
                    else variations = parsed
                }
                is Ai.Result.Err -> error = r.message
            }
            loading = false
        }
    }

    Screen("Hashtag Generator", onBack = back) {
        LazyColumn(state = rememberRestoredLazyListState("hashtag")) {
            item {
                Text("Paste your caption — AI makes 6 variations, 5 hashtags each. Use any one.",
                    color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Field(caption, { caption = it }, "Your caption", singleLine = false, minLines = 4)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(provider, true) {}
                    Chip(model.ifBlank { "No model selected" }, false) {}
                }
                Spacer(Modifier.height(14.dp))
                if (!hasKey || model.isBlank()) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text(if (!hasKey) "Add your $provider API key first"
                             else "Select a $provider model first", fontWeight = FontWeight.Bold)
                        Text("Workspace → AI providers: paste key, Test API, Load models, pick a model. " +
                            "Hashtags are generated with your own key — nothing is faked.",
                            color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        PillButton("Go to Workspace", Modifier.fillMaxWidth()) { goWorkspace() }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                PillButton(
                    when { loading -> "Generating…"; variations.isEmpty() -> "Generate hashtags"; else -> "Regenerate" },
                    Modifier.fillMaxWidth()
                ) { if (!loading) generate() }
                if (loading) {
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = Ink, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Asking $provider${if (model.isNotBlank()) " · $model" else ""}…",
                            color = Muted, fontSize = 12.sp)
                    }
                }
                error?.let { e ->
                    Spacer(Modifier.height(12.dp))
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("Could not generate", fontWeight = FontWeight.Bold, color = Ink)
                        Text(e, color = Muted, fontSize = 12.sp)
                    }
                }
                if (variations.isNotEmpty()) SectionLabel("Pick one variation")
            }
            itemsIndexed(variations, key = { i, _ -> i },
                contentType = { _, _ -> "hashtag-variation" }) { i, tags ->
                val line = tags.joinToString(" ")
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(Accent), Alignment.Center) {
                            Text("${i + 1}", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        Spacer(Modifier.width(10.dp))
                        Text(line, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                        PillButton("Copy", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(line)); toast("Variation ${i + 1} copied")
                        }
                        PillButton("Use in caption", Modifier.weight(1f), dark = false) {
                            val base = caption.trim().removeSuffix(line).trim()
                            caption = if (base.isBlank()) line else "$base\n\n$line"
                            clipboard.setText(AnnotatedString(caption))
                            toast("Added to caption and copied — paste anywhere")
                        }
                    }
                    PillButton("Save to Hashtag Bank", Modifier.fillMaxWidth().padding(top = 8.dp),
                        dark = false) {
                        update { data ->
                            if (data.hashtagSets.any { it.tags == tags }) data
                            else data.copy(hashtagSets = listOf(HashtagSet(newId(),
                                bankName.trim().ifBlank { "Set ${data.hashtagSets.size + 1}" },
                                tags, data.activeBrandId, System.currentTimeMillis())) + data.hashtagSets)
                        }
                        toast("Saved to Hashtag Bank")
                    }
                }
            }
            item {
                SectionLabel("Hashtag Bank")
                Field(bankName, { bankName = it }, "Name for next saved set (e.g. Shoes, Festival)")
                Spacer(Modifier.height(10.dp))
                Field(bankQuery, { bankQuery = it }, "Search bank")
                Spacer(Modifier.height(10.dp))
                if (d.hashtagSets.isEmpty()) Text(
                    "No saved sets yet. Generate above and tap Save to Hashtag Bank — reuse your best sets anytime.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            items(bankSets, key = { it.id }, contentType = { "hashtag-set" }) { set ->
                val line = set.tags.joinToString(" ")
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text(set.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Ink)
                    Text(line, fontSize = 13.sp, lineHeight = 18.sp, color = Muted,
                        modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Copy", Modifier.weight(1f)) {
                            clipboard.setText(AnnotatedString(line)); toast("Copied") }
                        PillButton("Add to caption", Modifier.weight(1f), dark = false) {
                            val base = caption.trim()
                            caption = if (base.isBlank()) line else "$base\n\n$line"
                            clipboard.setText(AnnotatedString(caption))
                            toast("Added to caption and copied")
                        }
                        IconButton(onClick = {
                            update { it.copy(hashtagSets = it.hashtagSets.filter { x -> x.id != set.id }) }
                            toast("Deleted")
                        }) { Icon(Icons.Filled.Delete, "Delete set", tint = Muted) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ---------- Workspace / Settings ----------
@Composable
fun WorkspaceScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit,
                    updateStatus: String? = null, onCheckUpdate: () -> Unit = {}) {
    val providers = remember {
        listOf("Google Gemini", "OpenAI", "Groq", "OpenRouter", "OpenCode", "TokenRouter", "FASHN AI", "Replicate")
    }
    var expandedProvider by rememberRestoredValue<String?>("workspace-expanded-provider", null)
    val context = LocalContext.current
    var pendingImport by remember { mutableStateOf<AppData?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val json = Store.backupEncode(d, BuildConfig.VERSION_NAME, System.currentTimeMillis())
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                AppLog.log("Backup exported"); toast("Backup exported — keep the file private")
            } catch (e: Exception) { toast("Export failed: ${e.message}") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: ""
                val parsed = Store.backupDecode(text)
                if (parsed == null) toast("That file is not a DigitalRoom backup — nothing changed")
                else pendingImport = parsed
            } catch (e: Exception) {
                toast("Could not read that file — nothing changed")
            }
        }
    }
    val workspaceListState = rememberRestoredLazyListState("tab-workspace")
    Screen(tr("workspace")) {
        LazyColumn(state = workspaceListState) {
            item {
                // Social accounts first (user request), above AI providers.
                SocialAccountsSection(d, update, toast)
                SectionLabel(tr("settings"))
                MenuRow(Icons.Filled.Language, tr("websites"), "WordPress sites for publishing") { go(Sub.Websites) }
                SectionLabel(tr("appearance"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    THEME_MODES.forEach { m ->
                        Chip(tr(m.lowercase()), d.themeMode == m) {
                            update { it.copy(themeMode = m, themeMigrated = true) } }
                    }
                }
                Text("Light, Dark, or follow your phone (System). Applies everywhere instantly.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel(tr("language"))
                MenuRow(Icons.Filled.Language, tr("language"),
                    appLanguage(d.languageCode).let {
                        it.nativeName + " · " + it.englishName }) {
                    showLanguagePicker = true }
                Text(tr("language_note"),
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                SectionLabel(tr("publishing_mode"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Manual", "Approval", "Automatic").forEach { m ->
                        Chip(tr(m.lowercase()), d.publishingMode == m) { update { it.copy(publishingMode = m) } }
                    }
                }
                Text("Automatic still respects per-brand caps and the kill switch on the server. Approval is the safe default.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel(tr("default_provider"))
                Row(Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ai.TEXT_PROVIDERS.forEach { p ->
                        Chip(p, d.defaultTextProvider == p) { update { it.copy(defaultTextProvider = p) } }
                    }
                }
                Text("Used by Hashtag Generator and other AI text tools, with the model you select below.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel(tr("ai_providers"))
                Text("Tap a provider to open it. Paste a key → Save key → pick a model; it closes by itself.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp))
            }
            items(providers, key = { it }, contentType = { "provider" }) { p ->
                ProviderCard(p, d, update, toast,
                    expanded = expandedProvider == p,
                    onToggle = { expandedProvider = if (expandedProvider == p) null else p },
                    // Keyed items anchor the scroll position while the
                    // card collapses; the old delay(60)+scrollToItem hack
                    // fought the collapse animation and jumped.
                    onCollapse = { if (expandedProvider == p) expandedProvider = null })
            }
            item {
                Text("Keys are stored only on this phone in this build (app-private storage), are sent only to the provider's official API, and are never shown again in full or logged. Before public release they move to encrypted storage + your backend vault. Never share a key in chat.",
                    color = Muted, fontSize = 12.sp)
                AiUsageSection(d, update, toast)
                SectionLabel(tr("backup"))
                Text("Export everything — brands, websites, drafts, posts, accounts, " +
                    "saved captions, API keys and settings — into one file. Import it on a " +
                    "new phone or after reinstalling to get it all back.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                Text("⚠ The backup file contains your API keys, WordPress passwords and social account tokens. " +
                    "Keep it private — never share it with anyone.",
                    color = Ink, fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(tr("export_backup"), Modifier.weight(1f)) {
                        val name = "digitalroom-backup-" +
                            SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) + ".json"
                        exportLauncher.launch(name)
                    }
                    PillButton(tr("import_backup"), Modifier.weight(1f), dark = false) {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                }
                SectionLabel(tr("app_updates"))
                Text("Current version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                Spacer(Modifier.height(10.dp))
                PillButton(tr("check_updates"), Modifier.fillMaxWidth()) { onCheckUpdate() }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Auto-check on app launch", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        color = Ink, modifier = Modifier.weight(1f))
                    Switch(checked = d.autoUpdateCheck,
                        onCheckedChange = { v -> update { it.copy(autoUpdateCheck = v) } })
                }
                updateStatus?.let { st ->
                    Text(st, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Text("The app checks GitHub Releases automatically on launch. When a newer release is published, it shows the feature list, downloads the APK, and opens the installer — updates install over the old app, no uninstall, no data loss.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                SectionLabel(tr("danger_zone"))
                Text("Reset wipes everything on this phone — brands, keys, websites, " +
                    "drafts, posts and settings — back to a fresh install. " +
                    "Export a backup first if you might want it back.",
                    color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                PillButton(tr("reset_app"), Modifier.fillMaxWidth(), dark = false) {
                    confirmReset = true }
                SectionLabel(tr("app_logs"))
                MenuRow(Icons.Filled.Article, tr("view_logs"),
                    "Events and errors for troubleshooting (no secrets)") { go(Sub.Logs) }
                Spacer(Modifier.height(16.dp))
                Text("DigitalRoom ${BuildConfig.VERSION_NAME}", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (showLanguagePicker) {
        LanguagePickerDialog(d.languageCode,
            onDismiss = { showLanguagePicker = false },
            onSelect = { code ->
                // Instant apply (recomposition + RTL flip), then persist.
                AppLanguageState.value = code
                update { it.copy(languageCode = code) }
                AppLog.log("Language changed: $code")
                showLanguagePicker = false
            })
    }
    if (confirmReset) {
        AlertDialog(onDismissRequest = { confirmReset = false }, containerColor = Card,
            title = { Text("Reset DigiRoom?", fontWeight = FontWeight.SemiBold) },
            text = { Text("ALL data on this phone will be deleted: API keys, social " +
                "accounts, WordPress sites, drafts, scheduled posts, brands and " +
                "settings. This cannot be undone.\n\nTip: export a backup first " +
                "(Workspace → Backup) if you want to restore later.") },
            confirmButton = { TextButton(onClick = {
                confirmReset = false
                AppLog.clear(); AppLog.log("App reset to fresh defaults")
                update { AppData() }
                toast("App reset — fresh start")
            }) { Text("Reset everything", color = Color(0xFFDC2626),
                fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) {
                Text("Cancel", color = Ink, fontWeight = FontWeight.Bold) } })
    }
    pendingImport?.let { imp ->
        AlertDialog(onDismissRequest = { pendingImport = null }, containerColor = Card,
            title = { Text("Import this backup?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text("This replaces ALL current app data with the backup:\n\n" +
                    "• ${imp.brands.size} brands\n" +
                    "• ${imp.wpSites.size} websites\n" +
                    "• ${imp.drafts.size} drafts\n" +
                    "• ${imp.posts.size} scheduled posts\n" +
                    "• ${imp.socialAccounts.size} social accounts\n" +
                    "• ${imp.savedCaptions.size} saved captions\n" +
                    "• ${imp.trends.size} trends, ${imp.keywordPlans.size} keyword plans\n" +
                    "• ${imp.competitors.size} competitors, ${imp.utmLinks.size} UTM links\n" +
                    "• ${imp.invoices.size} invoices/quotations, ${imp.invoiceClients.size} clients, ${imp.invoiceSavedItems.size} saved services\n" +
                    "• ${imp.landingTemplates.size} landing templates\n" +
                    "• ${imp.cvs.size} CVs, ${imp.coverLetters.size} cover letters\n" +
                    "• ${imp.apiKeys.count { it.value.isNotBlank() }} API keys",
                    fontSize = 14.sp, lineHeight = 20.sp, color = Ink)
            },
            confirmButton = {
                PillButton("Replace my data") {
                    update { imp }; pendingImport = null
                    AppLog.log("Backup imported"); toast("Backup imported — welcome back")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text("Cancel", color = Ink, fontWeight = FontWeight.Bold) }
            })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderCard(provider: String, d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit,
                 expanded: Boolean, onToggle: () -> Unit, onCollapse: () -> Unit) {
    val scope = rememberCoroutineScope()
    var key by remember(provider) { mutableStateOf(d.apiKeys[provider] ?: "") }
    var status by remember(provider) { mutableStateOf<String?>(null) }
    var statusOk by remember(provider) { mutableStateOf(false) }
    var busy by remember(provider) { mutableStateOf<String?>(null) } // "test" | "load"
    var models by remember(provider) { mutableStateOf<List<String>>(emptyList()) }
    var menuOpen by remember(provider) { mutableStateOf(false) }
    var manualModel by remember(provider) { mutableStateOf(d.selectedModels[provider] ?: "") }
    val selectedModel = d.selectedModels[provider] ?: ""
    val savedKey = d.apiKeys[provider] ?: ""
    val connected = savedKey.isNotBlank()
    val canList = provider != "FASHN AI"

    fun saveKey() {
        update { it.copy(apiKeys = it.apiKeys + (provider to key.trim())) }
        AppLog.log("Provider key saved: $provider")
    }
    var confirmDeleteKey by remember(provider) { mutableStateOf(false) }
    fun loadModels(openMenu: Boolean, afterSave: Boolean = false) {
        busy = "load"
        scope.launch {
            when (val r = Ai.loadModels(provider, key)) {
                is Ai.Result.Ok -> {
                    models = r.value
                    statusOk = true
                    status = (if (afterSave) "✓ Key saved. " else "") +
                        "Showing latest ${r.value.size} models — select one below."
                    if (openMenu && r.value.isNotEmpty()) menuOpen = true
                }
                is Ai.Result.Err -> {
                    statusOk = false
                    status = (if (afterSave) "✓ Key saved, but models could not load: " else "") + r.message
                }
            }
            busy = null
        }
    }
    fun saveKeyFlow() {
        if (key.isBlank()) { status = "Paste your $provider API key first."; statusOk = false; return }
        saveKey()
        status = "✓ Key saved"; statusOk = true
        toast("$provider key saved")
        if (!canList) onCollapse() else loadModels(openMenu = true, afterSave = true)
    }
    fun testApi() {
        if (key.isBlank()) { status = "Paste your $provider API key first."; statusOk = false; return }
        saveKey()
        busy = "test"; status = null
        scope.launch {
            when (val r = Ai.loadModels(provider, key)) {
                is Ai.Result.Ok -> {
                    models = r.value; statusOk = true
                    status = "✓ Test successful. Showing latest ${r.value.size} models."
                    update { it.copy(providerTestedAt = it.providerTestedAt +
                        (provider to System.currentTimeMillis().toString())) }
                    AppLog.log("Provider test OK: $provider")
                }
                is Ai.Result.Err -> { statusOk = false; status = r.message }
            }
            busy = null
        }
    }
    fun chooseModel(m: String) {
        update { it.copy(selectedModels = it.selectedModels + (provider to m)) }
        manualModel = m; menuOpen = false
        toast("$provider model: $m")
        onCollapse()
    }

    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)
        .clip(RoundedCornerShape(26.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(26.dp))) {
        Row(Modifier.fillMaxWidth().clickable { onToggle() }.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(provider, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        color = Ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (provider == d.defaultTextProvider) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(RoundedCornerShape(50)).background(Accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("DEFAULT", fontSize = 9.sp, maxLines = 1,
                                fontWeight = FontWeight.SemiBold, color = OnAccent) }
                    }
                }
                Text(selectedModel.ifBlank { "No model selected" },
                    color = Muted, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp))
            }
            Box(Modifier.clip(RoundedCornerShape(50))
                .background(if (connected) Accent else Soft)
                .padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(if (connected) "Connected" else "Not connected",
                    fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    color = if (connected) OnAccent else Muted) }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(32.dp).clip(CircleShape).background(Soft), Alignment.Center) {
                Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    if (expanded) "Collapse $provider" else "Expand $provider",
                    tint = Muted, modifier = Modifier.size(19.dp)) }
        }
        if (confirmDeleteKey) DeleteKeyDialog(provider, onConfirm = {
            update { it.copy(apiKeys = it.apiKeys - provider,
                selectedModels = it.selectedModels - provider,
                providerTestedAt = it.providerTestedAt - provider) }
            key = ""; manualModel = ""; models = emptyList()
            status = "Key deleted — not connected."; statusOk = false
            confirmDeleteKey = false
            AppLog.log("Provider key deleted: $provider")
            toast("$provider key deleted")
        }, onDismiss = { confirmDeleteKey = false })
        if (expanded) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
                Field(key, { key = it
                        if (it.trim() != savedKey && d.providerTestedAt.containsKey(provider))
                            update { data -> data.copy(providerTestedAt =
                                data.providerTestedAt - provider) }
                    }, "$provider API key", password = true)
                if (provider in listOf("Groq", "OpenRouter", "OpenCode", "TokenRouter"))
                    Text(when (provider) {
                        "Groq" -> "Free key at console.groq.com/keys — very fast open models."
                        "OpenRouter" -> "One key for hundreds of models — openrouter.ai/keys. Endpoint is built in; only the key (sk-or-v1-…) is needed, no URL to enter."
                        "TokenRouter" -> "Key from your TokenRouter console. Default endpoint api.tokenrouter.com/v1 — if your account is tokenrouter.io, change the base URL below."
                        else -> "OpenCode Zen gateway key from opencode.ai/console (pay-as-you-go credits; unified chat endpoint, beta)."
                    }, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                if (provider == "TokenRouter") {
                    Spacer(Modifier.height(10.dp))
                    var baseUrl by remember(provider) {
                        mutableStateOf(d.providerBaseUrls[provider] ?: "https://api.tokenrouter.com/v1") }
                    Field(baseUrl, { baseUrl = it }, "Base URL (TokenRouter)")
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        update { it.copy(providerBaseUrls = it.providerBaseUrls +
                            (provider to baseUrl.trim().trimEnd('/'))) }
                        toast("TokenRouter base URL saved")
                    }) { Text("Save base URL", color = Ink, fontWeight = FontWeight.SemiBold) }
                }
                Text(when {
                        connected && key.trim() == savedKey -> "✓ Key saved on this phone"
                        connected -> "Key saved — you have unsaved changes"
                        else -> "Not connected — paste your key and tap Save key"
                    },
                    color = if (connected && key.trim() == savedKey) Green else Muted,
                    fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                d.providerTestedAt[provider]?.toLongOrNull()?.let { testedAt ->
                    if (connected && key.trim() == savedKey) {
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(Soft).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, "Test successful",
                                tint = Green, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Test successful · ${fmtDateTime(testedAt)}",
                                color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Save key", Modifier.weight(1f)) { if (busy == null) saveKeyFlow() }
                    if (canList) PillButton(if (busy == "test") "Testing…" else "Test API",
                        Modifier.weight(1f), dark = false) { if (busy == null) testApi() }
                }
                if (connected) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { confirmDeleteKey = true }) {
                        Text("Delete saved key", color = Color(0xFFDC2626),
                            fontWeight = FontWeight.SemiBold) }
                }
                if (canList) {
                    Spacer(Modifier.height(8.dp))
                    PillButton(if (busy == "load") "Loading models…" else "Load models",
                        Modifier.fillMaxWidth(), dark = false) {
                        if (busy == null) {
                            if (key.isBlank()) { status = "Paste your $provider API key first."; statusOk = false }
                            else { saveKey(); loadModels(openMenu = true) }
                        }
                    }
                } else {
                    Text("FASHN has no zero-cost test endpoint — your key is verified at first try-on generation. " +
                        "Model selection for FASHN arrives with the backend.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                }
                status?.let { st ->
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(if (statusOk) Icons.Filled.CheckCircle else Icons.Filled.Error,
                            null, tint = if (statusOk) Green else Color(0xFFDC2626),
                            modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(st, color = if (statusOk) Green else Ink, fontSize = 12.sp,
                            fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    }
                }
                if (canList) {
                    Spacer(Modifier.height(14.dp))
                    Text("Selected model", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                    Spacer(Modifier.height(6.dp))
                    ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = it }) {
                        OutlinedTextField(
                            value = selectedModel.ifBlank { "No model selected" },
                            onValueChange = {}, readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Ink, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Soft, unfocusedContainerColor = Soft,
                                focusedLabelColor = Ink, unfocusedLabelColor = Muted,
                                focusedTextColor = Ink, unfocusedTextColor = Ink, cursorColor = Ink)
                        )
                        ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (models.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Tap “Load models” first") },
                                    onClick = { menuOpen = false })
                            }
                            models.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m, fontWeight = if (m == selectedModel) FontWeight.SemiBold else FontWeight.Normal) },
                                    onClick = { chooseModel(m) })
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            Field(manualModel, { manualModel = it }, "Or type model name manually")
                        }
                        TextButton(onClick = {
                            if (manualModel.isBlank()) { toast("Type a model name first"); return@TextButton }
                            saveKey()
                            chooseModel(manualModel.trim())
                        }) { Text("Use", color = Ink, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteKeyDialog(provider: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, containerColor = Card,
        title = { Text("Delete $provider key?", fontWeight = FontWeight.SemiBold) },
        text = { Text("The saved API key and selected model for $provider will be " +
            "removed from this phone. You can paste the key again anytime.") },
        confirmButton = { TextButton(onClick = onConfirm) {
            Text("Delete key", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) {
            Text("Cancel", color = Ink, fontWeight = FontWeight.Bold) } })
}
