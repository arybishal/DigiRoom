package com.digitalroom.app

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class MiniLmTest {

    // Small BERT-style vocab fixture; ids are line numbers, as in vocab.txt.
    private val vocab = listOf(
        "[PAD]", "[UNK]", "[CLS]", "[SEP]", "[MASK]",
        "hello", "world", "un", "##aff", "##able", "the", "cat", "sat",
        "cafe", ",", ".", "!", "play", "##ing", "shoes", "handmade",
        "kathmandu", "shop", "sells", "in", "for", "daily", "walking",
        "comfort", "our", "is", "a", "good", "day"
    )
    private val tokenizer = WordPieceTokenizer(vocab)

    // ---------- WordPiece tokenizer ----------

    @Test fun tokenizesWordsAndSubwords() {
        assertEquals(listOf("hello", "world"), tokenizer.tokenize("Hello world"))
        assertEquals(listOf("un", "##aff", "##able"), tokenizer.tokenize("unaffable"))
        assertEquals(listOf("play", "##ing"), tokenizer.tokenize("playing"))
    }

    @Test fun basicTokenizeLowercasesStripsAccentsAndSplitsPunctuation() {
        assertEquals(listOf("cafe", ",", "hello", "!"),
            tokenizer.tokenize("Café, HELLO!"))
        assertEquals(listOf("the", "cat", "sat", "."),
            tokenizer.tokenize("  The   cat\tsat. "))
    }

    @Test fun unknownWordsBecomeUnk() {
        assertEquals(listOf("[UNK]"), tokenizer.tokenize("xylophone"))
        // Partial segmentation is not enough: whole word falls back to [UNK].
        assertEquals(listOf("[UNK]"), tokenizer.tokenize("hellozzz"))
        assertEquals(listOf("[UNK]"), tokenizer.tokenize("a".repeat(101)))
    }

    @Test fun encodeAddsClsSepAndMasks() {
        val enc = tokenizer.encode("Hello world.")
        assertEquals(
            listOf(tokenizer.clsId.toLong(), vocab.indexOf("hello").toLong(),
                vocab.indexOf("world").toLong(), vocab.indexOf(".").toLong(),
                tokenizer.sepId.toLong()),
            enc.inputIds.toList())
        assertTrue(enc.attentionMask.all { it == 1L })
        assertTrue(enc.tokenTypeIds.all { it == 0L })
    }

    @Test fun encodeTruncatesToMaxLength() {
        val enc = tokenizer.encode("hello ".repeat(50), maxLength = 8)
        assertEquals(8, enc.inputIds.size)
        assertEquals(tokenizer.clsId.toLong(), enc.inputIds.first())
        assertEquals(tokenizer.sepId.toLong(), enc.inputIds.last())
    }

    @Test fun vocabTextParsingSkipsBlankLines() {
        val t = WordPieceTokenizer.fromVocabText("[PAD]\n[UNK]\n\n[CLS]\n[SEP]\nhello\n")
        assertEquals(2, t.clsId)
        assertEquals(4, t.idOf("hello"))
    }

    // ---------- Pooling / normalize / cosine ----------

    @Test fun meanPoolingRespectsAttentionMask() {
        // 3 tokens x 2 dims; third token is padding and must be ignored.
        val hidden = floatArrayOf(1f, 0f, 0f, 1f, 99f, 99f)
        val pooled = meanPoolNormalize(hidden, seqLen = 3, dim = 2,
            attentionMask = longArrayOf(1, 1, 0))
        val inv = (1.0 / sqrt(2.0)).toFloat()
        assertEquals(inv, pooled[0], 1e-6f)
        assertEquals(inv, pooled[1], 1e-6f)
    }

    @Test fun l2NormalizeMakesUnitVectorAndHandlesZero() {
        val v = l2Normalize(floatArrayOf(3f, 4f))
        assertEquals(0.6f, v[0], 1e-6f)
        assertEquals(0.8f, v[1], 1e-6f)
        assertTrue(l2Normalize(floatArrayOf(0f, 0f)).all { it == 0f })
    }

    @Test fun cosineSimilarityBasics() {
        assertEquals(1f, cosineSimilarity(floatArrayOf(1f, 2f), floatArrayOf(2f, 4f)), 1e-6f)
        assertEquals(0f, cosineSimilarity(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6f)
        assertEquals(-1f, cosineSimilarity(floatArrayOf(1f, 0f), floatArrayOf(-1f, 0f)), 1e-6f)
        assertEquals(0f, cosineSimilarity(floatArrayOf(0f, 0f), floatArrayOf(1f, 0f)), 1e-6f)
        assertEquals(0f, cosineSimilarity(floatArrayOf(1f), floatArrayOf(1f, 2f)), 1e-6f)
    }

    // ---------- Chunking ----------

    @Test fun chunkingKeepsSentencesWhole() {
        val units = embeddingUnits("First sentence here now. Second one follows after it.")
        assertEquals(2, units.size)
        assertEquals(units[0].displayText, units[0].embedText)
    }

    @Test fun chunkingSplitsLongSentenceWithOverlap() {
        val long = (1..250).joinToString(" ") { "word$it" } + "."
        val units = embeddingUnits(long, maxWords = 120, overlapWords = 20)
        assertEquals(3, units.size) // 1-120, 101-220, 201-250
        assertTrue(units.all { it.displayText == long })
        val first = units[0].embedText.split(" ")
        val second = units[1].embedText.split(" ")
        assertEquals(120, first.size)
        assertEquals(first.takeLast(20), second.take(20)) // overlap preserved
        assertEquals(50, units[2].embedText.split(" ").size)
    }

    @Test fun chunkTextForEmbeddingReturnsEmbedTexts() {
        val chunks = chunkTextForEmbedding("One short sentence here. Another short one follows.")
        assertEquals(2, chunks.size)
    }

    // ---------- Semantic analysis (fake embedder) ----------

    /** Deterministic fake: paraphrase pair shares a direction, others orthogonal. */
    private fun fakeEmbed(texts: List<String>): List<FloatArray> = texts.map { t ->
        when {
            t.contains("handmade shoes") || t.contains("crafted footwear") ->
                floatArrayOf(1f, 0f, 0f)
            t.contains("rice") -> floatArrayOf(0f, 1f, 0f)
            else -> floatArrayOf(0f, 0f, 1f)
        }
    }

    @Test fun semanticCatchesParaphraseThatNgramMisses() {
        val source = PlagiarismSource("d1", "Old article", "Draft",
            "Our shop sells handmade shoes in Kathmandu for daily walking comfort.")
        val paraphrase = "Our store offers crafted footwear in the capital for everyday comfort."
        // Exact-phrase check sees little; semantic check flags the sentence.
        assertTrue(analyzePlagiarism(paraphrase, listOf(source)).similarityPercent <= 30)
        val semantic = analyzeSemantic(paraphrase, listOf(source), ::fakeEmbed)
        assertEquals(100, semantic.percent)
        assertEquals(1, semantic.flagged.size)
        assertEquals(100, semantic.flagged[0].cosinePercent)
        assertEquals("Old article", semantic.flagged[0].sourceTitle)
    }

    @Test fun semanticScoreIsShareOfFlaggedSentences() {
        val source = PlagiarismSource("d1", "Old", "Draft",
            "Our shop sells handmade shoes in Kathmandu today.")
        val text = "Our store offers crafted footwear in the capital. " +
            "Cooking rice at home needs clean water. " +
            "Monsoon rain makes roads slippery for motorbikes."
        val semantic = analyzeSemantic(text, listOf(source), ::fakeEmbed)
        assertEquals(3, semantic.checkedSentences)
        assertEquals(1, semantic.flagged.size)
        assertEquals(33, semantic.percent)
    }

    @Test fun semanticEmptyInputsScoreZero() {
        val source = PlagiarismSource("d1", "Old", "Draft", "Some source sentence here.")
        assertEquals(0, analyzeSemantic("", listOf(source), ::fakeEmbed).percent)
        assertEquals(0, analyzeSemantic("Some checked sentence here.", emptyList(),
            ::fakeEmbed).percent)
    }

    @Test fun mergeSemanticIntoReportFlagsAndWarns() {
        val source = PlagiarismSource("d1", "Old article", "Draft",
            "Our shop sells handmade shoes in Kathmandu for daily walking comfort.")
        val paraphrase = "Our store offers crafted footwear in the capital for everyday comfort."
        val base = analyzePlagiarism(paraphrase, listOf(source))
        assertFalse(base.needsWarning)
        assertNull(base.semanticPercent)
        val merged = mergeSemanticResult(base,
            analyzeSemantic(paraphrase, listOf(source), ::fakeEmbed))
        assertEquals(100, merged.semanticPercent)
        assertEquals(1, merged.semanticFlaggedCount)
        assertTrue(merged.needsWarning) // semantic gate, even with low n-gram
        assertEquals(1, merged.flagged.size)
        assertTrue(merged.flagged[0].semanticOnly)
        assertEquals(100, merged.flagged[0].semanticPercent)
        // Summary labels it honestly.
        val summary = plagiarismSummaryText(merged, null)
        assertTrue(summary.contains("semantic (meaning) similarity"))
        assertTrue(summary.contains("NOT a web/Google plagiarism database"))
        assertTrue(summary.contains("your own content"))
    }

    @Test fun mergeDoesNotDuplicateAlreadyFlaggedSentence() {
        val text = "Our shop sells handmade shoes in Kathmandu for daily walking comfort."
        val source = PlagiarismSource("d1", "Old", "Draft", text)
        val base = analyzePlagiarism(text, listOf(source))
        assertEquals(1, base.flagged.size)
        val merged = mergeSemanticResult(base,
            analyzeSemantic(text, listOf(source), ::fakeEmbed))
        assertEquals(1, merged.flagged.size)
        assertFalse(merged.flagged[0].semanticOnly)
        assertEquals(100, merged.flagged[0].semanticPercent)
    }

    // ---------- Download constants ----------

    @Test fun modelUrlsArePinnedHttpsHuggingFace() {
        assertTrue(MINILM_MODEL_URL.startsWith("https://huggingface.co/Xenova/all-MiniLM-L6-v2/resolve/"))
        assertTrue(MINILM_MODEL_URL.endsWith("/onnx/model_quantized.onnx"))
        assertTrue(MINILM_VOCAB_URL.endsWith("/vocab.txt"))
        // Same pinned revision for model + vocab.
        assertEquals(
            MINILM_MODEL_URL.substringBefore("/onnx/"),
            MINILM_VOCAB_URL.substringBefore("/vocab.txt"))
        assertEquals(22_972_370L, MINILM_MODEL_BYTES)
        assertEquals(64, MINILM_MODEL_SHA256.length)
        assertEquals("Apache 2.0", MINILM_LICENSE)
        assertEquals(384, MINILM_EMBED_DIM)
    }
}
