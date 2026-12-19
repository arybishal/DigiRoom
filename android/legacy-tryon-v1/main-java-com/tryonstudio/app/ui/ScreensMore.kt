package com.tryonstudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tryonstudio.app.data.*
import kotlinx.coroutines.launch

@Composable
fun GalleryScreen(vm: GalleryVm, openJob: (String) -> Unit, goTryOn: () -> Unit) {
    val state by vm.jobs.collectAsState()
    val projects by vm.projects.collectAsState()
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("all") }
    var projectId by remember { mutableStateOf<String?>(null) }
    var grid by remember { mutableStateOf(true) }
    var newProject by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenHeader("Gallery") {
            CircleIconButton(if (grid) Icons.Outlined.ViewList else Icons.Outlined.GridView, "Toggle layout") { grid = !grid }
        }
        SearchField(query, { query = it }, "Search provider, model, status…")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(listOf("all" to "All", "succeeded" to "Completed", "active" to "In progress", "failed" to "Failed")) { (v, l) ->
                Chip(l, status == v) { status = v }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item { Chip("All projects", projectId == null) { projectId = null } }
            items(projects) { p -> Chip(p.name, projectId == p.id) { projectId = p.id } }
            item { Chip("＋ Project", false) { newProject = true } }
        }
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.refresh() }
            else -> {
                val all = state.data.orEmpty().filter { j ->
                    (status == "all" || (status == "active" && j.isActive) || j.status == status) &&
                    (projectId == null || j.projectId == projectId) &&
                    (query.isBlank() || listOfNotNull(j.providerSlug, j.modelId, j.status, taskLabel(j.taskType))
                        .joinToString(" ").contains(query, true))
                }
                if (all.isEmpty()) EmptyState("Nothing here yet", "Generated results will appear here with their model, product and provider.", "New try-on") { goTryOn() }
                else if (grid) LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(all) { job ->
                        Box(Modifier.clickable { openJob(job.id) }) {
                            RemoteImage(vm.resolve(job.resultImageUrl), Modifier.fillMaxWidth().height(128.dp), statusLabel(job))
                            if (job.status != "succeeded") TagPill(statusLabel(job).uppercase(),
                                Modifier.align(Alignment.BottomStart).padding(7.dp))
                        }
                    }
                } else LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(all) { job ->
                        Row(Modifier.fillMaxWidth().clickable { openJob(job.id) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RemoteImage(vm.resolve(job.resultImageUrl), Modifier.size(54.dp, 68.dp), statusLabel(job))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(statusLabel(job), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(jobSubtitle(job), fontSize = 12.sp, color = Tokens.Grey)
                            }
                            Text("›", color = Tokens.Faint, fontSize = 18.sp)
                        }
                        Hairline()
                    }
                }
            }
        }
    }
    if (newProject) {
        var name by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { newProject = false }, title = { Text("New project") },
            text = { StudioField(name, { name = it }, "Project name") },
            confirmButton = { TextButton(onClick = {
                if (name.isNotBlank()) scope.launch { vm.createProject(name.trim()) }; newProject = false
            }) { Text("Create", color = Tokens.Ink) } },
            dismissButton = { TextButton(onClick = { newProject = false }) { Text("Cancel", color = Tokens.Grey) } },
            containerColor = Tokens.Surface, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
    }
}

/* ---------------- Providers ---------------- */

@Composable
fun ProvidersScreen(vm: ProvidersVm, back: (() -> Unit)? = null) {
    val state by vm.list.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (back != null) { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { back() }; Spacer(Modifier.width(12.dp)) }
                Text("Providers", style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(10.dp))
            Text("Your own API keys, encrypted on the server. Never shown again, never sent from this app to the provider.",
                style = MaterialTheme.typography.bodySmall)
        }
        when {
            state.loading && state.data == null -> item { LoadingState() }
            state.error != null && state.data == null -> item { ErrorState(state.error!!) { vm.refresh() } }
            state.data != null -> {
                if (state.data!!.isEmpty()) item { EmptyState("No providers", "The backend returned no provider catalogue.") }
                items(state.data!!) { p -> ProviderCard(vm, p) }
            }
        }
    }
}

@Composable
fun ProviderCard(vm: ProvidersVm, p: ProviderInfo) {
    val scope = rememberCoroutineScope()
    var key by remember(p.slug) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    fun run(block: suspend () -> String?) {
        busy = true; error = null; message = null
        scope.launch { try { message = block() } catch (e: Exception) { error = e.userMessage() } finally { busy = false } }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Tokens.Soft), contentAlignment = Alignment.Center) {
                Text(p.name.firstOrNull()?.uppercase() ?: "?", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(p.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (p.connected) { Box(Modifier.size(7.dp).clip(CircleShape).background(Tokens.Live)); Spacer(Modifier.width(6.dp)) }
                    Text(if (p.connected) "Connected" + (p.keyLast4?.let { " · key ••••$it" } ?: "") else "Not connected",
                        fontSize = 12.sp, color = Tokens.Grey)
                }
            }
            Switch(p.enabled, { v -> run { vm.setEnabled(p.slug, v); null } }, enabled = !busy,
                colors = SwitchDefaults.colors(checkedTrackColor = Tokens.Black, checkedThumbColor = Color.White))
        }
        if (p.models.isNotEmpty()) {
            MicroLabel("Default model")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(p.models) { m ->
                    Chip(m.label + (m.lifecycle?.let { " · $it" } ?: ""), p.defaultModelId == m.modelId) {
                        run { vm.setDefault(p.slug, m.modelId); "Default model set to ${m.label}." }
                    }
                }
            }
            val tasks = p.models.flatMap { it.taskTypes }.distinct()
            if (tasks.isNotEmpty()) Text("Supports: " + tasks.joinToString(", ") { taskLabel(it) },
                style = MaterialTheme.typography.bodySmall)
        }
        if (!p.connected) {
            StudioField(key, { key = it }, "${p.name} API key", password = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password))
            PrimaryButton(if (busy) "Testing…" else "Save key & test connection", enabled = !busy && key.isNotBlank()) {
                run { val msg = vm.saveKey(p.slug, key.trim()); key = ""; "Connected. $msg" }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LineButton("Test connection", Modifier.weight(1f)) { run { vm.test(p.slug) } }
                LineButton("Remove key", Modifier.weight(1f)) { confirmRemove = true }
            }
            StudioField(key, { key = it }, "Replace API key", password = true,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Password))
            if (key.isNotBlank()) SoftButton("Save replacement & test", Modifier.fillMaxWidth()) {
                run { val msg = vm.saveKey(p.slug, key.trim()); key = ""; "Key replaced. $msg" }
            }
        }
        message?.let { Text("✓  $it", style = MaterialTheme.typography.bodySmall) }
        error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
        Hairline()
    }
    if (confirmRemove) ConfirmDialog("Remove ${p.name} key?", "Generations with this provider will stop until a key is added again.",
        onCancel = { confirmRemove = false }) {
        confirmRemove = false; run { vm.removeKey(p.slug); "Key removed." }
    }
}

