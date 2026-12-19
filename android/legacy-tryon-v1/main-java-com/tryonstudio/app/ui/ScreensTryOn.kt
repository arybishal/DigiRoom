package com.tryonstudio.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.tryonstudio.app.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TryOnScreen(vm: TryOnVm, openJob: (String) -> Unit, goProviders: () -> Unit,
                goModels: () -> Unit, goProducts: () -> Unit) {
    val state by vm.state.collectAsState()
    val scope = rememberCoroutineScope()
    var modelId by remember { mutableStateOf("") }
    var productId by remember { mutableStateOf("") }
    var providerSlug by remember { mutableStateOf("") }
    var aiModel by remember { mutableStateOf("") }
    var taskType by remember { mutableStateOf("garment_virtual_try_on") }
    var quality by remember { mutableStateOf("high") }
    var ratio by remember { mutableStateOf("3:4") }
    var instruction by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf<String?>(null) } // model|product|provider|project
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var seeded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }
    val data = state.data
    LaunchedEffect(data) {
        if (data != null && !seeded) {
            seeded = true
            modelId = data.session.lastModelId.ifBlank { data.models.firstOrNull()?.id ?: "" }
            productId = data.session.lastProductId.ifBlank { data.products.firstOrNull()?.id ?: "" }
            val prov = data.providers.firstOrNull { it.slug == data.session.lastProvider && it.connected }
                ?: data.providers.firstOrNull { it.connected && it.enabled } ?: data.providers.firstOrNull()
            providerSlug = prov?.slug ?: ""
            aiModel = data.session.lastAiModel.ifBlank { prov?.defaultModelId ?: prov?.models?.firstOrNull()?.modelId ?: "" }
            quality = data.session.defaultQuality; ratio = data.session.defaultRatio
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentPadding = PaddingValues(vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Try-On") { CircleIconButton(Icons.Outlined.Refresh, "Refresh") { seeded = false; vm.refresh() } } }
        when {
            state.loading && data == null -> item { LoadingState() }
            state.error != null && data == null -> item { ErrorState(state.error!!) { vm.refresh() } }
            data != null -> {
                val model = data.models.firstOrNull { it.id == modelId }
                val product = data.products.firstOrNull { it.id == productId }
                val provider = data.providers.firstOrNull { it.slug == providerSlug }
                val aiModels = provider?.models.orEmpty()
                val selectedAi = aiModels.firstOrNull { it.modelId == aiModel }
                val taskOptions = selectedAi?.taskTypes?.takeIf { it.isNotEmpty() } ?: TASK_TYPES.map { it.first }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            MicroLabel("01 · Model"); Spacer(Modifier.height(8.dp))
                            Box(Modifier.clickable { picker = "model" }) {
                                RemoteImage(vm.resolve(model?.images?.firstOrNull()?.displayUrl),
                                    Modifier.fillMaxWidth().height(190.dp), model?.name ?: "Select model")
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(model?.name ?: "Select a model", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("＋", Modifier.padding(top = 100.dp), color = Tokens.Faint)
                        Column(Modifier.weight(1f)) {
                            MicroLabel("02 · Garment"); Spacer(Modifier.height(8.dp))
                            Box(Modifier.clickable { picker = "product" }) {
                                RemoteImage(vm.resolve(product?.images?.firstOrNull()?.displayUrl),
                                    Modifier.fillMaxWidth().height(190.dp), product?.name ?: "Select product")
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(product?.name ?: "Select a product", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (data.models.isEmpty()) Text("No models yet — add one in Model Studio.", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable { goModels() }.padding(top = 8.dp))
                    if (data.products.isEmpty()) Text("No products yet — add one in Product Studio.", style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable { goProducts() }.padding(top = 4.dp))
                }
                item {
                    MicroLabel("03 · Provider & AI model"); Spacer(Modifier.height(8.dp))
                    SelectorRow(provider?.name ?: "Select provider",
                        when { provider == null -> ""; !provider.connected -> "Not connected — add your API key"
                            !provider.enabled -> "Disabled"; else -> "Connected" }) { picker = "provider" }
                    Spacer(Modifier.height(10.dp))
                    if (aiModels.isEmpty()) Text("No models listed for this provider. Test the connection in Provider Manager.",
                        style = MaterialTheme.typography.bodySmall)
                    else LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(aiModels) { m -> Chip(m.label + (m.lifecycle?.let { " · $it" } ?: ""), aiModel == m.modelId) { aiModel = m.modelId } }
                    }
                    if (provider != null && !provider.connected)
                        Text("Connect this provider with your own API key to generate.", color = Tokens.Grey,
                            fontSize = 12.5.sp, modifier = Modifier.clickable { goProviders() }.padding(top = 8.dp))
                }
                item {
                    MicroLabel("Task"); Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(taskOptions) { t -> Chip(taskLabel(t), taskType == t) { taskType = t } }
                    }
                    if (provider != null && provider.slug != "fashn" && taskType == "garment_virtual_try_on")
                        Text("Note: ${provider.name} is a general image-editing provider, not a dedicated virtual try-on service. Identity and garment fidelity are not guaranteed.",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            MicroLabel("Quality"); Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("standard", "high").forEach { q -> Chip(q.replaceFirstChar { it.uppercase() }, quality == q) { quality = q } }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            MicroLabel("Ratio"); Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                listOf("3:4", "1:1", "4:5", "9:16").forEach { r -> Chip(r, ratio == r) { ratio = r } }
                            }
                        }
                    }
                }
                item {
                    StudioField(instruction, { instruction = it }, "Optional instruction — e.g. studio light, plain backdrop", singleLine = false)
                    Spacer(Modifier.height(10.dp))
                    SelectorRow(data.projects.firstOrNull { it.id == projectId }?.name ?: "No project (optional)", "Project") { picker = "project" }
                }
                item {
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(8.dp)) }
                    val valid = model != null && product != null && provider?.connected == true && provider.enabled && aiModel.isNotBlank()
                    PrimaryButton(if (busy) "Submitting…" else "Generate", enabled = valid && !busy) {
                        busy = true; error = null
                        scope.launch {
                            try {
                                val job = vm.submit(modelId, productId, providerSlug, aiModel, taskType, instruction, quality, ratio, projectId)
                                openJob(job.id)
                            } catch (e: Exception) { error = e.userMessage() } finally { busy = false }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Generation runs on your provider account (BYOK). The estimated cost returned by the backend is shown on the job — token/compute-priced providers can only be estimated.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (picker != null && data != null) {
        ModalBottomSheet(onDismissRequest = { picker = null }, containerColor = Tokens.Surface) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (picker) {
                    "model" -> {
                        Text("Select model", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp))
                        if (data.models.isEmpty()) EmptyState("No models", "Add a model first.", "Model Studio") { picker = null; goModels() }
                        data.models.forEach { m ->
                            PickerRow(vm.resolve(m.images.firstOrNull()?.displayUrl), m.name, "${m.images.size} references") {
                                modelId = m.id; picker = null }
                        }
                    }
                    "product" -> {
                        Text("Select product", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp))
                        if (data.products.isEmpty()) EmptyState("No products", "Add a product first.", "Product Studio") { picker = null; goProducts() }
                        data.products.forEach { p ->
                            PickerRow(vm.resolve(p.images.firstOrNull()?.displayUrl), p.name, categoryLabel(p.category)) {
                                productId = p.id; picker = null }
                        }
                    }
                    "provider" -> {
                        Text("Select provider", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp))
                        data.providers.forEach { p ->
                            PickerRow(null, p.name, if (p.connected) "Connected" else "Not connected") {
                                providerSlug = p.slug
                                aiModel = p.defaultModelId ?: p.models.firstOrNull()?.modelId ?: ""
                                picker = null
                            }
                        }
                        Text("Manage providers & keys", color = Tokens.Grey, fontSize = 13.sp,
                            modifier = Modifier.clickable { picker = null; goProviders() }.padding(vertical = 10.dp))
                    }
                    "project" -> {
                        Text("Project", style = MaterialTheme.typography.titleMedium); Spacer(Modifier.height(8.dp))
                        PickerRow(null, "No project", "") { projectId = null; picker = null }
                        data.projects.forEach { pr -> PickerRow(null, pr.name, pr.description ?: "") { projectId = pr.id; picker = null } }
                        var newName by remember { mutableStateOf("") }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f)) { StudioField(newName, { newName = it }, "New project name") }
                            SoftButton("Create") {
                                if (newName.isNotBlank()) scope.launch {
                                    try { val pr = vm.createProject(newName.trim()); projectId = pr.id; picker = null; vm.refresh() }
                                    catch (e: Exception) { error = e.userMessage() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable fun SelectorRow(title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
        .background(Tokens.Surface).clickable { onClick() }
        .padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = Tokens.Grey)
        }
        Text("⌄", color = Tokens.Faint, fontSize = 16.sp)
    }
    Hairline()
}

@Composable fun PickerRow(url: String?, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (url != null) { RemoteImage(url, Modifier.size(48.dp, 60.dp), title); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = Tokens.Grey)
        }
    }
    Hairline()
}

/* ---------------- Job progress / result ---------------- */

@Composable
fun JobScreen(vm: JobVm, id: String, back: () -> Unit, openJob: (String) -> Unit) {
    val state by vm.job.collectAsState()
    val before by vm.before.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableStateOf(false) }
    LaunchedEffect(id) { vm.watch(id) }
    DetailScaffold("Generation", back) {
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.watch(id) }
            state.data != null -> {
                val job = state.data!!
                if (job.isActive) {
                    val pct = when (job.status) { "queued" -> 8; "validating" -> 22; "running" -> 48; "provider_waiting" -> 68; "processing" -> 88; else -> 40 }
                    ProgressRing(pct, job.progressStage ?: statusLabel(job))
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        StepRow("Images validated", job.status != "queued" && job.status != "validating", job.status == "validating")
                        StepRow("Accepted by ${job.providerSlug ?: "provider"}", job.status in setOf("provider_waiting", "processing"), job.status == "running")
                        StepRow("Generating try-on", job.status == "processing", job.status == "provider_waiting")
                        StepRow("Quality check & save", false, job.status == "processing")
                    }
                    Text("Leave anytime — generation continues on the server. Reopen it from Gallery or Home.",
                        style = MaterialTheme.typography.bodySmall)
                    CostLine(job)
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
                    SoftButton("Cancel generation", Modifier.fillMaxWidth()) {
                        scope.launch { try { vm.cancel(id) } catch (e: Exception) { error = e.userMessage() } }
                    }
                } else if (job.status == "succeeded") {
                    val resultUrl = vm.resolve(job.resultImageUrl)
                    if (before != null && resultUrl != null) CompareSlider(before!!, resultUrl)
                    else Box(Modifier.clickable { zoom = true }) {
                        RemoteImage(resultUrl, Modifier.fillMaxWidth().height(400.dp), "Generated result")
                    }
                    Text("Tap image to zoom. Drag the slider to compare with the original model photo.",
                        style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Chip(statusLabel(job), true) {}
                        job.providerSlug?.let { Chip(it, false) {} }
                        Chip(listOfNotNull(job.quality, job.aspectRatio).joinToString(" · ").ifBlank { taskLabel(job.taskType) }, false) {}
                    }
                    CostLine(job)
                    notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineButton("Regenerate", Modifier.weight(1f)) {
                            scope.launch { try { openJob(vm.regenerate(id).id) } catch (e: Exception) { error = e.userMessage() } }
                        }
                        Box(Modifier.weight(1f)) {
                            PrimaryButton("Save") {
                                if (resultUrl != null) scope.launch {
                                    try { saveToGallery(context, resultUrl); notice = "Saved to your device gallery (Pictures/TryOnStudio)." }
                                    catch (e: Exception) { error = e.userMessage() }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton("Zoom", Modifier.weight(1f)) { zoom = true }
                        SoftButton("Share", Modifier.weight(1f)) {
                            if (resultUrl != null) scope.launch {
                                try { shareImage(context, resultUrl) } catch (e: Exception) { error = e.userMessage() }
                            }
                        }
                    }
                    JobMeta(job)
                    if (zoom && resultUrl != null) ZoomDialog(resultUrl) { zoom = false }
                } else {
                    EmptyState(statusLabel(job),
                        job.errorMessage ?: "This generation did not complete. No result was produced.")
                    CostLine(job); JobMeta(job)
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
                    PrimaryButton("Try again (regenerate)") {
                        scope.launch { try { openJob(vm.regenerate(id).id) } catch (e: Exception) { error = e.userMessage() } }
                    }
                }
            }
        }
    }
}

