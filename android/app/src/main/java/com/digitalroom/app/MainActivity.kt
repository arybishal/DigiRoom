package com.digitalroom.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** App-wide dark state, set from the saved theme mode in DigitalRoomApp. Anime theme: yellow / black / white. */
var IsDark by mutableStateOf(false)
val Yellow = Color(0xFFFFD400)
val Ink: Color get() = if (IsDark) Color(0xFFFFFFFF) else Color(0xFF0A0A0A)
val OnInk: Color get() = if (IsDark) Color(0xFF0A0A0A) else Color.White
val Paper: Color get() = if (IsDark) Color(0xFF0A0A0A) else Color(0xFFFFF6D6)
val Card: Color get() = if (IsDark) Color(0xFF171717) else Color.White
val Hairline: Color get() = if (IsDark) Color(0xFF333333) else Color(0xFFE8DFAE)
val Outline: Color get() = if (IsDark) Yellow else Color(0xFF0A0A0A)
val Muted: Color get() = if (IsDark) Color(0xFFB8B8B0) else Color(0xFF5C5747)
val Green: Color get() = if (IsDark) Yellow else Color(0xFF7A5C00)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DigitalRoomApp() }
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home), Create("Create", Icons.Filled.AddCircle),
    Calendar("Calendar", Icons.Filled.DateRange), Assets("Assets", Icons.Filled.PhotoLibrary),
    Workspace("Workspace", Icons.Filled.Person)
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
    data object ImageStudio : Sub
    data object Campaign : Sub
    data class Composer(val postId: String?) : Sub
    data object Approvals : Sub
    data object Seo : Sub
    data object Analytics : Sub
    data object Brands : Sub
    data object Automation : Sub
    data object Hashtag : Sub
}

@Composable
fun DigitalRoomApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<AppData?>(null) }
    var tab by remember { mutableStateOf(Tab.Home) }
    var sub by remember { mutableStateOf<Sub?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { data = Store.load(context) }
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize().background(Paper), Alignment.Center) { CircularProgressIndicator(color = Ink) }
        return
    }
    fun update(fn: (AppData) -> AppData) {
        val next = fn(d); data = next
        scope.launch { Store.save(context, next) }
    }
    fun toast(msg: String) { scope.launch { snackbar.showSnackbar(msg) } }
    BackHandler(enabled = sub != null) { sub = null }

    // ---- auto-update ----
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<Int?>(null) }
    var downloadedApk by remember { mutableStateOf<java.io.File?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    fun checkUpdates(manual: Boolean) {
        scope.launch {
            if (manual) updateStatus = "Checking for updates…"
            when (val r = Updater.check(d.githubRepo)) {
                is Updater.CheckResult.Available -> { updateInfo = r.info; updateStatus = null }
                Updater.CheckResult.UpToDate ->
                    if (manual) updateStatus = "✓ You're on the latest version (${BuildConfig.VERSION_NAME})."
                is Updater.CheckResult.Failed -> if (manual) updateStatus = r.message
            }
        }
    }
    LaunchedEffect(Unit) { if (d.autoUpdateCheck) checkUpdates(manual = false) }

    val systemDark = isSystemInDarkTheme()
    val dark = when (d.themeMode) { "Dark" -> true; "Light" -> false; else -> systemDark }
    if (IsDark != dark) IsDark = dark
    MaterialTheme(colorScheme = if (dark) darkColorScheme(
        primary = Yellow, onPrimary = Color.Black, background = Paper,
        surface = Card, onSurface = Ink, outline = Hairline,
        surfaceVariant = Card, onSurfaceVariant = Muted
    ) else lightColorScheme(
        primary = Yellow, onPrimary = Color.Black, background = Paper,
        surface = Card, onSurface = Ink, outline = Hairline,
        surfaceVariant = Card, onSurfaceVariant = Muted
    )) {

    Scaffold(
        containerColor = Paper,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Card) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t && sub == null,
                        onClick = { tab = t; sub = null },
                        icon = { Icon(t.icon, t.label) }, label = { Text(t.label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black, selectedTextColor = Ink,
                            indicatorColor = Yellow, unselectedIconColor = Muted, unselectedTextColor = Muted)
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (val s = sub) {
                null -> when (tab) {
                    Tab.Home -> HomeScreen(d, ::update, { sub = it }, { tab = it })
                    Tab.Create -> CreateScreen({ sub = it })
                    Tab.Calendar -> CalendarScreen(d, ::update, { sub = it }, ::toast)
                    Tab.Assets -> AssetsScreen(d, ::update, ::toast)
                    Tab.Workspace -> WorkspaceScreen(d, ::update, { sub = it }, ::toast, updateStatus) { checkUpdates(manual = true) }
                }
                is Sub.Editor -> EditorScreen(d, s.draftId, ::update, { sub = it }, { sub = null }, ::toast)
                Sub.BlogNew -> BlogNewScreen(d, ::update, { sub = it }, ::toast)
                Sub.Rules -> RulesScreen(d, ::update, { sub = it }, { sub = null })
                is Sub.TemplateEdit -> TemplateEditScreen(d, s.id, ::update, { sub = Sub.Templates }, ::toast)
                Sub.Templates -> TemplatesScreen(d, ::update, { sub = it }, { sub = Sub.Rules }, ::toast)
                Sub.Websites -> WebsitesScreen(d, ::update, { sub = it }, { sub = null }, ::toast)
                is Sub.WpEdit -> WpEditScreen(d, s.id, ::update, { sub = Sub.Websites }, ::toast)
                Sub.Fashion -> FashionScreen(d, ::update, { sub = null }, ::toast)
                Sub.ImageStudio -> ImageStudioScreen(d, { sub = null }, ::toast)
                Sub.Campaign -> CampaignScreen(d, ::update, { sub = null }, ::toast)
                is Sub.Composer -> ComposerScreen(d, s.postId, ::update, { sub = null }, ::toast)
                Sub.Approvals -> ApprovalsScreen(d, ::update, { sub = it }, ::toast)
                Sub.Seo -> SeoScreen(d, { sub = null })
                Sub.Analytics -> AnalyticsScreen(d, { sub = null })
                Sub.Brands -> BrandsScreen(d, ::update, { sub = null }, ::toast)
                Sub.Automation -> AutomationScreen(d, ::update, { sub = null })
                Sub.Hashtag -> HashtagScreen(d, { sub = null }, { tab = Tab.Workspace; sub = null }, ::toast)
            }
        }
    }
    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { if (downloadProgress == null) { updateInfo = null; updateError = null } },
            containerColor = Card,
            title = { Text("✦ Update available!", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column {
                    Text("DigitalRoom ${info.versionName} is ready (you have ${BuildConfig.VERSION_NAME}).",
                        fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (info.features.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("What's new:", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Column(Modifier.heightIn(max = 220.dp)
                            .verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                            info.features.forEachIndexed { i, f ->
                                Row(Modifier.padding(vertical = 3.dp)) {
                                    Text("${i + 1}.", fontWeight = FontWeight.ExtraBold,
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
                                modifier = Modifier.fillMaxWidth(), color = Yellow, trackColor = Hairline)
                            Text("Downloading… $prog%", color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(),
                                color = Yellow, trackColor = Hairline)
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
    }
}

// ---------- common UI ----------
@Composable fun Screen(title: String, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Paper)) {
        Row(Modifier.fillMaxWidth().background(Yellow).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.Black) }
            Text("✦ $title", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp, color = Color.Black)
        }
        HorizontalDivider(color = Color.Black, thickness = 2.dp)
        Column(Modifier.fillMaxSize().padding(16.dp), content = content)
    }
}

@Composable fun CardBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier) {
        Box(Modifier.matchParentSize().offset(x = 4.dp, y = 4.dp)
            .clip(RoundedCornerShape(18.dp)).background(if (IsDark) Yellow else Color.Black))
        Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Card)
            .border(2.dp, Outline, RoundedCornerShape(18.dp)).padding(14.dp), content = content)
    }
}

