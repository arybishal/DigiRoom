package com.tryonstudio.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.tryonstudio.app.data.*
import kotlinx.coroutines.launch
import java.io.File

/** Photo picker + camera launcher returning chosen Uris. */
@Composable
fun rememberImagePicker(onPicked: (List<Uri>) -> Unit): Pair<() -> Unit, () -> Unit> {
    val context = LocalContext.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        if (uris.isNotEmpty()) onPicked(uris)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) cameraUri?.let { onPicked(listOf(it)) }
    }
    val pick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val shoot = {
        val file = File(context.cacheDir, "camera_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        cameraUri = uri; camera.launch(uri)
    }
    return pick to shoot
}

@Composable
fun SearchField(value: String, onValue: (String) -> Unit, hint: String) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(Tokens.Soft).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Search, "Search", Modifier.size(16.dp), tint = Tokens.Faint)
        TextField(value, onValue, placeholder = { Text(hint, color = Tokens.Faint, fontSize = 13.5.sp) },
            singleLine = true, colors = TextFieldDefaults.colors(
                focusedContainerColor = Tokens.Soft, unfocusedContainerColor = Tokens.Soft,
                focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
    }
}

@Composable
fun ModelsScreen(vm: ModelsVm, open: (String) -> Unit, add: () -> Unit) {
    val state by vm.list.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ScreenHeader("Models") { CircleIconButton(Icons.Outlined.Add, "Add model") { add() } }
        SearchField(query, { query = it }, "Search models")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(listOf("All", "Female", "Male")) { f -> Chip(f, filter == f) { filter = f } }
        }
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.refresh() }
            else -> {
                val all = state.data.orEmpty().filter {
                    (filter == "All" || it.gender.equals(filter, true)) &&
                    (query.isBlank() || it.name.contains(query, true))
                }
                if (all.isEmpty()) EmptyState("No models yet", "Add a human model with reference photos. Consent confirmation is required.", "Add model") { add() }
                else LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(all) { m ->
                        Column(Modifier.clickable { open(m.id) }) {
                            RemoteImage(vm.resolve(m.images.firstOrNull()?.displayUrl), Modifier.fillMaxWidth().height(190.dp), "Model photo")
                            Spacer(Modifier.height(8.dp))
                            Text(m.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${m.gender ?: "Model"} · ${m.images.size} references", fontSize = 12.sp, color = Tokens.Grey)
                        }
                    }
                    item {
                        Column(Modifier.height(190.dp).clip(RoundedCornerShape(20.dp))
                            .border(1.dp, Tokens.Line, RoundedCornerShape(20.dp)).clickable { add() },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("＋", fontSize = 22.sp); Text("Add model", fontSize = 12.sp, color = Tokens.Grey)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductsScreen(vm: ProductsVm, open: (String) -> Unit, add: () -> Unit, back: (() -> Unit)? = null) {
    val state by vm.list.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    LaunchedEffect(Unit) { vm.refresh() }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (back != null) { CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { back() }; Spacer(Modifier.width(12.dp)) }
            Box(Modifier.weight(1f)) { ScreenHeader("Products") }
            CircleIconButton(Icons.Outlined.Add, "Add product") { add() }
        }
        SearchField(query, { query = it }, "Search products")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            item { Chip("All", filter == "all") { filter = "all" } }
            items(PRODUCT_CATEGORIES) { (v, label) -> Chip(label, filter == v) { filter = v } }
        }
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.refresh() }
            else -> {
                val all = state.data.orEmpty().filter {
                    (filter == "all" || it.category == filter) && (query.isBlank() || it.name.contains(query, true))
                }
                if (all.isEmpty()) EmptyState("No products yet", "Add garments, shoes, bags or accessories with reference photos.", "Add product") { add() }
                else LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(all) { p ->
                        Column(Modifier.clickable { open(p.id) }) {
                            RemoteImage(vm.resolve(p.images.firstOrNull()?.displayUrl), Modifier.fillMaxWidth().height(170.dp), "Product photo")
                            Spacer(Modifier.height(8.dp))
                            Text(p.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${categoryLabel(p.category)} · ${p.images.size} references", fontSize = 12.sp, color = Tokens.Grey)
                        }
                    }
                    item {
                        Column(Modifier.height(170.dp).clip(RoundedCornerShape(20.dp))
                            .border(1.dp, Tokens.Line, RoundedCornerShape(20.dp)).clickable { add() },
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("＋", fontSize = 22.sp); Text("Add product", fontSize = 12.sp, color = Tokens.Grey)
                        }
                    }
                }
            }
        }
        Text("Garments use Virtual Try-On. Bags, jewelry and objects use Object Editing.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ModelDetailScreen(vm: ModelsVm, id: String, repo: StudioRepository, back: () -> Unit, useInTryOn: () -> Unit) {
    val state by vm.detail.collectAsState()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(id) { vm.loadDetail(id) }
    val (pick, shoot) = rememberImagePicker { uris ->
        scope.launch { try { uris.forEach { vm.addImage(id, repo.copyUriToCache(it), "full_body") } }
            catch (e: Exception) { error = e.userMessage() } }
    }
    DetailScaffold("Model", back) {
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.loadDetail(id) }
            state.data != null -> {
                val m = state.data!!
                if (editing) {
                    ModelForm(initial = m, onCancel = { editing = false }) { name, desc, gender, _, _ ->
                        vm.update(id, name, desc, gender); editing = false; vm.loadDetail(id)
                    }
                } else {
                    RemoteImage(vm.resolve(m.images.firstOrNull()?.displayUrl), Modifier.fillMaxWidth().height(340.dp), "Model photo")
                    Text(m.name, style = MaterialTheme.typography.headlineMedium)
                    Text(listOfNotNull(m.gender, m.description?.ifBlank { null }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                    MicroLabel("Reference photos (${m.images.size})")
                    ImageStrip(m.images.map { vm.resolve(it.displayUrl) to it.id }) { imageId ->
                        scope.launch { try { vm.deleteImage(id, imageId) } catch (e: Exception) { error = e.userMessage() } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton("Gallery", Modifier.weight(1f)) { pick() }
                        SoftButton("Camera", Modifier.weight(1f)) { shoot() }
                    }
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
                    PrimaryButton("Use in Try-On") { useInTryOn() }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineButton("Edit details", Modifier.weight(1f)) { editing = true }
                        LineButton("Delete model", Modifier.weight(1f)) { confirmDelete = true }
                    }
                }
            }
        }
    }
    if (confirmDelete) ConfirmDialog("Delete this model?", "Reference photos and the model profile will be removed.",
        onCancel = { confirmDelete = false }) {
        scope.launch { try { vm.delete(id); back() } catch (e: Exception) { error = e.userMessage() } }
        confirmDelete = false
    }
}

@Composable
fun ProductDetailScreen(vm: ProductsVm, id: String, repo: StudioRepository, back: () -> Unit, useInTryOn: () -> Unit) {
    val state by vm.detail.collectAsState()
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var kind by remember { mutableStateOf("front") }
    LaunchedEffect(id) { vm.loadDetail(id) }
    val (pick, shoot) = rememberImagePicker { uris ->
        scope.launch { try { uris.forEach { vm.addImage(id, repo.copyUriToCache(it), kind) } }
            catch (e: Exception) { error = e.userMessage() } }
    }
    DetailScaffold("Product", back) {
        when {
            state.loading && state.data == null -> LoadingState()
            state.error != null && state.data == null -> ErrorState(state.error!!) { vm.loadDetail(id) }
            state.data != null -> {
                val p = state.data!!
                if (editing) {
                    ProductForm(initial = p, onCancel = { editing = false }) { name, desc, cat, color, _ ->
                        vm.update(id, name, desc, cat, color); editing = false; vm.loadDetail(id)
                    }
                } else {
                    RemoteImage(vm.resolve(p.images.firstOrNull()?.displayUrl), Modifier.fillMaxWidth().height(320.dp), "Product photo")
                    Text(p.name, style = MaterialTheme.typography.headlineMedium)
                    Text(listOfNotNull(categoryLabel(p.category), p.color?.ifBlank { null }, p.description?.ifBlank { null }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall)
                    MicroLabel("Reference photos (${p.images.size})")
                    ImageStrip(p.images.map { vm.resolve(it.displayUrl) to it.id }) { imageId ->
                        scope.launch { try { vm.deleteImage(id, imageId) } catch (e: Exception) { error = e.userMessage() } }
                    }
                    MicroLabel("New photo view")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(listOf("front", "back", "side", "detail", "other")) { k ->
                            Chip(k.replaceFirstChar { it.uppercase() }, kind == k) { kind = k }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SoftButton("Gallery", Modifier.weight(1f)) { pick() }
                        SoftButton("Camera", Modifier.weight(1f)) { shoot() }
                    }
                    error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
                    PrimaryButton("Use in Try-On") { useInTryOn() }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineButton("Edit details", Modifier.weight(1f)) { editing = true }
                        LineButton("Delete product", Modifier.weight(1f)) { confirmDelete = true }
                    }
                }
            }
        }
    }
    if (confirmDelete) ConfirmDialog("Delete this product?", "Reference photos and the product profile will be removed.",
        onCancel = { confirmDelete = false }) {
        scope.launch { try { vm.delete(id); back() } catch (e: Exception) { error = e.userMessage() } }
        confirmDelete = false
    }
}

@Composable
fun DetailScaffold(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentPadding = PaddingValues(vertical = 20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back") { back() }
                Spacer(Modifier.width(14.dp)); Text(title, style = MaterialTheme.typography.headlineMedium)
            }
            Spacer(Modifier.height(18.dp))
        }
        item { Column(verticalArrangement = Arrangement.spacedBy(14.dp), content = content) }
    }
}