/* ---------------- Settings ---------------- */

@Composable
fun SettingsScreen(vm: SettingsVm, goProviders: () -> Unit) {
    val session by vm.session.collectAsState(initial = Session())
    val usage by vm.usage.collectAsState()
    val scope = rememberCoroutineScope()
    var baseUrl by remember(session.baseUrl) { mutableStateOf(session.baseUrl) }
    var quality by remember(session.defaultQuality) { mutableStateOf(session.defaultQuality) }
    var ratio by remember(session.defaultRatio) { mutableStateOf(session.defaultRatio) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.loadUsage() }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { ScreenHeader("Settings") }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(CircleShape).background(Tokens.Black), contentAlignment = Alignment.Center) {
                    Text(session.displayName.firstOrNull()?.uppercase() ?: session.email.firstOrNull()?.uppercase() ?: "S",
                        color = Color.White, fontSize = 16.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(session.displayName.ifBlank { "Account" }, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(session.email, fontSize = 12.5.sp, color = Tokens.Grey)
                }
            }
            Hairline()
        }
        item {
            SettingsRow("AI providers", "Bring your own keys") { goProviders() }
            Hairline()
        }
        item {
            MicroLabel("Generation defaults"); Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("standard", "high").forEach { q -> Chip(q.replaceFirstChar { it.uppercase() }, quality == q) { quality = q } }
                listOf("3:4", "1:1", "4:5", "9:16").forEach { r -> Chip(r, ratio == r) { ratio = r } }
            }
            Spacer(Modifier.height(12.dp))
            SoftButton("Save defaults") {
                scope.launch {
                    try { vm.saveDefaults(quality, ratio); message = "Defaults saved." }
                    catch (e: Exception) { message = "Saved on this device. Server sync failed: ${e.userMessage()}" }
                }
            }
        }
        item {
            MicroLabel("Backend"); Spacer(Modifier.height(10.dp))
            StudioField(baseUrl, { baseUrl = it }, "Backend URL",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Text("Emulator: http://10.0.2.2:8000 · Real device: your computer's LAN IP, e.g. http://192.168.1.10:8000",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            SoftButton("Save backend URL") {
                scope.launch { vm.setBaseUrl(baseUrl); message = "Backend URL saved. Sign in again if the server changed." }
            }
        }
        item {
            MicroLabel("Usage"); Spacer(Modifier.height(8.dp))
            Text(usage ?: "Loading usage…", style = MaterialTheme.typography.bodySmall)
        }
        item {
            MicroLabel("Privacy"); Spacer(Modifier.height(8.dp))
            Text("Model photos are private to your account and are sent only to the AI provider you select, using your own key. " +
                "Provider retention differs — see the provider research in the project docs. Deleting your account removes models, " +
                "products, results and stored provider keys from the backend.",
                style = MaterialTheme.typography.bodySmall)
        }
        message?.let { item { Text(it, style = MaterialTheme.typography.bodySmall) } }
        error?.let { item { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) } }
        item {
            LineButton("Sign out", Modifier.fillMaxWidth()) { confirmLogout = true }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { confirmDelete = true }, Modifier.fillMaxWidth()) {
                Text("Delete account", color = Tokens.Error)
            }
            Spacer(Modifier.height(8.dp))
            Text("Try-On Studio 1.0 · Android · Design: modern minimalist monochrome (Inter substitute: system sans).",
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (confirmLogout) AlertDialog(onDismissRequest = { confirmLogout = false }, title = { Text("Sign out?") },
        text = { Text("Your library stays on the server.") },
        confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Sign out", color = Tokens.Ink) } },
        dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel", color = Tokens.Grey) } },
        containerColor = Tokens.Surface, shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
    if (confirmDelete) ConfirmDialog("Delete your account?",
        "Models, products, results and stored provider keys will be deleted. This cannot be undone.",
        onCancel = { confirmDelete = false }) {
        confirmDelete = false
        scope.launch { try { vm.deleteAccount() } catch (e: Exception) { error = e.userMessage() } }
    }
}

@Composable fun SettingsRow(title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = Tokens.Grey)
        }
        Text("›", color = Tokens.Faint, fontSize = 18.sp)
    }
}