@Composable fun PillButton(text: String, modifier: Modifier = Modifier, dark: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (dark) Yellow else Card,
            contentColor = if (dark) Color.Black else Ink),
        border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
    ) { Text(text, fontWeight = FontWeight.ExtraBold) }
}

@Composable fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50))
        .background(if (selected) Yellow else Card)
        .border(2.dp, Outline, RoundedCornerShape(50))
        .clickable { onClick() }.padding(horizontal = 13.dp, vertical = 8.dp)) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
            color = if (selected) Color.Black else Ink)
    }
}

@Composable fun SectionLabel(text: String) {
    Box(Modifier.padding(top = 18.dp, bottom = 10.dp).clip(RoundedCornerShape(8.dp))
        .background(Yellow).border(2.dp, Color.Black, RoundedCornerShape(8.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text("★ " + text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
            color = Color.Black, letterSpacing = 1.2.sp)
    }
}

@Composable fun MenuRow(icon: ImageVector, title: String, subtitle: String, trailing: String? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card)
        .border(2.dp, Outline, RoundedCornerShape(16.dp)).clickable { onClick() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Yellow)
            .border(2.dp, Color.Black, RoundedCornerShape(12.dp)), Alignment.Center) {
            Icon(icon, null, tint = Color.Black, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Text(subtitle, color = Muted, fontSize = 12.sp)
        }
        if (trailing != null) Text(trailing, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Green)
        Icon(Icons.Filled.ChevronRight, null, tint = Muted)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
                   singleLine: Boolean = true, password: Boolean = false, minLines: Int = 1) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = modifier.fillMaxWidth(),
        singleLine = singleLine, minLines = minLines, shape = RoundedCornerShape(14.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Outline, unfocusedBorderColor = Outline,
            focusedContainerColor = Card, unfocusedContainerColor = Card))
}

