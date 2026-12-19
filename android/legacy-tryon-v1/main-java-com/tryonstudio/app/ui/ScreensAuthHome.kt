package com.tryonstudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tryonstudio.app.data.Job
import com.tryonstudio.app.data.taskLabel

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    val pages = listOf(
        "Your model.\nYour garment." to "One photograph.",
        "Identity and\nfabric, preserved." to "Every detail.",
        "Your keys.\nYour providers." to "No lock-in."
    )
    Column(Modifier.fillMaxSize().background(Tokens.Black).padding(28.dp)) {
        Spacer(Modifier.height(28.dp)); Wordmark(dark = true); Spacer(Modifier.weight(1f))
        val (head, accent) = pages[page]
        Text(head, color = Color.White, style = MaterialTheme.typography.displayLarge)
        Text(accent, color = Color.White, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontSize = 40.sp)
        Spacer(Modifier.height(16.dp))
        Text("Upload a person and a piece of clothing. Generate a photorealistic try-on with your own AI keys.",
            color = Tokens.Faint, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pages.indices.forEach { i ->
                Box(Modifier.height(6.dp).width(if (i == page) 18.dp else 6.dp).clip(CircleShape)
                    .background(if (i == page) Color.White else Color(0xFF3D3D3D)).clickable { page = i })
            }
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = { if (page < pages.lastIndex) page++ else onDone() },
            Modifier.fillMaxWidth().height(52.dp), shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Tokens.Black)) {
            Text(if (page < pages.lastIndex) "Continue" else "Get started")
        }
        TextButton(onClick = onDone, Modifier.fillMaxWidth()) { Text("I already have an account", color = Tokens.Faint) }
    }
}

@Composable
fun AuthScreen(vm: AuthVm) {
    var register by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val busy by vm.busy.collectAsState(); val error by vm.error.collectAsState()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(24.dp)); Wordmark(); Spacer(Modifier.height(12.dp))
        Text(if (register) "Create account" else "Welcome back", style = MaterialTheme.typography.headlineMedium)
        Text("Your models, products and generations stay private to your account.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        if (register) StudioField(name, { name = it }, "Display name")
        StudioField(email, { email = it }, "Email", keyboard = KeyboardOptions(keyboardType = KeyboardType.Email))
        StudioField(password, { password = it }, "Password", password = true)
        error?.let { Text(it, color = Tokens.Error, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton(if (busy) "Please wait…" else if (register) "Create account" else "Sign in",
            enabled = !busy && email.contains("@") && password.length >= 6 && (!register || name.isNotBlank())) {
            if (register) vm.register(email, password, name) else vm.login(email, password)
        }
        TextButton(onClick = { register = !register }, Modifier.fillMaxWidth()) {
            Text(if (register) "Already have an account? Sign in" else "New here? Create an account", color = Tokens.Grey)
        }
        Text("Backend URL can be changed in Settings after signing in. Default: http://10.0.2.2:8000 (emulator).",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun HomeScreen(vm: HomeVm, userName: String, goTryOn: () -> Unit, goModels: () -> Unit,
               goProducts: () -> Unit, goGallery: () -> Unit, goProviders: () -> Unit, openJob: (String) -> Unit) {
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(vertical = 20.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Wordmark() }
                Box(Modifier.size(36.dp).clip(CircleShape).background(Tokens.Black), contentAlignment = Alignment.Center) {
                    Text(userName.firstOrNull()?.uppercase() ?: "S", color = Color.White, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(if (userName.isBlank()) "Good day" else "Good day, $userName", style = MaterialTheme.typography.bodySmall)
            Text("What are we fitting today?", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            PrimaryButton("＋  New try-on") { goTryOn() }
        }
        when {
            state.loading && state.data == null -> item { LoadingState() }
            state.error != null && state.data == null -> item { ErrorState(state.error!!) { vm.refresh() } }
            state.data != null -> {
                val d = state.data!!
                item {
                    Row(Modifier.fillMaxWidth()) {
                        StatCell(d.stats.generations, "Generations", Modifier.weight(1f))
                        StatCell(d.stats.models, "Models", Modifier.weight(1f))
                        StatCell(d.stats.products, "Products", Modifier.weight(1f))
                    }
                    Hairline()
                }
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("See all", color = Tokens.Grey, fontSize = 12.5.sp, modifier = Modifier.clickable { goGallery() })
                    }
                    Spacer(Modifier.height(12.dp))
                    if (d.recentJobs.isEmpty()) EmptyState("No generations yet", "Create your first try-on from a model and a garment.", "Start try-on") { goTryOn() }
                    else LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(d.recentJobs.take(10)) { job ->
                            Column(Modifier.width(118.dp).clickable { openJob(job.id) }) {
                                RemoteImage(vm.resolve(job.resultImageUrl), Modifier.fillMaxWidth().height(148.dp), statusLabel(job))
                                Spacer(Modifier.height(6.dp))
                                Text(statusLabel(job), fontSize = 12.sp, color = Tokens.Grey)
                            }
                        }
                    }
                }
                item {
                    MicroLabel("Connected providers"); Spacer(Modifier.height(10.dp))
                    if (d.providers.isEmpty()) Text("No providers configured yet.", style = MaterialTheme.typography.bodySmall)
                    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        d.providers.take(3).forEach { p ->
                            Chip((if (p.connected) "● " else "") + p.name, p.connected) { goProviders() }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Manage providers", color = Tokens.Grey, fontSize = 12.5.sp, modifier = Modifier.clickable { goProviders() })
                }
                item {
                    MicroLabel("Libraries"); Spacer(Modifier.height(10.dp))
                    LibraryRow(Icons.Outlined.Person, "Model Studio", "${d.stats.models} models") { goModels() }
                    Hairline()
                    LibraryRow(Icons.Outlined.Checkroom, "Product Studio", "${d.stats.products} products") { goProducts() }
                    Hairline()
                    LibraryRow(Icons.Outlined.GridView, "Gallery", "${d.stats.generations} generations") { goGallery() }
                }
            }
        }
    }
}

@Composable private fun StatCell(n: Int, label: String, modifier: Modifier) {
    Column(modifier.padding(vertical = 14.dp)) {
        Text(n.toString(), fontSize = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        Text(label, fontSize = 11.sp, color = Tokens.Grey)
    }
}
@Composable private fun LibraryRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, title, Modifier.size(20.dp), tint = Tokens.Ink); Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = Tokens.Grey)
        }
        Text("›", color = Tokens.Faint, fontSize = 18.sp)
    }
}

fun statusLabel(job: Job): String = when (job.status) {
    "succeeded" -> "Completed"; "failed" -> "Failed"; "cancelled" -> "Cancelled"; "expired" -> "Expired"
    "provider_waiting" -> "Generating"; "processing" -> "Finishing"; "validating" -> "Validating"
    "running" -> "Generating"; else -> "Queued"
}
fun jobSubtitle(job: Job): String =
    listOfNotNull(taskLabel(job.taskType), job.providerSlug, job.createdAt?.take(10)).joinToString(" · ")
