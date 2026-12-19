package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreTest {
    @Test fun blogTemplatePlaceholdersAreFilled() {
        val out = applyBlogTemplate(
            "Topic: [INSERT TOPIC] Q: [INSERT EXACT QUESTION] B: [INSERT BRAND OR WEBSITE, OPTIONAL] K: [INSERT PRIMARY KEYWORD]",
            "Horn blanks", "How to choose?", "ButtonBlank", "horn button blanks")
        assertTrue(out.contains("Horn blanks"))
        assertTrue(out.contains("How to choose?"))
        assertTrue(out.contains("ButtonBlank"))
        assertTrue(out.contains("horn button blanks"))
    }

    @Test fun defaultDataHasStarterBrandsAndApprovalMode() {
        val d = AppData()
        assertEquals(3, d.brands.size)
        assertEquals("Approval", d.publishingMode)
        assertTrue(d.blogTemplateEnabled)
    }
}

class HashtagParseTest {
    @Test fun numberedVariationsParseToFiveEach() {
        val text = """
            1. #horn #buttons #fashion #craft #wholesale
            2. #naturalhorn #buttonblanks #garment #design #sustainable
            Here you go!
        """.trimIndent()
        val v = parseHashtagVariations(text)
        assertEquals(2, v.size)
        assertTrue(v.all { it.size == 5 })
        assertEquals("#horn", v[0][0])
    }

    @Test fun unnumberedBlockChunksIntoFives() {
        val tags = (1..12).joinToString(" ") { "#tag$it" }
        val v = parseHashtagVariations(tags)
        assertEquals(2, v.size)
        assertTrue(v.all { it.size == 5 })
    }
}

class MarkdownHtmlTest {
    @Test fun headingsListsAndBoldConvert() {
        val html = markdownToHtml("## Title\n\nHello **world**\n\n- one\n- two\n\n1. first")
        assertTrue(html.contains("<h2>Title</h2>"))
        assertTrue(html.contains("<strong>world</strong>"))
        assertTrue(html.contains("<li>one</li>"))
        assertTrue(html.contains("<li>first</li>"))
    }
}
