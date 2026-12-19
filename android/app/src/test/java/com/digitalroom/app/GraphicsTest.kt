package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GraphicsTest {
    @Test fun everyToolCategoryHasArt() {
        // CategoryHeader must never fall through for a real category.
        TOOL_CATEGORIES.forEach { cat ->
            assertTrue(cat, artKindForCategory(cat) in ArtKind.values())
        }
        assertEquals(ArtKind.Create, artKindForCategory("Instagram"))
        assertEquals(ArtKind.Publish, artKindForCategory("WordPress"))
        assertEquals(ArtKind.Cv, artKindForCategory("Job"))
        assertEquals(ArtKind.Assets, artKindForCategory("AI Studio"))
        // Unknown/future categories still get a sensible motif.
        assertEquals(ArtKind.Approvals, artKindForCategory("Something New"))
    }
}