@Composable
fun ImageStrip(images: List<Pair<String?, String>>, onDelete: (String) -> Unit) {
    if (images.isEmpty()) { Text("No reference photos yet.", style = MaterialTheme.typography.bodySmall); return }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(images) { (url, imageId) ->
            Box {
                RemoteImage(url, Modifier.size(92.dp, 118.dp), "Reference")
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape)
                    .background(Tokens.Black).clickable { onDelete(imageId) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Delete, "Delete photo", Modifier.size(14.dp), tint = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, title = { Text(title) }, text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete", color = Tokens.Error) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel", color = Tokens.Grey) } },
        containerColor = Tokens.Surface, shape = RoundedCornerShape(24.dp))
}

/** Create model screen; also used as edit form when initial != null (images managed in detail). */
@Composable
fun AddModelScreen(vm: ModelsVm, repo: StudioRepository, back: () -> Unit, done: (String) -> Unit) {
    DetailScaffold("Add model", back) {
        ModelForm(initial = null, onCancel = back) { name, desc, gender, consent, uris ->
            val files = uris.map { repo.copyUriToCache(it) to "full_body" }
            val created = vm.create(name, desc, gender, consent, files)
            done(created.id)
        }
    }
}

@Composable
fun ModelForm(initial: HumanModel?, onCancel: () -> Unit,
              onSave: suspend (String, String, String, Boolean, List<Uri>) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var gender by remember { mutableStateOf(initial?.gender ?: "Female") }
    var consent by remember { mutableStateOf(initial?.consentConfirmed ?: false) }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val (pick, shoot) = rememberImagePicker { uris = uris + it }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StudioField(name, { name = it }, "Model name")
        StudioField(desc, { desc = it }, "Description (optional)", singleLine = false)
        MicroLabel("Category")
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Female", "Male", "Other").forEach { g -> Chip(g, gender == g) { gender = g } }
        }
        if (initial == null) {
            MicroLabel("Reference photos")
            if (uris.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uris) { uri ->
                    Box {
                        AsyncImage(uri, "Selected photo", Modifier.size(92.dp, 118.dp).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape)
                            .background(Tokens.Black).clickable { uris = uris - uri }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Remove", Modifier.size(14.dp), tint = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("＋ Gallery", Modifier.weight(1f)) { pick() }
                SoftButton("Camera", Modifier.weight(1f)) { shoot() }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(consent, { consent = it }, colors = CheckboxDefaults.colors(checkedColor = Tokens.Black))
                Text("I confirm this person consented to their photos being used for virtual try-on, and they are 18 or older.",
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }
        error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton(if (busy) "Saving…" else if (initial == null) "Create model" else "Save changes",
            enabled = !busy && name.isNotBlank() && (initial != null || (consent && uris.isNotEmpty()))) {
            busy = true; error = null
            scope.launch { try { onSave(name.trim(), desc.trim(), gender, consent, uris) }
                catch (e: Exception) { error = e.userMessage() } finally { busy = false } }
        }
        if (initial == null && uris.isEmpty()) Text("Add at least one full-body or portrait reference photo.",
            style = MaterialTheme.typography.bodySmall)
        LineButton("Cancel", Modifier.fillMaxWidth()) { onCancel() }
    }
}

@Composable
fun AddProductScreen(vm: ProductsVm, repo: StudioRepository, back: () -> Unit, done: (String) -> Unit) {
    DetailScaffold("Add product", back) {
        ProductForm(initial = null, onCancel = back) { name, desc, cat, color, uris ->
            val files = uris.map { repo.copyUriToCache(it) to "front" }
            val created = vm.create(name, desc, cat, color, files)
            done(created.id)
        }
    }
}

@Composable
fun ProductForm(initial: Product?, onCancel: () -> Unit,
                onSave: suspend (String, String, String, String, List<Uri>) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "tshirt") }
    var color by remember { mutableStateOf(initial?.color ?: "") }
    var uris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val (pick, shoot) = rememberImagePicker { uris = uris + it }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StudioField(name, { name = it }, "Product name")
        MicroLabel("Category")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(PRODUCT_CATEGORIES) { (v, label) -> Chip(label, category == v) { category = v } }
        }
        StudioField(color, { color = it }, "Colour (optional)")
        StudioField(desc, { desc = it }, "Description (optional)", singleLine = false)
        if (initial == null) {
            MicroLabel("Reference photos (front first)")
            if (uris.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uris) { uri ->
                    Box {
                        AsyncImage(uri, "Selected photo", Modifier.size(92.dp, 118.dp).clip(RoundedCornerShape(20.dp)),
                            contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).clip(CircleShape)
                            .background(Tokens.Black).clickable { uris = uris - uri }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Remove", Modifier.size(14.dp), tint = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("＋ Gallery", Modifier.weight(1f)) { pick() }
                SoftButton("Camera", Modifier.weight(1f)) { shoot() }
            }
        }
        error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton(if (busy) "Saving…" else if (initial == null) "Create product" else "Save changes",
            enabled = !busy && name.isNotBlank() && (initial != null || uris.isNotEmpty())) {
            busy = true; error = null
            scope.launch { try { onSave(name.trim(), desc.trim(), category, color.trim(), uris) }
                catch (e: Exception) { error = e.userMessage() } finally { busy = false } }
        }
        if (initial == null && uris.isEmpty()) Text("Add at least one clear product photo.",
            style = MaterialTheme.typography.bodySmall)
        LineButton("Cancel", Modifier.fillMaxWidth()) { onCancel() }
    }
}
