package com.digitalroom.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Creator credit + support section, shown at the very bottom of
 * Workspace/Settings (v0.9.5, user request 2026-12-20).
 *
 * Links are the creator's own, exactly as given by Bishal:
 *  - Website: bishalaryal.com.np
 *  - Email:   mail@bishalaryal.com.np
 *  - GitHub:  github.com/arybishal/DigiRoom
 * "Buy me a coffee" goes through PayPal's donate flow addressed to the
 * creator's email (no PayPal.me username was provided, so none is invented).
 */
object Creator {
    const val NAME = "Bishal Aryal"
    const val WEBSITE_LABEL = "bishalaryal.com.np"
    const val WEBSITE_URL = "https://bishalaryal.com.np"
    const val EMAIL = "mail@bishalaryal.com.np"
    const val EMAIL_URL = "mailto:mail@bishalaryal.com.np"
    const val GITHUB_LABEL = "github.com/arybishal/DigiRoom"
    const val GITHUB_URL = "https://github.com/arybishal/DigiRoom"
    const val PAYPAL_URL =
        "https://www.paypal.com/donate/?business=mail@bishalaryal.com.np"
    const val SHARE_TEXT =
        "DigiRoom — a free AI digital marketing hub for Android with 236 tools " +
            "for social media, content, design, PDF and more. " +
            "Get it on GitHub: https://github.com/arybishal/DigiRoom"
}

@Composable
private fun CreatorLinkRow(icon: ImageVector, title: String, subtitle: String,
                           onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(Soft).clickable { onClick() }
        .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Card),
            Alignment.Center) {
            Icon(icon, null, tint = Ink, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Ink)
            Text(subtitle, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Icon(Icons.Filled.OpenInNew, null, tint = Muted, modifier = Modifier.size(16.dp))
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun CreatorSection(toast: (String) -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            toast("Could not open link")
        }
    }
    SectionLabel("Creator")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
        .background(Card)
        .border(1.dp, Hairline, RoundedCornerShape(26.dp))
        .padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(Accent),
                Alignment.Center) {
                Text("BA", color = OnAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Creator.NAME, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
                Text("Creator of DigiRoom · Digital Marketer & AI Enthusiast",
                    color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("DigiRoom is built and maintained by ${Creator.NAME}. " +
            "If this app helps your work, a coffee, a GitHub star, or sharing it " +
            "with a friend helps me grow this project. Thank you! ❤",
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(14.dp))
        CreatorLinkRow(Icons.Filled.Language, "My website", Creator.WEBSITE_LABEL) {
            open(Creator.WEBSITE_URL)
        }
        CreatorLinkRow(Icons.Filled.Email, "Email me", Creator.EMAIL) {
            open(Creator.EMAIL_URL)
        }
        CreatorLinkRow(Icons.Filled.Coffee, "Buy me a coffee",
            "Support DigiRoom via PayPal (${Creator.EMAIL})") {
            open(Creator.PAYPAL_URL)
        }
        CreatorLinkRow(Icons.Filled.Star, "Give a star on GitHub",
            Creator.GITHUB_LABEL) {
            open(Creator.GITHUB_URL)
        }
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Accent).clickable {
                try {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "DigiRoom — AI digital marketing hub")
                        putExtra(Intent.EXTRA_TEXT, Creator.SHARE_TEXT)
                    }
                    context.startActivity(Intent.createChooser(send, "Help me grow this project"))
                } catch (e: Exception) {
                    toast("Could not open share")
                }
            }
            .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Share, null, tint = OnAccent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Help me grow this project", fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp, color = OnAccent)
                Text("Share DigiRoom with a friend", fontSize = 12.sp,
                    color = OnAccent.copy(alpha = 0.75f))
            }
            Icon(Icons.Filled.ChevronRight, null, tint = OnAccent,
                modifier = Modifier.size(18.dp))
        }
    }
    Spacer(Modifier.height(6.dp))
    Text("Made with ❤ by ${Creator.NAME} · ${Creator.WEBSITE_LABEL}",
        color = Muted, fontSize = 12.sp,
        modifier = Modifier.padding(top = 8.dp))
}

/**
 * One-time "give a star" popup (v0.9.5). Shown once on first launch after
 * onboarding — existing users see it once too. The persisted flag is set
 * the moment it appears, so it never shows again after being shown,
 * dismissed, or acted on.
 */
@androidx.compose.runtime.Composable
fun StarPopupOnce(d: AppData, update: ((AppData) -> AppData) -> Unit,
                  toast: (String) -> Unit, blocked: Boolean = false) {
    val context = LocalContext.current
    var visible by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(!d.starPopupShown)
    }
    if (!visible || blocked) return
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Mark as shown immediately: never again, even if the app is
        // closed while the popup is on screen.
        update { it.copy(starPopupShown = true) }
        AppLog.log("Star popup shown (once)")
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { visible = false },
        containerColor = Card,
        icon = {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Accent),
                Alignment.Center) {
                Icon(Icons.Filled.Star, null, tint = OnAccent,
                    modifier = Modifier.size(26.dp))
            }
        },
        title = { Text("Help make this project bigger",
            fontWeight = FontWeight.Bold, color = Ink) },
        text = { Text("DigiRoom is free and open source, made by ${Creator.NAME}. " +
            "A star on GitHub helps more people discover it — it takes 10 seconds. Thank you! ❤",
            color = Muted, fontSize = 14.sp, lineHeight = 19.sp) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                visible = false
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW,
                        Uri.parse(Creator.GITHUB_URL)))
                } catch (e: Exception) { toast("Could not open GitHub") }
            }) { Text("⭐ Star on GitHub", color = Ink, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { visible = false }) {
                Text("Later", color = Muted, fontWeight = FontWeight.Bold) }
        })
}