@Composable fun CostLine(job: Job) {
    job.estimatedCostUsd?.let {
        Text((if (job.costIsEstimate) "Estimated cost: " else "Cost: ") + "$" + "%.4f".format(it) +
            if (job.costIsEstimate) " (estimate — final charge is on your provider account)" else "",
            style = MaterialTheme.typography.bodySmall)
    }
}
@Composable fun JobMeta(job: Job) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hairline()
        MetaRow("Task", taskLabel(job.taskType)); MetaRow("Provider", job.providerSlug ?: "—")
        MetaRow("AI model", job.modelId ?: "—"); MetaRow("Status", statusLabel(job))
        job.instruction?.takeIf { it.isNotBlank() }?.let { MetaRow("Instruction", it) }
        job.createdAt?.let { MetaRow("Created", it.take(16).replace('T', ' ')) }
    }
}
@Composable fun MetaRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(k, fontSize = 12.5.sp, color = Tokens.Grey, modifier = Modifier.weight(1f))
        Text(v, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable fun ProgressRing(pct: Int, stage: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(158.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(Tokens.Line, -90f, 360f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(10f))
                drawArc(Tokens.Black, -90f, 360f * pct / 100f, false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(10f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$pct%", fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
                Text(stage, fontSize = 11.5.sp, color = Tokens.Grey)
            }
        }
    }
}
@Composable fun StepRow(text: String, done: Boolean, now: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(21.dp).clip(CircleShape).background(if (done) Tokens.Black else Color.Transparent),
            contentAlignment = Alignment.Center) {
            Text(if (done) "✓" else "·", color = if (done) Color.White else Tokens.Faint, fontSize = 11.sp)
        }
        Text(text, fontSize = 13.5.sp, fontWeight = if (now) FontWeight.SemiBold else FontWeight.Normal,
            color = if (done || now) Tokens.Ink else Tokens.Faint)
    }
}

