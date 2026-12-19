package com.digitalroom.app

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ================= Settings: "How to get API" guides (v0.9.3) =================
// Step-by-step, per platform: where to create the developer app, the exact
// permissions/scopes, how to generate the token DigiRoom asks for, official
// links, and the honest app-review/audit gates + limits. Researched against
// official developer docs, Dec 2026. Token expiry is stated plainly: where
// DigiRoom only stores a pasted access token (no refresh-token field), the
// guide says when it must be re-pasted instead of pretending it is permanent.

data class SocialApiGuideLink(val label: String, val url: String)

data class SocialApiGuide(
    val platform: String,
    val accountNeeded: String,
    val permissions: List<String>,
    val steps: List<String>,
    val review: String,
    val limits: String,
    val links: List<SocialApiGuideLink>
)

val SOCIAL_API_GUIDES: List<SocialApiGuide> = listOf(
    SocialApiGuide(
        platform = "Instagram",
        accountNeeded = "Instagram Business or Creator (professional) account. " +
            "Personal accounts cannot post by API at all — switch in Instagram → " +
            "Settings → Account type and tools → Switch to professional account.",
        permissions = listOf("instagram_business_basic",
            "instagram_business_content_publish"),
        steps = listOf(
            "Open the Meta developer site (link below), sign in, go to My Apps → " +
                "Create App, choose the Other use case and the Business app type.",
            "In the app dashboard add the Instagram product and open " +
                "\"API setup with Instagram login\". No Facebook Page is needed " +
                "for this setup.",
            "Under App roles → Roles, add your Instagram account as an Instagram " +
                "Tester, then accept the invite inside Instagram (Edit profile → " +
                "Apps and websites → Tester invites). Token generation fails " +
                "until the invite is accepted.",
            "Back in Instagram → API setup with Instagram login → Generate access " +
                "tokens: Add account, log in with the professional account and " +
                "grant instagram_business_basic + instagram_business_content_publish.",
            "Click Generate token next to your account and copy the long-lived " +
                "access token. It lasts about 60 days.",
            "Get your Instagram account ID: call graph.instagram.com/me?fields=" +
                "user_id,username with that token (e.g. in Meta's Graph API " +
                "Explorer) and copy user_id — not the app-scoped id.",
            "Paste the account ID + token into DigiRoom's Instagram fields above, " +
                "then tap Test connection."),
        review = "Your own account (and app testers) works in development / " +
            "Standard Access with no review. Posting for other people's accounts " +
            "needs Meta App Review (Advanced Access for each permission), " +
            "Business Verification, and a published app.",
        limits = "Token expires after ~60 days; refresh it before expiry (after " +
            "it is 24 hours old) and re-paste it here — DigiRoom does not refresh " +
            "it automatically. About 100 API-published posts per rolling 24 " +
            "hours per account. Images must be JPEG (max 8 MB) on a public URL; " +
            "publishing is container → media_publish.",
        links = listOf(
            SocialApiGuideLink("Meta for Developers — create app",
                "https://developers.facebook.com"),
            SocialApiGuideLink("Graph API Explorer",
                "https://developers.facebook.com/tools/explorer/"))),
    SocialApiGuide(
        platform = "Facebook",
        accountNeeded = "A Facebook Page you admin. The API posts to Pages, " +
            "never to personal profiles.",
        permissions = listOf("pages_show_list", "pages_read_engagement",
            "pages_manage_posts"),
        steps = listOf(
            "Open the Meta developer site (link below), sign in with the account " +
                "that admins your Page, My Apps → Create App (Business type). " +
                "Note the App ID and App Secret under App settings → Basic; " +
                "keep the secret private.",
            "Open the Graph API Explorer (link below), select your app in the " +
                "Meta App dropdown, and under Permissions add pages_show_list, " +
                "pages_read_engagement and pages_manage_posts.",
            "Click Generate Access Token, opt in to your Page on the Pages " +
                "access screen, and approve. This user token is short-lived " +
                "(about 1–2 hours) — do the next steps straight away.",
            "Make it long-lived: paste the token into Meta's Access Token " +
                "Debugger and click Extend Access Token (or exchange it with " +
                "grant_type=fb_exchange_token using your App ID + Secret on " +
                "your own computer — never share the secret).",
            "In the Graph API Explorer, put the long-lived token in the Access " +
                "Token field and submit me/accounts. Copy your Page's id and " +
                "its access_token — that is the Page Access Token.",
            "Paste Page ID + Page Access Token into DigiRoom's Facebook fields " +
                "above, then tap Test connection. Facebook Page text/link " +
                "posts then publish directly from the Social Composer."),
        review = "Your own Page works with Standard Access, no review. Posting " +
            "to Pages you do not admin (clients) needs Advanced Access via Meta " +
            "App Review + Business Verification.",
        limits = "A Page token derived from a long-lived user token does not " +
            "expire on a timer, but Meta invalidates it if you change your " +
            "Facebook password, remove the app's permissions, or stop using " +
            "the app for a long period — then repeat these steps. Graph API " +
            "rate limits apply per app/Page.",
        links = listOf(
            SocialApiGuideLink("Meta for Developers — create app",
                "https://developers.facebook.com"),
            SocialApiGuideLink("Graph API Explorer",
                "https://developers.facebook.com/tools/explorer/"))),
    SocialApiGuide(
        platform = "TikTok",
        accountNeeded = "A TikTok account, plus a TikTok for Developers app. " +
            "You also need an HTTPS redirect URI you control for the OAuth " +
            "callback (a small server endpoint; TikTok does not offer a " +
            "copy-paste token generator).",
        permissions = listOf("user.info.basic", "video.publish (Direct Post)",
            "video.upload (inbox draft, optional)"),
        steps = listOf(
            "Open TikTok for Developers (link below), register, then Manage " +
                "apps → create an app. Note the Client key and Client secret.",
            "Add products: Login Kit and Content Posting API. In the Content " +
                "Posting API settings turn on Direct Post.",
            "Request the scopes user.info.basic and video.publish (add " +
                "video.upload if you also want send-to-inbox drafts), and " +
                "register your HTTPS redirect URI in the Login Kit settings. " +
                "Submit the app for TikTok's review so the scopes are approved.",
            "Authorize your account: open tiktok.com/v2/auth/authorize with " +
                "client_key, scope, response_type=code, your redirect_uri and " +
                "a random state, then approve as the TikTok account.",
            "Exchange the returned code on your server: POST " +
                "open.tiktokapis.com/v2/oauth/token/ with client_key, " +
                "client_secret, code, grant_type=authorization_code and the " +
                "same redirect_uri. The response contains access_token, " +
                "open_id and a refresh_token.",
            "Paste the access token (and Open ID) into DigiRoom's TikTok " +
                "fields above, then tap Test connection."),
        review = "Two gates: TikTok app review approves your app + scopes, and " +
            "a separate Content Posting API audit is required before Direct " +
            "Post can be public. Until the audit passes, every direct post is " +
            "restricted to private viewing (SELF_ONLY) — test on your own " +
            "account. The audit checks your posting screen: creator info " +
            "shown, privacy level chosen by the user with no default, " +
            "comment/duet/stitch toggles off by default, and commercial-" +
            "content disclosure. Inbox drafts (video.upload) are the " +
            "pre-audit fallback.",
        limits = "Access token lasts 24 hours; the refresh token lasts about " +
            "365 days. DigiRoom stores only the pasted access token (no " +
            "refresh field yet), so expect to re-paste a fresh token daily " +
            "until backend OAuth lands. Posting-init is limited to about 6 " +
            "requests/minute per token.",
        links = listOf(
            SocialApiGuideLink("TikTok for Developers",
                "https://developers.tiktok.com"),
            SocialApiGuideLink("Content Posting API overview",
                "https://developers.tiktok.com/docs/en/content-posting-api-overview"),
            SocialApiGuideLink("Login Kit for Web (OAuth + redirect URI)",
                "https://developers.tiktok.com/docs/en/login-kit-web"))),
    SocialApiGuide(
        platform = "YouTube",
        accountNeeded = "A YouTube channel owned by the Google account that " +
            "authorizes. An API key alone cannot upload — OAuth is required.",
        permissions = listOf("https://www.googleapis.com/auth/youtube.upload",
            "https://www.googleapis.com/auth/youtube.readonly (channel test)"),
        steps = listOf(
            "Open Google Cloud Console (link below), create a project, then " +
                "APIs & Services → Library → enable YouTube Data API v3.",
            "Open Google Auth Platform: set Branding (app name, support " +
                "email), Audience (External; add your Google account as a test " +
                "user while in Testing), and Data Access — add the " +
                "youtube.upload scope (plus youtube.readonly so DigiRoom can " +
                "read your channel name in Test connection).",
            "Create an OAuth client: Google Auth Platform → Clients → Create " +
                "client → Web application. Add the redirect URI of the token " +
                "tool you will use (e.g. Google's OAuth 2.0 Playground shows " +
                "its redirect URI in its settings). Copy the Client ID and " +
                "Client Secret.",
            "Generate a refresh token: in the OAuth 2.0 Playground open the " +
                "gear (OAuth 2.0 configuration), tick \"Use your own OAuth " +
                "credentials\", paste your Client ID/Secret, set Access type = " +
                "Offline and Force prompt = Consent Screen.",
            "Select the youtube.upload (and youtube.readonly) scopes, click " +
                "Authorize APIs, and sign in as the channel owner. Back in " +
                "the Playground click \"Exchange authorization code for " +
                "tokens\" and copy the refresh_token — the authorization code " +
                "itself is single-use and is not what DigiRoom needs.",
            "Paste OAuth Client ID + Client Secret + Refresh token into " +
                "DigiRoom's YouTube fields above, then tap Test connection."),
        review = "While the app is in Testing, only listed test users can " +
            "authorize and refresh tokens expire after 7 days. Publishing to " +
            "Production without verification caps you at 100 lifetime users " +
            "and shows an unverified-app warning; full Google OAuth " +
            "verification is needed to serve the public with this sensitive " +
            "scope. Extra upload quota needs a YouTube compliance audit.",
        limits = "Default quota: 100 video uploads/day per project (plus " +
            "10,000 units/day for other calls), resetting midnight Pacific. " +
            "Uploads from unverified projects are no longer locked to " +
            "private. Keep the Client Secret + refresh token private — " +
            "together they can upload to your channel.",
        links = listOf(
            SocialApiGuideLink("Google Cloud Console",
                "https://console.cloud.google.com"),
            SocialApiGuideLink("YouTube Data API — authorization guide",
                "https://developers.google.com/youtube/data/guides/authentication"),
            SocialApiGuideLink("Quota and compliance audits",
                "https://developers.google.com/youtube/data/guides/quota_and_compliance_audits"))),
    SocialApiGuide(
        platform = "Threads",
        accountNeeded = "A Threads profile. A Meta app with the Threads use " +
            "case; note Threads has its own App ID + Secret, separate from " +
            "the Facebook pair, and Facebook/Instagram tokens do not work here.",
        permissions = listOf("threads_basic", "threads_content_publish"),
        steps = listOf(
            "Open the Meta developer site (link below), My Apps → Create App, " +
                "and choose the Threads use case (\"Access the Threads API\").",
            "In the app settings note the Threads App ID and Threads App " +
                "Secret, add your OAuth redirect URI plus deauthorize and " +
                "data-deletion callback URLs, and add the permissions " +
                "threads_basic + threads_content_publish.",
            "Add yourself as a tester: App roles → Roles → Add People → " +
                "Threads Tester, then accept the invite in Threads → Account " +
                "Settings → Website permissions.",
            "Authorize: open threads.com/oauth/authorize with client_id = " +
                "Threads App ID, your redirect_uri, " +
                "scope=threads_basic,threads_content_publish, " +
                "response_type=code and a random state; approve as your " +
                "Threads profile.",
            "Exchange the code (valid 1 hour, single use) for a short-lived " +
                "token at graph.threads.com/oauth/access_token, then swap it " +
                "for a long-lived token with grant_type=th_exchange_token. " +
                "The token response also gives your Threads user ID.",
            "Paste Threads user ID + long-lived token into DigiRoom's Threads " +
                "fields above, then tap Test connection."),
        review = "Only app testers can grant the permissions until each " +
            "permission passes Meta App Review (Advanced Access) and the app " +
            "is published. Your own profile as a tester needs no review.",
        limits = "Long-lived token lasts 60 days; refresh it after it is 24 " +
            "hours old and before expiry, then re-paste — DigiRoom does not " +
            "refresh it automatically. Up to 250 API-published posts and " +
            "1,000 replies per profile per rolling 24 hours; posts are max " +
            "500 characters and media must be on a public URL. Publishing " +
            "is container → threads_publish.",
        links = listOf(
            SocialApiGuideLink("Meta for Developers — create app",
                "https://developers.facebook.com"),
            SocialApiGuideLink("Threads API — get started (official)",
                "https://developers.facebook.com/documentation/threads/get-started"))),
    SocialApiGuide(
        platform = "LinkedIn",
        accountNeeded = "A LinkedIn profile to post as yourself, plus a " +
            "LinkedIn Company Page to attach the developer app to (the app " +
            "form will not accept a personal profile; you must be a Page " +
            "admin and verify the association).",
        permissions = listOf("openid", "profile", "w_member_social",
            "w_organization_social (Company Page posts — approval required)"),
        steps = listOf(
            "Open the LinkedIn Developer Portal (link below), My apps → " +
                "Create app, and link it to your Company Page. Verify the " +
                "Page association when LinkedIn asks (a Page admin confirms).",
            "Open the Products tab and add \"Sign In with LinkedIn using " +
                "OpenID Connect\" and \"Share on LinkedIn\". Both are " +
                "self-serve and activate immediately; Share on LinkedIn is " +
                "what grants w_member_social.",
            "Check the Auth tab: OAuth 2.0 scopes should now list openid, " +
                "profile and w_member_social. Note your Client ID / Secret " +
                "if you ever run the OAuth flow yourself.",
            "Generate a token with LinkedIn's OAuth Token Generator (portal " +
                "Docs and Tools menu, or Auth tab → OAuth 2.0 tools → Create " +
                "token): select your app, tick openid + profile + " +
                "w_member_social, request the token and click Allow.",
            "Copy the access token. For the author URN, call " +
                "api.linkedin.com/v2/userinfo with the token and use its sub " +
                "value: urn:li:person:<sub>.",
            "Paste access token + Person URN into DigiRoom's LinkedIn fields " +
                "above, then tap Test connection."),
        review = "Personal posting (w_member_social) is self-serve — no " +
            "review. Posting as a Company Page (w_organization_social) " +
            "needs the Community Management API product: an access request " +
            "with use-case review and Page verification, starting on a " +
            "restricted development tier.",
        limits = "Access token lasts 60 days and self-serve apps get no " +
            "refresh token — generate a new one in the token tool and " +
            "re-paste it when it expires. Community Management development " +
            "tier is capped around 500 API calls/day per app and 100/day " +
            "per member until standard tier is approved.",
        links = listOf(
            SocialApiGuideLink("LinkedIn Developer Portal",
                "https://developer.linkedin.com"),
            SocialApiGuideLink("LinkedIn API access & partner support (official)",
                "https://learn.microsoft.com/en-us/linkedin/shared/linkedin-api-partner-support-guide"),
            SocialApiGuideLink("Posts API permissions (official)",
                "https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api?view=li-lms-2026-11"))),
    SocialApiGuide(
        platform = "Pinterest",
        accountNeeded = "A Pinterest business account. Pinterest reviews " +
            "every app — there is no instant API key.",
        permissions = listOf("boards:read", "pins:read", "pins:write",
            "user_accounts:read"),
        steps = listOf(
            "Open Pinterest Developers (link below) signed in with your " +
                "business account, go to My apps → Connect app, accept the " +
                "Developer Terms and submit the form for Trial access.",
            "Wait for Pinterest's review email. If approved, My apps shows " +
                "your app ID and app secret. On the Configure tab add your " +
                "OAuth redirect URI.",
            "Authorize: open pinterest.com/oauth/ with client_id = app ID, " +
                "your redirect_uri, response_type=code, a random state and " +
                "scope=boards:read,pins:read,pins:write,user_accounts:read; " +
                "approve as your business account.",
            "Exchange the returned code at Pinterest's oauth/token endpoint " +
                "using HTTP Basic auth (app ID : app secret). Copy the access " +
                "token (starts with pina, lasts 30 days). The 24-hour test " +
                "token from the developer site is read-only and cannot " +
                "create Pins.",
            "Get your Board ID from GET api.pinterest.com/v5/boards with " +
                "that token and pick the board Pins should go to.",
            "Paste access token + Board ID into DigiRoom's Pinterest fields " +
                "above, then tap Test connection."),
        review = "Two stages: Trial access first (reviewed application), " +
            "then Standard access via My apps → Upgrade with a demo video " +
            "showing your OAuth flow and a live API action — Pinterest " +
            "requires the video even if you are the only user. On Trial, " +
            "boards and Pins you create are visible only to you, so public " +
            "Pin publishing needs Standard access.",
        limits = "Trial: 1,000 API requests/day per app, 300 of them writes " +
            "(creating Pins/boards). Standard moves to per-minute limits. " +
            "Access token lasts 30 days; DigiRoom stores only the pasted " +
            "token, so re-authorize and re-paste before it expires.",
        links = listOf(
            SocialApiGuideLink("Pinterest Developers — connect app",
                "https://developers.pinterest.com/docs/getting-started/connect-app.md"),
            SocialApiGuideLink("Access tiers: Trial vs Standard (official)",
                "https://developers.pinterest.com/docs/key-concepts/access-tiers/"),
            SocialApiGuideLink("Authentication & scopes (official)",
                "https://developers.pinterest.com/docs/getting-started/set-up-authentication-and-authorization/"))),
    SocialApiGuide(
        platform = "X",
        accountNeeded = "An X account and prepaid API credits. New " +
            "developers are pay-per-use — there is no free tier, and the " +
            "Bearer Token alone cannot post.",
        permissions = listOf("OAuth 1.0a app permission: Read and write",
            "OAuth 2.0 alternative scopes: tweet.read, tweet.write, " +
                "users.read, media.write, offline.access"),
        steps = listOf(
            "Open the X Developer Console (link below), sign in with the X " +
                "account that will post, accept the Developer Agreement and " +
                "complete the developer profile.",
            "Click New App, give it a name, description and use case. X " +
                "shows credentials only once — save them in a password " +
                "manager immediately.",
            "Buy pay-per-use credits in the console; requests fail with a " +
                "zero balance, including DigiRoom's Test connection read.",
            "Open the app's User authentication settings, enable OAuth 1.0a " +
                "and set App permissions to Read and write (add a callback " +
                "URI and website URL if asked), then Save. Do this before " +
                "generating tokens: existing tokens keep their old " +
                "permission.",
            "Open Keys and tokens: copy the API Key + API Key Secret, then " +
                "Generate (or Regenerate, if you just changed permissions) " +
                "the Access Token + Access Token Secret for your own account.",
            "Paste all four values into DigiRoom's X fields above, then tap " +
                "Test connection. If your console no longer offers OAuth " +
                "1.0a tokens for a new app, these fields cannot be filled " +
                "yet — DigiRoom would need OAuth 2.0 support first; do not " +
                "paste the Bearer Token or Client ID/Secret instead."),
        review = "No app review for your own account: accept the terms, " +
            "describe your use, create the app, buy credits. Enterprise " +
            "access is sales-led. Automated posting must still follow X's " +
            "automation rules (no spam, duplicate or bulk unsolicited posts).",
        limits = "Pay-per-use at current published rates: about $0.015 per " +
            "post created and $0.20 for a post containing a URL; reads are " +
            "also charged per resource, so even testing costs credits. " +
            "Check the pricing link before budgeting — rates change. " +
            "Regenerating any key/token invalidates the old value in " +
            "DigiRoom until you paste the new one.",
        links = listOf(
            SocialApiGuideLink("X Developer Console",
                "https://console.x.com"),
            SocialApiGuideLink("Getting access (official)",
                "https://docs.x.com/x-api/getting-started/getting-access"),
            SocialApiGuideLink("X API pricing (official)",
                "https://docs.x.com/x-api/getting-started/pricing")))
)

