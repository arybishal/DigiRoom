package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetsTest {
    private fun asset(id: String, label: String, kind: String = "",
                      source: String = "", createdAt: Long = 0,
                      uri: String = "file:///files/assets/$id.png",
                      caption: String = "", originId: String = "",
                      cutoutUri: String = "") =
        AssetItem(id, uri, label, source = source, kind = kind,
            createdAt = createdAt, caption = caption, originId = originId,
            cutoutUri = cutoutUri)

    @Test fun legacyKindsAreInferredFromUriAndLabel() {
        assertEquals("photo", assetKindOf(asset("1", "BG removed",
            uri = "content://x/bg_remover/a.png")))
        assertEquals("photo", assetKindOf(asset("2", "AI image",
            uri = "file:///files/generated/a.png")))
        assertEquals("design", assetKindOf(asset("3", "ID Card Maker",
            uri = "file:///files/design/id-card-1.png")))
        assertEquals("pdf", assetKindOf(asset("4", "Merge PDF",
            uri = "content://x/pdf_tools/1-out.pdf")))
        assertEquals("pdf", assetKindOf(asset("5", "Report",
            uri = "file:///files/assets/report.pdf")))
        assertEquals("pdf", assetKindOf(asset("6a", "PDF Editor",
            uri = "content://x/pdf_tools/1-edited.pdf")))
        assertEquals("post", assetKindOf(asset("6", "Hello",
            caption = "Hello world")))
        // Explicit kind always wins over inference.
        assertEquals("design", assetKindOf(asset("7", "Carousel slide 1/3",
            kind = "design")))
    }

    @Test fun legacySourceLabelsAreInferred() {
        assertEquals("Background Remover",
            assetSourceLabel(asset("1", "BG removed (bulk)")))
        assertEquals("AI Image", assetSourceLabel(asset("2", "AI image")))
        assertEquals("Added manually", assetSourceLabel(asset("3", "Image")))
        assertEquals("Carousel Maker", assetSourceLabel(
            asset("4", "Carousel slide 1/3", source = "Carousel Maker")))
    }

    @Test fun filtersSplitByKind() {
        val all = listOf(
            asset("p", "BG removed", kind = "photo"),
            asset("d", "Quote", kind = "design"),
            asset("f", "Merge PDF", kind = "pdf"),
            asset("s", "Post", kind = "post", caption = "hi"))
        assertEquals(4, filterAssets(all, AssetFilter.All, "").size)
        assertEquals(listOf("p"),
            filterAssets(all, AssetFilter.Photos, "").map { it.id })
        assertEquals(listOf("d"),
            filterAssets(all, AssetFilter.Designs, "").map { it.id })
        assertEquals(listOf("f"),
            filterAssets(all, AssetFilter.Pdf, "").map { it.id })
        assertEquals(listOf("s"),
            filterAssets(all, AssetFilter.Posts, "").map { it.id })
    }

    @Test fun searchMatchesLabelSourceAndCaptionNewestFirst() {
        val all = listOf(
            asset("old", "Shoes", source = "Product Photo", createdAt = 10),
            asset("new", "Shoes poster", source = "AI Image", createdAt = 20),
            asset("post", "Launch", kind = "post", createdAt = 30,
                caption = "New shoes are here"),
            asset("other", "Hat", source = "AI Image", createdAt = 40))
        assertEquals(listOf("post", "new", "old"),
            filterAssets(all, AssetFilter.All, "shoes").map { it.id })
        assertEquals(listOf("other", "new"),
            filterAssets(all, AssetFilter.Photos, "ai image").map { it.id })
        assertTrue(filterAssets(all, AssetFilter.All, "zzz").isEmpty())
    }

    @Test fun upsertByOriginReplacesAndKeepsId() {
        val first = asset("a1", "BG removed", kind = "photo", originId = "bg-1",
            uri = "file:///files/assets/one.png", cutoutUri = "file:///c.png")
        val edited = asset("a2", "BG removed", kind = "photo", originId = "bg-1",
            uri = "file:///files/assets/two.png", cutoutUri = "file:///c.png",
            createdAt = 99)
        val result = upsertAssets(listOf(first), listOf(edited))
        assertEquals(1, result.size)
        assertEquals("a1", result[0].id) // id stable across re-edits
        assertEquals("file:///files/assets/two.png", result[0].uri)
        assertTrue(assetIsBgEditable(result[0]))
    }

    @Test fun upsertBySameUriDoesNotDuplicate() {
        val a = asset("a1", "AI image", kind = "photo")
        val again = asset("a2", "AI image", kind = "photo",
            uri = "file:///files/assets/a1.png")
        assertEquals(1, upsertAssets(listOf(a), listOf(again)).size)
        val different = asset("a3", "AI image", kind = "photo",
            uri = "file:///files/assets/other.png")
        assertEquals(2, upsertAssets(listOf(a), listOf(different)).size)
    }

    @Test fun postAssetCarriesMediaCaptionAndOrigin() {
        val p = postAsset("post42", "Big launch\nDetails inside",
            listOf("file:///a.png", "file:///b.png"), now = 1234)
        assertEquals("post", assetKindOf(p))
        assertEquals("Social Composer", p.source)
        assertEquals("post-post42", p.originId)
        assertEquals("file:///a.png", p.uri)
        assertEquals(2, p.mediaUris.size)
        assertEquals("Big launch", p.label)
        assertEquals(1234L, p.createdAt)
        // Caption-only post: no cover uri, label from caption.
        val textOnly = postAsset("p2", "Just words", emptyList())
        assertEquals("", textOnly.uri)
        assertEquals("Just words", textOnly.label)
        // Re-saving the same post updates one asset.
        val updated = postAsset("post42", "Big launch v2", listOf("file:///c.png"))
        val merged = upsertAssets(listOf(p), listOf(updated))
        assertEquals(1, merged.size)
        assertEquals("Big launch v2", merged[0].caption)
    }

    @Test fun aspectRatioUsesDimensionsAndClamps() {
        assertEquals(0.5625f, assetAspectRatio(
            AssetItem("x", "u", "Reel", width = 1080, height = 1920)), 0.001f)
        assertEquals(2.2f, assetAspectRatio(
            AssetItem("x", "u", "Wide", width = 4000, height = 500)), 0.001f)
        assertEquals(0.78f, assetAspectRatio(asset("f", "Doc", kind = "pdf")), 0.001f)
        val unknown = assetAspectRatio(asset("u", "Photo"))
        assertTrue(unknown in 0.45f..2.2f)
        assertFalse(assetIsBgEditable(asset("u", "Photo")))
    }

    @Test fun bgEditStateRoundTrips() {
        val shadow = ShadowSettings(enabled = true, style = ShadowStyle.Floor,
            intensity = 0.5f, softness = 0.7f, offsetX = 0.2f, offsetY = -0.1f)
        val encoded = encodeBgEditState(BG_SOLID_PRESETS[0], shadow,
            ExportAspect.Square)
        val decoded = decodeBgEditState(encoded)
        assertEquals(BG_SOLID_PRESETS[0], decoded.background)
        assertEquals(shadow, decoded.shadow)
        assertEquals(ExportAspect.Square, decoded.aspect)

        val gradient = decodeBgEditState(encodeBgEditState(
            BG_GRADIENT_PRESETS[1], ShadowSettings(), ExportAspect.Portrait))
        assertEquals(BG_GRADIENT_PRESETS[1], gradient.background)
        assertEquals(ExportAspect.Portrait, gradient.aspect)

        // AI scenes cannot persist their bitmap: decode to transparent,
        // shadow/aspect still restore. Garbage also decodes safely.
        val ai = decodeBgEditState(
            "ai:AI Studio|true,Floor,0.5,0.7,0.2,-0.1|Story")
        assertEquals(EditorBackground.Transparent, ai.background)
        assertEquals(shadow, ai.shadow)
        assertEquals(EditorBackground.Transparent,
            decodeBgEditState("nonsense").background)
        assertEquals(EditorBackground.Transparent,
            decodeBgEditState("").background)
    }

    @Test fun assetModelSurvivesBackupAndOldBackupsDecode() {
        val item = newAsset("BG removed", "file:///files/assets/a.png",
            "Background Remover", "photo", originId = "bg-1",
            cutoutUri = "file:///files/assets/cut.png",
            width = 800, height = 1000, editState = "solid:1:White||Square",
            now = 555, id = "asset1")
        val post = postAsset("p9", "Caption here", listOf("file:///m.png"), now = 777)
        val back = Store.backupDecode(
            Store.backupEncode(AppData(assets = listOf(item, post)), "0.9.2", 1L))
        assertEquals(2, back?.assets?.size)
        val restored = back!!.assets.first { it.id == "asset1" }
        assertEquals("Background Remover", restored.source)
        assertEquals("photo", restored.kind)
        assertEquals(555L, restored.createdAt)
        assertEquals("file:///files/assets/cut.png", restored.cutoutUri)
        assertEquals(800, restored.width)
        assertEquals("bg-1", restored.originId)
        assertEquals("Caption here",
            back.assets.first { it.originId == "post-p9" }.caption)

        // Pre-v0.9.2 backup: id/uri/label only.
        val old = Store.backupDecode(
            """{"assets":[{"id":"x1","uri":"file:///files/design/a.png","label":"Quote Image Maker"}]}""")
        assertEquals(1, old?.assets?.size)
        assertEquals("design", assetKindOf(old!!.assets[0]))
        assertEquals(0L, old.assets[0].createdAt)
        assertEquals("", old.assets[0].cutoutUri)
    }
}