@Composable fun CompareSlider(beforeUrl: String, afterUrl: String) {
    var fraction by remember { mutableFloatStateOf(0.54f) }
    var widthPx by remember { mutableIntStateOf(1) }
    Box(Modifier.fillMaxWidth().height(400.dp).clip(RoundedCornerShape(22.dp))
        .onSizeChanged { widthPx = it.width }
        .pointerInput(Unit) {
            detectDragGestures { change, _ ->
                fraction = (change.position.x / widthPx).coerceIn(0.02f, 0.98f); change.consume()
            }
        }) {
        AsyncImage(afterUrl, "After", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(22.dp))) {
            AsyncImage(beforeUrl, "Before", Modifier.fillMaxHeight().width(with(androidx.compose.ui.platform.LocalDensity.current) { widthPx.toDp() }),
                contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxHeight().width(2.dp).offset(x = with(androidx.compose.ui.platform.LocalDensity.current) { (widthPx * fraction).toDp() })
            .background(Color.White))
        TagPill("BEFORE", Modifier.align(Alignment.TopStart).padding(12.dp))
        TagPill("AFTER", Modifier.align(Alignment.TopEnd).padding(12.dp))
        Box(Modifier.align(Alignment.Center).offset(x = with(androidx.compose.ui.platform.LocalDensity.current) { (widthPx * (fraction - 0.5f)).toDp() })
            .size(36.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text("⇔", fontSize = 13.sp) }
    }
}
@Composable fun TagPill(text: String, modifier: Modifier) {
    Box(modifier.clip(CircleShape).background(Color(0xA80A0A0A)).padding(horizontal = 9.dp, vertical = 5.dp)) {
        Text(text, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun ZoomDialog(url: String, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose) {
        Box(Modifier.fillMaxWidth().height(520.dp).clip(RoundedCornerShape(24.dp)).background(Tokens.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f); offset += pan
                }
            }, contentAlignment = Alignment.Center) {
            AsyncImage(url, "Result zoom", Modifier.fillMaxSize()
                .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y),
                contentScale = ContentScale.Fit)
            Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(36.dp).clip(CircleShape)
                .background(Color.White).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, "Close", Modifier.size(18.dp))
            }
        }
    }
}

suspend fun downloadBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
    URL(url).openStream().use { it.readBytes() }
}
suspend fun saveToGallery(context: Context, url: String) {
    val bytes = downloadBytes(url)
    withContext(Dispatchers.IO) {
        val name = "tryon_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/TryOnStudio")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Could not create gallery entry")
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IllegalStateException("Could not write image")
    }
}
suspend fun shareImage(context: Context, url: String) {
    val bytes = downloadBytes(url)
    val file = withContext(Dispatchers.IO) {
        File(context.cacheDir, "share_${System.currentTimeMillis()}.jpg").apply { writeBytes(bytes) }
    }
    val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"; putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share result"))
}