fun fmtDateTime(ms: Long): String = SimpleDateFormat("EEE d MMM, h:mm a", Locale.getDefault()).format(Date(ms))
fun fmtDate(ms: Long): String = SimpleDateFormat("EEEE d MMMM yyyy", Locale.getDefault()).format(Date(ms))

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
@Composable
fun HomeScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, goTab: (Tab) -> Unit) {
    val pending = d.posts.count { it.status == "Needs approval" }
    val next = d.posts.filter { it.status == "Scheduled" }.minByOrNull { it.epochMillis }
    LazyColumn(Modifier.fillMaxSize().background(Paper).padding(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Digital", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("Room", fontSize = 22.sp, fontStyle = FontStyle.Italic)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(36.dp).clip(CircleShape).background(Yellow).border(2.dp, Color.Black, CircleShape), Alignment.Center) {
                    Text(d.activeBrand.name.take(1), color = Color.Black, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                d.brands.forEach { b -> Chip(b.name, b.id == d.activeBrandId) { update { it.copy(activeBrandId = b.id) } } }
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Yellow)
                .border(2.dp, Color.Black, RoundedCornerShape(20.dp)).padding(16.dp)) {
                Column {
                    Text("✦ ONE ROOM FOR YOUR", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                    Text("WHOLE MARKETING!", fontSize = 28.sp, fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp, lineHeight = 32.sp, color = Color.Black)
                }
            }
            Text("Starter brands are editable in Brands. Publishing mode: ${d.publishingMode}.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardBox(Modifier.weight(1f)) {
                    Text("SCHEDULED", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                    Text("${d.posts.count { it.status == "Scheduled" }}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("posts in queue", color = Muted, fontSize = 11.sp)
                }
                CardBox(Modifier.weight(1f)) {
                    Text("DRAFTS", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                    Text("${d.drafts.size}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("saved on this phone", color = Muted, fontSize = 11.sp)
                }
            }
            SectionLabel("Needs you")
            MenuRow(Icons.Filled.CheckCircle, "$pending approval${if (pending == 1) "" else "s"} waiting",
                "Nothing publishes without your yes") { go(Sub.Approvals) }
            MenuRow(Icons.Filled.Schedule, next?.let { "Next: ${fmtDateTime(it.epochMillis)}" } ?: "Nothing scheduled yet",
                next?.caption?.take(60) ?: "Create a social post to fill the calendar") { goTab(Tab.Calendar) }
            SectionLabel("Tools")
            MenuRow(Icons.Filled.Tag, "Hashtag Generator", "Paste a caption → 6 sets of 5 hashtags") { go(Sub.Hashtag) }
            SectionLabel("Modules")
            MenuRow(Icons.Filled.Edit, "Content Studio", "Blog writer + drafts, your writing rules") { go(Sub.BlogNew) }
            MenuRow(Icons.Filled.Checkroom, "Fashion Studio", "Model + garment try-on") { go(Sub.Fashion) }
            MenuRow(Icons.Filled.Share, "Social Composer", "Caption, platforms, schedule") { go(Sub.Composer(null)) }
            MenuRow(Icons.Filled.TrendingUp, "SEO Studio", "Search Console data") { go(Sub.Seo) }
            MenuRow(Icons.Filled.BarChart, "Analytics", "What worked, per brand") { go(Sub.Analytics) }
            MenuRow(Icons.Filled.AutoMode, "Automation", "Workflows with approval gates") { go(Sub.Automation) }
            MenuRow(Icons.Filled.Business, "Brands", "Brand kits, accounts, isolation") { go(Sub.Brands) }
        }
    }
}

// ---------- Create ----------
@Composable
fun CreateScreen(go: (Sub) -> Unit) {
    Screen("Create") {
        Text("What are we making today?", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
        Spacer(Modifier.height(16.dp))
        MenuRow(Icons.Filled.Article, "New blog post", "Expert Blog Writer template applied") { go(Sub.BlogNew) }
        MenuRow(Icons.Filled.Edit, "Blank draft", "Write freely, save locally") { go(Sub.Editor(null)) }
        MenuRow(Icons.Filled.Share, "Social post", "Caption + platforms + schedule") { go(Sub.Composer(null)) }
        MenuRow(Icons.Filled.Image, "AI image", "Product shots, posters, thumbnails") { go(Sub.ImageStudio) }
        MenuRow(Icons.Filled.Checkroom, "Fashion try-on", "Model photo + garment photo") { go(Sub.Fashion) }
        MenuRow(Icons.Filled.Campaign, "Campaign", "One idea → article + social drafts") { go(Sub.Campaign) }
        MenuRow(Icons.Filled.Tag, "Hashtag Generator", "Caption in → 6 sets of 5 hashtags") { go(Sub.Hashtag) }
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
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Outline, unfocusedBorderColor = Outline,
                focusedContainerColor = Card, unfocusedContainerColor = Card))
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            d.templates.forEach { t ->
                DropdownMenuItem(
                    text = { Text((if (t.id == selected?.id) "★ " else "") + t.name,
                        fontWeight = if (t.id == selected?.id) FontWeight.ExtraBold else FontWeight.Normal) },
                    onClick = { open = false; onSelect(t) })
            }
        }
    }
}

// ---------- Blog writer ----------
@Composable
fun BlogNewScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    var topic by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var brand by remember(d.activeBrandId) { mutableStateOf("${d.activeBrand.name} (${d.activeBrand.website})") }
    var templateId by remember { mutableStateOf(d.selectedTemplateId) }
    val template = d.templates.firstOrNull { it.id == templateId } ?: d.templates.first()
    Screen("New blog post", onBack = { go(Sub.Editor(null)) }) {
        LazyColumn {
            item {
                TemplateDropdown(d, templateId) { t ->
                    templateId = t.id; update { it.copy(selectedTemplateId = t.id) }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Selected template's rules are applied to this article.",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { go(Sub.Templates) }) { Text("Manage templates", color = Ink, fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                Field(topic, { topic = it }, "Topic")
                Spacer(Modifier.height(10.dp))
                Field(question, { question = it }, "Core Question (exact question readers ask)")
                Spacer(Modifier.height(10.dp))
                Field(brand, { brand = it }, "Brand / Website")
                Spacer(Modifier.height(10.dp))
                Field(keyword, { keyword = it }, "Primary Keyword")
                Spacer(Modifier.height(16.dp))
                PillButton("Create blog brief & draft", Modifier.fillMaxWidth()) {
                    if (topic.isBlank()) { toast("Add a topic first"); return@PillButton }
                    val brief = buildString {
                        appendLine("TOPIC: $topic")
                        appendLine("CORE QUESTION: $question")
                        appendLine("BRAND/WEBSITE: $brand")
                        appendLine("PRIMARY KEYWORD: $keyword")
                        appendLine()
                        appendLine("— Template applied: ${template.name} —")
                        appendLine(applyBlogTemplate(resolveTemplateText(context, d, template), topic, question, brand, keyword))
                        appendLine()
                        appendLine("— ARTICLE STARTS HERE —")
                    }
                    val id = newId()
                    update { it.copy(drafts = listOf(Draft(id, topic, brief, d.activeBrandId, System.currentTimeMillis(), template.id)) + it.drafts) }
                    toast("Draft created with ${template.name}")
                    go(Sub.Editor(id))
                }
                Text("In the editor, tap “Generate article with AI” (your key + selected model) or write it yourself following the brief.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}

// ---------- Editor / Content Studio ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(d: AppData, draftId: String?, update: ((AppData) -> AppData) -> Unit,
                 go: (Sub) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val existing = d.drafts.firstOrNull { it.id == draftId }
    var title by remember(draftId) { mutableStateOf(existing?.title ?: "") }
    var body by remember(draftId) { mutableStateOf(existing?.body ?: "") }
    var templateId by remember(draftId) { mutableStateOf(existing?.templateId ?: d.selectedTemplateId) }
    var generating by remember { mutableStateOf(false) }
    var confirmGenerate by remember { mutableStateOf(false) }
    var siteId by remember { mutableStateOf(d.wpSites.firstOrNull()?.id ?: "") }
    var wpStatus by remember { mutableStateOf("draft") }
    var publishing by remember { mutableStateOf(false) }
    var confirmPublish by remember { mutableStateOf(false) }
    var publishResult by remember { mutableStateOf<String?>(null) }
    var siteMenu by remember { mutableStateOf(false) }
    val words = body.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    val template = d.templates.firstOrNull { it.id == templateId } ?: d.templates.first()
    val site = d.wpSites.firstOrNull { it.id == siteId }

    fun saveDraft(showToast: Boolean = true) {
        val id = existing?.id ?: newId()
        val draft = Draft(id, title.ifBlank { "Untitled" }, body, d.activeBrandId, System.currentTimeMillis(), templateId)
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
            when (val r = WordPress.publish(s, title.ifBlank { "Untitled" }, markdownToHtml(body), wpStatus)) {
                is Ai.Result.Ok -> {
                    publishResult = "✓ ${if (wpStatus == "publish") "Published" else "Draft saved"} on ${s.name} " +
                        "(post #${r.value.id})" + if (r.value.link.isNotBlank()) "\n${r.value.link}" else ""
                    saveDraft(showToast = false)
                }
                is Ai.Result.Err -> publishResult = "✗ ${r.message}"
            }
            publishing = false
        }
    }

    Screen("Content Studio", onBack = back) {
        LazyColumn(Modifier.weight(1f)) {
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
                Field(title, { title = it }, "Headline")
                Spacer(Modifier.height(10.dp))
                Field(body, { body = it }, "Write here…", singleLine = false, minLines = 10)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Save draft", Modifier.weight(1f)) {
                        if (title.isBlank() && body.isBlank()) toast("Nothing to save yet") else saveDraft()
                    }
                    PillButton(if (generating) "Generating…" else "✦ Generate with AI", Modifier.weight(1f), dark = false) {
                        if (!generating) {
                            if (title.isBlank()) toast("Add a headline/topic first")
                            else if (body.length > 400) confirmGenerate = true else generate()
                        }
                    }
                }
                SectionLabel("Publish to website")
                if (d.wpSites.isEmpty()) {
                    CardBox(Modifier.fillMaxWidth()) {
                        Text("No WordPress website added yet", fontWeight = FontWeight.ExtraBold)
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
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Outline, unfocusedBorderColor = Outline,
                                focusedContainerColor = Card, unfocusedContainerColor = Card))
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
                            wpStatus == "publish" -> confirmPublish = true
                            else -> publish()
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
                if (d.drafts.isNotEmpty()) {
                    SectionLabel("Saved drafts")
                }
            }
            items(d.drafts) { dr ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { go(Sub.Editor(dr.id)) }) {
                        Text(dr.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
                        Text(fmtDateTime(dr.updated), color = Muted, fontSize = 11.sp)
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
                Text("Generate", color = Ink, fontWeight = FontWeight.ExtraBold) } },
            dismissButton = { TextButton(onClick = { confirmGenerate = false }) { Text("Cancel", color = Muted) } })
    }
    if (confirmPublish) {
        AlertDialog(onDismissRequest = { confirmPublish = false },
            title = { Text("Publish live?") },
            text = { Text("“$title” will go live on ${site?.name} (${site?.url}) immediately.") },
            confirmButton = { TextButton(onClick = { confirmPublish = false; publish() }) {
                Text("Publish", color = Ink, fontWeight = FontWeight.ExtraBold) } },
            dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel", color = Muted) } })
    }
}


// ---------- Writing rules + template ----------
@Composable
fun RulesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, back: () -> Unit) {
    var newRule by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("Brand") }
    Screen("Writing Rules", onBack = back) {
        LazyColumn {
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
            items(d.rules) { r ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text("${r.scope} rule", color = Muted, fontSize = 11.sp)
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
        LazyColumn(Modifier.weight(1f)) {
            items(d.templates) { t ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text((if (t.id == d.selectedTemplateId) "★ " else "") + t.name,
                                fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                            Text(if (t.id == "expert") "Default · your official blog template"
                                 else "${t.text.length} characters",
                                color = Muted, fontSize = 11.sp)
                        }
                        if (t.id == d.selectedTemplateId)
                            Text("IN USE", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Green)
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
        PillButton("＋ Add new template", Modifier.fillMaxWidth()) { go(Sub.TemplateEdit(newId())) }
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
                Text("No website added yet", fontWeight = FontWeight.ExtraBold)
                Text("Add your WordPress site with an Application Password, then publish articles straight from Content Studio.",
                    color = Muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
        }
        LazyColumn(Modifier.weight(1f)) {
            items(d.wpSites) { s ->
                CardBox(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Text("★ ${s.name}", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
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
        PillButton("＋ Add Website", Modifier.fillMaxWidth()) { go(Sub.WpEdit(null)) }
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
        LazyColumn {
            item {
                CardBox(Modifier.fillMaxWidth()) {
                    Text("★ How to get an Application Password", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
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
                Field(name, { name = it }, "Site name, e.g. ButtonBlank")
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
                d.backendUrl.isBlank() -> "Backend not connected yet — add your server URL in Workspace."
                !hasKey -> "Backend set, but no FASHN API key saved yet (Workspace → AI providers)."
                else -> "Ready: backend + key configured."
            }, color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        PillButton("Generate try-on", Modifier.fillMaxWidth()) {
            when {
                modelUri == null || garmentUri == null -> toast("Pick both a model and a garment photo first")
                d.backendUrl.isBlank() || !hasKey -> toast("Generation needs your backend + FASHN key — no fake result shown")
                else -> toast("Sending to your backend… (server endpoint goes live in Step 3)")
            }
        }
        if (modelUri != null || garmentUri != null) {
            Spacer(Modifier.height(10.dp))
            PillButton("Save picks to Assets", Modifier.fillMaxWidth(), dark = false) {
                val add = listOfNotNull(
                    modelUri?.let { AssetItem(newId(), it, "Model") },
                    garmentUri?.let { AssetItem(newId(), it, "Garment") })
                update { it.copy(assets = add + it.assets) }; toast("Saved to Assets")
            }
        }
        Text("Identity and garment preservation are checked before any result is saved. Gemini/OpenAI are general editors, not dedicated try-on.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
fun ImageSlot(label: String, uri: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(190.dp).clip(RoundedCornerShape(16.dp)).background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(16.dp)).clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (uri != null) AsyncImage(uri, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            Icon(Icons.Filled.AddAPhoto, null, tint = Muted, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("Tap to pick", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun ImageStudioScreen(d: AppData, back: () -> Unit, toast: (String) -> Unit) {
    var prompt by remember { mutableStateOf("") }
    var refUri by remember { mutableStateOf<String?>(null) }
    val pick = rememberImagePicker { refUri = it.toString() }
    Screen("AI Image Studio", onBack = back) {
        Field(prompt, { prompt = it }, "Describe the image", singleLine = false, minLines = 3)
        Spacer(Modifier.height(12.dp))
        ImageSlot("Reference image (optional)", refUri, Modifier.fillMaxWidth().height(160.dp)) { pick() }
        Spacer(Modifier.height(14.dp))
        PillButton("Generate image", Modifier.fillMaxWidth()) {
            toast(if (d.backendUrl.isBlank() || d.apiKeys.values.all { it.isBlank() })
                "Needs backend + an AI provider key (Workspace) — no fake image shown"
                else "Sending to your backend… (server endpoint goes live in Step 3)")
        }
    }
}

// ---------- Social composer ----------
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ComposerScreen(d: AppData, postId: String?, update: ((AppData) -> AppData) -> Unit, back: () -> Unit, toast: (String) -> Unit) {
    val existing = d.posts.firstOrNull { it.id == postId }
    var caption by remember(postId) { mutableStateOf(existing?.caption ?: "") }
    var platforms by remember(postId) { mutableStateOf(existing?.platforms?.toSet() ?: setOf("Instagram")) }
    var whenMs by remember(postId) { mutableStateOf(existing?.epochMillis ?: (System.currentTimeMillis() + 3600_000)) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val all = listOf("Instagram", "Facebook", "Threads", "LinkedIn", "Pinterest", "TikTok", "YouTube", "X")
    Screen("Social Composer", onBack = back) {
        LazyColumn {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Chip(d.activeBrand.name, true) {}
                    Chip("${d.publishingMode} mode", false) {}
                }
                Spacer(Modifier.height(12.dp))
                Field(caption, { caption = it }, "Caption", singleLine = false, minLines = 4)
                SectionLabel("Platforms")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    all.forEach { p -> Chip(p, p in platforms) {
                        platforms = if (p in platforms) platforms - p else platforms + p } }
                }
                if ("X" in platforms && caption.contains("http"))
                    Text("Heads-up: X charges more for posts containing a link.", color = Muted,
                        fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel("Schedule")
                CardBox(Modifier.fillMaxWidth()) {
                    Text(fmtDateTime(whenMs), fontWeight = FontWeight.SemiBold)
                    Text("Your phone timezone. Stored in UTC for the server scheduler.", color = Muted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        PillButton("Date", Modifier.weight(1f), dark = false) { showDate = true }
                        PillButton("Time", Modifier.weight(1f), dark = false) { showTime = true }
                    }
                }
                Spacer(Modifier.height(16.dp))
                PillButton(if (d.publishingMode == "Approval") "Send for approval" else "Add to calendar queue",
                    Modifier.fillMaxWidth()) {
                    if (caption.isBlank()) { toast("Write a caption first"); return@PillButton }
                    if (platforms.isEmpty()) { toast("Pick at least one platform"); return@PillButton }
                    val id = existing?.id ?: newId()
                    val status = if (d.publishingMode == "Approval") "Needs approval" else "Scheduled"
                    val post = Post(id, caption.trim(), platforms.toList(), d.activeBrandId, whenMs, status)
                    update { it.copy(posts = (listOf(post) + it.posts.filter { x -> x.id != id }).sortedBy { x -> x.epochMillis }) }
                    toast(if (status == "Needs approval") "Sent to Approvals" else "Scheduled in Calendar")
                    back()
                }
                Text("Actual publishing needs connected platform accounts + platform approvals (Meta/TikTok/LinkedIn reviews). The queue, schedule and approvals work now.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = whenMs)
        DatePickerDialog(onDismissRequest = { showDate = false }, confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { sel ->
                    val c = Calendar.getInstance().apply { timeInMillis = whenMs }
                    val s = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = sel }
                    c.set(s.get(Calendar.YEAR), s.get(Calendar.MONTH), s.get(Calendar.DAY_OF_MONTH))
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
fun CalendarScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    Screen("Calendar") {
        PillButton("＋ New scheduled post", Modifier.fillMaxWidth()) { go(Sub.Composer(null)) }
        Spacer(Modifier.height(8.dp))
        if (d.posts.isEmpty()) {
            Spacer(Modifier.height(40.dp))
            Text("Nothing scheduled yet.", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Posts you schedule appear here, grouped by day.", color = Muted, fontSize = 13.sp)
        } else {
            val grouped = d.posts.sortedBy { it.epochMillis }.groupBy { fmtDate(it.epochMillis) }
            LazyColumn {
                grouped.forEach { (day, posts) ->
                    item { SectionLabel(day) }
                    items(posts) { p -> PostRow(d, p, update, go, toast) }
                }
            }
        }
    }
}

@Composable
fun PostRow(d: AppData, p: Post, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.caption, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                Text("${p.platforms.joinToString(", ")} · ${fmtDateTime(p.epochMillis)} · " +
                    (d.brands.firstOrNull { it.id == p.brandId }?.name ?: ""), color = Muted, fontSize = 11.sp)
            }
            Text(p.status, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                color = if (p.status == "Scheduled") Green else Green)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            if (p.status == "Needs approval")
                PillButton("Approve", Modifier.weight(1f)) {
                    update { it.copy(posts = it.posts.map { x -> if (x.id == p.id) x.copy(status = "Scheduled") else x }) }
                    toast("Approved — now scheduled")
                }
            PillButton("Edit", Modifier.weight(1f), dark = false) { go(Sub.Composer(p.id)) }
            PillButton("Delete", Modifier.weight(1f), dark = false) {
                update { it.copy(posts = it.posts.filter { x -> x.id != p.id }) }; toast("Deleted")
            }
        }
    }
}

@Composable
fun ApprovalsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit) {
    val pending = d.posts.filter { it.status == "Needs approval" }
    Screen("Approvals", onBack = { go(Sub.Composer(null)) }) {
        Text("Nothing publishes without your yes.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Editing after approval sends a post back here automatically once publishing is connected.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
        if (pending.isEmpty()) Text("All clear — no approvals waiting.", color = Muted)
        LazyColumn { items(pending) { p -> PostRow(d, p, update, go, toast) } }
    }
}

// ---------- SEO / Analytics (honest empty states) ----------
@Composable
fun SeoScreen(d: AppData, back: () -> Unit) {
    var sample by remember { mutableStateOf(false) }
    Screen("SEO Studio", onBack = back) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("Connect Google Search Console", fontWeight = FontWeight.Bold)
            Text("Real clicks, impressions, CTR and position for ${d.activeBrand.website} appear here after you connect Search Console through your backend. No invented numbers.",
                color = Muted, fontSize = 12.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp)) {
            Text("Preview with sample data", Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Switch(sample, { sample = it })
        }
        if (sample) {
            SectionLabel("Sample data — not your real numbers")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CardBox(Modifier.weight(1f)) { Text("CLICKS · SAMPLE", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                    Text("1,284", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
                CardBox(Modifier.weight(1f)) { Text("AVG POSITION · SAMPLE", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                    Text("14.6", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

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
                Text("TOTAL REACH · SAMPLE", fontSize = 10.sp, color = Muted, fontWeight = FontWeight.Bold)
                Text("48,210", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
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
    Screen("Brands", onBack = back) {
        LazyColumn {
            items(d.brands) { b ->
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
                        if (b.id == d.activeBrandId) Text("ACTIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Green)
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
                PillButton("＋ Add brand", Modifier.fillMaxWidth()) {
                    editId = null; name = ""; website = ""; color = "#506930"; showAdd = true }
                Text("Each brand stays isolated: its own accounts, rules, assets and permissions.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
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
                                .border(if (color == c) 3.dp else 1.dp, if (color == c) Ink else Hairline, CircleShape)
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
fun AutomationScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, back: () -> Unit) {
    Screen("Automation Studio", onBack = back) {
        Text("Workflows run on your backend. The approval gate means nothing publishes without your yes.",
            color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        d.automation.forEach { (name, on) ->
            CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(when {
                            name.startsWith("New product") -> "Trigger → AI article + captions + try-on image → approval → publish"
                            name.startsWith("Approval") -> "Safety gate for every workflow"
                            name.startsWith("Weekly") -> "Search Console gaps → article ideas"
                            else -> "Re-queue your best post with a fresh caption"
                        }, color = Muted, fontSize = 11.sp)
                    }
                    Switch(on, { v -> update { it.copy(automation = it.automation + (name to v)) } })
                }
            }
        }
    }
}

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

// ---------- Assets ----------
@Composable
fun AssetsScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit) {
    val pick = rememberImagePicker { uri ->
        update { it.copy(assets = listOf(AssetItem(newId(), uri.toString(), "Image")) + it.assets) }
        toast("Added to Assets")
    }
    Screen("Asset Library") {
        PillButton("＋ Add image", Modifier.fillMaxWidth()) { pick() }
        Spacer(Modifier.height(12.dp))
        if (d.assets.isEmpty()) {
            Text("No assets yet.", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Model photos, garments, product shots and generated images live here per brand.", color = Muted, fontSize = 13.sp)
        } else {
            LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(d.assets) { a ->
                    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Card)
                        .border(1.dp, Hairline, RoundedCornerShape(14.dp))) {
                        AsyncImage(a.uri, a.label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        IconButton(onClick = { update { it.copy(assets = it.assets.filter { x -> x.id != a.id }) } },
                            modifier = Modifier.align(Alignment.TopEnd).size(30.dp)) {
                            Icon(Icons.Filled.Close, "Remove", tint = Color.White,
                                modifier = Modifier.background(Ink.copy(alpha = 0.55f), CircleShape).padding(3.dp))
                        }
                        Text(a.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.align(Alignment.BottomStart)
                                .background(Ink.copy(alpha = 0.55f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}

// ---------- Hashtag Generator ----------
@Composable
fun HashtagScreen(d: AppData, back: () -> Unit, goWorkspace: () -> Unit, toast: (String) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var variations by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    val provider = d.defaultTextProvider
    val model = d.selectedModels[provider] ?: ""
    val hasKey = !d.apiKeys[provider].isNullOrBlank()

    fun generate() {
        if (caption.isBlank()) { toast("Paste your caption first"); return }
        loading = true; error = null
        scope.launch {
            when (val r = Ai.generateText(provider, d.apiKeys[provider] ?: "", model, Ai.hashtagPrompt(caption.trim()))) {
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
        LazyColumn {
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
            items(variations.withIndex().toList()) { (i, tags) ->
                val line = tags.joinToString(" ")
                CardBox(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Yellow).border(2.dp, Color.Black, CircleShape), Alignment.Center) {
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
                }
            }
        }
    }
}

// ---------- Workspace / Settings ----------
@Composable
fun WorkspaceScreen(d: AppData, update: ((AppData) -> AppData) -> Unit, go: (Sub) -> Unit, toast: (String) -> Unit,
                    updateStatus: String? = null, onCheckUpdate: () -> Unit = {}) {
    var backend by remember(d.backendUrl) { mutableStateOf(d.backendUrl) }
    val providers = listOf("Google Gemini", "OpenAI", "FASHN AI", "Replicate")
    Screen("Workspace") {
        LazyColumn {
            item {
                MenuRow(Icons.Filled.Business, "Brands", d.brands.joinToString(", ") { it.name }) { go(Sub.Brands) }
                MenuRow(Icons.Filled.Rule, "Writing Rules", "Expert Blog Writer + ${d.rules.count { it.enabled }} rules on") { go(Sub.Rules) }
                MenuRow(Icons.Filled.CheckCircle, "Approvals", "${d.posts.count { it.status == "Needs approval" }} waiting") { go(Sub.Approvals) }
                MenuRow(Icons.Filled.AutoMode, "Automation", "Workflows and approval gate") { go(Sub.Automation) }
                MenuRow(Icons.Filled.Tag, "Hashtag Generator", "Caption → 6 sets of 5 hashtags") { go(Sub.Hashtag) }
                SectionLabel("Settings")
                MenuRow(Icons.Filled.Language, "Website", "WordPress sites for publishing") { go(Sub.Websites) }
                MenuRow(Icons.Filled.Article, "Article Templates", "${d.templates.size} templates · dropdown in Content Studio") { go(Sub.Templates) }
                SectionLabel("Appearance")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Light", "Dark", "System").forEach { m ->
                        Chip(m, d.themeMode == m) { update { it.copy(themeMode = m) } }
                    }
                }
                Text("Dark mode applies instantly across the whole app.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel("App updates")
                var repoField by remember(d.githubRepo) { mutableStateOf(d.githubRepo) }
                Text("Current version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Field(repoField, { repoField = it }, "GitHub repo (owner/name)")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Save repo", Modifier.weight(1f), dark = false) {
                        update { it.copy(githubRepo = repoField.trim().trim('/').removePrefix("https://github.com/")) }; toast("GitHub repo saved")
                    }
                    PillButton("Check for updates", Modifier.weight(1f)) { onCheckUpdate() }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Auto-check on app launch", fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    Switch(checked = d.autoUpdateCheck,
                        onCheckedChange = { v -> update { it.copy(autoUpdateCheck = v) } })
                }
                updateStatus?.let { st ->
                    Text(st, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Text("The app checks GitHub Releases automatically on launch. When a newer release is published, it shows the feature list, downloads the APK, and opens the installer — updates install over the old app, no uninstall, no data loss.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                SectionLabel("Publishing mode")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Manual", "Approval", "Automatic").forEach { m ->
                        Chip(m, d.publishingMode == m) { update { it.copy(publishingMode = m) } }
                    }
                }
                Text("Automatic still respects per-brand caps and the kill switch on the server. Approval is the safe default.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel("Default AI text provider")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Google Gemini", "OpenAI").forEach { p ->
                        Chip(p, d.defaultTextProvider == p) { update { it.copy(defaultTextProvider = p) } }
                    }
                }
                Text("Used by Hashtag Generator and other AI text tools, with the model you select below.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                SectionLabel("Backend")
                Field(backend, { backend = it }, "Backend URL, e.g. https://api.yourdomain.com")
                Spacer(Modifier.height(8.dp))
                PillButton("Save backend URL", Modifier.fillMaxWidth(), dark = false) {
                    update { it.copy(backendUrl = backend.trim()) }; toast("Backend URL saved")
                }
                SectionLabel("AI providers (your own keys)")
                Text("Paste a key → Save → Test API → Load models → select your model.",
                    color = Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
            }
            items(providers) { p -> ProviderCard(p, d, update, toast) }
            item {
                Text("Keys are stored only on this phone in this build (app-private storage), are sent only to the provider's official API, and are never shown again in full or logged. Before public release they move to encrypted storage + your backend vault. Never share a key in chat.",
                    color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Text("DigitalRoom ${BuildConfig.VERSION_NAME}", color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderCard(provider: String, d: AppData, update: ((AppData) -> AppData) -> Unit, toast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var key by remember(provider) { mutableStateOf(d.apiKeys[provider] ?: "") }
    var status by remember(provider) { mutableStateOf<String?>(null) }
    var statusOk by remember(provider) { mutableStateOf(false) }
    var busy by remember(provider) { mutableStateOf<String?>(null) } // "test" | "load"
    var models by remember(provider) { mutableStateOf<List<String>>(emptyList()) }
    var menuOpen by remember(provider) { mutableStateOf(false) }
    var manualModel by remember(provider) { mutableStateOf(d.selectedModels[provider] ?: "") }
    val selectedModel = d.selectedModels[provider] ?: ""
    val canList = provider != "FASHN AI"

    fun saveKey() { update { it.copy(apiKeys = it.apiKeys + (provider to key.trim())) } }
    fun testOrLoad(load: Boolean) {
        if (key.isBlank()) { status = "Paste your $provider API key first."; statusOk = false; return }
        saveKey()
        busy = if (load) "load" else "test"; status = null
        scope.launch {
            when (val r = Ai.loadModels(provider, key)) {
                is Ai.Result.Ok -> {
                    models = r.value
                    statusOk = true
                    status = if (load) "Loaded ${r.value.size} models — select one below."
                             else "✓ API key works. ${r.value.size} models available."
                    if (load && r.value.isNotEmpty()) menuOpen = true
                }
                is Ai.Result.Err -> { statusOk = false; status = r.message }
            }
            busy = null
        }
    }

    CardBox(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(provider, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (provider == d.defaultTextProvider)
                Text("DEFAULT TEXT", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Green)
        }
        Spacer(Modifier.height(10.dp))
        Field(key, { key = it }, "$provider API key", password = true)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (key.isBlank()) "Not connected" else "Key saved on this phone",
                color = if (key.isBlank()) Muted else Green, fontSize = 11.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { saveKey(); toast("$provider key saved") }) {
                Text("Save key", color = Ink, fontWeight = FontWeight.Bold) }
        }
        if (canList) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (busy == "test") "Testing…" else "Test API", Modifier.weight(1f), dark = false) {
                    if (busy == null) testOrLoad(load = false) }
                PillButton(if (busy == "load") "Loading…" else "Load models", Modifier.weight(1f)) {
                    if (busy == null) testOrLoad(load = true) }
            }
        } else {
            Text("FASHN has no zero-cost test endpoint — your key is verified at first try-on generation. " +
                "Model selection for FASHN arrives with the backend.",
                color = Muted, fontSize = 11.sp)
        }
        status?.let { st ->
            Spacer(Modifier.height(8.dp))
            Text(st, color = if (statusOk) Green else Ink, fontSize = 12.sp,
                fontWeight = FontWeight.Medium)
        }
        if (canList) {
            Spacer(Modifier.height(12.dp))
            Text("Selected model", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Muted)
            Spacer(Modifier.height(6.dp))
            ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = it }) {
                OutlinedTextField(
                    value = selectedModel.ifBlank { "No model selected" },
                    onValueChange = {}, readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Ink, unfocusedBorderColor = Hairline,
                        focusedContainerColor = Card, unfocusedContainerColor = Card)
                )
                ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (models.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Tap “Load models” first") },
                            onClick = { menuOpen = false })
                    }
                    models.forEach { m ->
                        DropdownMenuItem(
                            text = { Text(m, fontWeight = if (m == selectedModel) FontWeight.Bold else FontWeight.Normal) },
                            onClick = {
                                update { it.copy(selectedModels = it.selectedModels + (provider to m)) }
                                manualModel = m; menuOpen = false
                                toast("$provider model: $m")
                            })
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
                    update { it.copy(selectedModels = it.selectedModels + (provider to manualModel.trim())) }
                    toast("$provider model saved: ${manualModel.trim()}")
                }) { Text("Use", color = Ink, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
