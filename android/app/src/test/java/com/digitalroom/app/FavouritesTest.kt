package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test

/** v0.9.3 favourites list (Home/Create top-bar heart -> Sub.Favourites). */
class FavouritesTest {

    @Test fun blankQueryShowsAllFavouritesUnlimitedInUserOrder() {
        val many = ToolRegistry.take(25).map { it.id }
        assertEquals(many, filterFavouriteTools(many, "").map { it.id })
        assertEquals(many, filterFavouriteTools(many, "   ").map { it.id })
        // Unknown ids dropped, duplicates collapsed (same as Home section).
        assertEquals(listOf("hooks", "caption"),
            filterFavouriteTools(listOf("hooks", "nope", "caption", "hooks"), "")
                .map { it.id })
        assertTrue(filterFavouriteTools(emptyList(), "").isEmpty())
    }

    @Test fun searchMatchesTitleCategoryAndKeywords() {
        val pinned = listOf("caption", "hooks", "blog", "invoices")
        // Title, case-insensitive.
        assertEquals(listOf("caption"),
            filterFavouriteTools(pinned, "CAPTION").map { it.id })
        // Category.
        assertEquals(listOf("blog"),
            filterFavouriteTools(pinned, "wordpress").map { it.id })
        // Keywords only ("viral" is in Hooks' keywords, not its title).
        assertEquals(listOf("hooks"),
            filterFavouriteTools(pinned, "viral").map { it.id })
        // No match / non-favourite tools never leak into the list.
        assertTrue(filterFavouriteTools(pinned, "hashtag").isEmpty())
        assertTrue(filterFavouriteTools(pinned, "zzzz").isEmpty())
    }

    @Test fun favouritesScreenHasNoFavouriteThisToolHeart() {
        // The list itself (and Home/Create, which carry the top-bar heart
        // instead) must not get Screen()'s favourite-this-tool heart.
        assertNull(favouriteToolIdFor(Sub.Favourites, Tab.Home))
        assertNull(favouriteToolIdFor(Sub.Favourites, Tab.Create))
        assertNull(favouriteToolIdFor(null, Tab.Home))
        assertNull(favouriteToolIdFor(null, Tab.Create))
    }
}
