package com.tryonstudio.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

// Mockup v2 tokens. Typography: system sans (Roboto) with tight tracking as an
// Inter substitute — embedding Inter/Instrument Serif binaries was avoided to
// keep the build self-contained; swap FontFamily here when fonts are bundled.
object Tokens {
    val Black = Color(0xFF0A0A0A); val Ink = Color(0xFF171717); val Grey = Color(0xFF737373)
    val Faint = Color(0xFFA3A3A3); val Line = Color(0xFFE9E9E7); val Bg = Color(0xFFF6F6F4)
    val Surface = Color.White; val Soft = Color(0xFFF2F2F0); val Live = Color(0xFF1A9E54)
    val Error = Color(0xFFB3261E)
}

private val scheme = lightColorScheme(
    primary = Tokens.Black, onPrimary = Color.White, surface = Tokens.Surface,
    background = Tokens.Surface, onSurface = Tokens.Ink, onBackground = Tokens.Ink,
    onSurfaceVariant = Tokens.Grey, outline = Tokens.Line, surfaceVariant = Tokens.Soft,
    error = Tokens.Error
)

private val type = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.035).em),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 27.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.03).em),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = (-0.011).em),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 13.5.sp, lineHeight = 19.sp, letterSpacing = (-0.011).em),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.5.sp, lineHeight = 17.sp, color = Tokens.Grey),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.14.em)
)

@Composable fun StudioTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = scheme, typography = type, content = content)

@Composable fun Wordmark(dark: Boolean = false) {
    Row {
        Text("Try-On ", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em, color = if (dark) Color.White else Tokens.Ink)
        Text("Studio", fontSize = 15.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, color = if (dark) Color.White else Tokens.Ink)
    }
}

@Composable fun MicroLabel(text: String) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Tokens.Faint)

@Composable fun PrimaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().height(52.dp), enabled = enabled, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Tokens.Black, contentColor = Color.White,
            disabledContainerColor = Tokens.Soft, disabledContentColor = Tokens.Faint)) { Text(text) }
}
@Composable fun SoftButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick, modifier.height(48.dp), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Tokens.Soft, contentColor = Tokens.Ink)) { Text(text) }
}
@Composable fun LineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier.height(48.dp), shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(1.dp, Tokens.Line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tokens.Ink)) { Text(text) }
}

@Composable fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(CircleShape).background(if (selected) Tokens.Black else Color.White)
        .border(1.dp, if (selected) Tokens.Black else Tokens.Line, CircleShape)
        .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = if (selected) Color.White else Tokens.Grey)
    }
}

@Composable fun StudioField(value: String, onValue: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    singleLine: Boolean = true, password: Boolean = false, keyboard: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default) {
    OutlinedTextField(value, onValue, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine,
        shape = RoundedCornerShape(16.dp), keyboardOptions = keyboard,
        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tokens.Black, unfocusedBorderColor = Tokens.Line,
            focusedLabelColor = Tokens.Grey, unfocusedLabelColor = Tokens.Faint, cursorColor = Tokens.Black))
}

@Composable fun RemoteImage(url: String?, modifier: Modifier = Modifier, label: String = "Photo") {
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Tokens.Soft), contentAlignment = Alignment.Center) {
        if (url.isNullOrBlank()) Text(label, fontSize = 11.sp, color = Tokens.Faint, fontWeight = FontWeight.Medium)
        else AsyncImage(model = url, contentDescription = label, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable fun LoadingState(text: String = "Loading…") {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            CircularProgressIndicator(color = Tokens.Black, strokeWidth = 2.dp)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable fun EmptyState(title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        if (action != null && onAction != null) { Spacer(Modifier.height(6.dp)); SoftButton(action) { onAction() } }
    }
}

@Composable fun ErrorState(message: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Something went wrong", style = MaterialTheme.typography.titleMedium)
        Text(message, style = MaterialTheme.typography.bodySmall)
        if (onRetry != null) LineButton("Retry") { onRetry() }
    }
}

@Composable fun ScreenHeader(title: String, action: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable fun CircleIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).border(1.dp, Tokens.Line, CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(18.dp), tint = Tokens.Ink)
    }
}

@Composable fun Hairline() = HorizontalDivider(color = Tokens.Line, thickness = 1.dp)