fun socialApiGuide(platform: String): SocialApiGuide? =
    SOCIAL_API_GUIDES.firstOrNull { it.platform == platform }

/** Full-screen expandable "How to get API" guides for Social settings. */
@Composable
fun SocialApiGuidesDialog(initialPlatform: String? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(initialPlatform) }
    Dialog(onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.94f)
            .clip(RoundedCornerShape(24.dp)).background(Paper)
            .padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("How to get API", fontWeight = FontWeight.Bold,
                        fontSize = 19.sp, color = Ink)
                    Text("Step by step per platform. Tokens are passwords — " +
                        "never share them or paste them into random websites.",
                        color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, "Close guides", tint = Muted) }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(SOCIAL_API_GUIDES, key = { it.platform }) { g ->
                    val expanded = open == g.platform
                    CardBox(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().clickable {
                                open = if (expanded) null else g.platform },
                            verticalAlignment = Alignment.CenterVertically) {
                            PlatformIcon(g.platform, 44)
                            Spacer(Modifier.width(12.dp))
                            Text(g.platform, fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp, color = Ink,
                                modifier = Modifier.weight(1f))
                            Icon(if (expanded) Icons.Filled.KeyboardArrowUp
                                else Icons.Filled.KeyboardArrowDown,
                                if (expanded) "Collapse" else "Expand", tint = Muted)
                        }
                        AnimatedVisibility(expanded) {
                            Column(Modifier.padding(top = 12.dp)) {
                                SOCIAL_SPECS[g.platform]?.let { spec ->
                                    GuideHeading("Paste into DigiRoom")
                                    spec.fields.forEach { f ->
                                        GuideBody("• ${f.label}" +
                                            if (f.required) "" else " (optional)")
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                                GuideHeading("Account needed")
                                GuideBody(g.accountNeeded)
                                Spacer(Modifier.height(8.dp))
                                GuideHeading("Permissions / scopes")
                                g.permissions.forEach { GuideBody("• $it") }
                                Spacer(Modifier.height(8.dp))
                                GuideHeading("Steps")
                                g.steps.forEachIndexed { i, step ->
                                    GuideBody("${i + 1}. $step",
                                        Modifier.padding(top = 4.dp))
                                }
                                Spacer(Modifier.height(8.dp))
                                GuideHeading("App review / audit — honest version")
                                GuideBody(g.review)
                                Spacer(Modifier.height(8.dp))
                                GuideHeading("Limits & token expiry")
                                GuideBody(g.limits)
                                Spacer(Modifier.height(12.dp))
                                g.links.forEach { link ->
                                    Row(Modifier.fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Soft)
                                        .clickable {
                                            runCatching {
                                                context.startActivity(Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(link.url)))
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        Text(link.label, fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Ink, modifier = Modifier.weight(1f))
                                        Text("↗", fontSize = 14.sp, color = Muted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideHeading(text: String) {
    Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink,
        modifier = Modifier.padding(bottom = 3.dp))
}

@Composable
private fun GuideBody(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Muted, fontSize = 12.sp, lineHeight = 17.sp,
        modifier = modifier)
}
