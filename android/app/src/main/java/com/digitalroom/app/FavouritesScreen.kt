package com.digitalroom.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// =====================================================================
// Favourites list (v0.9.3): heart button on the Home + Create top bars
// opens this screen — every favourited tool in one place.
//
// ONE source of truth, unchanged: AppData.pinnedTools via
// favouriteTools()/toggleFavourite() (Tools.kt / MainActivity.kt), the
// same list the heart inside each tool, Create long-press and Home's
// "Favourite tools" section already read/write. Favourites are
// unlimited; this list shows all of them in the user's order.
// =====================================================================

/**
 * Heart button for the Home/Create top bars. Filled heart + count badge
 * when favourites exist, outline heart when none yet. Tap opens the
 * favourites list (Sub.Favourites) either way.
 */
@Composable
fun FavouritesTopBarButton(count: Int, size: Int = 44, bg: Color = Soft,
                           onClick: () -> Unit) {
    Box(Modifier.size(size.dp)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(bg)
            .border(1.dp, Hairline, CircleShape)
            .clickable { onClick() }, Alignment.Center) {
            Icon(
                if (count > 0) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                if (count > 0) "${tr("favourite_tools")} ($count)"
                else tr("favourite_tools"),
                tint = if (count > 0) Ink else Muted,
                modifier = Modifier.size(22.dp))
        }
        if (count > 0) Box(
            Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp)
                .heightIn(min = 18.dp).clip(RoundedCornerShape(50))
                .background(Accent).padding(horizontal = 5.dp),
            Alignment.Center) {
            Text(if (count > 99) "99+" else "$count", color = OnAccent,
                fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Favourites matching [query] (title/category/keywords), user order kept. */
fun filterFavouriteTools(pinned: List<String>, query: String): List<ToolDef> {
    val all = favouriteTools(pinned)
    val q = query.trim()
    if (q.isEmpty()) return all
    return all.filter { t ->
        t.title.contains(q, true) || t.category.contains(q, true) ||
            t.keywords.contains(q, true)
    }
}

@Composable
fun FavouritesScreen(d: AppData, update: ((AppData) -> AppData) -> Unit,
                     go: (Sub) -> Unit, goTab: (Tab) -> Unit,
                     back: () -> Unit, toast: (String) -> Unit) {
    var query by rememberRestoredValue("favourites-query", "")
    val all = remember(d.pinnedTools) { favouriteTools(d.pinnedTools) }
    val visible = remember(d.pinnedTools, query) {
        filterFavouriteTools(d.pinnedTools, query)
    }
    // Removing the last favourite hides the search field; don't leave a
    // stale query filtering the next favourites the user adds.
    LaunchedEffect(all.isEmpty()) { if (all.isEmpty()) query = "" }
    val openTool: (ToolDef) -> Unit = remember(go, goTab) {
        { t -> t.sub?.let { go(it) } ?: t.tab?.let { goTab(it) } }
    }
    Screen(tr("favourite_tools"), onBack = back) {
        Text(
            when (all.size) {
                0 -> "Tools you favourite live here for one-tap access."
                1 -> "1 favourite tool — tap to open it, tap its heart to remove it."
                else -> "${all.size} favourite tools, no limit — tap to open, " +
                    "tap a heart to remove."
            },
            color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        if (all.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Field(query, { query = it }, tr("search_tools") + "…")
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(state = rememberRestoredLazyListState("sub-favourites"),
            modifier = Modifier.weight(1f)) {
            if (all.isEmpty()) item(key = "fav-empty", contentType = "empty") {
                EmptyStateGraphic(ArtKind.Favourites, tr("no_favourite_tools"),
                    "Open a tool and tap the heart at the top — or long-press " +
                        "a tile in Create. It will appear here and on Home.",
                    actionLabel = tr("browse_tools")) { goTab(Tab.Create) }
            } else if (visible.isEmpty()) item(key = "fav-no-match",
                contentType = "empty") {
                EmptyStateGraphic(ArtKind.Search,
                    "No favourite matches \"$query\"",
                    "Try a shorter word, or clear the search to see all " +
                        "${all.size} favourites.",
                    actionLabel = tr("clear_search")) { query = "" }
            }
            items(visible, key = { it.id }, contentType = { "favourite-row" }) { t ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Card)
                    .border(1.dp, Hairline, RoundedCornerShape(24.dp))
                    .clickable { openTool(t) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(AccentSoft), Alignment.Center) {
                        Icon(t.icon, null, tint = Accent,
                            modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(loc(t.title), fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp, color = Ink, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(categoryLabel(t.category), color = Muted,
                            fontSize = 13.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    // Remove from favourites (same toggle as the heart
                    // inside the tool / Create long-press, with toast).
                    Box(Modifier.size(44.dp).clip(CircleShape)
                        .background(AccentSoft)
                        .border(1.dp, Hairline, CircleShape)
                        .clickable { toggleFavourite(t, update, toast) },
                        Alignment.Center) {
                        Icon(Icons.Filled.Favorite,
                            "Remove ${t.title} from favourites",
                            tint = Ink, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted,
                        modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            item(key = "fav-bottom", contentType = "spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
